package com.wxn.reader.util.tts.offline

import android.content.Context
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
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
import com.wxn.reader.data.source.local.PerfColorTelemetry
import com.wxn.reader.domain.model.TTSModelData
import com.wxn.reader.domain.repository.BooksRepository
import com.wxn.reader.domain.repository.ChaptersRepository
import com.wxn.reader.domain.repository.TTSModelsRepository
import com.wxn.reader.domain.use_case.chapters.BookHelper
import com.wxn.reader.util.tts.EdgeBoundary
import com.wxn.reader.util.tts.EdgeTtsClient
import com.wxn.reader.util.tts.GeminiPcmPolish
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
import com.wxn.reader.util.translation.BookTranslationManager
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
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
    private val priorityCoordinator: TtsDownloadPriorityCoordinator,
) : CoroutineWorker(appContext, params) {

    @Volatile
    private var adaptiveGeminiPaceMs: Long = GEMINI_INITIAL_PACE_MS

    override suspend fun doWork(): Result {
        val bookId = inputData.getLong(KEY_BOOK_ID, -1L)
        val chapterIndex = inputData.getInt(KEY_CHAPTER_INDEX, -1)
        val mode = OfflineTtsMode.fromString(inputData.getString(KEY_MODE))
        val priority = inputData.getInt(KEY_PRIORITY, TtsDownloadPriorityCoordinator.PRIORITY_1_NEXT_CHAPTER_UP)
        val audioLang = inputData.getString(KEY_AUDIO_LANG)?.trim()?.lowercase()?.ifBlank { "orig" } ?: "orig"
        if (bookId <= 0L || chapterIndex < 0) {
            return Result.failure()
        }

        val workKey = "${bookId}_${chapterIndex}_${mode.name}"
        priorityCoordinator.onWorkStarted(workKey)

        // Funtouch OS / OriginOS WakeLock + WifiLock during background synthesis
        val powerManager = applicationContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = runCatching {
            powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "HandyReader::OfflineTtsDownloadWakeLock",
            ).apply {
                setReferenceCounted(false)
                acquire(45 * 60 * 1000L)
            }
        }.getOrNull()
        val wifiLock = if (mode != OfflineTtsMode.OFFLINE_NEURAL_AI) {
            runCatching {
                val wm = applicationContext.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val lockMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wm?.createWifiLock(lockMode, "HandyReader::OfflineTtsWifiLock")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }.getOrNull()
        } else {
            null
        }

        var poolDir = offlineRepo.chapterBaseDir(bookId, chapterIndex)
        var folderName = "default"
        var displayChapterTitle = applicationContext.getString(R.string.audio_offline_chapter_fallback, chapterIndex + 1)
        var sherpaTts: OfflineTts? = null
        var succeeded = false
        var savedBytes = 0L
        var failureMsg: String? = null

        try {
            // Post immediately so Android 15 / Vivo Funtouch OS 15 displays the active download notification right away
            promoteToForegroundIfPermitted(
                chapterTitle = displayChapterTitle,
                completed = 0,
                total = 1,
                indeterminate = true,
            )
            priorityCoordinator.postActiveProgress(
                chapterTitle = displayChapterTitle,
                completedChunks = 0,
                totalChunks = 1,
                indeterminate = true,
            )

            val book = booksRepository.getBookById(bookId)
                ?: return failWith(bookId, chapterIndex, folderName, displayChapterTitle, "Book not found.", clearTmp = false, tmpDir = poolDir)
                    .also { failureMsg = "Book not found." }

            var chapter = chaptersRepository.getChapter(bookId, chapterIndex).firstOrNull()
            if (chapter == null) {
                chapter = BookHelper.getChapters(applicationContext, bookId, book.filePath, textParser)
                    .firstOrNull { it.chapterIndex == chapterIndex }
            }
            if (chapter == null) {
                return failWith(bookId, chapterIndex, folderName, displayChapterTitle, "Chapter $chapterIndex not found.", clearTmp = false, tmpDir = poolDir)
                    .also { failureMsg = "Chapter $chapterIndex not found." }
            }
            displayChapterTitle = chapter.chapterName.ifBlank { displayChapterTitle }

            promoteToForegroundIfPermitted(
                chapterTitle = displayChapterTitle,
                completed = 0,
                total = 1,
                indeterminate = true,
            )

            val ttsPrefs = ttsPreferencesUtil.ttsPreferencesFlow.firstOrNull()
            val locale = book.language?.takeIf { it.isNotBlank() }?.toLocale()
                ?: ttsPrefs?.localeCode?.takeIf { it.isNotBlank() }?.let { Locale.forLanguageTag(it) }
                ?: Locale.getDefault()

            val geminiApiKeys = geminiTtsCredentialStore.getApiKeys()
            val useTranslatedAudio = audioLang != "orig"
            val targetLangOpt = if (useTranslatedAudio) BookTranslationManager.findLanguage(audioLang) else null
            val effectiveLocale = if (targetLangOpt != null) {
                Locale.forLanguageTag(targetLangOpt.ttsLocaleTag)
            } else {
                locale
            }

            val rawTexts = BookHelper.loadChapterContent(applicationContext, book, chapter, textParser)
            val readerTexts = BookHelper.disposeContent(appPreferencesUtil, chapter, rawTexts)

            val originalParagraphs = ArrayList<String>(readerTexts.size)
            for (paragraph in readerTexts) {
                val paragraphText = when (paragraph) {
                    is ReaderText.Chapter -> paragraph.title
                    is ReaderText.Text -> paragraph.line
                    else -> null
                } ?: continue
                if (paragraphText.isBlank()) continue
                originalParagraphs.add(paragraphText)
            }

            val finalParagraphs: List<String> = if (targetLangOpt != null) {
                if (originalParagraphs.isEmpty()) {
                    failureMsg = "Chapter has no speakable text."
                    return failWith(bookId, chapterIndex, folderName, displayChapterTitle, failureMsg, clearTmp = false, tmpDir = poolDir)
                }
                val cachedTr = BookTranslationManager.loadCachedTranslation(
                    context = applicationContext,
                    bookId = bookId,
                    chapterOrPageIndex = chapterIndex,
                    targetLang = targetLangOpt.code,
                )
                if (cachedTr != null && cachedTr.translatedParagraphs.isNotEmpty()) {
                    cachedTr.translatedParagraphs.filter { it.isNotBlank() }
                } else {
                    val trEngine = BookTranslationManager.getSavedEngine(
                        context = applicationContext,
                        hasGeminiKeys = geminiApiKeys.isNotEmpty(),
                    )
                    priorityCoordinator.postActiveProgress(
                        chapterTitle = "$displayChapterTitle · Translating (${targetLangOpt.displayName})",
                        completedChunks = 0,
                        totalChunks = 1,
                        indeterminate = true,
                    )
                    val trResult = BookTranslationManager.translateParagraphs(
                        context = applicationContext,
                        bookId = bookId,
                        chapterOrPageIndex = chapterIndex,
                        originalParagraphs = originalParagraphs,
                        targetLang = targetLangOpt.code,
                        engine = trEngine,
                        geminiApiKeys = geminiApiKeys,
                        sourceLang = book.language?.takeIf { it.isNotBlank() } ?: "en",
                    )
                    val translated = trResult.getOrNull()?.translatedParagraphs?.filter { it.isNotBlank() }
                    if (translated.isNullOrEmpty()) {
                        failureMsg = trResult.exceptionOrNull()?.message
                            ?: "Translation to ${targetLangOpt.displayName} failed."
                        return failWith(bookId, chapterIndex, folderName, displayChapterTitle, failureMsg, clearTmp = false, tmpDir = poolDir)
                    }
                    translated
                }
            } else {
                originalParagraphs
            }

            val sentences = ArrayList<SpeakSentence>()
            for ((pIndex, paragraphText) in finalParagraphs.withIndex()) {
                if (paragraphText.isBlank()) continue
                sentences.addAll(
                    BreakParagraphUtil.buildParagraphSentences(
                        paragraph = paragraphText,
                        language = effectiveLocale,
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
                failureMsg = "Chapter has no speakable text."
                return failWith(bookId, chapterIndex, folderName, displayChapterTitle, failureMsg, clearTmp = false, tmpDir = poolDir)
            }

            val geminiModel = ttsPrefs?.geminiModel ?: TtsPreferences.DEFAULT_GEMINI_MODEL
            val geminiVoice = ttsPrefs?.geminiVoice ?: TtsPreferences.DEFAULT_GEMINI_VOICE
            val baseGeminiStyle = ttsPrefs?.geminiStylePrompt?.trim()?.ifEmpty { TtsPreferences.DEFAULT_GEMINI_STYLE_PROMPT }
                ?: TtsPreferences.DEFAULT_GEMINI_STYLE_PROMPT
            val geminiStyle = if (targetLangOpt != null) {
                "Speak naturally in ${targetLangOpt.displayName}."
            } else {
                baseGeminiStyle
            }
            val rawEdgeVoice = ttsPrefs?.edgeVoice ?: TtsPreferences.DEFAULT_EDGE_VOICE
            val edgeVoice = if (targetLangOpt != null) {
                val preserveChosen = rawEdgeVoice.isNotBlank() && (
                    rawEdgeVoice.startsWith(targetLangOpt.code, ignoreCase = true) ||
                        TtsVoiceCatalog.isMultilingualEdgeVoice(rawEdgeVoice)
                    )
                if (preserveChosen) rawEdgeVoice else targetLangOpt.preferredEdgeVoice
            } else {
                rawEdgeVoice
            }
            val edgeVoiceOpt = TtsVoiceCatalog.findEdgeVoice(edgeVoice)
            // Keep identical rule to CloudTtsAudioEngine.cacheKeyFor():
            // Dual-voice is ONLY valid for Gemini original-language playback; always false for Edge & Offline Neural AI.
            val dualVoiceEnabled = mode == OfflineTtsMode.HIGH_QUALITY_GEMINI &&
                targetLangOpt == null &&
                (ttsPrefs?.dualVoiceHindiDialogue ?: false)
            val hindiDialogueVoice = ttsPrefs?.hindiDialogueVoice ?: TtsPreferences.DEFAULT_HINDI_VOICE
            val devanagariHinglish = (ttsPrefs?.devanagariHinglishAudio ?: true) && targetLangOpt == null
            val customPronunciationsJson = ttsPrefs?.customPronunciationsJson.orEmpty()
            val customPronunciations = TtsTextPreprocessor.parsePronunciations(customPronunciationsJson)
            val sherpaSpeakerId = ttsPrefs?.selectedSpeaker ?: 0
            val sherpaSpeed = ttsPrefs?.speed ?: 1.0f

            if (mode == OfflineTtsMode.HIGH_QUALITY_GEMINI && geminiApiKeys.isEmpty()) {
                failureMsg = "Add a Gemini API key in Engines & Voices."
                return failWith(
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    folderName = folderName,
                    chapterTitle = displayChapterTitle,
                    message = failureMsg,
                    clearTmp = false,
                    tmpDir = poolDir,
                )
            }

            var sherpaModelName = ""
            var sherpaModelLocale = ""
            if (mode == OfflineTtsMode.OFFLINE_NEURAL_AI) {
                if (!SherpaOnnxDeviceChecker.isDeviceSupported(applicationContext)) {
                    failureMsg = "On-device neural TTS is not supported on this device."
                    return failWith(
                        bookId = bookId,
                        chapterIndex = chapterIndex,
                        folderName = folderName,
                        chapterTitle = displayChapterTitle,
                        message = failureMsg,
                        clearTmp = false,
                        tmpDir = poolDir,
                    )
                }
                val selectedName = ttsPrefs?.selectedTTSModel?.takeIf { it.isNotBlank() }
                val modelData = selectedName?.let { ttsModelsRepository.getLocalModelByName(it) }
                    ?: ttsModelsRepository.getDownloadedModels().firstOrNull()?.firstOrNull()
                if (modelData == null) {
                    failureMsg = "No offline neural model installed. Download one in TTS Model Management."
                    return failWith(
                        bookId = bookId,
                        chapterIndex = chapterIndex,
                        folderName = folderName,
                        chapterTitle = displayChapterTitle,
                        message = failureMsg,
                        clearTmp = false,
                        tmpDir = poolDir,
                    )
                }
                sherpaModelName = modelData.name
                sherpaModelLocale = modelData.locale
                sherpaTts = createOfflineSherpaTts(modelData)
                if (sherpaTts == null) {
                    failureMsg = "Failed to initialize local neural model ($sherpaModelName)."
                    return failWith(
                        bookId = bookId,
                        chapterIndex = chapterIndex,
                        folderName = folderName,
                        chapterTitle = displayChapterTitle,
                        message = failureMsg,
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
            val modelName = when (mode) {
                OfflineTtsMode.HIGH_QUALITY_GEMINI -> geminiModel.ifBlank { TtsPreferences.DEFAULT_GEMINI_MODEL }
                OfflineTtsMode.OFFLINE_NEURAL_AI -> sherpaModelName
                OfflineTtsMode.FAST_EDGE -> "neural"
            }
            val voiceKey = when (mode) {
                OfflineTtsMode.HIGH_QUALITY_GEMINI -> {
                    val primaryCore = GeminiTtsClient.sanitizeCoreVoiceName(geminiVoice)
                    if (targetLangOpt != null) {
                        "${primaryCore}_lang_${targetLangOpt.code}"
                    } else {
                        val styleTag = if (geminiStyle.isBlank()) "nostyle" else sha256Short(geminiStyle)
                        val baseVoiceKey = "${primaryCore}_$styleTag"
                        val secondaryCore = if (dualVoiceEnabled) {
                            TtsVoiceCatalog.resolveSecondaryGeminiVoice(primaryCore, hindiDialogueVoice)
                        } else {
                            ""
                        }
                        TtsChunkCache.voiceKeyForDualVoice(baseVoiceKey, dualVoiceEnabled, primaryCore, secondaryCore)
                    }
                }
                OfflineTtsMode.FAST_EDGE -> {
                    val pronHash = customPronunciationsJson.trim().takeIf { it.isNotEmpty() }
                        ?.let { "_pr_${sha256Short(it)}" }
                        .orEmpty()
                    "$edgeVoice$pronHash"
                }
                OfflineTtsMode.OFFLINE_NEURAL_AI -> "spk$sherpaSpeakerId"
            }

            folderName = TtsChunkCache.poolFolderName(engineName, modelName, voiceKey)
            poolDir = offlineRepo.poolDir(bookId, chapterIndex, engineName, modelName, voiceKey).apply { mkdirs() }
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
                bookId = bookId,
                chapterIndex = chapterIndex,
                state = OfflineChapterDownloadState.Downloading(
                    completedChunks = alreadyDoneCount,
                    totalChunks = chunks.size,
                    progress = initialProgress,
                ),
                folderName = folderName,
            )
            priorityCoordinator.postActiveProgress(
                chapterTitle = displayChapterTitle,
                completedChunks = alreadyDoneCount,
                totalChunks = chunks.size,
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
                    // Priority 0 (Live Now Playing + lazy lookahead) preempts all background tiers
                    priorityCoordinator.awaitChunkTurn(priority, workKey) { isStopped }
                    if (isStopped) throw CancellationException("Offline TTS download cancelled")

                    try {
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
                                val rawGeminiAudio = synthesizeGeminiWithRetry(
                                    text = payloadText,
                                    apiKeys = geminiApiKeys,
                                    model = geminiModel,
                                    voice = geminiVoice,
                                    stylePrompt = geminiStyle,
                                    dualVoiceEnabled = dualVoiceEnabled,
                                    hindiDialogueVoice = hindiDialogueVoice,
                                    chapterTitle = displayChapterTitle,
                                    completedSoFar = completedCount,
                                    totalChunks = chunks.size,
                                )
                                val polishedAudio = GeminiPcmPolish.polish(rawGeminiAudio)
                                val refinedBoundaries = runCatching {
                                    GeminiTimingAligner.alignBoundaries(
                                        chunk = chunk,
                                        audio = polishedAudio,
                                        context = applicationContext,
                                        devanagariHinglishAudio = devanagariHinglish && !bypassDevanagari,
                                        customPronunciationsJson = customPronunciationsJson,
                                        geminiApiKeys = geminiApiKeys,
                                    )
                                }.getOrDefault(emptyList())
                                polishedAudio to refinedBoundaries
                            }
                            OfflineTtsMode.FAST_EDGE -> {
                                synthesizeEdgeChunkWithDualVoice(
                                    text = payloadText,
                                    edgeVoice = edgeVoice,
                                    edgeLocale = edgeVoiceOpt.locale,
                                    dualVoiceEnabled = dualVoiceEnabled,
                                    hindiDialogueVoice = hindiDialogueVoice,
                                )
                            }
                            OfflineTtsMode.OFFLINE_NEURAL_AI -> {
                                val localTts = sherpaTts ?: throw TtsSynthesisException("Local neural engine is null.")
                                val generated = localTts.generateWithConfig(
                                    text = payloadText,
                                    config = GenerationConfig(sid = sherpaSpeakerId, speed = sherpaSpeed),
                                )
                                val samples = generated.samples
                                val sr = generated.sampleRate.coerceAtLeast(8000)
                                if (samples.isEmpty()) {
                                    throw TtsSynthesisException("Local neural model produced empty audio.")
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
                    } finally {
                        priorityCoordinator.releaseChunkTurn(workKey)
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
                        startTextOffset = it.locator.startTextOffset,
                        endTextOffset = it.locator.endTextOffset,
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
                        contentHash = chunk.contentHash,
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
                    model = modelName,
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
                    pcmPolished = (mode == OfflineTtsMode.HIGH_QUALITY_GEMINI),
                    polishVersion = if (mode == OfflineTtsMode.HIGH_QUALITY_GEMINI) GeminiPcmPolish.POLISH_VERSION else 0,
                )
                offlineRepo.writeManifest(poolDir, partialManifest)

                offlineRepo.updateState(
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    state = OfflineChapterDownloadState.Downloading(
                        completedChunks = completedCount,
                        totalChunks = chunks.size,
                        progress = progress,
                        etaSeconds = etaSeconds,
                    ),
                    folderName = folderName,
                )
                setProgress(workDataOf(KEY_PROGRESS to progress))
                priorityCoordinator.postActiveProgress(
                    chapterTitle = displayChapterTitle,
                    completedChunks = completedCount,
                    totalChunks = chunks.size,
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
                model = modelName,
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
                pcmPolished = (mode == OfflineTtsMode.HIGH_QUALITY_GEMINI),
                polishVersion = if (mode == OfflineTtsMode.HIGH_QUALITY_GEMINI) GeminiPcmPolish.POLISH_VERSION else 0,
            )

            if (!offlineRepo.writeManifest(poolDir, manifest)) {
                failureMsg = "Failed saving offline chapter files."
                return failWith(
                    bookId = bookId,
                    chapterIndex = chapterIndex,
                    folderName = folderName,
                    chapterTitle = displayChapterTitle,
                    message = failureMsg,
                    clearTmp = false,
                    tmpDir = poolDir,
                )
            }

            savedBytes = poolDir.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.sumOf { it.length() }
            offlineRepo.updateState(
                bookId = bookId,
                chapterIndex = chapterIndex,
                state = OfflineChapterDownloadState.Downloaded(
                    sizeBytes = savedBytes,
                    totalDurationMs = manifest.totalDurationMs,
                    mode = manifest.mode,
                    voice = manifest.voice,
                ),
                folderName = folderName,
            )
            succeeded = true
            return Result.success()
        } catch (ce: CancellationException) {
            // Preserve completed seg_*.wav and incremental manifest.json on preemption/stop
            if (!offlineRepo.isChapterDownloaded(bookId, chapterIndex)) {
                offlineRepo.updateState(bookId, chapterIndex, OfflineChapterDownloadState.NotDownloaded, folderName)
            }
            throw ce
        } catch (t: Throwable) {
            Logger.e("OfflineTtsDownloadWorker failed book=$bookId ch=$chapterIndex: ${t.message}")
            failureMsg = t.message ?: "Offline download failed."
            return failWith(
                bookId = bookId,
                chapterIndex = chapterIndex,
                folderName = folderName,
                chapterTitle = displayChapterTitle,
                message = failureMsg,
                clearTmp = false,
                tmpDir = poolDir,
            )
        } finally {
            offlineRepo.clearDefaultState(bookId, chapterIndex)
            priorityCoordinator.onWorkFinished(
                workKey = workKey,
                succeeded = succeeded,
                chapterTitle = displayChapterTitle,
                savedBytes = savedBytes,
                errorMsg = failureMsg,
            )
            runCatching { sherpaTts?.release() }
            runCatching { if (wifiLock?.isHeld == true) wifiLock.release() }
            runCatching { if (wakeLock?.isHeld == true) wakeLock.release() }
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

    private suspend fun synthesizeEdgeChunkWithDualVoice(
        text: String,
        edgeVoice: String,
        edgeLocale: String,
        dualVoiceEnabled: Boolean,
        hindiDialogueVoice: String,
    ): Pair<PcmAudio, List<EdgeBoundary>> {
        if (!dualVoiceEnabled) {
            val res = synthesizeEdgeWithRetry(text, edgeVoice, edgeLocale)
            return res.audio to res.boundaries
        }
        val turns = HinglishDialogueRouter.splitNarratorCharacterTurns(text)
        if (turns.none { it.isCharacter }) {
            val res = synthesizeEdgeWithRetry(text, edgeVoice, edgeLocale)
            return res.audio to res.boundaries
        }
        val primaryOpt = TtsVoiceCatalog.findEdgeVoice(edgeVoice)
        val secondaryOpt = TtsVoiceCatalog.resolveSecondaryEdgeVoice(edgeVoice, hindiDialogueVoice)
        val res = EdgeTtsClient.synthesizeDualVoiceWithBoundaries(
            turns = turns,
            primaryVoice = primaryOpt,
            secondaryVoice = secondaryOpt,
        )
        return res.audio to res.boundaries
    }

    private suspend fun synthesizeGeminiWithRetry(
        text: String,
        apiKeys: List<String>,
        model: String,
        voice: String,
        stylePrompt: String,
        dualVoiceEnabled: Boolean,
        hindiDialogueVoice: String,
        chapterTitle: String,
        completedSoFar: Int,
        totalChunks: Int,
    ): PcmAudio {
        val primaryCore = GeminiTtsClient.sanitizeCoreVoiceName(voice)
        val primaryGender = TtsVoiceCatalog.findGeminiVoice(primaryCore).gender
        val taggedTurns = if (dualVoiceEnabled && apiKeys.isNotEmpty()) {
            TtsTextPreprocessor.tagDialogueSpeakersCached(
                context = applicationContext,
                text = text,
                primaryGender = primaryGender,
                apiKeys = apiKeys,
            )
        } else {
            null
        }
        val useMultiSpeaker = dualVoiceEnabled &&
            taggedTurns != null &&
            taggedTurns.any { it.useOppositeVoice } &&
            taggedTurns.any { !it.useOppositeVoice }
        val speakerVoices = if (useMultiSpeaker) {
            val secondaryCore = TtsVoiceCatalog.resolveSecondaryGeminiVoice(primaryCore, hindiDialogueVoice)
            mapOf("PRIMARY" to primaryCore, "OPPOSITE" to secondaryCore)
        } else {
            null
        }
        val structuredTurns = if (useMultiSpeaker && taggedTurns != null) {
            taggedTurns.map { t ->
                GeminiTtsClient.StructuredSpeechTurn(
                    speaker = if (t.useOppositeVoice) "OPPOSITE" else "PRIMARY",
                    text = t.text,
                )
            }
        } else {
            null
        }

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
                    speakerVoices = speakerVoices,
                    turns = structuredTurns,
                    onStatus = { status ->
                        priorityCoordinator.postActiveProgress(
                            chapterTitle = "$chapterTitle · $status",
                            completedChunks = completedSoFar,
                            totalChunks = totalChunks,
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
                val fallbackWaitMs = if (is429) {
                    (25_000L + attempt * 15_000L).coerceAtMost(65_000L)
                } else {
                    (5_000L * (attempt + 1)).coerceAtMost(30_000L)
                }
                val backoffMs = (e.retryAfterMs ?: fallbackWaitMs).coerceIn(5_000L, 65_000L)
                Logger.w("OfflineTtsDownloadWorker Gemini retry #${attempt + 1} in ${backoffMs}ms: ${e.userMessage}")

                var remainingMs = backoffMs
                while (remainingMs > 0L) {
                    if (isStopped) throw CancellationException("Offline TTS download cancelled")
                    val waitSec = ((remainingMs + 999L) / 1000L).coerceAtLeast(1L)
                    priorityCoordinator.postActiveProgress(
                        chapterTitle = "$chapterTitle · Gemini resting (${waitSec}s)",
                        completedChunks = completedSoFar,
                        totalChunks = totalChunks,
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
        folderName: String,
        chapterTitle: String,
        message: String,
        clearTmp: Boolean,
        tmpDir: File,
    ): Result {
        if (clearTmp) {
            tmpDir.deleteRecursively()
        }
        offlineRepo.updateState(
            bookId = bookId,
            chapterIndex = chapterIndex,
            state = OfflineChapterDownloadState.Failed(message),
            folderName = folderName,
        )
        return Result.failure(workDataOf(KEY_ERROR to message))
    }

    private suspend fun promoteToForegroundIfPermitted(
        chapterTitle: String,
        completed: Int,
        total: Int,
        indeterminate: Boolean,
    ) {
        val notif = priorityCoordinator.buildActiveProgressNotification(
            chapterTitle = chapterTitle,
            completedChunks = completed,
            totalChunks = total,
            indeterminate = indeterminate,
        )
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                TtsDownloadPriorityCoordinator.DOWNLOAD_ACTIVE_NOTIFICATION_ID,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(TtsDownloadPriorityCoordinator.DOWNLOAD_ACTIVE_NOTIFICATION_ID, notif)
        }
        try {
            setForeground(info)
            PerfColorTelemetry.recordDownloadNotifEvent("setForeground ok ($completed/$total)", failed = false)
        } catch (t: Throwable) {
            Logger.w("OfflineTtsDownloadWorker: setForeground failed (${t::class.java.simpleName}: ${t.message})")
            PerfColorTelemetry.recordDownloadNotifEvent("setForeground failed: ${t::class.java.simpleName}: ${t.message}", failed = true)
        }
    }

    private fun sha256Short(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.trim().toByteArray(Charsets.UTF_8))
        return bytes.take(6).joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val KEY_BOOK_ID = "book_id"
        const val KEY_CHAPTER_INDEX = "chapter_index"
        const val KEY_MODE = "offline_tts_mode"
        const val KEY_PRIORITY = "download_priority"
        const val KEY_AUDIO_LANG = "audio_lang"
        const val KEY_PROGRESS = "progress"
        const val KEY_ERROR = "error"
        const val TAG_ALL_OFFLINE_TTS = "offline_tts_all"

        private const val GEMINI_INITIAL_PACE_MS = 22_000L
        private const val GEMINI_MAX_PACE_MS = 25_000L
        private const val MAX_GEMINI_RETRIES = 3
        private const val MAX_EDGE_RETRIES = 3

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
            priority: Int = TtsDownloadPriorityCoordinator.PRIORITY_1_NEXT_CHAPTER_UP,
            audioLang: String = "orig",
        ): OneTimeWorkRequest {
            val normalizedLang = audioLang.trim().lowercase().ifBlank { "orig" }
            val data = Data.Builder()
                .putLong(KEY_BOOK_ID, bookId)
                .putInt(KEY_CHAPTER_INDEX, chapterIndex)
                .putString(KEY_MODE, mode.name)
                .putInt(KEY_PRIORITY, priority)
                .putString(KEY_AUDIO_LANG, normalizedLang)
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
                .addTag(TAG_ALL_OFFLINE_TTS)
                .addTag(bookTag(bookId))
                .addTag(uniqueWorkName(bookId, chapterIndex))
                .addTag(uniqueWorkName(bookId, chapterIndex, mode))
                .build()
        }
    }
}
