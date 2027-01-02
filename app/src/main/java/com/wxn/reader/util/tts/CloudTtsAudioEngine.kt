package com.wxn.reader.util.tts

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes as Media3AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.wxn.base.bean.Locator
import com.wxn.base.bean.SpeakSentence
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsFallbackPolicy
import com.wxn.base.util.Logger
import com.wxn.bookread.data.model.preference.TtsPreferences
import com.wxn.reader.data.source.local.PerfColorTelemetry
import com.wxn.reader.util.ErrorReportManager
import com.wxn.reader.util.tts.offline.OfflineTtsRepository
import com.wxn.reader.util.tts.offline.TtsDownloadPriorityCoordinator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/**
 * Unified cloud & offline-cached TTS playback engine for Gemini 3.8 TTS and Microsoft Edge TTS.
 *
 * - Gemini Gear 1 Probe (~75-100 words, 0 prefetch on fresh play/voice switch/jump) transitions
 *   to Gear 2 Immersion (~2,800-3,400 chars / ~450-550 words snapped strictly to paragraph breaks)
 *   with 1-chunk lazy prefetch triggered only at ~65-70% played.
 * - Priority 0 synthesis lease preempts background chapter downloads immediately.
 * - Decouples `currentSentenceIndex` / `currentLocator` highlight tracking from whole-chapter
 *   duration math (`totalChapterMs = cachedExactDurationMs + uncachedEstimatedDurationMs`).
 * - Applies fast 24 kHz Kotlin PCM polish once before caching Gemini chunks and plays staged
 *   WAV chunks through Media3 ExoPlayer strictly on the Main Looper (handleAudioFocus = false
 *   so TtsPlaybackService remains the sole AudioFocus owner).
 */
class CloudTtsAudioEngine(
    private val chunkCache: TtsChunkCache? = null,
    private val offlineRepo: OfflineTtsRepository? = null,
    private val resumeStore: TtsResumeStore? = null,
    private val voicePreviewPlayer: TtsVoicePreviewPlayer? = null,
    private val priorityCoordinator: TtsDownloadPriorityCoordinator? = null,
) {

    data class Config(
        val engineType: TTSEngineType,
        val speed: Float,
        val geminiApiKey: String,
        val geminiModel: String,
        val geminiVoice: String,
        val geminiStylePrompt: String,
        val edgeVoice: String,
        val bookId: Long = 0L,
        val fallbackPolicy: TtsFallbackPolicy = TtsFallbackPolicy.AUTO_SWITCH_EDGE,
        val dualVoiceHindiDialogue: Boolean = false,
        val hindiDialogueVoice: String = "hi-IN-SwaraNeural",
        val geminiApiKeys: List<String> = emptyList(),
        val devanagariHinglishAudio: Boolean = true,
        val customPronunciationsJson: String = "",
        val audioPoolMaxMb: Int = 500,
        val highlightSyncOffsetMs: Long = 0L,
        val overrideVoiceKey: String = "",
        val studioVoicePolish: Boolean = true,
    ) {
        fun resolvedGeminiApiKeys(): List<String> {
            val pool = geminiApiKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (pool.isNotEmpty()) return pool
            val single = geminiApiKey.trim()
            return if (single.isNotEmpty()) listOf(single) else emptyList()
        }
    }

    interface Listener {
        fun onCheckTimer(): Boolean
        fun onTimerExpired()
        fun onSpeakLocator(locator: Locator, sentenceIndex: Int)
        fun onNeedNextChapter(nextChapterIndex: Int): Boolean
        fun onFinishedNormal()
        fun onError(message: String, isApiKeyMissing: Boolean, isNetworkIssue: Boolean)
        fun onPlaybackProgress(
            chunkIndex: Int,
            paragraphIndex: Int,
            sentenceIndex: Int,
            chunkPositionMs: Long,
            chunkDurationMs: Long,
            chapterPositionMs: Long,
            chapterDurationMs: Long,
        ) {}
        fun onActiveSentenceTiming(
            sentenceIndex: Int,
            positionMs: Long,
            durationMs: Long,
            playbackRate: Float,
            syncedAtElapsedMs: Long,
        ) {}
        fun onNonBlockingNotice(message: String) {}
        fun onActiveEngineChanged(engine: TTSEngineType) {}
        fun onActiveModelChanged(model: String) {}
        fun onDailyLimitReached(reached: Boolean) {}
        fun onBufferingChanged(isBuffering: Boolean) {}
        fun onFallbackToSystemTts(sentenceIndex: Int) {}
    }

    private data class SynthesizedChunk(
        val audio: PcmAudio,
        val boundaries: List<EdgeBoundary>,
        val usedEngine: TTSEngineType,
        val usedModel: String,
        val usedVoice: String,
    )

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) {
            Logger.e("CloudTtsAudioEngine uncaught coroutine error: ${throwable.message}", throwable)
        }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val prefetchCache = ConcurrentHashMap<Int, Deferred<Result<SynthesizedChunk>>>()
    private val observedChunkDurationsMs = ConcurrentHashMap<Int, Long>()
    private val playbackMutex = Mutex()
    private val playbackGenerationId = AtomicLong(0L)

    @Volatile
    private var chunks: List<SpeakChunk> = emptyList()

    @Volatile
    private var currentChunkIndex: Int = 0

    @Volatile
    private var currentChunkPositionMs: Long = 0L

    @Volatile
    private var pendingResumeOffsetMs: Long = 0L

    @Volatile
    private var currentParagraphIndex: Int = 0

    @Volatile
    private var currentSentenceIndex: Int = 0

    @Volatile
    private var currentConfig: Config? = null

    @Volatile
    private var listener: Listener? = null

    @Volatile
    private var isPlayingFlag: Boolean = false

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var exoPlayer: ExoPlayer? = null

    @Volatile
    private var activeChunkDone: CompletableDeferred<Boolean>? = null

    @Volatile
    private var activeChunkError: PlaybackException? = null

    @Volatile
    private var activeChunkGenId: Long = -1L

    @Volatile
    private var playbackFrozenByError: Boolean = false

    // Cross-chunk sticky scene mood seed (cleared on chapter change, non-adjacent seek, book switch, stop)
    @Volatile
    private var previousChunkMoodSeed: String? = null

    @Volatile
    private var lastMoodSeedChapterIndex: Int = -1

    @Volatile
    private var lastMoodSeedChunkIndex: Int = -1

    private fun clearMoodSeed() {
        previousChunkMoodSeed = null
        lastMoodSeedChapterIndex = -1
        lastMoodSeedChunkIndex = -1
    }

    // Fallback & adaptive cooldown state
    @Volatile
    private var geminiCooldownUntilMs: Long = 0L

    @Volatile
    private var consecutive429Count: Int = 0

    @Volatile
    private var edgeFallbackChunksRemaining: Int = 0

    @Volatile
    private var edgeFallbackSessionLocked: Boolean = false

    @Volatile
    private var lastActiveUsedEngine: TTSEngineType? = null

    @Volatile
    private var lazyPrefetchedForChunk: Int = -1

    private data class SeekTarget(
        val chunkIndex: Int,
        val paragraphIndex: Int,
        val startTextOffset: Int,
    )

    @Volatile
    private var pendingSeekTarget: SeekTarget? = null

    private data class ResolvedOfflineSource(
        val engine: String,
        val model: String,
        val voice: String,
        val isFallbackVoice: Boolean,
        val displayName: String,
    )

    @Volatile
    private var activeOfflineSource: ResolvedOfflineSource? = null

    @Volatile
    private var activeOfflineNoticeSentForChapter: Int = -1

    private var lastResumePersistMs: Long = 0L
    private var playJob: Job? = null
    private var waitingChapterDeferred: CompletableDeferred<Boolean>? = null
    @Volatile
    private var highlightSyncOffsetMs: Long = 0L

    fun setHighlightSyncOffsetMs(offsetMs: Long) {
        highlightSyncOffsetMs = offsetMs.coerceIn(-2000L, 2000L)
    }

    fun setListener(listener: Listener?) {
        this.listener = listener
    }

    fun updateConfig(config: Config) {
        val sanitizedConfig = if (config.engineType != TTSEngineType.GEMINI) {
            config.copy(dualVoiceHindiDialogue = false)
        } else {
            config
        }
        val old = currentConfig
        currentConfig = sanitizedConfig
        highlightSyncOffsetMs = sanitizedConfig.highlightSyncOffsetMs.coerceIn(-2000L, 2000L)
        if (old != null && (
                old.bookId != sanitizedConfig.bookId ||
                    old.engineType != sanitizedConfig.engineType ||
                    old.geminiModel != sanitizedConfig.geminiModel ||
                    old.geminiVoice != sanitizedConfig.geminiVoice ||
                    old.geminiStylePrompt != sanitizedConfig.geminiStylePrompt ||
                    old.edgeVoice != sanitizedConfig.edgeVoice ||
                    old.dualVoiceHindiDialogue != sanitizedConfig.dualVoiceHindiDialogue ||
                    old.hindiDialogueVoice != sanitizedConfig.hindiDialogueVoice ||
                    old.overrideVoiceKey != sanitizedConfig.overrideVoiceKey ||
                    old.studioVoicePolish != sanitizedConfig.studioVoicePolish ||
                    old.customPronunciationsJson != sanitizedConfig.customPronunciationsJson
                )
        ) {
            clearPrefetchCache()
            observedChunkDurationsMs.clear()
            edgeFallbackChunksRemaining = 0
            edgeFallbackSessionLocked = false
            lastActiveUsedEngine = null
            geminiCooldownUntilMs = 0L
            consecutive429Count = 0
            lazyPrefetchedForChunk = -1
            activeOfflineSource = null
            activeOfflineNoticeSentForChapter = -1
            clearMoodSeed()
        }
        applySpeedToTrack(sanitizedConfig.speed)
    }

    fun setSentences(
        sentences: List<SpeakSentence>,
        startSentenceIndex: Int,
        resumeChunkIndex: Int? = null,
        resumePositionMs: Long = 0L,
    ) {
        val config = currentConfig
        val isGemini = config?.engineType == TTSEngineType.GEMINI
        val clampedStart = if (sentences.isNotEmpty()) {
            startSentenceIndex.coerceIn(0, sentences.lastIndex)
        } else {
            0
        }

        val chapterIdx = sentences.firstOrNull()?.locator?.chapterIndex ?: 0
        if (chapterIdx != lastMoodSeedChapterIndex) {
            clearMoodSeed()
        }
        val offlineSource = config?.let { resolvePinnedOfflineSource(it, chapterIdx) }
        activeOfflineSource = offlineSource
        activeOfflineNoticeSentForChapter = -1

        val (newChunks, targetChunkIdx) = if (offlineSource != null) {
            val offlineChunks = when (offlineSource.engine) {
                TTSEngineType.GEMINI.name -> TtsChunker.buildChunks(
                    sentences = sentences,
                    targetMinChars = TtsChunker.GEMINI_TARGET_MIN_CHUNK_CHARS,
                    targetMaxChars = TtsChunker.GEMINI_TARGET_MAX_CHUNK_CHARS,
                )
                TTSEngineType.OFFLINE_NEURAL_AI.name -> TtsChunker.buildChunks(
                    sentences = sentences,
                    targetMinChars = 160,
                    targetMaxChars = 320,
                )
                else -> TtsChunker.buildChunks(sentences)
            }
            val idx = if (resumeChunkIndex != null && resumeChunkIndex in offlineChunks.indices) {
                resumeChunkIndex
            } else {
                TtsChunker.findChunkForSentence(offlineChunks, clampedStart)
            }
            offlineChunks to idx
        } else if (isGemini) {
            val gear2PreviewChunks = TtsChunker.buildChunks(
                sentences = sentences,
                targetMinChars = TtsChunker.GEMINI_TARGET_MIN_CHUNK_CHARS,
                targetMaxChars = TtsChunker.GEMINI_TARGET_MAX_CHUNK_CHARS,
            )
            val gear2TargetIdx = if (resumeChunkIndex != null && resumeChunkIndex in gear2PreviewChunks.indices) {
                resumeChunkIndex
            } else {
                TtsChunker.findChunkForSentence(gear2PreviewChunks, clampedStart)
            }
            val startGear2Chunk = gear2PreviewChunks.getOrNull(gear2TargetIdx)
            val probeAlreadyCached = if (config != null && config.bookId > 0L && startGear2Chunk != null) {
                val primaryKey = cacheKeyFor(
                    config = config,
                    chapterIndex = chapterIdx,
                    chunkIndex = startGear2Chunk.chunkIndex,
                    engine = TTSEngineType.GEMINI,
                    contentHash = startGear2Chunk.contentHash,
                )
                val lookupKeys = buildList {
                    add(primaryKey)
                    GeminiTtsClient.alternateModelFor(primaryKey.model)?.let { altModel ->
                        add(primaryKey.copy(model = altModel))
                    }
                }
                lookupKeys.any { key ->
                    chunkCache?.contains(key) == true ||
                        offlineRepo?.loadChunkAudio(
                            bookId = config.bookId,
                            chapterIndex = chapterIdx,
                            chunkIndex = key.chunkIndex,
                            engine = key.engine,
                            voice = key.voice,
                            model = key.model,
                        ) != null
                }
            } else {
                false
            }
            val (adaptive, adaptiveTarget) = TtsChunker.buildGeminiAdaptiveChunks(
                sentences = sentences,
                startSentenceIndex = clampedStart,
                probeAlreadyCached = probeAlreadyCached,
            )
            val idx = if (resumeChunkIndex != null && resumeChunkIndex in adaptive.indices) {
                resumeChunkIndex
            } else {
                adaptiveTarget
            }
            adaptive to idx
        } else {
            val edgeChunks = TtsChunker.buildChunks(sentences)
            val idx = if (resumeChunkIndex != null && resumeChunkIndex in edgeChunks.indices) {
                resumeChunkIndex
            } else {
                TtsChunker.findChunkForSentence(edgeChunks, clampedStart)
            }
            edgeChunks to idx
        }

        clearPrefetchCache()
        observedChunkDurationsMs.clear()
        lazyPrefetchedForChunk = -1
        pendingSeekTarget = null
        chunks = newChunks
        currentChunkIndex = targetChunkIdx

        val targetChunk = newChunks.getOrNull(targetChunkIdx)
        val initialOffsetMs = if (resumeChunkIndex != null && resumeChunkIndex in newChunks.indices) {
            resumePositionMs.coerceAtLeast(0L)
        } else if (targetChunk != null && clampedStart > targetChunk.firstSentenceIndex) {
            val startPara = sentences.getOrNull(clampedStart)?.locator?.startParagraphIndex
                ?: targetChunk.firstParagraphIndex
            val startChar = sentences.getOrNull(clampedStart)?.locator?.startTextOffset ?: 0
            val (timings, exact) = resolveChunkTimingsForSeek(targetChunk)
            val seg = targetChunk.segments.firstOrNull {
                it.paragraphIndex == startPara &&
                    startChar in it.locator.startTextOffset until maxOf(it.locator.startTextOffset + 1, it.locator.endTextOffset)
            } ?: targetChunk.segments.firstOrNull { it.paragraphIndex >= startPara }
            if (!exact && seg != null) {
                pendingSeekTarget = SeekTarget(targetChunk.chunkIndex, seg.paragraphIndex, seg.locator.startTextOffset)
            }
            timings.firstOrNull {
                it.paragraphIndex == (seg?.paragraphIndex ?: startPara) &&
                    it.locator.startTextOffset == (seg?.locator?.startTextOffset ?: 0)
            }?.startMs ?: timings.firstOrNull { it.paragraphIndex >= startPara }?.startMs ?: 0L
        } else {
            0L
        }

        pendingResumeOffsetMs = initialOffsetMs
        currentChunkPositionMs = initialOffsetMs
        if (targetChunk != null) {
            val startPara = sentences.getOrNull(clampedStart)?.locator?.startParagraphIndex
                ?: targetChunk.firstParagraphIndex
            currentParagraphIndex = startPara
            currentSentenceIndex = clampedStart
        }

        waitingChapterDeferred?.complete(newChunks.isNotEmpty())
        waitingChapterDeferred = null

        // 0 prefetch on fresh play / voice switch / jump; lazy prefetch fires only at ~65-70% played.
        emitProgressSnapshot(forcePersist = false)
    }

    fun setSpeed(speed: Float) {
        currentConfig = currentConfig?.copy(speed = speed)
        applySpeedToTrack(speed)
    }

    fun isPlaying(): Boolean = isPlayingFlag && playJob?.isActive == true

    fun play() {
        val config = currentConfig ?: return
        if (config.fallbackPolicy == TtsFallbackPolicy.OFFLINE_SYSTEM_ONLY) {
            val firstChunk = chunks.getOrNull(currentChunkIndex)
            val hasOffline = firstChunk != null && hasLocalAudioForChunk(config, firstChunk.locator.chapterIndex, currentChunkIndex)
            if (!hasOffline) {
                isPlayingFlag = false
                listener?.onFallbackToSystemTts(currentSentenceIndex)
                return
            }
        }
        if (config.engineType == TTSEngineType.GEMINI &&
            config.resolvedGeminiApiKeys().isEmpty() &&
            !isCurrentChapterDownloadedOffline()
        ) {
            isPlayingFlag = false
            listener?.onError(
                message = "Add a Gemini API key to use Gemini AI, or continue with Microsoft Voices.",
                isApiKeyMissing = true,
                isNetworkIssue = false,
            )
            return
        }

        listener?.onDailyLimitReached(false)
        playbackFrozenByError = false
        if (!isPlayingFlag) {
            geminiCooldownUntilMs = 0L
            consecutive429Count = 0
        }
        val genId = playbackGenerationId.incrementAndGet()
        isPlayingFlag = true
        val prevJob = playJob
        prevJob?.cancel()
        scope.launch(exceptionHandler) {
            playbackMutex.withLock {
                if (playbackGenerationId.get() != genId || !isPlayingFlag || !scope.isActive) {
                    return@withLock
                }
                try {
                    prevJob?.cancelAndJoin()
                } catch (_: CancellationException) {
                } catch (t: Throwable) {
                    Logger.w("CloudTtsAudioEngine: previous playJob join error: ${t.message}")
                }
                if (playbackGenerationId.get() != genId || !isPlayingFlag || !scope.isActive) {
                    return@withLock
                }
                playJob = scope.launch(exceptionHandler) {
                    try {
                        runPlaybackLoop(genId)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (t: Throwable) {
                        if (playbackGenerationId.get() != genId) return@launch
                        Logger.e("CloudTtsAudioEngine runPlaybackLoop uncaught error: ${t.message}", t)
                        pendingResumeOffsetMs = currentChunkPositionMs
                        persistResumeState()
                        isPlayingFlag = false
                        pauseAndFlushTrackWithFade()
                        listener?.onError("Audio playback error: ${t.message ?: "Unknown error"}", false, false)
                    }
                }
            }
        }
    }

    fun pause() {
        val genId = playbackGenerationId.incrementAndGet()
        pendingResumeOffsetMs = currentChunkPositionMs
        persistResumeState()
        isPlayingFlag = false
        pauseAndFlushTrackWithFade()
        val prevJob = playJob
        playJob = null
        prevJob?.cancel()
        scope.launch(exceptionHandler) {
            playbackMutex.withLock {
                if (playbackGenerationId.get() == genId) {
                    runCatching { prevJob?.cancelAndJoin() }
                }
            }
        }
    }

    fun stop() {
        val genId = playbackGenerationId.incrementAndGet()
        persistResumeState()
        isPlayingFlag = false
        pauseAndFlushTrackWithFade()
        val prevJob = playJob
        playJob = null
        prevJob?.cancel()
        waitingChapterDeferred?.cancel()
        waitingChapterDeferred = null
        clearPrefetchCache()
        observedChunkDurationsMs.clear()
        chunks = emptyList()
        currentChunkIndex = 0
        currentChunkPositionMs = 0L
        pendingResumeOffsetMs = 0L
        edgeFallbackChunksRemaining = 0
        edgeFallbackSessionLocked = false
        lastActiveUsedEngine = null
        geminiCooldownUntilMs = 0L
        consecutive429Count = 0
        clearMoodSeed()
        scope.launch(exceptionHandler) {
            playbackMutex.withLock {
                runCatching { prevJob?.cancelAndJoin() }
                clearPrefetchCache()
                if (playbackGenerationId.get() == genId) {
                    releaseTrackWithFade()
                }
            }
        }
    }

    fun shutdown() {
        stop()
        listener = null
        scope.cancel()
    }

    fun skipToPreviousParagraph(): Boolean {
        val list = chunks
        if (list.isEmpty()) return false
        val current = list.getOrNull(currentChunkIndex) ?: return false
        val prevPara = current.segments.lastOrNull { it.paragraphIndex < currentParagraphIndex }
        if (prevPara != null) {
            val (timings, exact) = resolveChunkTimingsForSeek(current)
            val targetTiming = timings.firstOrNull { it.paragraphIndex == prevPara.paragraphIndex }
            pendingSeekTarget = if (!exact) {
                SeekTarget(currentChunkIndex, prevPara.paragraphIndex, prevPara.locator.startTextOffset)
            } else {
                null
            }
            jumpToChunkAndOffset(
                targetChunkIndex = currentChunkIndex,
                targetOffsetMs = targetTiming?.startMs ?: 0L,
                targetSentenceIndex = prevPara.sentenceIndex,
                targetParagraphIndex = prevPara.paragraphIndex,
            )
            return true
        }
        if (currentChunkIndex <= 0) return false
        val targetChunk = list[currentChunkIndex - 1]
        val lastParaIdx = targetChunk.lastParagraphIndex
        val lastParaFirstSeg = targetChunk.segments.firstOrNull { it.paragraphIndex == lastParaIdx }
        val (timings, exact) = resolveChunkTimingsForSeek(targetChunk)
        val targetTiming = timings.firstOrNull { it.paragraphIndex == lastParaIdx }
        pendingSeekTarget = if (!exact && lastParaFirstSeg != null) {
            SeekTarget(targetChunk.chunkIndex, lastParaIdx, lastParaFirstSeg.locator.startTextOffset)
        } else {
            null
        }
        jumpToChunkAndOffset(
            targetChunkIndex = targetChunk.chunkIndex,
            targetOffsetMs = targetTiming?.startMs ?: 0L,
            targetSentenceIndex = lastParaFirstSeg?.sentenceIndex ?: targetChunk.firstSentenceIndex,
            targetParagraphIndex = lastParaIdx,
        )
        return true
    }

    fun skipToNextParagraph(): Boolean {
        val list = chunks
        if (list.isEmpty()) return false
        val current = list.getOrNull(currentChunkIndex) ?: return false
        val nextPara = current.segments.firstOrNull { it.paragraphIndex > currentParagraphIndex }
        if (nextPara != null) {
            val (timings, exact) = resolveChunkTimingsForSeek(current)
            val targetTiming = timings.firstOrNull { it.paragraphIndex == nextPara.paragraphIndex }
            pendingSeekTarget = if (!exact) {
                SeekTarget(currentChunkIndex, nextPara.paragraphIndex, nextPara.locator.startTextOffset)
            } else {
                null
            }
            jumpToChunkAndOffset(
                targetChunkIndex = currentChunkIndex,
                targetOffsetMs = targetTiming?.startMs ?: 0L,
                targetSentenceIndex = nextPara.sentenceIndex,
                targetParagraphIndex = nextPara.paragraphIndex,
            )
            return true
        }
        if (currentChunkIndex >= list.lastIndex) return false
        val targetChunk = list[currentChunkIndex + 1]
        pendingSeekTarget = null
        jumpToChunkAndOffset(
            targetChunkIndex = targetChunk.chunkIndex,
            targetOffsetMs = 0L,
            targetSentenceIndex = targetChunk.firstSentenceIndex,
            targetParagraphIndex = targetChunk.firstParagraphIndex,
        )
        return true
    }

    fun seekToParagraph(paragraphIndex: Int, charOffset: Int = -1): Boolean {
        val list = chunks
        if (list.isEmpty()) return false
        val chapterIndex = list.first().locator.chapterIndex
        val offlineTarget = currentConfig?.let { cfg ->
            if (cfg.bookId > 0L) {
                val key = cacheKeyFor(cfg, chapterIndex, 0, cfg.engineType)
                val primaryTarget = offlineRepo?.findSubBlockTarget(
                    bookId = cfg.bookId,
                    chapterIndex = chapterIndex,
                    paragraphIndex = paragraphIndex,
                    charOffset = charOffset,
                    engine = key.engine,
                    voice = key.voice,
                    model = key.model,
                )
                if (primaryTarget != null) {
                    primaryTarget
                } else {
                    val altTarget = if (cfg.engineType == TTSEngineType.GEMINI) {
                        val altModel = GeminiTtsClient.alternateModelFor(key.model)
                        altModel?.let {
                            offlineRepo?.findSubBlockTarget(
                                bookId = cfg.bookId,
                                chapterIndex = chapterIndex,
                                paragraphIndex = paragraphIndex,
                                charOffset = charOffset,
                                engine = key.engine,
                                voice = key.voice,
                                model = it,
                            )
                        }
                    } else {
                        null
                    }
                    altTarget ?: activeOfflineSource?.takeIf { it.isFallbackVoice }?.let { fb ->
                        offlineRepo?.findSubBlockTarget(
                            bookId = cfg.bookId,
                            chapterIndex = chapterIndex,
                            paragraphIndex = paragraphIndex,
                            charOffset = charOffset,
                            engine = fb.engine,
                            voice = fb.voice,
                            model = fb.model,
                        )
                    }
                }
            } else {
                null
            }
        }
        if (offlineTarget != null && offlineTarget.chunkIndex in list.indices) {
            val offlineChunk = list[offlineTarget.chunkIndex]
            val seg = selectSubBlockSegment(offlineChunk, paragraphIndex, charOffset)
            pendingSeekTarget = null
            jumpToChunkAndOffset(
                targetChunkIndex = offlineTarget.chunkIndex,
                targetOffsetMs = offlineTarget.offsetMsInChunk,
                targetSentenceIndex = seg?.sentenceIndex ?: offlineTarget.sentenceIndex,
                targetParagraphIndex = seg?.paragraphIndex ?: paragraphIndex,
            )
            return true
        }
        val targetIdx = TtsChunker.findChunkForParagraph(list, paragraphIndex)
        val chunk = list[targetIdx]
        val seg = selectSubBlockSegment(chunk, paragraphIndex, charOffset)
        val (timings, exact) = resolveChunkTimingsForSeek(chunk)
        val timing = seg?.let { s ->
            timings.firstOrNull {
                it.paragraphIndex == s.paragraphIndex &&
                    it.locator.startTextOffset == s.locator.startTextOffset
            } ?: timings.firstOrNull { it.paragraphIndex == s.paragraphIndex }
        }
        pendingSeekTarget = if (!exact && seg != null) {
            SeekTarget(targetIdx, seg.paragraphIndex, seg.locator.startTextOffset)
        } else {
            null
        }
        jumpToChunkAndOffset(
            targetChunkIndex = targetIdx,
            targetOffsetMs = timing?.startMs ?: 0L,
            targetSentenceIndex = seg?.sentenceIndex ?: chunk.firstSentenceIndex,
            targetParagraphIndex = seg?.paragraphIndex ?: paragraphIndex,
        )
        return true
    }

    fun seekToSentenceIndex(sentenceIndex: Int): Boolean {
        val list = chunks
        if (list.isEmpty()) return false
        val targetIdx = TtsChunker.findChunkForSentence(list, sentenceIndex)
        val chunk = list[targetIdx]
        val seg = chunk.segments.firstOrNull { it.sentenceIndex >= sentenceIndex } ?: chunk.segments.firstOrNull()
        val offlineTarget = currentConfig?.let { cfg ->
            if (cfg.bookId > 0L && seg != null) {
                val key = cacheKeyFor(cfg, chunk.locator.chapterIndex, targetIdx, cfg.engineType)
                offlineRepo?.findSubBlockTarget(
                    bookId = cfg.bookId,
                    chapterIndex = chunk.locator.chapterIndex,
                    paragraphIndex = seg.paragraphIndex,
                    charOffset = seg.locator.startTextOffset,
                    engine = key.engine,
                    voice = key.voice,
                    model = key.model,
                ) ?: (if (cfg.engineType == TTSEngineType.GEMINI) {
                    GeminiTtsClient.alternateModelFor(key.model)?.let { altModel ->
                        offlineRepo?.findSubBlockTarget(
                            bookId = cfg.bookId,
                            chapterIndex = chunk.locator.chapterIndex,
                            paragraphIndex = seg.paragraphIndex,
                            charOffset = seg.locator.startTextOffset,
                            engine = key.engine,
                            voice = key.voice,
                            model = altModel,
                        )
                    }
                } else {
                    null
                }) ?: activeOfflineSource?.takeIf { it.isFallbackVoice }?.let { fb ->
                    offlineRepo?.findSubBlockTarget(
                        bookId = cfg.bookId,
                        chapterIndex = chunk.locator.chapterIndex,
                        paragraphIndex = seg.paragraphIndex,
                        charOffset = seg.locator.startTextOffset,
                        engine = fb.engine,
                        voice = fb.voice,
                        model = fb.model,
                    )
                }
            } else {
                null
            }
        }
        if (offlineTarget != null && offlineTarget.chunkIndex in list.indices) {
            pendingSeekTarget = null
            jumpToChunkAndOffset(
                targetChunkIndex = offlineTarget.chunkIndex,
                targetOffsetMs = offlineTarget.offsetMsInChunk,
                targetSentenceIndex = offlineTarget.sentenceIndex,
                targetParagraphIndex = seg?.paragraphIndex ?: chunk.firstParagraphIndex,
            )
            return true
        }
        val (timings, exact) = resolveChunkTimingsForSeek(chunk)
        val timing = seg?.let { s ->
            timings.firstOrNull {
                it.sentenceIndex == s.sentenceIndex &&
                    it.locator.startTextOffset == s.locator.startTextOffset
            } ?: timings.firstOrNull { it.sentenceIndex == s.sentenceIndex }
        }
        pendingSeekTarget = if (!exact && seg != null) {
            SeekTarget(targetIdx, seg.paragraphIndex, seg.locator.startTextOffset)
        } else {
            null
        }
        jumpToChunkAndOffset(
            targetChunkIndex = targetIdx,
            targetOffsetMs = timing?.startMs ?: 0L,
            targetSentenceIndex = seg?.sentenceIndex ?: chunk.firstSentenceIndex,
            targetParagraphIndex = seg?.paragraphIndex ?: chunk.firstParagraphIndex,
        )
        return true
    }

    fun seekToProgress(progress: Float): Boolean {
        val list = chunks
        if (list.isEmpty()) return false
        val clamped = progress.coerceIn(0f, 1f)
        val chapterDurMs = estimateChapterDurationMs()
        val targetChapterMs = (chapterDurMs * clamped).toLong()
        return seekToPositionMs(targetChapterMs)
    }

    fun seekToPositionMs(positionMs: Long): Boolean {
        val list = chunks
        if (list.isEmpty()) return false
        val chapterIndex = list.first().locator.chapterIndex
        val cfg = currentConfig
        val offlineTarget = if (cfg != null && cfg.bookId > 0L) {
            val key = cacheKeyFor(cfg, chapterIndex, 0, cfg.engineType)
            offlineRepo?.findChapterPositionTarget(cfg.bookId, chapterIndex, positionMs, key.engine, key.voice, key.model)
                ?: (if (cfg.engineType == TTSEngineType.GEMINI) {
                    GeminiTtsClient.alternateModelFor(key.model)?.let { altModel ->
                        offlineRepo?.findChapterPositionTarget(cfg.bookId, chapterIndex, positionMs, key.engine, key.voice, altModel)
                    }
                } else {
                    null
                })
                ?: activeOfflineSource?.takeIf { it.isFallbackVoice }?.let { fb ->
                    offlineRepo?.findChapterPositionTarget(cfg.bookId, chapterIndex, positionMs, fb.engine, fb.voice, fb.model)
                }
        } else {
            null
        }
        if (offlineTarget != null && offlineTarget.chunkIndex in list.indices) {
            pendingSeekTarget = null
            jumpToChunkAndOffset(
                targetChunkIndex = offlineTarget.chunkIndex,
                targetOffsetMs = offlineTarget.offsetMsInChunk,
                targetSentenceIndex = offlineTarget.sentenceIndex,
                targetParagraphIndex = offlineTarget.paragraphIndex,
            )
            return true
        }

        val chapterDurMs = estimateChapterDurationMs().coerceAtLeast(1L)
        val clampedMs = positionMs.coerceIn(0L, chapterDurMs)
        var runningMs = 0L
        var targetChunk = list.last()
        var offsetInChunk = 0L
        for (chunk in list) {
            val dur = estimateChunkDurationMs(chunk.chunkIndex)
            if (clampedMs <= runningMs + dur || chunk.chunkIndex == list.lastIndex) {
                targetChunk = chunk
                offsetInChunk = (clampedMs - runningMs).coerceIn(0L, dur)
                break
            }
            runningMs += dur
        }

        val (timings, _) = resolveChunkTimingsForSeek(targetChunk)
        pendingSeekTarget = null
        val segTiming = timings.firstOrNull { offsetInChunk in it.startMs..it.endMs }
            ?: timings.lastOrNull()
        jumpToChunkAndOffset(
            targetChunkIndex = targetChunk.chunkIndex,
            targetOffsetMs = offsetInChunk,
            targetSentenceIndex = segTiming?.sentenceIndex ?: targetChunk.firstSentenceIndex,
            targetParagraphIndex = segTiming?.paragraphIndex ?: targetChunk.firstParagraphIndex,
        )
        return true
    }

    private fun jumpToChunkAndOffset(
        targetChunkIndex: Int,
        targetOffsetMs: Long,
        targetSentenceIndex: Int,
        targetParagraphIndex: Int,
    ) {
        val list = chunks
        if (targetChunkIndex !in list.indices) return
        val genId = playbackGenerationId.incrementAndGet()
        val wasPlaying = isPlayingFlag
        if (wasPlaying) {
            pauseAndFlushTrackWithFade()
        }
        val prevJob = playJob
        playJob = null
        prevJob?.cancel()
        clearPrefetchCache()
        lazyPrefetchedForChunk = -1
        if (targetChunkIndex != lastMoodSeedChunkIndex + 1) {
            clearMoodSeed()
        }

        currentChunkIndex = targetChunkIndex
        pendingResumeOffsetMs = targetOffsetMs.coerceAtLeast(0L)
        currentChunkPositionMs = pendingResumeOffsetMs
        currentSentenceIndex = targetSentenceIndex
        currentParagraphIndex = targetParagraphIndex

        val targetChunk = list[targetChunkIndex]
        val segLocator = targetChunk.segments.firstOrNull { it.sentenceIndex == targetSentenceIndex }?.locator
            ?: targetChunk.locator
        listener?.onSpeakLocator(segLocator, targetSentenceIndex)
        emitProgressSnapshot(forcePersist = true)

        if (wasPlaying) {
            isPlayingFlag = true
            scope.launch(exceptionHandler) {
                playbackMutex.withLock {
                    runCatching { prevJob?.cancelAndJoin() }
                    clearPrefetchCache()
                    if (playbackGenerationId.get() != genId || !isPlayingFlag || !scope.isActive) {
                        pauseAndFlushTrackWithFade()
                        return@withLock
                    }
                    releaseTrackWithFade()
                    playJob = scope.launch(exceptionHandler) {
                        try {
                            runPlaybackLoop(genId)
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            if (playbackGenerationId.get() != genId) return@launch
                            Logger.e("CloudTtsAudioEngine runPlaybackLoop uncaught error: ${t.message}", t)
                            pendingResumeOffsetMs = currentChunkPositionMs
                            persistResumeState()
                            isPlayingFlag = false
                            releaseTrackWithFade()
                            listener?.onError("Audio playback error: ${t.message ?: "Unknown error"}", false, false)
                        }
                    }
                }
            }
        } else {
            scope.launch(exceptionHandler) {
                playbackMutex.withLock {
                    runCatching { prevJob?.cancelAndJoin() }
                    if (playbackGenerationId.get() == genId) {
                        releaseTrackWithFade()
                    }
                }
            }
        }
    }

    private suspend fun runPlaybackLoop(genId: Long) {
        while (scope.isActive && isPlayingFlag && playbackGenerationId.get() == genId) {
            val list = chunks
            val idx = currentChunkIndex
            if (list.isEmpty() || idx !in list.indices) {
                break
            }

            if (listener?.onCheckTimer() == false) {
                pendingResumeOffsetMs = currentChunkPositionMs
                persistResumeState()
                isPlayingFlag = false
                pauseAndFlushTrackWithFade()
                listener?.onTimerExpired()
                return
            }

            val chunk = list[idx]
            val config = currentConfig ?: break

            // OFFLINE_SYSTEM_ONLY: never perform network requests; switch to System TTS if chunk not local
            if (config.fallbackPolicy == TtsFallbackPolicy.OFFLINE_SYSTEM_ONLY &&
                !hasLocalAudioForChunk(config, chunk.locator.chapterIndex, idx)
            ) {
                persistResumeState()
                isPlayingFlag = false
                pauseAndFlushTrackWithFade()
                listener?.onFallbackToSystemTts(currentSentenceIndex)
                return
            }

            val currentDeferred = getOrStartPrefetch(idx, isPrefetch = false)
            lazyPrefetchedForChunk = -1
            evictCacheOutsideWindow(minIdx = idx, maxIdx = idx + 1)

            val synthesizedResult = try {
                if (!currentDeferred.isCompleted) {
                    stopTrackForBuffering()
                    listener?.onBufferingChanged(true)
                }
                currentDeferred.await()
            } catch (ce: CancellationException) {
                listener?.onBufferingChanged(false)
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            }

            if (synthesizedResult.isFailure) {
                listener?.onBufferingChanged(false)
            }

            val synthesized = synthesizedResult.getOrElse { err ->
                when (err) {
                    is CancellationException -> throw err
                    is TtsSynthesisException -> {
                        Logger.w("CloudTtsAudioEngine synthesis error at chunk=$idx: ${err.userMessage}")
                        pendingResumeOffsetMs = currentChunkPositionMs
                        persistResumeState()
                        isPlayingFlag = false
                        pauseAndFlushTrackWithFade()
                        if (err.isDailyQuotaExhausted) {
                            listener?.onDailyLimitReached(true)
                            listener?.onNonBlockingNotice(GeminiTtsClient.DAILY_LIMIT_NOTICE)
                        }
                        listener?.onError(err.userMessage, err.isApiKeyIssue, err.isNetworkIssue)
                        return
                    }
                    else -> {
                        Logger.e("CloudTtsAudioEngine unexpected error: ${err.message}", err)
                        pendingResumeOffsetMs = currentChunkPositionMs
                        persistResumeState()
                        isPlayingFlag = false
                        pauseAndFlushTrackWithFade()
                        listener?.onError("Audio synthesis failed: ${err.message ?: "Unknown error"}", false, false)
                        return
                    }
                }
            }

            if (!scope.isActive || !isPlayingFlag || playbackGenerationId.get() != genId) {
                listener?.onBufferingChanged(false)
                return
            }

            val prevEngine = lastActiveUsedEngine
            val engineTransitioned = prevEngine != null && prevEngine != synthesized.usedEngine
            lastActiveUsedEngine = synthesized.usedEngine
            if (engineTransitioned) {
                observedChunkDurationsMs.clear()
                if (pendingSeekTarget == null) {
                    pendingResumeOffsetMs = 0L
                }
            }

            listener?.onActiveEngineChanged(synthesized.usedEngine)
            if (synthesized.usedEngine == TTSEngineType.GEMINI && synthesized.usedModel.isNotBlank()) {
                listener?.onActiveModelChanged(synthesized.usedModel)
            }

            val bytesPerFrame = 2 * synthesized.audio.channelCount.coerceIn(1, 2)
            val totalFrames = synthesized.audio.pcmBytes.size / bytesPerFrame
            val chunkDurationMs = ((totalFrames * 1000L) / synthesized.audio.sampleRate.coerceAtLeast(8000))
                .coerceAtLeast(1L)
            observedChunkDurationsMs[idx] = chunkDurationMs

            val rawTimings = if (synthesized.usedEngine == TTSEngineType.OFFLINE_NEURAL_AI) {
                val firstSeg = chunk.segments.firstOrNull()
                listOf(
                    SegmentTiming(
                        sentenceIndex = firstSeg?.sentenceIndex ?: chunk.firstSentenceIndex,
                        paragraphIndex = firstSeg?.paragraphIndex ?: chunk.firstParagraphIndex,
                        locator = firstSeg?.locator ?: chunk.locator,
                        startMs = 0L,
                        endMs = chunkDurationMs,
                    )
                )
            } else {
                TtsChunker.computeSegmentTimings(
                    chunk = chunk,
                    totalDurationMs = chunkDurationMs,
                    boundaries = synthesized.boundaries,
                )
            }
            val timings = if (synthesized.usedEngine == TTSEngineType.GEMINI &&
                synthesized.boundaries.isEmpty() &&
                rawTimings.size > 1
            ) {
                val pauses = GeminiPcmPolish.detectPauseBoundariesMs(synthesized.audio, minSilenceMs = 180)
                GeminiPcmPolish.snapTimingsToPauses(rawTimings, pauses)
            } else {
                rawTimings
            }

            // Save ~6-8s real-book preview clip into protected filesDir/voice_previews/ if not yet captured
            if (synthesized.usedVoice.isNotBlank()) {
                voicePreviewPlayer?.saveBookPreviewClipIfMissing(
                    engine = synthesized.usedEngine,
                    voiceId = synthesized.usedVoice,
                    audio = synthesized.audio,
                    timings = timings,
                )
            }

            val seekTarget = pendingSeekTarget
            val rawResumeOffsetMs = if (seekTarget != null && seekTarget.chunkIndex == idx) {
                pendingSeekTarget = null
                val exactSegTiming = timings.firstOrNull {
                    it.paragraphIndex == seekTarget.paragraphIndex &&
                        it.locator.startTextOffset == seekTarget.startTextOffset
                } ?: timings.firstOrNull { it.paragraphIndex == seekTarget.paragraphIndex }
                exactSegTiming?.startMs ?: pendingResumeOffsetMs
            } else {
                pendingSeekTarget = null
                pendingResumeOffsetMs
            }
            val startOffsetMs = rawResumeOffsetMs.coerceIn(0L, (chunkDurationMs - 20L).coerceAtLeast(0L))
            pendingResumeOffsetMs = 0L

            val playedCleanly = streamPcmToTrack(
                genId = genId,
                chunk = chunk,
                audio = synthesized.audio,
                chunkDurationMs = chunkDurationMs,
                startOffsetMs = startOffsetMs,
                timings = timings,
                usedEngine = synthesized.usedEngine,
                wordBoundaries = synthesized.boundaries,
            )
            if (!playedCleanly || !scope.isActive || !isPlayingFlag || playbackGenerationId.get() != genId) {
                listener?.onBufferingChanged(false)
                return
            }

            val nextIdx = idx + 1
            if (nextIdx < list.size) {
                currentChunkIndex = nextIdx
                currentChunkPositionMs = 0L
                pendingResumeOffsetMs = 0L
                currentParagraphIndex = list[nextIdx].firstParagraphIndex
                currentSentenceIndex = list[nextIdx].firstSentenceIndex
                persistResumeState()
            } else {
                // Reached end of chapter — request next chapter
                val nextChapterIndex = chunk.locator.chapterIndex + 1
                val chapterDeferred = CompletableDeferred<Boolean>()
                waitingChapterDeferred = chapterDeferred
                val hasNext = listener?.onNeedNextChapter(nextChapterIndex) == true
                if (!hasNext) {
                    waitingChapterDeferred = null
                    currentChunkPositionMs = 0L
                    pendingResumeOffsetMs = 0L
                    isPlayingFlag = false
                    pauseAndFlushTrackWithFade()
                    listener?.onFinishedNormal()
                    return
                }
                val loaded = try {
                    chapterDeferred.await()
                } catch (_: CancellationException) {
                    return
                }
                if (!loaded) {
                    isPlayingFlag = false
                    pauseAndFlushTrackWithFade()
                    listener?.onFinishedNormal()
                    return
                }
            }
        }
    }

    private suspend fun streamPcmToTrack(
        genId: Long,
        chunk: SpeakChunk,
        audio: PcmAudio,
        chunkDurationMs: Long,
        startOffsetMs: Long,
        timings: List<SegmentTiming>,
        usedEngine: TTSEngineType = TTSEngineType.GEMINI,
        wordBoundaries: List<EdgeBoundary> = emptyList(),
    ): Boolean {
        if (playbackGenerationId.get() != genId) return false
        val appCtx = chunkCache?.context ?: run {
            listener?.onBufferingChanged(false)
            PerfColorTelemetry.recordAudioEvent("CloudExo missing context", isError = true)
            listener?.onError("Unable to initialize audio output.", false, false)
            return false
        }

        // Save-Before-Play: stage valid 16-bit PCM WAV file on disk BEFORE ExoPlayer loads it
        val wavFile = stageChunkWavFile(appCtx, chunk, audio) ?: run {
            listener?.onBufferingChanged(false)
            PerfColorTelemetry.recordAudioEvent("CloudExo failed staging WAV ch=${chunk.locator.chapterIndex} chunk=${chunk.chunkIndex}", isError = true)
            listener?.onError("Unable to prepare audio clip for playback.", false, false)
            return false
        }

        val speed = currentConfig?.speed ?: 1.0f
        val doneDeferred = CompletableDeferred<Boolean>()
        activeChunkError = null
        activeChunkGenId = genId
        activeChunkDone = doneDeferred

        val startOk = try {
            withContext(Dispatchers.Main.immediate) {
                if (playbackGenerationId.get() != genId || !isPlayingFlag) return@withContext false
                val player = ensureExoPlayerOnMain(appCtx)
                player.stop()
                player.clearMediaItems()
                val item = MediaItem.fromUri(Uri.fromFile(wavFile))
                player.setMediaItem(item, startOffsetMs.coerceAtLeast(0L))
                // Speaker headroom cap: prevent tiny phone speakers from clipping hot Edge/Gemini peaks
                player.volume = if (usedEngine == TTSEngineType.EDGE_TTS) 0.90f else 0.95f
                applySpeedOnMain(player, speed)
                player.prepare()
                player.playWhenReady = true
                player.play()
                true
            }
        } catch (ce: CancellationException) {
            listener?.onBufferingChanged(false)
            throw ce
        } catch (t: Throwable) {
            listener?.onBufferingChanged(false)
            PerfColorTelemetry.recordAudioEvent("CloudExo start threw: ${t.message}", isError = true)
            triggerPlaybackErrorFreeze("Unable to start audio playback: ${t.message ?: "unknown error"}")
            return false
        }
        if (!startOk) {
            listener?.onBufferingChanged(false)
            if (activeChunkDone === doneDeferred) activeChunkDone = null
            return false
        }
        listener?.onBufferingChanged(false)

        var lastEmittedSentenceIdx = -1
        var lastEmittedParagraphIdx = -1
        var lastEmittedStartOffset = -1
        var lastEmittedEndOffset = -1
        var lastProgressEmitMs = 0L
        var lastSentenceTimingEmitElapsedMs = 0L
        var cachedAnchorSentenceIdx = -1
        var cachedAnchorStartOffset = -1
        var cachedClauseWarp: List<Pair<Float, Float>> = emptyList()
        var cachedEdgeSegIdx = -1
        var cachedEdgeStartOffset = -1
        var cachedEdgeWordAnchors: List<Triple<Long, Long, Float>> = emptyList()
        val edgeWordBoundaries: List<EdgeBoundary> = if (
            usedEngine == TTSEngineType.EDGE_TTS && wordBoundaries.isNotEmpty()
        ) {
            wordBoundaries.filter { it.isWord && it.text.isNotBlank() }
                .ifEmpty { wordBoundaries.filter { it.text.isNotBlank() } }
                .sortedBy { it.offsetMs }
        } else {
            emptyList()
        }

        fun updateLiveProgress(playedMsRaw: Long, forceEmit: Boolean) {
            if (playbackGenerationId.get() != genId) return
            val playedMs = playedMsRaw.coerceIn(0L, chunkDurationMs)
            currentChunkPositionMs = playedMs

            // Lazy 1-chunk prefetch only after active chunk passes ~65% and playback is healthy
            if (!playbackFrozenByError &&
                chunkDurationMs > 0L &&
                playedMs >= (chunkDurationMs * LAZY_PREFETCH_THRESHOLD).toLong() &&
                lazyPrefetchedForChunk != chunk.chunkIndex
            ) {
                lazyPrefetchedForChunk = chunk.chunkIndex
                triggerLazyNextChunkPrefetch(chunk.chunkIndex)
            }

            // Highlight sync strictly driven by chunk-local timings (decoupled from whole-chapter math)
            val effectivePlayedMs = (playedMs - highlightSyncOffsetMs).coerceIn(0L, chunkDurationMs)
            val activeSeg = timings.lastOrNull { effectivePlayedMs >= it.startMs } ?: timings.firstOrNull()
            var sentenceChanged = false
            if (activeSeg != null) {
                currentSentenceIndex = activeSeg.sentenceIndex
                currentParagraphIndex = activeSeg.paragraphIndex
                if (activeSeg.sentenceIndex != lastEmittedSentenceIdx ||
                    activeSeg.paragraphIndex != lastEmittedParagraphIdx ||
                    activeSeg.locator.startTextOffset != lastEmittedStartOffset ||
                    activeSeg.locator.endTextOffset != lastEmittedEndOffset
                ) {
                    sentenceChanged = true
                    lastEmittedSentenceIdx = activeSeg.sentenceIndex
                    lastEmittedParagraphIdx = activeSeg.paragraphIndex
                    lastEmittedStartOffset = activeSeg.locator.startTextOffset
                    lastEmittedEndOffset = activeSeg.locator.endTextOffset
                    listener?.onSpeakLocator(activeSeg.locator, activeSeg.sentenceIndex)
                }

                val nowElapsed = SystemClock.elapsedRealtime()
                if (forceEmit || sentenceChanged || nowElapsed - lastSentenceTimingEmitElapsedMs >= 80L) {
                    lastSentenceTimingEmitElapsedMs = nowElapsed
                    val segDurationMs = (activeSeg.endMs - activeSeg.startMs).coerceAtLeast(120L)
                    val rawSegPosMs = (effectivePlayedMs - activeSeg.startMs).coerceIn(0L, segDurationMs)

                    // Real Edge TTS WordBoundary timestamp mapping for active sentence word progress
                    if (usedEngine == TTSEngineType.EDGE_TTS &&
                        edgeWordBoundaries.isNotEmpty() &&
                        (cachedEdgeSegIdx != activeSeg.sentenceIndex ||
                            cachedEdgeStartOffset != activeSeg.locator.startTextOffset)
                    ) {
                        cachedEdgeSegIdx = activeSeg.sentenceIndex
                        cachedEdgeStartOffset = activeSeg.locator.startTextOffset
                        cachedEdgeWordAnchors = run {
                            val seg = chunk.segments.firstOrNull {
                                it.sentenceIndex == activeSeg.sentenceIndex &&
                                    it.locator.startTextOffset == activeSeg.locator.startTextOffset
                            } ?: return@run emptyList()
                            val s = seg.charStartInChunk.coerceIn(0, chunk.text.length)
                            val e = seg.charEndInChunk.coerceIn(s, chunk.text.length)
                            val segText = chunk.text.substring(s, e)
                            val segLen = segText.length.coerceAtLeast(1).toFloat()
                            val segBounds = edgeWordBoundaries.filter { b ->
                                val bEnd = b.offsetMs + b.durationMs.coerceAtLeast(0L)
                                bEnd >= activeSeg.startMs && b.offsetMs <= activeSeg.endMs
                            }
                            if (segBounds.isEmpty()) return@run emptyList()
                            val anchors = ArrayList<Triple<Long, Long, Float>>(segBounds.size)
                            var cursor = 0
                            for (b in segBounds) {
                                val token = b.text.trim()
                                val matchIdx = if (token.isNotEmpty()) {
                                    segText.indexOf(token, startIndex = cursor, ignoreCase = true)
                                } else {
                                    -1
                                }
                                val charEnd = if (matchIdx >= 0) {
                                    cursor = (matchIdx + token.length).coerceAtMost(segText.length)
                                    cursor
                                } else {
                                    cursor
                                }
                                val frac = (charEnd.toFloat() / segLen).coerceIn(0f, 1f)
                                val bStart = b.offsetMs.coerceIn(activeSeg.startMs, activeSeg.endMs)
                                val bEnd = (b.offsetMs + b.durationMs.coerceAtLeast(40L))
                                    .coerceIn(bStart + 1L, activeSeg.endMs.coerceAtLeast(bStart + 1L))
                                anchors.add(Triple(bStart, bEnd, frac))
                            }
                            anchors
                        }
                    }

                    // Zero-quota local PCM breath/clause pause anchors for long Gemini sentences (>12 words)
                    if (usedEngine == TTSEngineType.GEMINI &&
                        (cachedAnchorSentenceIdx != activeSeg.sentenceIndex ||
                            cachedAnchorStartOffset != activeSeg.locator.startTextOffset)
                    ) {
                        cachedAnchorSentenceIdx = activeSeg.sentenceIndex
                        cachedAnchorStartOffset = activeSeg.locator.startTextOffset
                        cachedClauseWarp = run {
                            if (segDurationMs < 1400L) return@run emptyList()
                            val seg = chunk.segments.firstOrNull {
                                it.sentenceIndex == activeSeg.sentenceIndex &&
                                    it.locator.startTextOffset == activeSeg.locator.startTextOffset
                            } ?: return@run emptyList()
                            val s = seg.charStartInChunk.coerceIn(0, chunk.text.length)
                            val e = seg.charEndInChunk.coerceIn(s, chunk.text.length)
                            val segText = chunk.text.substring(s, e)
                            val internalPauses = GeminiPcmPolish.detectInternalPauseAnchorsMs(
                                audio = audio,
                                segStartMs = activeSeg.startMs,
                                segEndMs = activeSeg.endMs,
                            )
                            GeminiPcmPolish.buildClausePauseWarp(
                                segmentText = segText,
                                segDurationMs = segDurationMs,
                                internalPauseRelMs = internalPauses,
                            )
                        }
                    }

                    val anchoredPosMs = when {
                        usedEngine == TTSEngineType.EDGE_TTS && cachedEdgeWordAnchors.isNotEmpty() -> {
                            var prevFrac = 0f
                            var mappedFrac = 0f
                            var matched = false
                            for ((wStart, wEnd, wEndFrac) in cachedEdgeWordAnchors) {
                                if (effectivePlayedMs < wStart) {
                                    mappedFrac = prevFrac
                                    matched = true
                                    break
                                } else if (effectivePlayedMs <= wEnd) {
                                    val span = (wEnd - wStart).coerceAtLeast(1L).toFloat()
                                    val local = ((effectivePlayedMs - wStart).toFloat() / span).coerceIn(0f, 1f)
                                    mappedFrac = prevFrac + (wEndFrac - prevFrac) * local
                                    matched = true
                                    break
                                }
                                prevFrac = maxOf(prevFrac, wEndFrac)
                            }
                            if (!matched) mappedFrac = prevFrac
                            (segDurationMs * mappedFrac.coerceIn(0f, 1f)).toLong().coerceIn(0L, segDurationMs)
                        }
                        usedEngine == TTSEngineType.GEMINI && cachedClauseWarp.isNotEmpty() -> {
                            GeminiPcmPolish.applyClausePauseWarp(rawSegPosMs, segDurationMs, cachedClauseWarp)
                        }
                        else -> rawSegPosMs
                    }
                    val liveRate = (currentConfig?.speed ?: speed).coerceIn(0.25f, 3.0f)
                    listener?.onActiveSentenceTiming(
                        sentenceIndex = activeSeg.sentenceIndex,
                        positionMs = anchoredPosMs,
                        durationMs = segDurationMs,
                        playbackRate = liveRate,
                        syncedAtElapsedMs = nowElapsed,
                    )
                }
            }

            val now = System.currentTimeMillis()
            if (forceEmit || now - lastProgressEmitMs >= 250L) {
                lastProgressEmitMs = now
                emitProgressSnapshot(forcePersist = now - lastResumePersistMs >= 2000L)
            }
        }

        updateLiveProgress(startOffsetMs, forceEmit = true)

        try {
            while (scope.isActive && isPlayingFlag && playbackGenerationId.get() == genId && !doneDeferred.isCompleted) {
                val posMs = withContext(Dispatchers.Main.immediate) {
                    exoPlayer?.currentPosition ?: startOffsetMs
                }
                updateLiveProgress(posMs, forceEmit = false)
                delay(40L)
            }
        } finally {
            if (activeChunkDone === doneDeferred) {
                activeChunkDone = null
            }
        }

        if (!scope.isActive || !isPlayingFlag || playbackGenerationId.get() != genId) return false
        val completedCleanly = if (doneDeferred.isCompleted) doneDeferred.await() else false
        if (!completedCleanly) {
            val err = activeChunkError
            activeChunkError = null
            if (err != null) {
                val detail = "ExoPlayer ${err.errorCodeName}: ${err.message ?: "playback failed"}"
                triggerPlaybackErrorFreeze(detail)
            }
            return false
        }
        updateLiveProgress(chunkDurationMs, forceEmit = false)
        return true
    }

    private fun stageChunkWavFile(context: android.content.Context, chunk: SpeakChunk, audio: PcmAudio): File? {
        return try {
            val dir = File(context.cacheDir, "exo_active_chunks").apply { mkdirs() }
            val tag = if (chunk.isProbeChunk) "probe" else "c${chunk.chunkIndex}"
            val file = File(dir, "${tag}_${chunk.contentHash}.wav")
            val tmp = File(dir, "${file.name}.tmp")
            TtsChunkCache.writeWavFile(tmp, audio)
            if (file.exists()) file.delete()
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            // Keep only the 3 most recent staging WAV files so cache stays tiny
            val existing = dir.listFiles().orEmpty()
                .filter { it.isFile && it.name.endsWith(".wav") }
                .sortedByDescending { it.lastModified() }
            if (existing.size > 3) {
                existing.drop(3).forEach { runCatching { it.delete() } }
            }
            file
        } catch (t: Throwable) {
            Logger.w("CloudTtsAudioEngine: stageChunkWavFile failed: ${t.message}")
            null
        }
    }

    private fun triggerPlaybackErrorFreeze(detail: String) {
        playbackFrozenByError = true
        isPlayingFlag = false
        playbackGenerationId.incrementAndGet()
        clearPrefetchCache()
        runCatching { TtsDownloadPriorityCoordinator.activeDownloadManager?.pauseAllDownloads() }
        PerfColorTelemetry.recordAudioEvent("FREEZE $detail", isError = true)
        chunkCache?.context?.let { ctx ->
            ErrorReportManager.recordRaw(
                context = ctx,
                bookFormat = "TTS",
                modelCalled = currentConfig?.engineType?.name ?: "CLOUD_TTS",
                httpCode = null,
                rawError = "CloudTtsAudioEngine FREEZE: $detail",
            )
        }
        Logger.e("CloudTtsAudioEngine: Playback-Error Freeze triggered -> $detail")
        pendingResumeOffsetMs = currentChunkPositionMs
        persistResumeState()
        pauseAndFlushTrackWithFade()
        listener?.onError(detail, false, false)
    }

    private fun triggerLazyNextChunkPrefetch(currentIdx: Int) {
        val cfg = currentConfig ?: return
        if (playbackFrozenByError) return
        if (cfg.fallbackPolicy == TtsFallbackPolicy.OFFLINE_SYSTEM_ONLY) return
        val inCooldown = cfg.engineType == TTSEngineType.GEMINI && geminiCooldownUntilMs > System.currentTimeMillis()
        if (inCooldown) return
        val nextIdx = currentIdx + 1
        if (nextIdx in chunks.indices) {
            getOrStartPrefetch(nextIdx, isPrefetch = true)
        }
    }

    private fun getOrStartPrefetch(chunkIdx: Int, isPrefetch: Boolean): Deferred<Result<SynthesizedChunk>> {
        prefetchCache[chunkIdx]?.let { existing ->
            val failedCompleted = existing.isCompleted && runCatching { existing.getCompleted().isFailure }.getOrDefault(false)
            if (!existing.isCancelled && (isPrefetch || !failedCompleted)) {
                return existing
            }
        }
        val chunk = chunks.getOrNull(chunkIdx)
            ?: return CompletableDeferred(Result.failure(TtsSynthesisException("Chunk index out of bounds.")))
        val config = currentConfig
            ?: return CompletableDeferred(Result.failure(TtsSynthesisException("TTS config not initialized.")))
        val job = scope.async(exceptionHandler) {
            try {
                Result.success(loadOrSynthesizeChunk(chunk, config, isPrefetch))
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Logger.w("CloudTtsAudioEngine prefetch/load error chunk=$chunkIdx isPrefetch=$isPrefetch: ${t.message}")
                Result.failure(t)
            }
        }
        prefetchCache[chunkIdx] = job
        return job
    }

    private fun tryLoadOfflineChunk(
        chunk: SpeakChunk,
        config: Config,
        engine: String,
        model: String,
        voice: String,
        isFallbackVoice: Boolean,
        displayName: String,
    ): SynthesizedChunk? {
        val chapterIndex = chunk.locator.chapterIndex
        val offlineAudio = offlineRepo?.loadChunkAudio(
            bookId = config.bookId,
            chapterIndex = chapterIndex,
            chunkIndex = chunk.chunkIndex,
            engine = engine,
            voice = voice,
            model = model,
        ) ?: return null
        val manifest = offlineRepo?.loadManifest(
            bookId = config.bookId,
            chapterIndex = chapterIndex,
            engine = engine,
            voice = voice,
            model = model,
        )
        val mc = manifest?.chunks?.firstOrNull { it.chunkIndex == chunk.chunkIndex }
        val isPinnedChunkCountMatch = manifest != null &&
            manifest.pinned &&
            manifest.chunks.size == chunks.size &&
            mc != null
        val hashMatches = mc == null ||
            mc.contentHash.isEmpty() ||
            mc.contentHash == chunk.contentHash ||
            isPinnedChunkCountMatch
        if (!hashMatches) return null

        val resolvedEngine = when (manifest?.engine ?: engine) {
            TTSEngineType.GEMINI.name -> TTSEngineType.GEMINI
            TTSEngineType.OFFLINE_NEURAL_AI.name -> TTSEngineType.OFFLINE_NEURAL_AI
            else -> TTSEngineType.EDGE_TTS
        }
        val finalAudio = if (resolvedEngine == TTSEngineType.GEMINI) {
            val ver = manifest?.polishVersion ?: if (manifest?.pcmPolished == true) 1 else 0
            GeminiPcmPolish.ensurePolished(offlineAudio, ver, config.studioVoicePolish)
        } else {
            offlineAudio
        }
        val boundaries = if (manifest != null) {
            val wordBoundaries = mc?.wordTimings.orEmpty().map {
                EdgeBoundary(it.offsetMs, it.durationMs, it.text, isWord = true)
            }
            val chunkSentenceTimings = mc?.sentenceTimings.orEmpty()
            if (resolvedEngine == TTSEngineType.EDGE_TTS && wordBoundaries.isNotEmpty()) {
                wordBoundaries
            } else if (chunkSentenceTimings.isNotEmpty() && chunkSentenceTimings.size == chunk.segments.size) {
                chunkSentenceTimings.map {
                    EdgeBoundary(it.startMs, (it.endMs - it.startMs).coerceAtLeast(0L), "", isWord = false)
                }
            } else if (resolvedEngine == TTSEngineType.GEMINI) {
                expandManifestTimingsToSubBlocks(chunk, manifest, finalAudio)
            } else {
                manifest.paragraphMappings
                    .filter { it.chunkIndex == chunk.chunkIndex }
                    .map { EdgeBoundary(it.startMsInChunk, (it.endMsInChunk - it.startMsInChunk).coerceAtLeast(0L), "") }
            }
        } else {
            emptyList()
        }
        val rawVoice = if (isFallbackVoice) {
            manifest?.voice?.ifBlank { voice } ?: voice
        } else {
            when (resolvedEngine) {
                TTSEngineType.GEMINI -> GeminiTtsClient.sanitizeCoreVoiceName(config.geminiVoice)
                TTSEngineType.EDGE_TTS -> config.edgeVoice
                else -> voice
            }
        }
        if (isFallbackVoice && activeOfflineNoticeSentForChapter != chapterIndex) {
            activeOfflineNoticeSentForChapter = chapterIndex
            listener?.onNonBlockingNotice("Playing saved offline voice: $displayName")
        }
        return SynthesizedChunk(
            audio = finalAudio,
            boundaries = boundaries,
            usedEngine = resolvedEngine,
            usedModel = manifest?.model?.ifBlank { model } ?: model,
            usedVoice = rawVoice,
        )
    }

    private suspend fun loadOrSynthesizeChunk(
        chunk: SpeakChunk,
        config: Config,
        isPrefetch: Boolean,
    ): SynthesizedChunk {
        val chapterIndex = chunk.locator.chapterIndex
        val primaryKey = cacheKeyFor(config, chapterIndex, chunk.chunkIndex, config.engineType, chunk.contentHash)
        val candidateKeys = buildList {
            add(primaryKey)
            if (config.engineType == TTSEngineType.GEMINI) {
                GeminiTtsClient.alternateModelFor(primaryKey.model)?.let { altModel ->
                    add(primaryKey.copy(model = altModel))
                }
            }
        }

        val shouldLogCacheDiag = !isPrefetch || chunk.chunkIndex == 0

        // 1. Check Offline Chapter Downloader store first (strictly isolated by engine & voice pool,
        // allowing Flash <-> Flash-Lite disk hits without network refetch)
        if (config.bookId > 0L) {
            for (lookupKey in candidateKeys) {
                tryLoadOfflineChunk(
                    chunk = chunk,
                    config = config,
                    engine = lookupKey.engine,
                    model = lookupKey.model,
                    voice = lookupKey.voice,
                    isFallbackVoice = false,
                    displayName = lookupKey.voice,
                )?.let { hit ->
                    if (shouldLogCacheDiag) {
                        PerfColorTelemetry.recordAudioEvent(
                            "TTS_CACHE_HIT ch=$chapterIndex chunk=${chunk.chunkIndex} " +
                                "src=offline_repo folder=${lookupKey.engine}_${lookupKey.model}_${lookupKey.voice} pre=$isPrefetch"
                        )
                    }
                    return hit
                }
            }
        }

        // 2. Check disk lookahead & partial-chapter pool across compatible voice variants (exact first,
        // then compatible voice pools such as Flash <-> Flash-Lite, style/accent/dv1 variants)
        if (config.bookId > 0L) {
            for (lookupKey in candidateKeys) {
                chunkCache?.getDetailed(lookupKey)?.let { lookup ->
                    val cached = lookup.cached
                    val rawVoice = when (config.engineType) {
                        TTSEngineType.GEMINI -> GeminiTtsClient.sanitizeCoreVoiceName(config.geminiVoice)
                        else -> config.edgeVoice
                    }
                    val finalAudio = if (config.engineType == TTSEngineType.GEMINI) {
                        GeminiPcmPolish.ensurePolished(cached.audio, cached.polishVersion, config.studioVoicePolish)
                    } else {
                        cached.audio
                    }
                    if (shouldLogCacheDiag) {
                        PerfColorTelemetry.recordAudioEvent(
                            "TTS_CACHE_HIT ch=$chapterIndex chunk=${chunk.chunkIndex} " +
                                "src=${lookup.hitKind.name.lowercase()} folder=${lookup.resolvedFolder} pre=$isPrefetch"
                        )
                    }
                    return SynthesizedChunk(
                        audio = finalAudio,
                        boundaries = cached.boundaries,
                        usedEngine = config.engineType,
                        usedModel = lookup.resolvedModel,
                        usedVoice = rawVoice,
                    )
                }
            }
        }

        // 2b. True offline-first fallback ("Play Downloaded First"): if active voice misses on disk,
        // check the pinned saved offline voice for this chapter before attempting any network call.
        if (config.bookId > 0L) {
            val fallbackSource = activeOfflineSource?.takeIf { it.isFallbackVoice }
                ?: resolvePinnedOfflineSource(config, chapterIndex)?.takeIf { it.isFallbackVoice }
            if (fallbackSource != null) {
                tryLoadOfflineChunk(
                    chunk = chunk,
                    config = config,
                    engine = fallbackSource.engine,
                    model = fallbackSource.model,
                    voice = fallbackSource.voice,
                    isFallbackVoice = true,
                    displayName = fallbackSource.displayName,
                )?.let { hit ->
                    if (shouldLogCacheDiag) {
                        PerfColorTelemetry.recordAudioEvent(
                            "TTS_CACHE_HIT ch=$chapterIndex chunk=${chunk.chunkIndex} " +
                                "src=offline_fallback folder=${fallbackSource.engine}_${fallbackSource.model}_${fallbackSource.voice} pre=$isPrefetch"
                        )
                    }
                    return hit
                }
            }
        }

        if (config.fallbackPolicy == TtsFallbackPolicy.OFFLINE_SYSTEM_ONLY) {
            throw TtsSynthesisException(
                userMessage = "Offline-only policy active and chunk is not cached.",
                isNetworkIssue = false,
            )
        }

        if (shouldLogCacheDiag) {
            val missReason = when {
                config.bookId <= 0L -> "no_book_id"
                chunk.isProbeChunk -> "gear1_probe"
                candidateKeys.all { k ->
                    chunkCache?.resolveExistingDirs(k, chunkIndexFilter = null).isNullOrEmpty()
                } -> "no_compatible_folder"
                candidateKeys.none { k ->
                    chunkCache?.resolveExistingDirs(k, chunkIndexFilter = chunk.chunkIndex).isNullOrEmpty().not()
                } -> "chunk_not_on_disk"
                else -> "content_hash_mismatch"
            }
            PerfColorTelemetry.recordAudioEvent(
                "TTS_CACHE_MISS ch=$chapterIndex chunk=${chunk.chunkIndex} reason=$missReason " +
                    "key=${primaryKey.engine}_${primaryKey.model}_${primaryKey.voice} pre=$isPrefetch"
            )
        }

        // 3. Synthesize online under Priority 0 lease (preempts background chapter downloads)
        val liveBlock: suspend () -> SynthesizedChunk = {
            when (config.engineType) {
                TTSEngineType.GEMINI -> synthesizeGeminiWithPolicy(chunk, config, isPrefetch)
                TTSEngineType.EDGE_TTS -> synthesizeEdgeAndCache(chunk, config)
                else -> throw TtsSynthesisException("Unsupported cloud engine: ${config.engineType}")
            }
        }
        return if (priorityCoordinator != null) {
            priorityCoordinator.withLivePriority(liveBlock)
        } else {
            liveBlock()
        }
    }

    private suspend fun synthesizeGeminiWithPolicy(
        chunk: SpeakChunk,
        config: Config,
        isPrefetch: Boolean,
    ): SynthesizedChunk {
        val chapterIndex = chunk.locator.chapterIndex

        // AUTO_SWITCH_EDGE active window (session-locked after daily quota, or 1 chunk on transient 429/network)
        if (config.fallbackPolicy == TtsFallbackPolicy.AUTO_SWITCH_EDGE &&
            !isPrefetch &&
            (edgeFallbackSessionLocked || edgeFallbackChunksRemaining > 0)
        ) {
            if (!edgeFallbackSessionLocked) {
                edgeFallbackChunksRemaining = (edgeFallbackChunksRemaining - 1).coerceAtLeast(0)
            }
            listener?.onActiveEngineChanged(TTSEngineType.EDGE_TTS)
            return synthesizeEdgeAndCache(chunk, config.copy(dualVoiceHindiDialogue = false))
        }

        val maxAttempts = if (config.fallbackPolicy == TtsFallbackPolicy.STRICT_LOCK) {
            if (isPrefetch) 1 else 3
        } else {
            1
        }
        var lastError: TtsSynthesisException? = null

        for (attempt in 0 until maxAttempts) {
            val waitMs = geminiCooldownUntilMs - System.currentTimeMillis()
            if (waitMs > 0L) {
                if (isPrefetch && config.fallbackPolicy == TtsFallbackPolicy.STRICT_LOCK) {
                    val waitSec = ((waitMs + 999L) / 1000L).coerceAtLeast(1L)
                    throw TtsSynthesisException(
                        userMessage = "Gemini is catching its breath (${waitSec}s)…",
                        httpStatusCode = 429,
                    )
                }
                var remainingMs = waitMs
                while (remainingMs > 0L && scope.isActive && isPlayingFlag) {
                    val sec = ((remainingMs + 999L) / 1000L).coerceAtLeast(1L)
                    listener?.onNonBlockingNotice("Gemini is catching its breath (${sec}s)…")
                    val step = minOf(1000L, remainingMs)
                    delay(step)
                    remainingMs -= step
                }
            }

            try {
                val keys = config.resolvedGeminiApiKeys()
                val rawPayloadText = prepareTtsPayloadText(chunk.text, config, isEdgeTarget = false)
                val payloadText = TtsTextPreprocessor.stripGeminiStageDirections(rawPayloadText)
                    .ifEmpty { rawPayloadText.trim() }
                val effectiveStyle = config.geminiStylePrompt.trim()
                    .ifEmpty { TtsPreferences.DEFAULT_GEMINI_STYLE_PROMPT }
                val primaryCoreVoice = GeminiTtsClient.sanitizeCoreVoiceName(config.geminiVoice)
                val forceIndianAccent = com.wxn.reader.BuildConfig.ENABLE_UI_LAB &&
                    com.wxn.reader.data.source.local.UiLabPreferences.state.value.forceIndianEnglishAccent
                val incomingMoodSeed = if (
                    chapterIndex == lastMoodSeedChapterIndex &&
                    chunk.chunkIndex == lastMoodSeedChunkIndex + 1
                ) {
                    previousChunkMoodSeed
                } else {
                    null
                }

                var speakerVoices: Map<String, String>? = null
                var structuredTurns: List<GeminiTtsClient.StructuredSpeechTurn>? = null
                var effectiveChunkStyle = effectiveStyle
                if (config.dualVoiceHindiDialogue) {
                    val ctx = chunkCache?.context
                    val primaryGender = TtsVoiceCatalog.findGeminiVoice(primaryCoreVoice).gender
                    val taggedTurns = if (ctx != null && keys.isNotEmpty()) {
                        TtsTextPreprocessor.tagDialogueSpeakersCached(
                            context = ctx,
                            text = payloadText,
                            primaryGender = primaryGender,
                            apiKeys = keys,
                            previousChunkMoodSeed = incomingMoodSeed,
                            forceIndianEnglishAccent = forceIndianAccent,
                        )
                    } else {
                        null
                    }
                    val endingMoodSeed = TtsTextPreprocessor.extractEndingMoodSeed(taggedTurns)
                    if (endingMoodSeed != null) {
                        previousChunkMoodSeed = endingMoodSeed
                        lastMoodSeedChapterIndex = chapterIndex
                        lastMoodSeedChunkIndex = chunk.chunkIndex
                    }
                    val chunkStyleSeed = taggedTurns
                        ?.firstOrNull { !it.style.isNullOrBlank() }
                        ?.style?.trim()?.takeIf { it.isNotEmpty() }
                        ?: endingMoodSeed
                    if (chunkStyleSeed != null) {
                        effectiveChunkStyle = chunkStyleSeed
                    }
                    val hasBoth = taggedTurns != null &&
                        taggedTurns.any { !it.useOppositeVoice } &&
                        taggedTurns.any { it.useOppositeVoice }
                    if (hasBoth && taggedTurns != null) {
                        val secondaryCoreVoice = TtsVoiceCatalog.resolveSecondaryGeminiVoice(
                            primaryVoiceId = primaryCoreVoice,
                            configuredSecondary = config.hindiDialogueVoice,
                        )
                        speakerVoices = mapOf(
                            "PRIMARY" to primaryCoreVoice,
                            "OPPOSITE" to secondaryCoreVoice,
                        )
                        structuredTurns = taggedTurns.map { turn ->
                            GeminiTtsClient.StructuredSpeechTurn(
                                speaker = if (turn.useOppositeVoice) "OPPOSITE" else "PRIMARY",
                                text = turn.text,
                                style = turn.style,
                            )
                        }
                    }
                }

                val synthResult = GeminiTtsClient.synthesizeWithRotationDetailed(
                    text = payloadText,
                    apiKeys = keys,
                    model = config.geminiModel,
                    voice = config.geminiVoice,
                    stylePrompt = effectiveChunkStyle,
                    alternateModel = true,
                    speakerVoices = speakerVoices,
                    turns = structuredTurns,
                    onStatus = { status -> listener?.onNonBlockingNotice(status) },
                )

                // Apply Studio Voice Polish only when enabled (raw + edge fades when OFF for live A/B).
                val polishedAudio = if (config.studioVoicePolish) {
                    GeminiPcmPolish.polish(synthResult.audio)
                } else {
                    GeminiPcmPolish.applyEdgeFades(synthResult.audio)
                }

                consecutive429Count = 0
                geminiCooldownUntilMs = 0L
                // Live playback skips synchronous GeminiTimingAligner network calls so Chunk 0
                // starts immediately; runPlaybackLoop snaps sentence timings locally using
                // GeminiPcmPolish.detectPauseBoundariesMs(...) (offline downloads keep full alignment).
                val refinedBoundaries = emptyList<EdgeBoundary>()

                // Cache Gear 2 chunks into audio_pool under the actual model used (skip overwriting Gear 2 slots with tiny probe)
                if (config.bookId > 0L && !chunk.isProbeChunk) {
                    val key = cacheKeyFor(config, chapterIndex, chunk.chunkIndex, TTSEngineType.GEMINI, chunk.contentHash)
                        .copy(model = synthResult.modelUsed)
                    val maxBytes = if (config.audioPoolMaxMb > 0) config.audioPoolMaxMb.toLong() * 1024L * 1024L else 0L
                    runCatching {
                        chunkCache?.put(
                            key = key,
                            audio = polishedAudio,
                            boundaries = refinedBoundaries,
                            chunk = chunk,
                            totalChunksInChapter = chunks.size,
                            maxUnpinnedBytes = maxBytes,
                            pcmPolished = config.studioVoicePolish,
                            polishVersion = if (config.studioVoicePolish) GeminiPcmPolish.POLISH_VERSION else 0,
                        )
                    }
                }
                return SynthesizedChunk(
                    audio = polishedAudio,
                    boundaries = refinedBoundaries,
                    usedEngine = TTSEngineType.GEMINI,
                    usedModel = synthResult.modelUsed,
                    usedVoice = primaryCoreVoice,
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: TtsSynthesisException) {
                lastError = e
                val isRateLimited = e.httpStatusCode == 429
                if (!isRateLimited) {
                    if (config.fallbackPolicy == TtsFallbackPolicy.AUTO_SWITCH_EDGE &&
                        e.isNetworkIssue &&
                        !isPrefetch
                    ) {
                        return fallbackToEdge(
                            chunk = chunk,
                            config = config,
                            reason = "network_error",
                            lockSession = false,
                            notice = "Gemini unreachable — continuing on Edge",
                        )
                    }
                    throw e
                }

                if (e.isDailyQuotaExhausted) {
                    listener?.onDailyLimitReached(true)
                    if (config.fallbackPolicy == TtsFallbackPolicy.AUTO_SWITCH_EDGE && !isPrefetch) {
                        return fallbackToEdge(
                            chunk = chunk,
                            config = config,
                            reason = "daily_quota",
                            lockSession = true,
                            notice = "Daily Gemini limit reached (resets 1:30 PM IST) — continuing on Edge.",
                        )
                    }
                    listener?.onNonBlockingNotice(GeminiTtsClient.DAILY_LIMIT_NOTICE)
                    throw e
                }

                consecutive429Count++
                val backoffMs = e.retryAfterMs
                    ?: (25_000L * minOf(consecutive429Count, 2)).coerceAtMost(65_000L)
                geminiCooldownUntilMs = System.currentTimeMillis() + backoffMs

                when (config.fallbackPolicy) {
                    TtsFallbackPolicy.STRICT_LOCK -> {
                        val backoffSec = ((backoffMs + 999L) / 1000L).coerceAtLeast(1L)
                        listener?.onNonBlockingNotice("Gemini is catching its breath (${backoffSec}s)…")
                        if (!isPrefetch && attempt < maxAttempts - 1) {
                            Logger.w("Gemini 429 under STRICT_LOCK; cooling down ${backoffMs}ms (attempt ${attempt + 1}/$maxAttempts)")
                            continue
                        }
                        throw e
                    }
                    TtsFallbackPolicy.AUTO_SWITCH_EDGE -> {
                        if (isPrefetch) {
                            throw e
                        }
                        return fallbackToEdge(
                            chunk = chunk,
                            config = config,
                            reason = "rate_limit_429",
                            lockSession = false,
                            notice = "Gemini is resting — continuing on Edge meanwhile",
                        )
                    }
                    TtsFallbackPolicy.OFFLINE_SYSTEM_ONLY -> throw e
                }
            } catch (t: Throwable) {
                val wrapped = TtsSynthesisException(
                    userMessage = "Gemini couldn't synthesize this section. Try again or continue on Edge.",
                    isNetworkIssue = true,
                    cause = t,
                )
                if (config.fallbackPolicy == TtsFallbackPolicy.AUTO_SWITCH_EDGE && !isPrefetch) {
                    return fallbackToEdge(
                        chunk = chunk,
                        config = config,
                        reason = "exception:${t::class.java.simpleName}",
                        lockSession = false,
                        notice = "Gemini unreachable — continuing on Edge",
                    )
                }
                throw wrapped
            }
        }
        throw lastError ?: TtsSynthesisException("Gemini synthesis failed.")
    }

    private suspend fun fallbackToEdge(
        chunk: SpeakChunk,
        config: Config,
        reason: String,
        lockSession: Boolean,
        notice: String,
    ): SynthesizedChunk {
        if (lockSession) {
            edgeFallbackSessionLocked = true
        } else {
            edgeFallbackChunksRemaining = 1
        }
        // Reset previous-engine duration cache & stale mid-chunk offset so Edge's decoded duration
        // and EdgeBoundary timestamps drive highlights cleanly from the start of the chunk.
        observedChunkDurationsMs.clear()
        if (pendingSeekTarget == null) {
            pendingResumeOffsetMs = 0L
        }
        lastActiveUsedEngine = TTSEngineType.EDGE_TTS
        listener?.onActiveEngineChanged(TTSEngineType.EDGE_TTS)
        listener?.onNonBlockingNotice(notice)
        PerfColorTelemetry.recordAudioEvent(
            "AUDIO_FALLBACK_EDGE ch=${chunk.locator.chapterIndex} chunk=${chunk.chunkIndex} reason=$reason lock=$lockSession voice=${config.edgeVoice}",
            isError = false,
        )
        return synthesizeEdgeAndCache(chunk, config.copy(dualVoiceHindiDialogue = false))
    }

    private suspend fun synthesizeEdgeAndCache(
        chunk: SpeakChunk,
        config: Config,
    ): SynthesizedChunk {
        val singleVoiceConfig = if (config.dualVoiceHindiDialogue) {
            config.copy(dualVoiceHindiDialogue = false)
        } else {
            config
        }
        val chapterIndex = chunk.locator.chapterIndex
        val edgeKey = cacheKeyFor(singleVoiceConfig, chapterIndex, chunk.chunkIndex, TTSEngineType.EDGE_TTS, chunk.contentHash)
        if (singleVoiceConfig.bookId > 0L) {
            runCatching { chunkCache?.getDetailed(edgeKey) }.getOrNull()?.let { lookup ->
                PerfColorTelemetry.recordAudioEvent(
                    "TTS_CACHE_HIT ch=$chapterIndex chunk=${chunk.chunkIndex} " +
                        "src=${lookup.hitKind.name.lowercase()} folder=${lookup.resolvedFolder} edge=true"
                )
                return SynthesizedChunk(
                    audio = lookup.cached.audio,
                    boundaries = lookup.cached.boundaries,
                    usedEngine = TTSEngineType.EDGE_TTS,
                    usedModel = lookup.resolvedModel,
                    usedVoice = singleVoiceConfig.edgeVoice,
                )
            }
        }

        val voiceInfo = TtsVoiceCatalog.findEdgeVoice(singleVoiceConfig.edgeVoice)
        val payloadText = prepareTtsPayloadText(chunk.text, singleVoiceConfig, isEdgeTarget = true)
        val result = try {
            EdgeTtsClient.synthesizeWithBoundaries(
                text = payloadText,
                voiceShortName = singleVoiceConfig.edgeVoice,
                locale = voiceInfo.locale,
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: TtsSynthesisException) {
            throw e
        } catch (t: Throwable) {
            throw TtsSynthesisException(
                userMessage = "Edge TTS error: ${t.message ?: "Unknown error"}",
                isNetworkIssue = true,
                cause = t,
            )
        }
        if (singleVoiceConfig.bookId > 0L) {
            val maxBytes = if (singleVoiceConfig.audioPoolMaxMb > 0) singleVoiceConfig.audioPoolMaxMb.toLong() * 1024L * 1024L else 0L
            runCatching {
                chunkCache?.put(
                    key = edgeKey,
                    audio = result.audio,
                    boundaries = result.boundaries,
                    chunk = chunk,
                    totalChunksInChapter = chunks.size,
                    maxUnpinnedBytes = maxBytes,
                )
            }
        }
        return SynthesizedChunk(
            audio = result.audio,
            boundaries = result.boundaries,
            usedEngine = TTSEngineType.EDGE_TTS,
            usedModel = edgeKey.model,
            usedVoice = singleVoiceConfig.edgeVoice,
        )
    }

    private fun isPredominantlyNonLatinScript(text: String): Boolean {
        var totalLetters = 0
        var nonLatinLetters = 0
        for (ch in text) {
            if (Character.isLetter(ch)) {
                totalLetters++
                if (ch in '\u0900'..'\u097F' || ch.code > 0x024F) {
                    nonLatinLetters++
                }
            }
        }
        return totalLetters >= 4 && nonLatinLetters * 10 >= totalLetters * 4
    }

    private suspend fun prepareTtsPayloadText(
        rawText: String,
        config: Config,
        isEdgeTarget: Boolean = false,
    ): String {
        var text = TtsTextPreprocessor.applyCustomPronunciations(rawText, config.customPronunciationsJson)
        val bypassDevanagari = (isEdgeTarget && TtsVoiceCatalog.isNonMultilingualEnglishEdgeVoice(config.edgeVoice)) ||
            isPredominantlyNonLatinScript(text)
        if (config.devanagariHinglishAudio && !bypassDevanagari) {
            val ctx = chunkCache?.context
            val keys = config.resolvedGeminiApiKeys()
            if (ctx != null && keys.isNotEmpty()) {
                text = TtsTextPreprocessor.convertHinglishToDevanagariCached(ctx, text, keys)
            }
        }
        return text
    }

    private fun resolvePinnedOfflineSource(config: Config, chapterIdx: Int): ResolvedOfflineSource? {
        if (config.bookId <= 0L) return null
        val repo = offlineRepo ?: return null
        val activeKey = cacheKeyFor(config, chapterIdx, 0, config.engineType)
        if (repo.isChapterDownloaded(config.bookId, chapterIdx, activeKey.engine, activeKey.voice, activeKey.model)) {
            return ResolvedOfflineSource(
                engine = activeKey.engine,
                model = activeKey.model,
                voice = activeKey.voice,
                isFallbackVoice = false,
                displayName = activeKey.voice,
            )
        }
        if (config.engineType == TTSEngineType.GEMINI) {
            val altModel = GeminiTtsClient.alternateModelFor(activeKey.model)
            if (altModel != null && repo.isChapterDownloaded(config.bookId, chapterIdx, activeKey.engine, activeKey.voice, altModel)) {
                return ResolvedOfflineSource(
                    engine = activeKey.engine,
                    model = altModel,
                    voice = activeKey.voice,
                    isFallbackVoice = false,
                    displayName = activeKey.voice,
                )
            }
        }
        val activeIdentity = com.wxn.reader.util.tts.offline.VoicePoolIdentity(
            engine = activeKey.engine,
            model = activeKey.model,
            voice = activeKey.voice,
            displayLabel = activeKey.voice,
        )
        val saved = repo.findPlayableSavedVoiceForChapter(config.bookId, chapterIdx, activeIdentity) ?: return null
        return ResolvedOfflineSource(
            engine = saved.engine,
            model = saved.model,
            voice = saved.voice,
            isFallbackVoice = true,
            displayName = saved.displayName,
        )
    }

    private fun hasLocalAudioForChunk(
        config: Config,
        chapterIndex: Int,
        chunkIndex: Int,
    ): Boolean {
        if (config.bookId <= 0L) return false
        val key = cacheKeyFor(config, chapterIndex, chunkIndex, config.engineType)
        if (offlineRepo?.loadChunkAudio(config.bookId, chapterIndex, chunkIndex, key.engine, key.voice, key.model) != null) {
            return true
        }
        if (chunkCache?.contains(key) == true) {
            return true
        }
        val fallback = activeOfflineSource?.takeIf { it.isFallbackVoice }
            ?: resolvePinnedOfflineSource(config, chapterIndex)?.takeIf { it.isFallbackVoice }
        if (fallback != null &&
            offlineRepo?.loadChunkAudio(config.bookId, chapterIndex, chunkIndex, fallback.engine, fallback.voice, fallback.model) != null
        ) {
            return true
        }
        return false
    }

    private fun isCurrentChapterDownloadedOffline(): Boolean {
        val cfg = currentConfig ?: return false
        val chapterIdx = chunks.firstOrNull()?.locator?.chapterIndex ?: return false
        if (cfg.bookId <= 0L) return false
        return resolvePinnedOfflineSource(cfg, chapterIdx) != null
    }

    private fun cacheKeyFor(
        config: Config,
        chapterIndex: Int,
        chunkIndex: Int,
        engine: TTSEngineType,
        contentHash: String = "",
    ): TtsChunkCache.CacheKey {
        val primaryVoice = when (engine) {
            TTSEngineType.GEMINI -> GeminiTtsClient.sanitizeCoreVoiceName(config.geminiVoice)
            else -> config.edgeVoice
        }
        val effectiveStyle = config.geminiStylePrompt.trim()
            .ifEmpty { TtsPreferences.DEFAULT_GEMINI_STYLE_PROMPT }
        val modelKey = when (engine) {
            TTSEngineType.GEMINI -> config.geminiModel.ifBlank { TtsPreferences.DEFAULT_GEMINI_MODEL }
            TTSEngineType.EDGE_TTS -> "neural"
            else -> "default"
        }
        val dualVoiceEnabled = engine == TTSEngineType.GEMINI && config.dualVoiceHindiDialogue
        val secondaryVoice = if (dualVoiceEnabled) {
            TtsVoiceCatalog.resolveSecondaryGeminiVoice(
                primaryVoiceId = primaryVoice,
                configuredSecondary = config.hindiDialogueVoice,
            )
        } else {
            ""
        }
        val usableOverrideVoiceKey = config.overrideVoiceKey.takeIf {
            it.isNotBlank() &&
                engine == config.engineType &&
                (engine == TTSEngineType.GEMINI || !it.contains("_dv1_"))
        }
        val voiceKey = when {
            usableOverrideVoiceKey != null -> usableOverrideVoiceKey
            engine == TTSEngineType.GEMINI -> {
                val inEnSuffix = if (
                    com.wxn.reader.BuildConfig.ENABLE_UI_LAB &&
                    com.wxn.reader.data.source.local.UiLabPreferences.state.value.forceIndianEnglishAccent
                ) {
                    "_inEn"
                } else {
                    ""
                }
                TtsChunkCache.voiceKeyForDualVoice(
                    baseVoiceKey = "${primaryVoice}_${sha256Short(effectiveStyle)}$inEnSuffix",
                    dualVoiceEnabled = dualVoiceEnabled,
                    primaryVoice = primaryVoice,
                    secondaryVoice = secondaryVoice,
                )
            }
            else -> {
                val pronHash = config.customPronunciationsJson.trim().takeIf { it.isNotEmpty() }
                    ?.let { "_pr_${sha256Short(it)}" }
                    .orEmpty()
                "$primaryVoice$pronHash"
            }
        }
        return TtsChunkCache.CacheKey(
            bookId = config.bookId,
            chapterIndex = chapterIndex,
            chunkIndex = chunkIndex,
            engine = engine.name,
            model = modelKey,
            voice = voiceKey,
            dualVoiceEnabled = dualVoiceEnabled,
            primaryVoice = primaryVoice,
            secondaryVoice = secondaryVoice,
            contentHash = contentHash,
        )
    }

    private fun sha256Short(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return bytes.take(6).joinToString("") { "%02x".format(it) }
    }

    /**
     * Returns exact observed/cached duration in ms for [chunkIdx] if available for the active
     * `(engine, model, voice)`, or null if uncached.
     */
    private fun exactCachedChunkDurationMs(chunkIdx: Int): Long? {
        observedChunkDurationsMs[chunkIdx]?.let { return it }
        val cfg = currentConfig ?: return null
        val chunk = chunks.getOrNull(chunkIdx) ?: return null
        val chapterIdx = chunk.locator.chapterIndex
        if (cfg.bookId <= 0L) return null
        val activeEngine = lastActiveUsedEngine ?: cfg.engineType
        val key = cacheKeyFor(cfg, chapterIdx, chunkIdx, activeEngine, chunk.contentHash)
        val manifest = offlineRepo?.loadManifest(cfg.bookId, chapterIdx, key.engine, key.voice, key.model)
            ?: activeOfflineSource?.let { src ->
                offlineRepo?.loadManifest(cfg.bookId, chapterIdx, src.engine, src.voice, src.model)
            }
            ?: return null
        val mc = manifest.chunks.firstOrNull { it.chunkIndex == chunkIdx } ?: return null
        val isPinnedMatch = manifest.pinned && manifest.chunks.size == chunks.size
        if (!isPinnedMatch && mc.contentHash.isNotEmpty() && mc.contentHash != chunk.contentHash) return null
        return mc.durationMs.coerceAtLeast(500L)
    }

    private fun estimateChunkDurationMs(chunkIdx: Int): Long {
        exactCachedChunkDurationMs(chunkIdx)?.let { return it }
        val chunkChars = chunks.getOrNull(chunkIdx)?.text?.length ?: 0
        val msPerChar = computeCalibratedMsPerChar()
        return (chunkChars * msPerChar).toLong().coerceAtLeast(1000L)
    }

    /**
     * Computes stable whole-chapter clock:
     * `totalChapterMs = cachedExactDurationMs + uncachedEstimatedDurationMs`
     * Never collapses to partial cached chunks when later chunks remain uncached.
     */
    internal fun estimateChapterDurationMs(): Long {
        if (chunks.isEmpty()) return 0L
        val msPerChar = computeCalibratedMsPerChar()
        var cachedExactDurationMs = 0L
        var uncachedEstimatedDurationMs = 0L
        for (c in chunks) {
            val exact = exactCachedChunkDurationMs(c.chunkIndex)
            if (exact != null) {
                cachedExactDurationMs += exact
            } else {
                uncachedEstimatedDurationMs += (c.text.length * msPerChar).toLong().coerceAtLeast(1000L)
            }
        }
        return (cachedExactDurationMs + uncachedEstimatedDurationMs).coerceAtLeast(1000L)
    }

    private fun estimateChapterPositionMs(): Long {
        var prefix = 0L
        for (i in 0 until currentChunkIndex.coerceAtMost(chunks.size)) {
            prefix += estimateChunkDurationMs(i)
        }
        val curDur = estimateChunkDurationMs(currentChunkIndex)
        return (prefix + currentChunkPositionMs.coerceIn(0L, curDur)).coerceAtLeast(0L)
    }

    private fun computeCalibratedMsPerChar(): Double {
        if (observedChunkDurationsMs.isEmpty()) return DEFAULT_MS_PER_CHAR
        var totalChars = 0L
        var totalMs = 0L
        for ((idx, dur) in observedChunkDurationsMs) {
            val len = chunks.getOrNull(idx)?.text?.length ?: 0
            if (len > 0 && dur > 0L) {
                totalChars += len
                totalMs += dur
            }
        }
        return if (totalChars > 0L) {
            (totalMs.toDouble() / totalChars.toDouble()).coerceIn(30.0, 140.0)
        } else {
            DEFAULT_MS_PER_CHAR
        }
    }

    private fun emitProgressSnapshot(forcePersist: Boolean) {
        val list = chunks
        if (list.isEmpty()) return
        val chunkDur = estimateChunkDurationMs(currentChunkIndex)
        val chapterDur = estimateChapterDurationMs()
        val chapterPos = estimateChapterPositionMs().coerceIn(0L, chapterDur.coerceAtLeast(1L))
        listener?.onPlaybackProgress(
            chunkIndex = currentChunkIndex,
            paragraphIndex = currentParagraphIndex,
            sentenceIndex = currentSentenceIndex,
            chunkPositionMs = currentChunkPositionMs,
            chunkDurationMs = chunkDur,
            chapterPositionMs = chapterPos,
            chapterDurationMs = chapterDur,
        )
        if (forcePersist) {
            persistResumeState()
        }
    }

    private fun persistResumeState() {
        val cfg = currentConfig ?: return
        val chapterIdx = chunks.getOrNull(currentChunkIndex)?.locator?.chapterIndex ?: return
        if (cfg.bookId <= 0L) return
        lastResumePersistMs = System.currentTimeMillis()
        val key = cacheKeyFor(cfg, chapterIdx, currentChunkIndex, cfg.engineType)
        resumeStore?.save(
            TtsResumeState(
                bookId = cfg.bookId,
                chapterIndex = chapterIdx,
                chunkIndex = currentChunkIndex,
                paragraphIndex = currentParagraphIndex,
                sentenceIndex = currentSentenceIndex,
                currentPositionMs = currentChunkPositionMs,
                engine = key.engine,
                voice = key.voice,
                updatedAtMs = lastResumePersistMs,
            )
        )
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    /**
     * Must only be called on the Android Main Looper.
     * Constructs a single reusable Media3 ExoPlayer with handleAudioFocus = false so
     * TtsPlaybackService remains the sole AudioFocus owner (no self-pausing).
     */
    private fun ensureExoPlayerOnMain(context: android.content.Context): ExoPlayer {
        exoPlayer?.let { return it }
        val attrs = Media3AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
            .build()
        val player = ExoPlayer.Builder(context.applicationContext)
            .setAudioAttributes(attrs, /* handleAudioFocus = */ false)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && activeChunkGenId == playbackGenerationId.get()) {
                    activeChunkDone?.complete(true)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val detail = "CloudExo error ${error.errorCodeName}: ${error.message ?: "unknown"}"
                Logger.e("CloudTtsAudioEngine: $detail", error)
                PerfColorTelemetry.recordAudioEvent(detail, isError = true)
                ErrorReportManager.recordRaw(
                    context = context.applicationContext,
                    bookFormat = "TTS",
                    modelCalled = currentConfig?.engineType?.name ?: "CLOUD_TTS",
                    httpCode = null,
                    rawError = detail,
                )
                if (activeChunkGenId == playbackGenerationId.get()) {
                    activeChunkError = error
                    activeChunkDone?.complete(false)
                }
            }
        })
        exoPlayer = player
        return player
    }

    private fun applySpeedToTrack(speed: Float) {
        runOnMain {
            exoPlayer?.let { applySpeedOnMain(it, speed) }
        }
    }

    private fun applySpeedOnMain(player: ExoPlayer, speed: Float) {
        try {
            val clampedSpeed = speed.coerceIn(0.25f, 3.0f)
            val params = if (abs(clampedSpeed - 1.0f) < 0.01f) {
                PlaybackParameters.DEFAULT
            } else {
                PlaybackParameters(clampedSpeed)
            }
            if (player.playbackParameters.speed != params.speed || player.playbackParameters.pitch != params.pitch) {
                player.playbackParameters = params
            }
        } catch (t: Throwable) {
            Logger.w("CloudTtsAudioEngine: ExoPlayer PlaybackParameters failed (${t.message})")
        }
    }

    private fun stopTrackForBuffering() {
        runOnMain {
            val player = exoPlayer ?: return@runOnMain
            runCatching {
                player.playWhenReady = false
                player.stop()
            }
        }
    }

    private fun pauseAndFlushTrackWithFade() {
        runOnMain {
            val player = exoPlayer ?: return@runOnMain
            runCatching {
                player.playWhenReady = false
                player.stop()
            }
            activeChunkDone?.complete(false)
        }
    }

    private fun releaseTrackWithFade() {
        runOnMain {
            val player = exoPlayer
            exoPlayer = null
            activeChunkDone?.complete(false)
            activeChunkDone = null
            activeChunkError = null
            if (player != null) {
                runCatching {
                    player.playWhenReady = false
                    player.stop()
                    player.clearMediaItems()
                }
                runCatching { player.release() }
            }
        }
    }

    private fun evictCacheOutsideWindow(minIdx: Int, maxIdx: Int) {
        val keys = prefetchCache.keys.toList()
        for (k in keys) {
            if (k < minIdx || k > maxIdx) {
                prefetchCache.remove(k)?.cancel()
            }
        }
    }

    private fun clearPrefetchCache() {
        val keys = prefetchCache.keys.toList()
        for (k in keys) {
            prefetchCache.remove(k)?.cancel()
        }
    }

    private fun selectSubBlockSegment(
        chunk: SpeakChunk,
        paragraphIndex: Int,
        charOffset: Int,
    ): ChunkSegment? {
        if (charOffset >= 0) {
            val exact = chunk.segments.firstOrNull { seg ->
                seg.paragraphIndex == paragraphIndex &&
                    charOffset in seg.locator.startTextOffset until maxOf(seg.locator.startTextOffset + 1, seg.locator.endTextOffset)
            } ?: chunk.segments.lastOrNull { seg ->
                seg.paragraphIndex == paragraphIndex && charOffset >= seg.locator.startTextOffset
            }
            if (exact != null) return exact
        }
        return chunk.segments.firstOrNull { it.paragraphIndex == paragraphIndex }
            ?: chunk.segments.firstOrNull { it.paragraphIndex >= paragraphIndex }
            ?: chunk.segments.firstOrNull()
    }

    private fun resolveChunkTimingsForSeek(chunk: SpeakChunk): Pair<List<SegmentTiming>, Boolean> {
        val cfg = currentConfig
        if (cfg != null && cfg.bookId > 0L) {
            val chapterIndex = chunk.locator.chapterIndex
            val primaryKey = cacheKeyFor(cfg, chapterIndex, chunk.chunkIndex, cfg.engineType, chunk.contentHash)
            val keys = buildList {
                add(primaryKey)
                if (cfg.engineType == TTSEngineType.GEMINI) {
                    GeminiTtsClient.alternateModelFor(primaryKey.model)?.let { alt ->
                        add(primaryKey.copy(model = alt))
                    }
                }
                activeOfflineSource?.takeIf { it.isFallbackVoice }?.let { fb ->
                    add(primaryKey.copy(engine = fb.engine, model = fb.model, voice = fb.voice))
                }
            }
            for (k in keys) {
                val manifest = offlineRepo?.loadManifest(cfg.bookId, chapterIndex, k.engine, k.voice, k.model)
                val mc = manifest?.chunks?.firstOrNull { it.chunkIndex == chunk.chunkIndex }
                if (mc != null && mc.durationMs > 0L) {
                    val wordBoundaries = mc.wordTimings.map {
                        EdgeBoundary(it.offsetMs, it.durationMs, it.text, isWord = true)
                    }
                    val boundaries = when {
                        (k.engine.equals(TTSEngineType.EDGE_TTS.name, ignoreCase = true) || k.engine.equals("edge", ignoreCase = true)) && wordBoundaries.isNotEmpty() -> wordBoundaries
                        mc.sentenceTimings.size == chunk.segments.size -> mc.sentenceTimings.map {
                            EdgeBoundary(it.startMs, (it.endMs - it.startMs).coerceAtLeast(0L), "", isWord = false)
                        }
                        else -> expandManifestTimingsToSubBlocks(chunk, manifest, totalDurationMsOverride = mc.durationMs)
                    }
                    if (boundaries.isNotEmpty()) {
                        return TtsChunker.computeSegmentTimings(chunk, mc.durationMs, boundaries) to true
                    }
                }
                val cached = chunkCache?.get(k)
                if (cached != null) {
                    val bpf = 2 * cached.audio.channelCount.coerceIn(1, 2)
                    val frames = cached.audio.pcmBytes.size / bpf
                    val durMs = ((frames.toLong() * 1000L) / cached.audio.sampleRate.coerceAtLeast(8000)).coerceAtLeast(1L)
                    if (cached.boundaries.isNotEmpty()) {
                        return TtsChunker.computeSegmentTimings(chunk, durMs, cached.boundaries) to true
                    }
                }
            }
        }
        val estDurMs = estimateChunkDurationMs(chunk.chunkIndex)
        return TtsChunker.computeSegmentTimings(chunk, estDurMs) to false
    }

    private fun expandManifestTimingsToSubBlocks(
        chunk: SpeakChunk,
        manifest: com.wxn.reader.util.tts.offline.OfflineChapterManifest,
        audio: PcmAudio? = null,
        totalDurationMsOverride: Long = 0L,
    ): List<EdgeBoundary> {
        val paras = manifest.paragraphMappings.filter { it.chunkIndex == chunk.chunkIndex }
        if (paras.isEmpty()) return emptyList()
        val totalDurMs = if (totalDurationMsOverride > 0L) {
            totalDurationMsOverride
        } else if (audio != null) {
            val bpf = 2 * audio.channelCount.coerceIn(1, 2)
            ((audio.pcmBytes.size / bpf).toLong() * 1000L / audio.sampleRate.coerceAtLeast(8000)).coerceAtLeast(1L)
        } else {
            manifest.chunks.firstOrNull { it.chunkIndex == chunk.chunkIndex }?.durationMs ?: return emptyList()
        }
        val byPara = paras.associateBy { it.paragraphIndex }
        val out = ArrayList<EdgeBoundary>(chunk.segments.size)
        val grouped = chunk.segments.groupBy { it.paragraphIndex }
        for (seg in chunk.segments) {
            val pMap = byPara[seg.paragraphIndex]
            if (pMap == null) {
                val estStart = ((totalDurMs * seg.charStartInChunk) / chunk.text.length.coerceAtLeast(1)).coerceIn(0L, totalDurMs)
                out.add(EdgeBoundary(estStart, 0L, "", isWord = false))
                continue
            }
            val siblings = grouped[seg.paragraphIndex].orEmpty()
            if (siblings.size <= 1) {
                out.add(
                    EdgeBoundary(
                        pMap.startMsInChunk.coerceIn(0L, totalDurMs),
                        (pMap.endMsInChunk - pMap.startMsInChunk).coerceAtLeast(0L),
                        "",
                        isWord = false,
                    )
                )
            } else {
                val totalChars = siblings.sumOf { (it.charEndInChunk - it.charStartInChunk).coerceAtLeast(1) }.toDouble()
                val idxInGroup = siblings.indexOf(seg)
                val charsBefore = siblings.take(idxInGroup).sumOf { (it.charEndInChunk - it.charStartInChunk).coerceAtLeast(1) }.toDouble()
                val pStart = pMap.startMsInChunk.coerceIn(0L, totalDurMs)
                val pDur = (pMap.endMsInChunk - pMap.startMsInChunk).coerceAtLeast(1L)
                val segStart = pStart + ((pDur * charsBefore) / totalChars).toLong()
                val segDur = ((pDur * (seg.charEndInChunk - seg.charStartInChunk).coerceAtLeast(1)) / totalChars).toLong()
                out.add(EdgeBoundary(segStart.coerceIn(0L, totalDurMs), segDur.coerceAtLeast(0L), "", isWord = false))
            }
        }
        return out
    }

    companion object {
        private const val DEFAULT_MS_PER_CHAR = 66.7
        private const val LAZY_PREFETCH_THRESHOLD = 0.65f
    }
}
