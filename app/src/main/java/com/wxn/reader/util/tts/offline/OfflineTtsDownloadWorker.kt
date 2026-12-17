package com.wxn.reader.util.tts.offline

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.getOfflineTtsConfig
import com.wxn.base.bean.DownloadFileType
import com.wxn.base.bean.MODEL_TYPE_KITTEN
import com.wxn.base.bean.MODEL_TYPE_KOKORO
import com.wxn.base.bean.MODEL_TYPE_MATCHA_ICEFALL
import com.wxn.base.bean.MODEL_TYPE_VITS_PIPER
import com.wxn.base.bean.ReaderText
import com.wxn.base.bean.SpeakSentence
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.util.BreakParagraphUtil
import com.wxn.base.util.Logger
import com.wxn.base.util.PathUtil
import com.wxn.base.util.SherpaOnnxDeviceChecker
import com.wxn.base.util.toLocale
import com.wxn.bookparser.TextParser
import com.wxn.bookread.data.model.preference.TtsPreferences
import com.wxn.bookread.data.source.local.TtsPreferencesUtil
import com.wxn.reader.R
import com.wxn.reader.data.source.local.AppPreferencesUtil
import com.wxn.reader.domain.model.TTSModelData
import com.wxn.reader.domain.repository.BooksRepository
import com.wxn.reader.domain.repository.ChaptersRepository
import com.wxn.reader.domain.repository.TTSModelsRepository
import com.wxn.reader.domain.use_case.chapters.BookHelper
import com.wxn.reader.util.tts.EdgeBoundary
import com.wxn.reader.util.tts.EdgeTtsClient
import com.wxn.reader.util.tts.GeminiTimingAligner
import com.wxn.reader.util.tts.GeminiTtsClient
import com.wxn.reader.util.tts.GeminiTtsCredentialStore
import com.wxn.reader.util.tts.HinglishDialogueRouter
import com.wxn.reader.util.tts.PcmAudio
import com.wxn.reader.util.tts.TtsChunkCache
import com.wxn.reader.util.tts.TtsChunker
import com.wxn.reader.util.tts.TtsSynthesisException
import com.wxn.reader.util.tts.TtsTextPreprocessor
import com.wxn.reader.util.tts.TtsVoiceCatalog
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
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
    private val ttsModelsRepository: TTSModelsRepository,
) : CoroutineWorker(appContext, params) {

    private val notificationManager: NotificationManager by lazy {
        applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    @Volatile
    private var adaptiveGeminiPaceMs: Long = GEMINI_INITIAL_PACE_MS

    override suspend fun doWork(): Result {
        val bookId = inputData.getLong(KEY_BOOK_ID, -1L)
        val chapterIndex = inputData.getInt(KEY_CHAPTER_INDEX, -1)
        val mode = OfflineTtsMode.fromString(inputData.getString(KEY_MODE))
        if (bookId <= 0L || chapterIndex < 0) {
            return Result.failure()
        }

        val notifId = notifIdFor(bookId, chapterIndex)
        ensureDownloadNotificationChannel()

        var poolDir = offlineRepo.chapterBaseDir(bookId, chapterIndex)
        var displayChapterTitle = applicationContext.getString(R.string.audio_offline_chapter_fallback, chapterIndex + 1)
        var sherpaTts: OfflineTts? = null
        try {
            val book = booksRepository.getBookById(bookId)
                ?: return failWith(bookId, chapterIndex, notifId, displayChapterTitle, "Book not found.", clearTmp = false, tmpDir = poolDir)

            var chapter = chaptersRepository.getChapter(bookId, chapterIndex).firstOrNull()
            if (chapter == null) {
                chapter = BookHelper.getChapters(applicationContext, bookId, book.filePath, textParser)
                    .firstOrNull { it.chapterIndex == chapterIndex }
            }
            if (chapter == null) {
                return failWith(bookId, chapterIndex, notifId, displayChapterTitle, "Chapter $chapterIndex not found.", clearTmp = false, tmpDir = poolDir)
            }
            displayChapterTitle = chapter.chapterName.ifBlank { displayChapterTitle }

            promoteToForegroundIfPermitted(
                notifId = notifId,
                chapterTitle = displayChapterTitle,
                completed = 0,
                total = 1,
                indeterminate = true,
            )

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
                    BreakParagraphUtil.buildParagraphSentences(
                        paragraph = paragraphText,
                        language = locale,
                        chapterIndex = chapterIndex,
                        paragraphIndex = pIndex,
                    )
                )
            }

            val chunks = when (mode) {
                OfflineTtsMode.HIGH_QUALITY_GEMINI -> TtsChunker.buildChunks(
                    sentences = sentences,
                    targetMinChars = TtsChunker.GEMINI_TARGET_MIN_CHUNK_CHARS,
                    targetMaxChars = TtsChunker.GEMINI_TARGET_MAX_CHUNK_CHARS,
                )
                OfflineTtsMode.OFFLINE_NEURAL_AI -> TtsChunker.buildChunks(
                    sentences = sentences,
                    targetMinChars = 160,
                    targetMaxChars = 320,
                )
                OfflineTtsMode.FAST_EDGE -> TtsChunker.buildChunks(sentences)
            }
            if (chunks.isEmpty()) {
                return failWith(bookId, chapterIndex, notifId, displayChapterTitle, "Chapter has no speakable text.", clearTmp = false, tmpDir = poolDir)
            }

            val geminiApiKeys = geminiTtsCredentialStore.getApiKeys()
            val geminiModel = ttsPrefs?.geminiModel ?: TtsPreferences.DEFAULT_GEMINI_MODEL
            val geminiVoice = ttsPrefs?.geminiVoice ?: TtsPreferences.DEFAULT_GEMINI_VOICE
            val geminiStyle = ttsPrefs?.geminiStylePrompt.orEmpty()
            val edgeVoice = ttsPrefs?.edgeVoice ?: TtsPreferences.DEFAULT_EDGE_VOICE
            val edgeVoiceOpt = TtsVoiceCatalog.findEdgeVoice(edgeVoice)
            val dualVoiceEnabled = ttsPrefs?.dualVoiceHindiDialogue ?: false
            val hindiDialogueVoice = ttsPrefs?.hindiDialogueVoice ?: TtsPreferences.DEFAULT_HINDI_VOICE
            val devanagariHinglish = ttsPrefs?.devanagariHinglishAudio ?: false
            val customPronunciationsJson = ttsPrefs?.customPronunciationsJson.orEmpty()
            val customPronunciations = TtsTextPreprocessor.parsePronunciations(customPronunciationsJson)
            val sherpaSpeakerId = ttsPrefs?.selectedSpeaker ?: 0
            val sherpaSpeed = ttsPrefs?.speed ?: 1.0f

            if (mode == OfflineTtsMode.HIGH_QUALITY_GEMINI && geminiApiKeys.isEmpty()) {
                return failWith(
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    notifId = notifId,
                    chapterTitle = displayChapterTitle,
                    message = "Gemini API key is missing. Add it in TTS Settings.",
                    clearTmp = false,
                    tmpDir = poolDir,
                )
            }

            var sherpaModelName = ""
            var sherpaModelLocale = ""
            if (mode == OfflineTtsMode.OFFLINE_NEURAL_AI) {
                if (!SherpaOnnxDeviceChecker.isDeviceSupported(applicationContext)) {
                    return failWith(
                        bookId = bookId,
                        chapterIndex = chapterIndex,
                        notifId = notifId,
                        chapterTitle = displayChapterTitle,
                        message = "On-device neural TTS is not supported on this device.",
                        clearTmp = false,
                        tmpDir = poolDir,
                    )
                }
                val selectedName = ttsPrefs?.selectedTTSModel?.takeIf { it.isNotBlank() }
                val modelData = selectedName?.let { ttsModelsRepository.getLocalModelByName(it) }
                    ?: ttsModelsRepository.getDownloadedModels().firstOrNull()?.firstOrNull()
                if (modelData == null) {
                    return failWith(
                        bookId = bookId,
                        chapterIndex = chapterIndex,
                        notifId = notifId,
                        chapterTitle = displayChapterTitle,
                        message = "No offline sherpa-onnx voice model installed. Download one in Engines & Voices.",
                        clearTmp = false,
                        tmpDir = poolDir,
                    )
                }
                sherpaModelName = modelData.name
                sherpaModelLocale = modelData.locale
                sherpaTts = createOfflineSherpaTts(modelData)
                if (sherpaTts == null) {
                    return failWith(
                        bookId = bookId,
                        chapterIndex = chapterIndex,
                        notifId = notifId,
                        chapterTitle = displayChapterTitle,
                        message = "Failed to initialize local sherpa-onnx model ($sherpaModelName).",
                        clearTmp = false,
                        tmpDir = poolDir,
                    )
                }
            }

            val engineName = when (mode) {
                OfflineTtsMode.HIGH_QUALITY_GEMINI -> TTSEngineType.GEMINI.name
                OfflineTtsMode.FAST_EDGE -> TTSEngineType.EDGE_TTS.name
                OfflineTtsMode.OFFLINE_NEURAL_AI -> TTSEngineType.OFFLINE_NEURAL_AI.name
            }
            val voiceKey = when (mode) {
                OfflineTtsMode.HIGH_QUALITY_GEMINI -> {
                    val styleTag = if (geminiStyle.isBlank()) "nostyle" else sha256Short(geminiStyle)
                    val base = "${geminiModel}_${geminiVoice}_$styleTag"
                    if (dualVoiceEnabled) "${base}_dv_${hindiDialogueVoice.replace(Regex("[^A-Za-z0-9._-]"), "_")}" else base
                }
                OfflineTtsMode.FAST_EDGE -> {
                    if (dualVoiceEnabled) "${edgeVoice}_dv_${hindiDialogueVoice.replace(Regex("[^A-Za-z0-9._-]"), "_")}" else edgeVoice
                }
                OfflineTtsMode.OFFLINE_NEURAL_AI -> "${sherpaModelName}_spk$sherpaSpeakerId"
            }

            poolDir = offlineRepo.poolDir(bookId, chapterIndex, engineName, voiceKey).apply { mkdirs() }
            val existingManifest = offlineRepo.loadManifestForPool(poolDir)

            val alreadyDoneCount = chunks.count { ch ->
                val f = File(poolDir, TtsChunkCache.slotFileName(ch.chunkIndex))
                f.exists() && f.length() > 44L
            }
            val initialProgress = if (chunks.isNotEmpty()) {
                (alreadyDoneCount.toFloat() / chunks.size.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }

            offlineRepo.updateState(
                bookId,
                chapterIndex,
                OfflineChapterDownloadState.Downloading(
                    completedChunks = alreadyDoneCount,
                    totalChunks = chunks.size,
                    progress = initialProgress,
                ),
            )
            postProgressNotification(
                notifId = notifId,
                chapterTitle = displayChapterTitle,
                completed = alreadyDoneCount,
                total = chunks.size,
                indeterminate = alreadyDoneCount == 0,
            )

            val manifestChunks = ArrayList<ManifestChunk>(chunks.size)
            val paragraphMappings = ArrayList<ManifestParagraphMapping>()
            var chapterCursorMs = 0L
            var totalBytes = 0L
            var detectedSampleRate = 24000
            var detectedChannels = 1
            var synthesizedSinceStart = 0
            var completedCount = alreadyDoneCount
            var synthCharsCount = 0L
            var synthElapsedMs = 0L
            val totalRemainingCharsInit = chunks.sumOf { ch ->
                val f = File(poolDir, TtsChunkCache.slotFileName(ch.chunkIndex))
                if (f.exists() && f.length() > 44L) 0L else ch.text.length.toLong()
            }
            var remainingChars = totalRemainingCharsInit
            val bypassDevanagari = (mode == OfflineTtsMode.OFFLINE_NEURAL_AI &&
                TtsTextPreprocessor.isSingleLanguageEnglishSherpaModel(sherpaModelLocale, sherpaModelName)) ||
                (mode == OfflineTtsMode.FAST_EDGE &&
                    TtsVoiceCatalog.isNonMultilingualEnglishEdgeVoice(edgeVoice))

            for (chunk in chunks) {
                if (isStopped) {
                    throw CancellationException("Offline TTS download cancelled")
                }

                val fileName = TtsChunkCache.slotFileName(chunk.chunkIndex)
                val chunkFile = File(poolDir, fileName)
                val cachedChunkAudio = if (chunkFile.exists() && chunkFile.length() > 44L) {
                    runCatching { TtsChunkCache.readWavFile(chunkFile) }.getOrNull()
                } else {
                    null
                }

                val audio: PcmAudio
                val boundaries: List<EdgeBoundary>
                if (cachedChunkAudio != null) {
                    audio = cachedChunkAudio
                    boundaries = existingManifest?.chunks
                        ?.firstOrNull { it.chunkIndex == chunk.chunkIndex }
                        ?.wordTimings
                        ?.map { EdgeBoundary(it.offsetMs, it.durationMs, it.text, isWord = true) }
                        .orEmpty()
                } else {
                    if (mode == OfflineTtsMode.HIGH_QUALITY_GEMINI && synthesizedSinceStart > 0) {
                        delay(adaptiveGeminiPaceMs)
                    }
                    var payloadText = TtsTextPreprocessor.applyCustomPronunciations(chunk.text, customPronunciations)
                    if (devanagariHinglish && !bypassDevanagari && geminiApiKeys.isNotEmpty()) {
                        payloadText = TtsTextPreprocessor.convertHinglishToDevanagariCached(
                            context = applicationContext,
                            text = payloadText,
                            apiKeys = geminiApiKeys,
                        )
                    }

                    val chunkStartWallMs = System.currentTimeMillis()
                    val synthesized = when (mode) {
                        OfflineTtsMode.HIGH_QUALITY_GEMINI -> {
                            val geminiAudio = synthesizeGeminiChunkWithDualVoice(
                                text = payloadText,
                                apiKeys = geminiApiKeys,
                                model = geminiModel,
                                voice = geminiVoice,
                                stylePrompt = geminiStyle,
                                dualVoiceEnabled = dualVoiceEnabled,
                                hindiDialogueVoice = hindiDialogueVoice,
                                notifId = notifId,
                                chapterTitle = displayChapterTitle,
                                completedSoFar = completedCount,
                                totalChunks = chunks.size,
                            )
                            val refinedBoundaries = runCatching {
                                GeminiTimingAligner.alignBoundaries(
                                    chunk = chunk,
                                    audio = geminiAudio,
                                    context = applicationContext,
                                    devanagariHinglishAudio = devanagariHinglish && !bypassDevanagari,
                                    customPronunciationsJson = customPronunciationsJson,
                                    geminiApiKeys = geminiApiKeys,
                                )
                            }.getOrDefault(emptyList())
                            geminiAudio to refinedBoundaries
                        }
                        OfflineTtsMode.FAST_EDGE -> {
                            synthesizeEdgeChunkWithDualVoice(
                                text = payloadText,
                                edgeVoice = edgeVoice,
                                edgeLocale = edgeVoiceOpt.locale,
                                dualVoiceEnabled = dualVoiceEnabled,
                                hindiDialogueVoice = hindiDialogueVoice,
                                geminiApiKeys = geminiApiKeys,
                                geminiModel = geminiModel,
                                geminiStyle = geminiStyle,
                            )
                        }
                        OfflineTtsMode.OFFLINE_NEURAL_AI -> {
                            val localTts = sherpaTts ?: throw TtsSynthesisException("Local sherpa-onnx engine is null.")
                            val generated = localTts.generateWithConfig(
                                text = payloadText,
                                config = GenerationConfig(sid = sherpaSpeakerId, speed = sherpaSpeed),
                            )
                            val samples = generated.samples
                            val sr = generated.sampleRate.coerceAtLeast(8000)
                            if (samples.isEmpty()) {
                                throw TtsSynthesisException("Local sherpa-onnx produced empty audio.")
                            }
                            val pcm = ByteArray(samples.size * 2)
                            for (i in samples.indices) {
                                val s = (samples[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort().toInt()
                                pcm[i * 2] = (s and 0xFF).toByte()
                                pcm[i * 2 + 1] = ((s ushr 8) and 0xFF).toByte()
                            }
                            PcmAudio(pcmBytes = pcm, sampleRate = sr, channelCount = 1) to emptyList()
                        }
                    }
                    val chunkElapsedMs = (System.currentTimeMillis() - chunkStartWallMs).coerceAtLeast(1L)
                    synthCharsCount += chunk.text.length.coerceAtLeast(1)
                    synthElapsedMs += chunkElapsedMs
                    remainingChars = (remainingChars - chunk.text.length).coerceAtLeast(0L)

                    audio = synthesized.first
                    boundaries = synthesized.second
                    synthesizedSinceStart++
                    completedCount = (completedCount + 1).coerceAtMost(chunks.size)

                    val tmpChunk = File(poolDir, "$fileName.tmp")
                    TtsChunkCache.writeWavFile(tmpChunk, audio)
                    if (chunkFile.exists()) chunkFile.delete()
                    if (!tmpChunk.renameTo(chunkFile)) {
                        tmpChunk.copyTo(chunkFile, overwrite = true)
                        tmpChunk.delete()
                    }
                }

                detectedSampleRate = audio.sampleRate.coerceAtLeast(8000)
                detectedChannels = audio.channelCount.coerceIn(1, 2)
                val bytesPerFrame = 2 * detectedChannels
                val frames = (audio.pcmBytes.size / bytesPerFrame).toLong()
                val chunkDurationMs = ((frames * 1000L) / detectedSampleRate).coerceAtLeast(1L)
                totalBytes += chunkFile.length()

                val chunkStartMs = chapterCursorMs
                val chunkEndMs = chunkStartMs + chunkDurationMs

                val segmentTimings = TtsChunker.computeSegmentTimings(
                    chunk = chunk,
                    totalDurationMs = chunkDurationMs,
                    boundaries = boundaries,
                )
                val wordTimings = boundaries.filter { it.isWord }.map {
                    ManifestWordTiming(offsetMs = it.offsetMs, durationMs = it.durationMs, text = it.text)
                }
                val sentenceTimings = segmentTimings.map {
                    ManifestSentenceTiming(
                        sentenceIndex = it.sentenceIndex,
                        paragraphIndex = it.paragraphIndex,
                        startMs = it.startMs,
                        endMs = it.endMs,
                    )
                }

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
                        wordTimings = wordTimings,
                        sentenceTimings = sentenceTimings,
                    )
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
                val progress = completedCount.toFloat() / chunks.size.toFloat()
                val etaSeconds = if (synthCharsCount > 0L && remainingChars > 0L) {
                    val msPerChar = synthElapsedMs.toDouble() / synthCharsCount.toDouble()
                    ((remainingChars.toDouble() * msPerChar) / 1000.0).toLong().coerceAtLeast(1L)
                } else {
                    null
                }

                val partialManifest = OfflineChapterManifest(
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    chapterTitle = chapter.chapterName,
                    mode = mode,
                    engine = engineName,
                    model = when (mode) {
                        OfflineTtsMode.HIGH_QUALITY_GEMINI -> geminiModel
                        OfflineTtsMode.OFFLINE_NEURAL_AI -> sherpaModelName
                        OfflineTtsMode.FAST_EDGE -> ""
                    },
                    voice = voiceKey,
                    sampleRate = detectedSampleRate,
                    channelCount = detectedChannels,
                    totalDurationMs = chapterCursorMs,
                    totalBytes = totalBytes,
                    createdAtMs = System.currentTimeMillis(),
                    chunks = manifestChunks.toList(),
                    paragraphMappings = paragraphMappings.sortedWith(compareBy({ it.chunkIndex }, { it.paragraphIndex })),
                    pinned = false,
                    totalChunksInChapter = chunks.size,
                )
                offlineRepo.writeManifest(poolDir, partialManifest)

                offlineRepo.updateState(
                    bookId,
                    chapterIndex,
                    OfflineChapterDownloadState.Downloading(
                        completedChunks = completedCount,
                        totalChunks = chunks.size,
                        progress = progress,
                        etaSeconds = etaSeconds,
                    ),
                )
                setProgress(workDataOf(KEY_PROGRESS to progress))
                postProgressNotification(
                    notifId = notifId,
                    chapterTitle = displayChapterTitle,
                    completed = completedCount,
                    total = chunks.size,
                    indeterminate = false,
                    etaSeconds = etaSeconds,
                )
            }

            val manifest = OfflineChapterManifest(
                bookId = bookId,
                chapterIndex = chapterIndex,
                chapterTitle = chapter.chapterName,
                mode = mode,
                engine = engineName,
                model = when (mode) {
                    OfflineTtsMode.HIGH_QUALITY_GEMINI -> geminiModel
                    OfflineTtsMode.OFFLINE_NEURAL_AI -> sherpaModelName
                    OfflineTtsMode.FAST_EDGE -> ""
                },
                voice = voiceKey,
                sampleRate = detectedSampleRate,
                channelCount = detectedChannels,
                totalDurationMs = chapterCursorMs,
                totalBytes = totalBytes,
                createdAtMs = System.currentTimeMillis(),
                chunks = manifestChunks,
                paragraphMappings = paragraphMappings.sortedWith(compareBy({ it.chunkIndex }, { it.paragraphIndex })),
                pinned = true,
                totalChunksInChapter = chunks.size,
            )

            if (!offlineRepo.writeManifest(poolDir, manifest)) {
                return failWith(
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    notifId = notifId,
                    chapterTitle = displayChapterTitle,
                    message = "Failed saving offline chapter files.",
                    clearTmp = false,
                    tmpDir = poolDir,
                )
            }

            val savedSizeBytes = offlineRepo.getChapterSizeBytes(bookId, chapterIndex)
            offlineRepo.updateState(
                bookId,
                chapterIndex,
                OfflineChapterDownloadState.Downloaded(
                    sizeBytes = savedSizeBytes,
                    totalDurationMs = manifest.totalDurationMs,
                    mode = manifest.mode,
                    voice = manifest.voice,
                ),
            )
            postCompletionNotification(notifId, displayChapterTitle, savedSizeBytes)
            return Result.success()
        } catch (ce: CancellationException) {
            // Preserve completed chunk_*.wav and incremental manifest.json on worker stop/preemption
            // so retries resume instead of resetting to 0%.
            runCatching { notificationManager.cancel(notifId) }
            if (!offlineRepo.isChapterDownloaded(bookId, chapterIndex)) {
                offlineRepo.updateState(bookId, chapterIndex, OfflineChapterDownloadState.NotDownloaded)
            }
            throw ce
        } catch (t: Throwable) {
            Logger.e("OfflineTtsDownloadWorker failed book=$bookId ch=$chapterIndex: ${t.message}")
            return failWith(
                bookId = bookId,
                chapterIndex = chapterIndex,
                notifId = notifId,
                chapterTitle = displayChapterTitle,
                message = t.message ?: "Offline download failed.",
                clearTmp = false,
                tmpDir = poolDir,
            )
        } finally {
            runCatching { sherpaTts?.release() }
        }
    }

    private fun createOfflineSherpaTts(modelData: TTSModelData): OfflineTts? {
        return runCatching {
            val modelDirName = "${modelData.type}-${modelData.locale}-${modelData.name}"
            var engineModelDir = File(PathUtil.getDownloadDir(applicationContext, DownloadFileType.TTS_MODEL), modelDirName)
            if (!engineModelDir.exists()) {
                val parent = PathUtil.getDownloadDir(applicationContext, DownloadFileType.TTS_MODEL)
                engineModelDir = parent.listFiles().orEmpty().firstOrNull {
                    it.isDirectory && it.name.contains(modelData.name) && it.name.startsWith(modelData.type)
                } ?: engineModelDir
            }
            if (!engineModelDir.exists()) return null

            var dataDir = ""
            var vocoder = ""
            for (baseData in modelData.base.orEmpty()) {
                val depDir = PathUtil.getDownloadDir(applicationContext, DownloadFileType.TTS_DEPENDENCY)
                val dirCandidate = File(depDir, baseData.name)
                val onnxCandidate = File(depDir, if (baseData.name.endsWith(".onnx")) baseData.name else "${baseData.name}.onnx")
                val localPath = when {
                    dirCandidate.exists() && dirCandidate.isDirectory -> dirCandidate.absolutePath
                    onnxCandidate.exists() && onnxCandidate.isFile -> onnxCandidate.absolutePath
                    else -> ""
                }
                if (baseData.name == "espeak-ng-data") dataDir = localPath
                else if (baseData.name == "vocos-22khz-univ" || baseData.name == "vocos-16khz-univ") vocoder = localPath
            }

            var modelName = ""
            var acousticModelName = ""
            var voices = ""
            var lexicon = ""
            var ruleFsts = ""
            var isKitten = false
            val files = engineModelDir.listFiles().orEmpty()
            when (modelData.type) {
                MODEL_TYPE_VITS_PIPER -> {
                    modelName = files.firstOrNull { it.name.endsWith(".onnx") }?.name.orEmpty()
                }
                MODEL_TYPE_MATCHA_ICEFALL -> {
                    for (f in files) {
                        if (f.name == "lexicon.txt") lexicon = f.name
                        else if (f.name == "model-steps-3.onnx") acousticModelName = f.name
                    }
                }
                MODEL_TYPE_KITTEN -> {
                    for (f in files) {
                        if (f.name.endsWith(".onnx")) modelName = f.name
                        else if (f.name == "voices.bin") voices = f.name
                    }
                    isKitten = true
                }
                MODEL_TYPE_KOKORO -> {
                    val lexs = mutableListOf<String>()
                    val fsts = mutableListOf<String>()
                    for (f in files) {
                        if (f.name.endsWith(".onnx")) modelName = f.name
                        else if (f.name == "voices.bin") voices = f.name
                        else if (f.name.startsWith("lexicon") && f.name.endsWith(".txt")) lexs.add(f.absolutePath)
                        else if (f.name.endsWith(".fst")) fsts.add(f.absolutePath)
                    }
                    lexicon = lexs.joinToString(",")
                    ruleFsts = fsts.joinToString(",")
                }
            }
            val numThreads = if (SherpaOnnxDeviceChecker.isLowEndDevice()) 1 else null
            val config = getOfflineTtsConfig(
                modelDir = engineModelDir.absolutePath,
                modelName = modelName,
                acousticModelName = acousticModelName,
                vocoder = vocoder,
                voices = voices,
                lexicon = lexicon,
                dataDir = dataDir,
                dictDir = "",
                ruleFsts = ruleFsts,
                ruleFars = "",
                numThreads = numThreads,
                isKitten = isKitten,
            )
            OfflineTts(assetManager = null, config = config)
        }.onFailure {
            Logger.e("OfflineTtsDownloadWorker: createOfflineSherpaTts failed: ${it.message}")
        }.getOrNull()
    }

    private suspend fun synthesizeGeminiChunkWithDualVoice(
        text: String,
        apiKeys: List<String>,
        model: String,
        voice: String,
        stylePrompt: String,
        dualVoiceEnabled: Boolean,
        hindiDialogueVoice: String,
        notifId: Int,
        chapterTitle: String,
        completedSoFar: Int,
        totalChunks: Int,
    ): PcmAudio {
        if (!dualVoiceEnabled) {
            return synthesizeGeminiWithRetry(
                text = text,
                apiKeys = apiKeys,
                model = model,
                voice = voice,
                stylePrompt = stylePrompt,
                notifId = notifId,
                chapterTitle = chapterTitle,
                completedSoFar = completedSoFar,
                totalChunks = totalChunks,
            )
        }
        val spans = HinglishDialogueRouter.splitForDualVoice(text)
        if (spans.none { it.isHindiDialogue }) {
            return synthesizeGeminiWithRetry(
                text = text,
                apiKeys = apiKeys,
                model = model,
                voice = voice,
                stylePrompt = stylePrompt,
                notifId = notifId,
                chapterTitle = chapterTitle,
                completedSoFar = completedSoFar,
                totalChunks = totalChunks,
            )
        }
        val pcms = ArrayList<PcmAudio>(spans.size)
        for (span in spans) {
            if (span.isHindiDialogue) {
                val hindiIsEdge = TtsVoiceCatalog.isEdgeVoiceId(hindiDialogueVoice)
                if (!hindiIsEdge) {
                    pcms.add(
                        synthesizeGeminiWithRetry(
                            text = span.text,
                            apiKeys = apiKeys,
                            model = model,
                            voice = hindiDialogueVoice,
                            stylePrompt = stylePrompt,
                            notifId = notifId,
                            chapterTitle = chapterTitle,
                            completedSoFar = completedSoFar,
                            totalChunks = totalChunks,
                        )
                    )
                } else {
                    val edgeOpt = TtsVoiceCatalog.edgeVoices.find { it.shortName == hindiDialogueVoice }
                        ?: TtsVoiceCatalog.findEdgeVoice("hi-IN-SwaraNeural")
                    pcms.add(synthesizeEdgeWithRetry(span.text, edgeOpt.shortName, edgeOpt.locale).audio)
                }
            } else {
                pcms.add(
                    synthesizeGeminiWithRetry(
                        text = span.text,
                        apiKeys = apiKeys,
                        model = model,
                        voice = voice,
                        stylePrompt = stylePrompt,
                        notifId = notifId,
                        chapterTitle = chapterTitle,
                        completedSoFar = completedSoFar,
                        totalChunks = totalChunks,
                    )
                )
            }
        }
        return HinglishDialogueRouter.concatenatePcm(pcms)
    }

    private suspend fun synthesizeEdgeChunkWithDualVoice(
        text: String,
        edgeVoice: String,
        edgeLocale: String,
        dualVoiceEnabled: Boolean,
        hindiDialogueVoice: String,
        geminiApiKeys: List<String>,
        geminiModel: String,
        geminiStyle: String,
    ): Pair<PcmAudio, List<EdgeBoundary>> {
        if (!dualVoiceEnabled) {
            val res = synthesizeEdgeWithRetry(text, edgeVoice, edgeLocale)
            return res.audio to res.boundaries
        }
        val spans = HinglishDialogueRouter.splitForDualVoice(text)
        if (spans.none { it.isHindiDialogue }) {
            val res = synthesizeEdgeWithRetry(text, edgeVoice, edgeLocale)
            return res.audio to res.boundaries
        }
        val pcms = ArrayList<PcmAudio>(spans.size)
        for (span in spans) {
            if (span.isHindiDialogue) {
                val hindiIsEdge = TtsVoiceCatalog.isEdgeVoiceId(hindiDialogueVoice)
                if (!hindiIsEdge && geminiApiKeys.isNotEmpty()) {
                    pcms.add(
                        GeminiTtsClient.synthesizeWithRotation(
                            text = span.text,
                            apiKeys = geminiApiKeys,
                            model = geminiModel,
                            voice = hindiDialogueVoice,
                            stylePrompt = geminiStyle,
                            alternateModel = true,
                        )
                    )
                } else {
                    val edgeOpt = TtsVoiceCatalog.edgeVoices.find { it.shortName == hindiDialogueVoice }
                        ?: TtsVoiceCatalog.findEdgeVoice("hi-IN-SwaraNeural")
                    pcms.add(synthesizeEdgeWithRetry(span.text, edgeOpt.shortName, edgeOpt.locale).audio)
                }
            } else {
                pcms.add(synthesizeEdgeWithRetry(span.text, edgeVoice, edgeLocale).audio)
            }
        }
        return HinglishDialogueRouter.concatenatePcm(pcms) to emptyList()
    }

    private suspend fun synthesizeGeminiWithRetry(
        text: String,
        apiKeys: List<String>,
        model: String,
        voice: String,
        stylePrompt: String,
        notifId: Int,
        chapterTitle: String,
        completedSoFar: Int,
        totalChunks: Int,
    ): PcmAudio {
        var lastError: TtsSynthesisException? = null
        for (attempt in 0 until MAX_GEMINI_RETRIES) {
            if (isStopped) throw CancellationException("Offline TTS download cancelled")
            try {
                return GeminiTtsClient.synthesizeWithRotation(
                    text = text,
                    apiKeys = apiKeys,
                    model = model,
                    voice = voice,
                    stylePrompt = stylePrompt,
                    alternateModel = true,
                    onStatus = { status ->
                        postProgressNotification(
                            notifId = notifId,
                            chapterTitle = "$chapterTitle · $status",
                            completed = completedSoFar,
                            total = totalChunks,
                            indeterminate = false,
                        )
                    },
                )
            } catch (e: TtsSynthesisException) {
                lastError = e
                if (e.isApiKeyIssue || e.isDailyQuotaExhausted || attempt >= MAX_GEMINI_RETRIES - 1) {
                    throw e
                }
                val is429 = e.httpStatusCode == 429
                if (!is429 && !e.isNetworkIssue) {
                    throw e
                }
                if (is429) {
                    adaptiveGeminiPaceMs = (adaptiveGeminiPaceMs * 3L / 2L).coerceIn(GEMINI_INITIAL_PACE_MS, GEMINI_MAX_PACE_MS)
                }
                // Respect Retry-After header or use adaptive 25-65s cooldown on HTTP 429
                val fallbackWaitMs = if (is429) {
                    (25_000L + attempt * 15_000L).coerceAtMost(65_000L)
                } else {
                    (5_000L * (attempt + 1)).coerceAtMost(30_000L)
                }
                val backoffMs = (e.retryAfterMs ?: fallbackWaitMs).coerceIn(5_000L, 65_000L)
                Logger.w("OfflineTtsDownloadWorker Gemini retry #${attempt + 1} in ${backoffMs}ms (http=${e.httpStatusCode}): ${e.userMessage}")

                var remainingMs = backoffMs
                while (remainingMs > 0L) {
                    if (isStopped) throw CancellationException("Offline TTS download cancelled")
                    val waitSec = ((remainingMs + 999L) / 1000L).coerceAtLeast(1L)
                    postProgressNotification(
                        notifId = notifId,
                        chapterTitle = "$chapterTitle · Cooldown: retrying in ${waitSec}s",
                        completed = completedSoFar,
                        total = totalChunks,
                        indeterminate = false,
                    )
                    val step = minOf(5_000L, remainingMs)
                    delay(step)
                    remainingMs -= step
                }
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
        notifId: Int,
        chapterTitle: String,
        message: String,
        clearTmp: Boolean,
        tmpDir: File,
    ): Result {
        // Only clear tmpDir on non-resumable metadata failures; keep completed chunk_*.wav on 429/network errors!
        if (clearTmp) {
            tmpDir.deleteRecursively()
        }
        offlineRepo.updateState(
            bookId,
            chapterIndex,
            OfflineChapterDownloadState.Failed(message),
        )
        postFailureNotification(notifId, chapterTitle, message)
        return Result.failure(workDataOf(KEY_ERROR to message))
    }

    private fun canPostNotifications(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
    }

    private fun ensureDownloadNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                DOWNLOAD_CHANNEL_ID,
                applicationContext.getString(R.string.tts_download_notif_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            )
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildProgressNotification(
        chapterTitle: String,
        completed: Int,
        total: Int,
        indeterminate: Boolean,
        etaSeconds: Long? = null,
    ): Notification {
        val safeTotal = total.coerceAtLeast(1)
        val pct = ((completed.toFloat() / safeTotal.toFloat()) * 100f).toInt().coerceIn(0, 100)
        val baseText = applicationContext.getString(
            R.string.tts_download_notif_progress,
            completed.coerceIn(0, safeTotal),
            safeTotal,
            pct,
        )
        val etaSuffix = etaSeconds?.takeIf { it > 0L }?.let { eta ->
            val mins = eta / 60L
            val secs = eta % 60L
            if (mins > 0L) " · ~${mins}m ${secs}s left" else " · ~${secs}s left"
        }.orEmpty()
        return NotificationCompat.Builder(applicationContext, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tts_notification)
            .setContentTitle("${applicationContext.getString(R.string.tts_download_notif_title)} · $chapterTitle")
            .setContentText(baseText + etaSuffix)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, pct, indeterminate)
            .build()
    }

    private suspend fun promoteToForegroundIfPermitted(
        notifId: Int,
        chapterTitle: String,
        completed: Int,
        total: Int,
        indeterminate: Boolean,
    ) {
        val notif = buildProgressNotification(chapterTitle, completed, total, indeterminate)
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notifId, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notifId, notif)
        }
        runCatching { setForeground(info) }
    }

    private fun postProgressNotification(
        notifId: Int,
        chapterTitle: String,
        completed: Int,
        total: Int,
        indeterminate: Boolean,
        etaSeconds: Long? = null,
    ) {
        if (!canPostNotifications()) return
        runCatching {
            notificationManager.notify(
                notifId,
                buildProgressNotification(chapterTitle, completed, total, indeterminate, etaSeconds),
            )
        }
    }

    private fun postCompletionNotification(notifId: Int, chapterTitle: String, sizeBytes: Long) {
        if (!canPostNotifications()) return
        val kb = sizeBytes / 1024.0
        val sizeStr = if (kb >= 1024.0) String.format(Locale.US, "%.1f MB", kb / 1024.0) else String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        val notif = NotificationCompat.Builder(applicationContext, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tts_notification)
            .setContentTitle(chapterTitle)
            .setContentText(applicationContext.getString(R.string.tts_download_notif_done, sizeStr))
            .setAutoCancel(true)
            .setOngoing(false)
            .build()
        runCatching { notificationManager.notify(notifId, notif) }
    }

    private fun postFailureNotification(notifId: Int, chapterTitle: String, message: String) {
        if (!canPostNotifications()) return
        val notif = NotificationCompat.Builder(applicationContext, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tts_notification)
            .setContentTitle(chapterTitle)
            .setContentText(applicationContext.getString(R.string.tts_download_notif_failed, message))
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setOngoing(false)
            .build()
        runCatching { notificationManager.notify(notifId, notif) }
    }

    private fun sha256Short(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.trim().toByteArray(Charsets.UTF_8))
        return bytes.take(6).joinToString("") { "%02x".format(it) }
    }

    private fun buildResumeSignature(
        mode: OfflineTtsMode,
        model: String,
        voice: String,
        style: String,
        totalChunks: Int,
        dualVoice: Boolean,
        hindiVoice: String,
    ): String {
        val styleHash = MessageDigest.getInstance("SHA-256")
            .digest(style.trim().toByteArray(Charsets.UTF_8))
            .take(6)
            .joinToString("") { "%02x".format(it) }
        return JSONObject().apply {
            put("mode", mode.name)
            put("model", model)
            put("voice", voice)
            put("styleHash", styleHash)
            put("totalChunks", totalChunks)
            put("dualVoice", dualVoice)
            put("hindiVoice", if (dualVoice) hindiVoice else "")
        }.toString()
    }

    companion object {
        const val KEY_BOOK_ID = "book_id"
        const val KEY_CHAPTER_INDEX = "chapter_index"
        const val KEY_MODE = "offline_tts_mode"
        const val KEY_PROGRESS = "progress"
        const val KEY_ERROR = "error"

        private const val DOWNLOAD_CHANNEL_ID = "tts_offline_download_channel"
        private const val RESUME_META_FILE = "resume_meta.json"
        private const val GEMINI_INITIAL_PACE_MS = 22_000L
        private const val GEMINI_MAX_PACE_MS = 25_000L
        private const val MAX_GEMINI_RETRIES = 3
        private const val MAX_EDGE_RETRIES = 3

        private fun notifIdFor(bookId: Long, chapterIndex: Int): Int {
            return 22000 + ((bookId * 131 + chapterIndex).toInt() and 0x3FFF)
        }

        fun uniqueWorkName(bookId: Long, chapterIndex: Int): String {
            return "offline_tts_${bookId}_$chapterIndex"
        }

        fun uniqueWorkName(bookId: Long, chapterIndex: Int, mode: OfflineTtsMode): String {
            return "offline_tts_${bookId}_${chapterIndex}_${mode.name}"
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
            val networkType = if (mode == OfflineTtsMode.OFFLINE_NEURAL_AI) {
                NetworkType.NOT_REQUIRED
            } else {
                NetworkType.CONNECTED
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(networkType)
                .build()
            return OneTimeWorkRequestBuilder<OfflineTtsDownloadWorker>()
                .setInputData(data)
                .setConstraints(constraints)
                .addTag(bookTag(bookId))
                .addTag(uniqueWorkName(bookId, chapterIndex))
                .addTag(uniqueWorkName(bookId, chapterIndex, mode))
                .build()
        }
    }
}
