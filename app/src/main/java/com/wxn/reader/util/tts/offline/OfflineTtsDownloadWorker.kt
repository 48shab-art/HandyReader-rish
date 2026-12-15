package com.wxn.reader.util.tts.offline

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.wxn.base.bean.ReaderText
import com.wxn.base.bean.SpeakSentence
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.util.BreakParagraphUtil
import com.wxn.base.util.Logger
import com.wxn.base.util.toLocale
import com.wxn.bookparser.TextParser
import com.wxn.bookread.data.model.preference.TtsPreferences
import com.wxn.bookread.data.source.local.TtsPreferencesUtil
import com.wxn.reader.data.source.local.AppPreferencesUtil
import com.wxn.reader.domain.repository.BooksRepository
import com.wxn.reader.domain.repository.ChaptersRepository
import com.wxn.reader.domain.use_case.chapters.BookHelper
import com.wxn.reader.util.tts.EdgeBoundary
import com.wxn.reader.util.tts.EdgeTtsClient
import com.wxn.reader.util.tts.GeminiTtsClient
import com.wxn.reader.util.tts.GeminiTtsCredentialStore
import com.wxn.reader.util.tts.PcmAudio
import com.wxn.reader.util.tts.TtsChunkCache
import com.wxn.reader.util.tts.TtsChunker
import com.wxn.reader.util.tts.TtsSynthesisException
import com.wxn.reader.util.tts.TtsVoiceCatalog
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import java.io.File
import java.util.Locale

@HiltWorker
class OfflineTtsDownloadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val booksRepository: BooksRepository,
    private val chaptersRepository: ChaptersRepository,
    private val textParser: TextParser,
    private val appPreferencesUtil: AppPreferencesUtil,
    private val ttsPreferencesUtil: TtsPreferencesUtil,
    private val geminiTtsCredentialStore: GeminiTtsCredentialStore,
    private val offlineRepo: OfflineTtsRepository,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val bookId = inputData.getLong(KEY_BOOK_ID, -1L)
        val chapterIndex = inputData.getInt(KEY_CHAPTER_INDEX, -1)
        val mode = OfflineTtsMode.fromString(inputData.getString(KEY_MODE))
        if (bookId <= 0L || chapterIndex < 0) {
            return Result.failure()
        }

        val tmpDir = offlineRepo.tempChapterDir(bookId, chapterIndex)
        try {
            val book = booksRepository.getBookById(bookId)
                ?: return failWith(bookId, chapterIndex, tmpDir, "Book not found.")

            var chapter = chaptersRepository.getChapter(bookId, chapterIndex).firstOrNull()
            if (chapter == null) {
                chapter = BookHelper.getChapters(applicationContext, bookId, book.filePath, textParser)
                    .firstOrNull { it.chapterIndex == chapterIndex }
            }
            if (chapter == null) {
                return failWith(bookId, chapterIndex, tmpDir, "Chapter $chapterIndex not found.")
            }

            val ttsPrefs = ttsPreferencesUtil.ttsPreferencesFlow.firstOrNull()
            val locale = book.language?.takeIf { it.isNotBlank() }?.toLocale()
                ?: ttsPrefs?.localeCode?.takeIf { it.isNotBlank() }?.let { Locale.forLanguageTag(it) }
                ?: Locale.getDefault()

            val rawTexts = BookHelper.loadChapterContent(applicationContext, book, chapter, textParser)
            val readerTexts = BookHelper.disposeContent(appPreferencesUtil, chapter, rawTexts)

            val sentences = ArrayList<SpeakSentence>()
            for ((pIndex, paragraph) in readerTexts.withIndex()) {
                val paragraphText = when (paragraph) {
                    is ReaderText.Chapter -> paragraph.title
                    is ReaderText.Text -> paragraph.line
                    else -> null
                } ?: continue
                if (paragraphText.isBlank()) continue
                sentences.addAll(
                    BreakParagraphUtil.breakParagraph(
                        paragraphText,
                        locale,
                        chapterIndex,
                        pIndex,
                    )
                )
            }

            val chunks = TtsChunker.buildChunks(sentences)
            if (chunks.isEmpty()) {
                return failWith(bookId, chapterIndex, tmpDir, "Chapter has no speakable text.")
            }

            val geminiApiKey = geminiTtsCredentialStore.getApiKey()
            val geminiModel = ttsPrefs?.geminiModel ?: TtsPreferences.DEFAULT_GEMINI_MODEL
            val geminiVoice = ttsPrefs?.geminiVoice ?: TtsPreferences.DEFAULT_GEMINI_VOICE
            val geminiStyle = ttsPrefs?.geminiStylePrompt.orEmpty()
            val edgeVoice = ttsPrefs?.edgeVoice ?: TtsPreferences.DEFAULT_EDGE_VOICE
            val edgeVoiceOpt = TtsVoiceCatalog.findEdgeVoice(edgeVoice)

            if (mode == OfflineTtsMode.HIGH_QUALITY_GEMINI && geminiApiKey.isBlank()) {
                return failWith(
                    bookId,
                    chapterIndex,
                    tmpDir,
                    "Gemini API key is missing. Add it in TTS Settings.",
                )
            }

            tmpDir.deleteRecursively()
            tmpDir.mkdirs()

            offlineRepo.updateState(
                bookId,
                chapterIndex,
                OfflineChapterDownloadState.Downloading(
                    completedChunks = 0,
                    totalChunks = chunks.size,
                    progress = 0f,
                ),
            )

            val manifestChunks = ArrayList<ManifestChunk>(chunks.size)
            val paragraphMappings = ArrayList<ManifestParagraphMapping>()
            var chapterCursorMs = 0L
            var totalBytes = 0L
            var detectedSampleRate = 24000
            var detectedChannels = 1

            for (chunk in chunks) {
                if (isStopped) {
                    throw CancellationException("Offline TTS download cancelled")
                }

                // Pace Gemini requests to avoid bursting rate limits
                if (mode == OfflineTtsMode.HIGH_QUALITY_GEMINI && chunk.chunkIndex > 0) {
                    delay(GEMINI_CHUNK_PACE_MS)
                }

                val (audio, boundaries) = when (mode) {
                    OfflineTtsMode.HIGH_QUALITY_GEMINI -> {
                        synthesizeGeminiWithRetry(
                            text = chunk.text,
                            apiKey = geminiApiKey,
                            model = geminiModel,
                            voice = geminiVoice,
                            stylePrompt = geminiStyle,
                        ) to emptyList()
                    }
                    OfflineTtsMode.FAST_EDGE -> {
                        val res = synthesizeEdgeWithRetry(
                            text = chunk.text,
                            voiceShortName = edgeVoice,
                            locale = edgeVoiceOpt.locale,
                        )
                        res.audio to res.boundaries
                    }
                }

                detectedSampleRate = audio.sampleRate.coerceAtLeast(8000)
                detectedChannels = audio.channelCount.coerceIn(1, 2)
                val bytesPerFrame = 2 * detectedChannels
                val frames = (audio.pcmBytes.size / bytesPerFrame).toLong()
                val chunkDurationMs = ((frames * 1000L) / detectedSampleRate).coerceAtLeast(1L)

                val fileName = "chunk_${chunk.chunkIndex}.wav"
                val chunkFile = File(tmpDir, fileName)
                TtsChunkCache.writeWavFile(chunkFile, audio)
                totalBytes += chunkFile.length()

                val chunkStartMs = chapterCursorMs
                val chunkEndMs = chunkStartMs + chunkDurationMs

                manifestChunks.add(
                    ManifestChunk(
                        chunkIndex = chunk.chunkIndex,
                        fileName = fileName,
                        durationMs = chunkDurationMs,
                        startMsInChapter = chunkStartMs,
                        endMsInChapter = chunkEndMs,
                        firstSentenceIndex = chunk.firstSentenceIndex,
                        lastSentenceIndex = chunk.lastSentenceIndex,
                        firstParagraphIndex = chunk.firstParagraphIndex,
                        lastParagraphIndex = chunk.lastParagraphIndex,
                        textLength = chunk.text.length,
                    )
                )

                val segmentTimings = TtsChunker.computeSegmentTimings(
                    chunk = chunk,
                    totalDurationMs = chunkDurationMs,
                    boundaries = boundaries,
                )
                val groupedByParagraph = segmentTimings.groupBy { it.paragraphIndex }
                for ((paraIdx, segs) in groupedByParagraph) {
                    val startInChunk = segs.minOf { it.startMs }
                    val endInChunk = segs.maxOf { it.endMs }
                    paragraphMappings.add(
                        ManifestParagraphMapping(
                            paragraphIndex = paraIdx,
                            sentenceStartIndex = segs.minOf { it.sentenceIndex },
                            sentenceEndIndex = segs.maxOf { it.sentenceIndex },
                            chunkIndex = chunk.chunkIndex,
                            startMsInChunk = startInChunk,
                            endMsInChunk = endInChunk,
                            startMsInChapter = chunkStartMs + startInChunk,
                            endMsInChapter = chunkStartMs + endInChunk,
                        )
                    )
                }

                chapterCursorMs = chunkEndMs
                val completed = chunk.chunkIndex + 1
                val progress = completed.toFloat() / chunks.size.toFloat()
                offlineRepo.updateState(
                    bookId,
                    chapterIndex,
                    OfflineChapterDownloadState.Downloading(
                        completedChunks = completed,
                        totalChunks = chunks.size,
                        progress = progress,
                    ),
                )
                setProgress(workDataOf(KEY_PROGRESS to progress))
            }

            val manifest = OfflineChapterManifest(
                bookId = bookId,
                chapterIndex = chapterIndex,
                chapterTitle = chapter.chapterName,
                mode = mode,
                engine = if (mode == OfflineTtsMode.HIGH_QUALITY_GEMINI) TTSEngineType.GEMINI.name else TTSEngineType.EDGE_TTS.name,
                model = if (mode == OfflineTtsMode.HIGH_QUALITY_GEMINI) geminiModel else "",
                voice = if (mode == OfflineTtsMode.HIGH_QUALITY_GEMINI) geminiVoice else edgeVoice,
                sampleRate = detectedSampleRate,
                channelCount = detectedChannels,
                totalDurationMs = chapterCursorMs,
                totalBytes = totalBytes,
                createdAtMs = System.currentTimeMillis(),
                chunks = manifestChunks,
                paragraphMappings = paragraphMappings.sortedWith(compareBy({ it.chunkIndex }, { it.paragraphIndex })),
            )

            if (!offlineRepo.promoteTempChapter(bookId, chapterIndex, manifest)) {
                return failWith(bookId, chapterIndex, tmpDir, "Failed saving offline chapter files.")
            }

            offlineRepo.updateState(
                bookId,
                chapterIndex,
                OfflineChapterDownloadState.Downloaded(
                    sizeBytes = offlineRepo.getChapterSizeBytes(bookId, chapterIndex),
                    totalDurationMs = manifest.totalDurationMs,
                    mode = manifest.mode,
                    voice = manifest.voice,
                ),
            )
            return Result.success()
        } catch (ce: CancellationException) {
            tmpDir.deleteRecursively()
            if (!offlineRepo.isChapterDownloaded(bookId, chapterIndex)) {
                offlineRepo.updateState(bookId, chapterIndex, OfflineChapterDownloadState.NotDownloaded)
            }
            throw ce
        } catch (t: Throwable) {
            Logger.e("OfflineTtsDownloadWorker failed book=$bookId ch=$chapterIndex: ${t.message}")
            return failWith(bookId, chapterIndex, tmpDir, t.message ?: "Offline download failed.")
        }
    }

    private suspend fun synthesizeGeminiWithRetry(
        text: String,
        apiKey: String,
        model: String,
        voice: String,
        stylePrompt: String,
    ): PcmAudio {
        var lastError: TtsSynthesisException? = null
        for (attempt in 0 until MAX_GEMINI_RETRIES) {
            try {
                return GeminiTtsClient.synthesize(
                    text = text,
                    apiKey = apiKey,
                    model = model,
                    voice = voice,
                    stylePrompt = stylePrompt,
                )
            } catch (e: TtsSynthesisException) {
                lastError = e
                if (e.isApiKeyIssue || attempt >= MAX_GEMINI_RETRIES - 1) {
                    throw e
                }
                val is429 = e.httpStatusCode == 429
                if (!is429 && !e.isNetworkIssue) {
                    throw e
                }
                val backoffMs = e.retryAfterMs
                    ?: (3000L * (1 shl minOf(attempt, 4))).coerceAtMost(45_000L)
                Logger.w("OfflineTtsDownloadWorker Gemini retry #${attempt + 1} in ${backoffMs}ms (http=${e.httpStatusCode})")
                delay(backoffMs)
            }
        }
        throw lastError ?: TtsSynthesisException("Gemini synthesis failed.")
    }

    private suspend fun synthesizeEdgeWithRetry(
        text: String,
        voiceShortName: String,
        locale: String,
    ) = run {
        var lastError: Throwable? = null
        for (attempt in 0 until MAX_EDGE_RETRIES) {
            try {
                return@run EdgeTtsClient.synthesizeWithBoundaries(
                    text = text,
                    voiceShortName = voiceShortName,
                    locale = locale,
                )
            } catch (e: TtsSynthesisException) {
                lastError = e
                if (attempt >= MAX_EDGE_RETRIES - 1) throw e
                delay(1000L * (attempt + 1))
            }
        }
        throw (lastError ?: TtsSynthesisException("Edge synthesis failed."))
    }

    private fun failWith(
        bookId: Long,
        chapterIndex: Int,
        tmpDir: File,
        message: String,
    ): Result {
        tmpDir.deleteRecursively()
        offlineRepo.updateState(
            bookId,
            chapterIndex,
            OfflineChapterDownloadState.Failed(message),
        )
        return Result.failure(workDataOf(KEY_ERROR to message))
    }

    companion object {
        const val KEY_BOOK_ID = "book_id"
        const val KEY_CHAPTER_INDEX = "chapter_index"
        const val KEY_MODE = "offline_tts_mode"
        const val KEY_PROGRESS = "progress"
        const val KEY_ERROR = "error"

        private const val GEMINI_CHUNK_PACE_MS = 1500L
        private const val MAX_GEMINI_RETRIES = 5
        private const val MAX_EDGE_RETRIES = 3

        fun uniqueWorkName(bookId: Long, chapterIndex: Int): String {
            return "offline_tts_${bookId}_$chapterIndex"
        }

        fun bookTag(bookId: Long): String = "offline_tts_book_$bookId"

        fun buildRequest(
            bookId: Long,
            chapterIndex: Int,
            mode: OfflineTtsMode,
        ): OneTimeWorkRequest {
            val data = Data.Builder()
                .putLong(KEY_BOOK_ID, bookId)
                .putInt(KEY_CHAPTER_INDEX, chapterIndex)
                .putString(KEY_MODE, mode.name)
                .build()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            return OneTimeWorkRequestBuilder<OfflineTtsDownloadWorker>()
                .setInputData(data)
                .setConstraints(constraints)
                .addTag(bookTag(bookId))
                .addTag(uniqueWorkName(bookId, chapterIndex))
                .build()
        }
    }
}
