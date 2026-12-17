package com.wxn.reader.util.tts

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import com.wxn.base.bean.Locator
import com.wxn.base.bean.SpeakSentence
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsFallbackPolicy
import com.wxn.base.util.Logger
import com.wxn.reader.util.tts.offline.OfflineTtsRepository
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
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

/**
 * Unified cloud & offline-cached TTS playback engine for Gemini 3.8 TTS and Microsoft Edge TTS.
 *
 * - Batches paragraphs into ~1,200-1,800 char chunks (~1.5-2 min) for Edge TTS or ~4,500-5,500
 *   char chunks (~4.5-6 min) for Gemini 3.8 TTS so chapters need only 2-3 API calls.
 * - Checks OfflineTtsRepository, in-memory lookahead cache, and TtsChunkCache disk cache before network synthesis.
 * - Uses lazy 1-chunk prefetch triggered only after the active chunk passes ~70% playback.
 * - Supports exact resume (chunkIndex, paragraphIndex, currentPositionMs) across pauses and errors.
 * - Drives live paragraph highlighting via Edge sentence boundaries or proportional char timing for Gemini.
 * - Enforces 3-way fallback policy: STRICT_LOCK, AUTO_SWITCH_EDGE, OFFLINE_SYSTEM_ONLY.
 */
class CloudTtsAudioEngine(
    private val chunkCache: TtsChunkCache? = null,
    private val offlineRepo: OfflineTtsRepository? = null,
    private val resumeStore: TtsResumeStore? = null,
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
        val devanagariHinglishAudio: Boolean = false,
        val customPronunciationsJson: String = "",
        val audioPoolMaxMb: Int = 500,
        val highlightSyncOffsetMs: Long = 0L,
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
        fun onNonBlockingNotice(message: String) {}
        fun onActiveEngineChanged(engine: TTSEngineType) {}
        fun onBufferingChanged(isBuffering: Boolean) {}
        fun onFallbackToSystemTts(sentenceIndex: Int) {}
    }

    private data class SynthesizedChunk(
        val audio: PcmAudio,
        val boundaries: List<EdgeBoundary>,
        val usedEngine: TTSEngineType,
    )

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable !is CancellationException) {
            Logger.e("CloudTtsAudioEngine uncaught coroutine error: ${throwable.message}", throwable)
        }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val prefetchCache = ConcurrentHashMap<Int, Deferred<Result<SynthesizedChunk>>>()
    private val observedChunkDurationsMs = ConcurrentHashMap<Int, Long>()
    private val trackLock = Any()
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

    @Volatile
    private var audioTrack: AudioTrack? = null

    @Volatile
    private var trackSampleRate: Int = 0

    @Volatile
    private var trackChannelCount: Int = 0

    @Volatile
    private var totalFramesWritten: Long = 0L

    // Fallback & adaptive cooldown state
    @Volatile
    private var geminiCooldownUntilMs: Long = 0L

    @Volatile
    private var consecutive429Count: Int = 0

    @Volatile
    private var edgeFallbackChunksRemaining: Int = 0

    @Volatile
    private var lazyPrefetchedForChunk: Int = -1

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
        val old = currentConfig
        currentConfig = config
        highlightSyncOffsetMs = config.highlightSyncOffsetMs.coerceIn(-2000L, 2000L)
        if (old != null && (
                old.engineType != config.engineType ||
                    old.geminiModel != config.geminiModel ||
                    old.geminiVoice != config.geminiVoice ||
                    old.geminiStylePrompt != config.geminiStylePrompt ||
                    old.edgeVoice != config.edgeVoice
                )
        ) {
            clearPrefetchCache()
            observedChunkDurationsMs.clear()
            edgeFallbackChunksRemaining = 0
            geminiCooldownUntilMs = 0L
            consecutive429Count = 0
        }
        applySpeedToTrack(config.speed)
    }

    fun setSentences(
        sentences: List<SpeakSentence>,
        startSentenceIndex: Int,
        resumeChunkIndex: Int? = null,
        resumePositionMs: Long = 0L,
    ) {
        val isGemini = currentConfig?.engineType == TTSEngineType.GEMINI
        val newChunks = if (isGemini) {
            TtsChunker.buildChunks(
                sentences = sentences,
                targetMinChars = TtsChunker.GEMINI_TARGET_MIN_CHUNK_CHARS,
                targetMaxChars = TtsChunker.GEMINI_TARGET_MAX_CHUNK_CHARS,
            )
        } else {
            TtsChunker.buildChunks(sentences)
        }
        val targetChunkIdx = if (resumeChunkIndex != null && resumeChunkIndex in newChunks.indices) {
            resumeChunkIndex
        } else {
            TtsChunker.findChunkForSentence(newChunks, startSentenceIndex)
        }

        clearPrefetchCache()
        observedChunkDurationsMs.clear()
        lazyPrefetchedForChunk = -1
        chunks = newChunks
        currentChunkIndex = targetChunkIdx
        pendingResumeOffsetMs = if (resumeChunkIndex != null && resumeChunkIndex in newChunks.indices) {
            resumePositionMs.coerceAtLeast(0L)
        } else {
            0L
        }
        currentChunkPositionMs = pendingResumeOffsetMs
        newChunks.getOrNull(targetChunkIdx)?.let { c ->
            currentParagraphIndex = c.firstParagraphIndex
            currentSentenceIndex = c.firstSentenceIndex
        }

        waitingChapterDeferred?.complete(newChunks.isNotEmpty())
        waitingChapterDeferred = null

        // Eager prefetch on Play is disabled; next chunk is lazily prefetched at ~70% playback.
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
                message = "Gemini API key is missing. Add it in TTS Settings.",
                isApiKeyMissing = true,
                isNetworkIssue = false,
            )
            return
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
                        pauseAndFlushTrack()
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
        val prevJob = playJob
        playJob = null
        prevJob?.cancel()
        pauseAndFlushTrack()
        scope.launch(exceptionHandler) {
            playbackMutex.withLock {
                if (playbackGenerationId.get() == genId) {
                    runCatching { prevJob?.cancelAndJoin() }
                    pauseAndFlushTrack()
                }
            }
        }
    }

    fun stop() {
        val genId = playbackGenerationId.incrementAndGet()
        persistResumeState()
        isPlayingFlag = false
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
        releaseTrack()
        scope.launch(exceptionHandler) {
            playbackMutex.withLock {
                if (playbackGenerationId.get() == genId) {
                    runCatching { prevJob?.cancelAndJoin() }
                    clearPrefetchCache()
                    releaseTrack()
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
            val durMs = estimateChunkDurationMs(currentChunkIndex)
            val timings = TtsChunker.computeSegmentTimings(current, durMs)
            val targetTiming = timings.firstOrNull { it.paragraphIndex == prevPara.paragraphIndex }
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
        val durMs = estimateChunkDurationMs(targetChunk.chunkIndex)
        val timings = TtsChunker.computeSegmentTimings(targetChunk, durMs)
        val targetTiming = timings.firstOrNull { it.paragraphIndex == lastParaIdx }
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
            val durMs = estimateChunkDurationMs(currentChunkIndex)
            val timings = TtsChunker.computeSegmentTimings(current, durMs)
            val targetTiming = timings.firstOrNull { it.paragraphIndex == nextPara.paragraphIndex }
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
        jumpToChunkAndOffset(
            targetChunkIndex = targetChunk.chunkIndex,
            targetOffsetMs = 0L,
            targetSentenceIndex = targetChunk.firstSentenceIndex,
            targetParagraphIndex = targetChunk.firstParagraphIndex,
        )
        return true
    }

    fun seekToParagraph(paragraphIndex: Int): Boolean {
        val list = chunks
        if (list.isEmpty()) return false
        val chapterIndex = list.first().locator.chapterIndex
        val offlineTarget = currentConfig?.let { cfg ->
            if (cfg.bookId > 0L) {
                offlineRepo?.findParagraphTarget(cfg.bookId, chapterIndex, paragraphIndex)
            } else {
                null
            }
        }
        if (offlineTarget != null && offlineTarget.chunkIndex in list.indices) {
            val offlineChunk = list[offlineTarget.chunkIndex]
            val seg = offlineChunk.segments.firstOrNull { it.paragraphIndex == paragraphIndex }
                ?: offlineChunk.segments.firstOrNull { it.paragraphIndex >= paragraphIndex }
                ?: offlineChunk.segments.firstOrNull()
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
        val seg = chunk.segments.firstOrNull { it.paragraphIndex == paragraphIndex }
            ?: chunk.segments.firstOrNull { it.paragraphIndex >= paragraphIndex }
            ?: chunk.segments.firstOrNull()
        val estDurMs = estimateChunkDurationMs(targetIdx)
        val timings = TtsChunker.computeSegmentTimings(chunk, estDurMs)
        val timing = seg?.let { s -> timings.firstOrNull { it.paragraphIndex == s.paragraphIndex } }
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
                offlineRepo?.findParagraphTarget(cfg.bookId, chunk.locator.chapterIndex, seg.paragraphIndex)
            } else {
                null
            }
        }
        if (offlineTarget != null && offlineTarget.chunkIndex in list.indices) {
            jumpToChunkAndOffset(
                targetChunkIndex = offlineTarget.chunkIndex,
                targetOffsetMs = offlineTarget.offsetMsInChunk,
                targetSentenceIndex = offlineTarget.sentenceIndex,
                targetParagraphIndex = seg?.paragraphIndex ?: chunk.firstParagraphIndex,
            )
            return true
        }
        val estDurMs = estimateChunkDurationMs(targetIdx)
        val timings = TtsChunker.computeSegmentTimings(chunk, estDurMs)
        val timing = seg?.let { s -> timings.firstOrNull { it.sentenceIndex == s.sentenceIndex } }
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
        val bookId = currentConfig?.bookId ?: 0L
        val offlineTarget = if (bookId > 0L) {
            offlineRepo?.findChapterPositionTarget(bookId, chapterIndex, positionMs)
        } else {
            null
        }
        if (offlineTarget != null && offlineTarget.chunkIndex in list.indices) {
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

        val chunkDur = estimateChunkDurationMs(targetChunk.chunkIndex)
        val timings = TtsChunker.computeSegmentTimings(targetChunk, chunkDur)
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
        val prevJob = playJob
        playJob = null
        prevJob?.cancel()
        clearPrefetchCache()
        releaseTrack()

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
                    if (playbackGenerationId.get() != genId || !isPlayingFlag || !scope.isActive) {
                        return@withLock
                    }
                    runCatching { prevJob?.cancelAndJoin() }
                    clearPrefetchCache()
                    releaseTrack()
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
                            releaseTrack()
                            listener?.onError("Audio playback error: ${t.message ?: "Unknown error"}", false, false)
                        }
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
                pauseAndFlushTrack()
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
                pauseAndFlushTrack()
                listener?.onFallbackToSystemTts(currentSentenceIndex)
                return
            }

            val currentDeferred = getOrStartPrefetch(idx, isPrefetch = false)
            lazyPrefetchedForChunk = -1
            evictCacheOutsideWindow(minIdx = idx, maxIdx = idx + 1)

            val synthesizedResult = try {
                if (!currentDeferred.isCompleted) {
                    listener?.onBufferingChanged(true)
                }
                currentDeferred.await()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Result.failure(t)
            } finally {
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
                        pauseAndFlushTrack()
                        if (err.httpStatusCode == 429 && config.fallbackPolicy == TtsFallbackPolicy.STRICT_LOCK) {
                            listener?.onNonBlockingNotice("Gemini rate limit (429) — fetcher paused. Tap Play to resume.")
                            listener?.onError(err.userMessage, err.isApiKeyIssue, err.isNetworkIssue)
                        } else {
                            listener?.onError(err.userMessage, err.isApiKeyIssue, err.isNetworkIssue)
                        }
                        return
                    }
                    else -> {
                        Logger.e("CloudTtsAudioEngine unexpected error: ${err.message}", err)
                        pendingResumeOffsetMs = currentChunkPositionMs
                        persistResumeState()
                        isPlayingFlag = false
                        pauseAndFlushTrack()
                        listener?.onError("Audio synthesis failed: ${err.message ?: "Unknown error"}", false, false)
                        return
                    }
                }
            }

            if (!scope.isActive || !isPlayingFlag || playbackGenerationId.get() != genId) return

            listener?.onActiveEngineChanged(synthesized.usedEngine)

            val bytesPerFrame = 2 * synthesized.audio.channelCount.coerceIn(1, 2)
            val totalFrames = synthesized.audio.pcmBytes.size / bytesPerFrame
            val chunkDurationMs = ((totalFrames * 1000L) / synthesized.audio.sampleRate.coerceAtLeast(8000))
                .coerceAtLeast(1L)
            observedChunkDurationsMs[idx] = chunkDurationMs

            val timings = if (synthesized.usedEngine == TTSEngineType.OFFLINE_NEURAL_AI) {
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

            val startOffsetMs = pendingResumeOffsetMs.coerceIn(0L, (chunkDurationMs - 20L).coerceAtLeast(0L))
            pendingResumeOffsetMs = 0L

            val playedCleanly = streamPcmToTrack(
                genId = genId,
                chunk = chunk,
                audio = synthesized.audio,
                chunkDurationMs = chunkDurationMs,
                startOffsetMs = startOffsetMs,
                timings = timings,
            )
            if (!playedCleanly || !scope.isActive || !isPlayingFlag || playbackGenerationId.get() != genId) {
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
    ): Boolean {
        if (playbackGenerationId.get() != genId) return false
        val speed = currentConfig?.speed ?: 1.0f
        val track = ensureAudioTrack(audio.sampleRate, audio.channelCount, speed) ?: run {
            listener?.onError("Unable to initialize audio output.", false, false)
            return false
        }

        val bytesPerFrame = 2 * audio.channelCount.coerceIn(1, 2)
        val totalFrames = (audio.pcmBytes.size / bytesPerFrame).toLong()
        if (totalFrames <= 0L) return true

        val startFrame = ((startOffsetMs * audio.sampleRate) / 1000L).coerceIn(0L, (totalFrames - 1L).coerceAtLeast(0L))
        val startByteOffset = (startFrame * bytesPerFrame).toInt().coerceIn(0, audio.pcmBytes.size)
        val remainingFrames = totalFrames - startFrame
        if (remainingFrames <= 0L) return true

        val currentHead = synchronized(trackLock) {
            val h = try {
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                } else {
                    totalFramesWritten
                }
            } catch (_: Throwable) {
                totalFramesWritten
            }
            if (totalFramesWritten < h) totalFramesWritten = h
            totalFramesWritten
        }
        val clipStartFrame = currentHead
        val clipEndFrame = clipStartFrame + remainingFrames

        var lastEmittedSentenceIdx = -1
        var lastEmittedParagraphIdx = -1
        var lastProgressEmitMs = 0L

        fun updateLiveProgress(forceEmit: Boolean) {
            if (playbackGenerationId.get() != genId) return
            val head = try {
                synchronized(trackLock) {
                    if (audioTrack === track && track.state == AudioTrack.STATE_INITIALIZED) {
                        track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                    } else {
                        clipStartFrame
                    }
                }
            } catch (_: Throwable) {
                clipStartFrame
            }
            val framesPlayedInThisSlice = (head - clipStartFrame).coerceIn(0L, remainingFrames)
            val totalPlayedFrames = startFrame + framesPlayedInThisSlice
            val playedMs = ((totalPlayedFrames * 1000L) / audio.sampleRate).coerceIn(0L, chunkDurationMs)
            currentChunkPositionMs = playedMs

            // Lazy 1-chunk prefetch only after the active chunk passes ~70% playback
            if (chunkDurationMs > 0L &&
                playedMs >= (chunkDurationMs * LAZY_PREFETCH_THRESHOLD).toLong() &&
                lazyPrefetchedForChunk != chunk.chunkIndex
            ) {
                lazyPrefetchedForChunk = chunk.chunkIndex
                triggerLazyNextChunkPrefetch(chunk.chunkIndex)
            }

            val effectivePlayedMs = (playedMs - highlightSyncOffsetMs).coerceIn(0L, chunkDurationMs)
            val activeSeg = timings.lastOrNull { effectivePlayedMs >= it.startMs } ?: timings.firstOrNull()
            if (activeSeg != null) {
                currentSentenceIndex = activeSeg.sentenceIndex
                currentParagraphIndex = activeSeg.paragraphIndex
                if (activeSeg.sentenceIndex != lastEmittedSentenceIdx ||
                    activeSeg.paragraphIndex != lastEmittedParagraphIdx
                ) {
                    lastEmittedSentenceIdx = activeSeg.sentenceIndex
                    lastEmittedParagraphIdx = activeSeg.paragraphIndex
                    listener?.onSpeakLocator(activeSeg.locator, activeSeg.sentenceIndex)
                }
            }

            val now = System.currentTimeMillis()
            if (forceEmit || now - lastProgressEmitMs >= 250L) {
                lastProgressEmitMs = now
                emitProgressSnapshot(forcePersist = now - lastResumePersistMs >= 2000L)
            }
        }

        // Emit initial locator immediately for the resume/start offset
        updateLiveProgress(forceEmit = true)

        var offset = startByteOffset
        val writeSliceBytes = 4096
        while (offset < audio.pcmBytes.size && scope.isActive && isPlayingFlag && playbackGenerationId.get() == genId) {
            val toWrite = minOf(writeSliceBytes, audio.pcmBytes.size - offset)
            val written = try {
                track.write(audio.pcmBytes, offset, toWrite, AudioTrack.WRITE_BLOCKING)
            } catch (t: Throwable) {
                Logger.w("CloudTtsAudioEngine: AudioTrack write threw ${t.message}")
                return false
            }
            if (playbackGenerationId.get() != genId) return false
            if (written < 0) {
                Logger.w("CloudTtsAudioEngine: AudioTrack write returned $written")
                return false
            }
            if (written > 0) {
                synchronized(trackLock) {
                    totalFramesWritten += (written / bytesPerFrame)
                }
                offset += written
            }
            updateLiveProgress(forceEmit = false)
        }

        if (!scope.isActive || !isPlayingFlag || playbackGenerationId.get() != genId) return false

        // Drain wait loop with 30ms lead margin for gapless transition to the prefetched next chunk
        val leadMarginFrames = (audio.sampleRate * 0.03f).roundToInt().toLong()
        val targetHead = (clipEndFrame - leadMarginFrames).coerceAtLeast(clipStartFrame)
        val estimatedRemainingMs = ((remainingFrames * 1000.0) / audio.sampleRate / speed.coerceAtLeast(0.25f)).toLong()
        val deadlineMs = System.currentTimeMillis() + estimatedRemainingMs + 3000L
        while (scope.isActive && isPlayingFlag && playbackGenerationId.get() == genId && System.currentTimeMillis() < deadlineMs) {
            val head = try {
                synchronized(trackLock) {
                    if (audioTrack === track && track.state == AudioTrack.STATE_INITIALIZED) {
                        track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                    } else {
                        targetHead
                    }
                }
            } catch (_: Throwable) {
                break
            }
            updateLiveProgress(forceEmit = false)
            if (head >= targetHead) break
            delay(25L)
        }
        return scope.isActive && isPlayingFlag && playbackGenerationId.get() == genId
    }

    private fun triggerLazyNextChunkPrefetch(currentIdx: Int) {
        val cfg = currentConfig ?: return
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

    private suspend fun loadOrSynthesizeChunk(
        chunk: SpeakChunk,
        config: Config,
        isPrefetch: Boolean,
    ): SynthesizedChunk {
        val chapterIndex = chunk.locator.chapterIndex

        // 1. Check Offline Chapter Downloader store first (strictly isolated by engine + voice)
        val primaryKey = cacheKeyFor(config, chapterIndex, chunk.chunkIndex, config.engineType)
        if (config.bookId > 0L) {
            val offlineAudio = offlineRepo?.loadChunkAudio(
                bookId = config.bookId,
                chapterIndex = chapterIndex,
                chunkIndex = chunk.chunkIndex,
                engine = primaryKey.engine,
                voice = primaryKey.voice,
            )
            if (offlineAudio != null) {
                val manifest = offlineRepo?.loadManifest(
                    bookId = config.bookId,
                    chapterIndex = chapterIndex,
                    engine = primaryKey.engine,
                    voice = primaryKey.voice,
                )
                val resolvedEngine = when (manifest?.engine) {
                    TTSEngineType.GEMINI.name -> TTSEngineType.GEMINI
                    TTSEngineType.OFFLINE_NEURAL_AI.name -> TTSEngineType.OFFLINE_NEURAL_AI
                    else -> TTSEngineType.EDGE_TTS
                }
                val boundaries = if (manifest != null) {
                    val mc = manifest.chunks.firstOrNull { it.chunkIndex == chunk.chunkIndex }
                    val wordBoundaries = mc?.wordTimings.orEmpty().map {
                        EdgeBoundary(it.offsetMs, it.durationMs, it.text, isWord = true)
                    }
                    val chunkSentenceTimings = mc?.sentenceTimings.orEmpty()
                    if (resolvedEngine == TTSEngineType.EDGE_TTS && wordBoundaries.isNotEmpty()) {
                        wordBoundaries
                    } else if (chunkSentenceTimings.isNotEmpty()) {
                        chunkSentenceTimings.map {
                            EdgeBoundary(it.startMs, (it.endMs - it.startMs).coerceAtLeast(0L), "", isWord = false)
                        }
                    } else {
                        manifest.paragraphMappings
                            .filter { it.chunkIndex == chunk.chunkIndex }
                            .map { EdgeBoundary(it.startMsInChunk, (it.endMsInChunk - it.startMsInChunk).coerceAtLeast(0L), "") }
                    }
                } else {
                    emptyList()
                }
                return SynthesizedChunk(
                    audio = offlineAudio,
                    boundaries = boundaries,
                    usedEngine = resolvedEngine,
                )
            }
        }

        // 2. Check disk lookahead cache
        if (config.bookId > 0L) {
            chunkCache?.get(primaryKey)?.let { cached ->
                return SynthesizedChunk(cached.audio, cached.boundaries, config.engineType)
            }
        }

        if (config.fallbackPolicy == TtsFallbackPolicy.OFFLINE_SYSTEM_ONLY) {
            throw TtsSynthesisException(
                userMessage = "Offline-only policy active and chunk is not cached.",
                isNetworkIssue = false,
            )
        }

        // 3. Synthesize online with 3-way policy handling
        return when (config.engineType) {
            TTSEngineType.GEMINI -> synthesizeGeminiWithPolicy(chunk, config, isPrefetch)
            TTSEngineType.EDGE_TTS -> synthesizeEdgeAndCache(chunk, config)
            else -> throw TtsSynthesisException("Unsupported cloud engine: ${config.engineType}")
        }
    }

    private suspend fun synthesizeGeminiWithPolicy(
        chunk: SpeakChunk,
        config: Config,
        isPrefetch: Boolean,
    ): SynthesizedChunk {
        val chapterIndex = chunk.locator.chapterIndex

        // AUTO_SWITCH_EDGE active window (1-2 chunks before auto-recovery to Gemini)
        if (config.fallbackPolicy == TtsFallbackPolicy.AUTO_SWITCH_EDGE &&
            edgeFallbackChunksRemaining > 0 &&
            !isPrefetch
        ) {
            edgeFallbackChunksRemaining = (edgeFallbackChunksRemaining - 1).coerceAtLeast(0)
            return synthesizeEdgeAndCache(chunk, config)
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
                        userMessage = "Cooldown: retrying in ${waitSec}s",
                        httpStatusCode = 429,
                    )
                }
                var remainingMs = waitMs
                while (remainingMs > 0L && scope.isActive && isPlayingFlag) {
                    val sec = ((remainingMs + 999L) / 1000L).coerceAtLeast(1L)
                    listener?.onNonBlockingNotice("Cooldown: retrying in ${sec}s")
                    val step = minOf(1000L, remainingMs)
                    delay(step)
                    remainingMs -= step
                }
            }

            try {
                val keys = config.resolvedGeminiApiKeys()
                val payloadText = prepareTtsPayloadText(chunk.text, config, isEdgeTarget = false)
                val audio = if (config.dualVoiceHindiDialogue) {
                    synthesizeDualVoiceGeminiChunk(payloadText, config)
                } else {
                    GeminiTtsClient.synthesizeWithRotation(
                        text = payloadText,
                        apiKeys = keys,
                        model = config.geminiModel,
                        voice = config.geminiVoice,
                        stylePrompt = config.geminiStylePrompt,
                        alternateModel = true,
                        onStatus = { status -> listener?.onNonBlockingNotice(status) },
                    )
                }
                consecutive429Count = 0
                geminiCooldownUntilMs = 0L
                val refinedBoundaries = runCatching {
                    GeminiTimingAligner.alignBoundaries(
                        chunk = chunk,
                        audio = audio,
                        context = chunkCache?.context,
                        devanagariHinglishAudio = config.devanagariHinglishAudio,
                        customPronunciationsJson = config.customPronunciationsJson,
                        geminiApiKeys = keys,
                    )
                }.getOrDefault(emptyList())
                if (config.bookId > 0L) {
                    val key = cacheKeyFor(config, chapterIndex, chunk.chunkIndex, TTSEngineType.GEMINI)
                    val maxBytes = if (config.audioPoolMaxMb > 0) config.audioPoolMaxMb.toLong() * 1024L * 1024L else 0L
                    runCatching {
                        chunkCache?.put(
                            key = key,
                            audio = audio,
                            boundaries = refinedBoundaries,
                            chunk = chunk,
                            totalChunksInChapter = chunks.size,
                            maxUnpinnedBytes = maxBytes,
                        )
                    }
                }
                return SynthesizedChunk(audio, refinedBoundaries, TTSEngineType.GEMINI)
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
                        edgeFallbackChunksRemaining = 1
                        listener?.onNonBlockingNotice("Gemini unreachable — switched to Edge TTS")
                        return synthesizeEdgeAndCache(chunk, config)
                    }
                    throw e
                }

                if (e.isDailyQuotaExhausted) {
                    listener?.onNonBlockingNotice("Daily quota reached")
                    if (config.fallbackPolicy == TtsFallbackPolicy.AUTO_SWITCH_EDGE && !isPrefetch) {
                        edgeFallbackChunksRemaining = 1
                        return synthesizeEdgeAndCache(chunk, config)
                    }
                    throw e
                }

                consecutive429Count++
                val backoffMs = e.retryAfterMs
                    ?: (25_000L * minOf(consecutive429Count, 2)).coerceAtMost(65_000L)
                geminiCooldownUntilMs = System.currentTimeMillis() + backoffMs

                when (config.fallbackPolicy) {
                    TtsFallbackPolicy.STRICT_LOCK -> {
                        val backoffSec = ((backoffMs + 999L) / 1000L).coerceAtLeast(1L)
                        listener?.onNonBlockingNotice("Cooldown: retrying in ${backoffSec}s")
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
                        // Silent 2-chunk Edge fallback (this chunk + next chunk), then auto-recover to Gemini
                        edgeFallbackChunksRemaining = 1
                        listener?.onNonBlockingNotice("Cooldown: retrying in ${((backoffMs + 999L) / 1000L).coerceAtLeast(1L)}s · using Edge TTS meanwhile")
                        return synthesizeEdgeAndCache(chunk, config)
                    }
                    TtsFallbackPolicy.OFFLINE_SYSTEM_ONLY -> throw e
                }
            } catch (t: Throwable) {
                val wrapped = TtsSynthesisException(
                    userMessage = "Gemini TTS error: ${t.message ?: "Unknown error"}",
                    isNetworkIssue = true,
                    cause = t,
                )
                if (config.fallbackPolicy == TtsFallbackPolicy.AUTO_SWITCH_EDGE && !isPrefetch) {
                    edgeFallbackChunksRemaining = 1
                    listener?.onNonBlockingNotice("Gemini error — using Edge TTS")
                    return synthesizeEdgeAndCache(chunk, config)
                }
                throw wrapped
            }
        }
        throw lastError ?: TtsSynthesisException("Gemini TTS synthesis failed.")
    }

    private suspend fun synthesizeEdgeAndCache(
        chunk: SpeakChunk,
        config: Config,
    ): SynthesizedChunk {
        val chapterIndex = chunk.locator.chapterIndex
        val edgeKey = cacheKeyFor(config, chapterIndex, chunk.chunkIndex, TTSEngineType.EDGE_TTS)
        if (config.bookId > 0L) {
            runCatching { chunkCache?.get(edgeKey) }.getOrNull()?.let { cached ->
                return SynthesizedChunk(cached.audio, cached.boundaries, TTSEngineType.EDGE_TTS)
            }
        }

        val voiceInfo = TtsVoiceCatalog.findEdgeVoice(config.edgeVoice)
        val payloadText = prepareTtsPayloadText(chunk.text, config, isEdgeTarget = true)
        val result = try {
            if (config.dualVoiceHindiDialogue) {
                synthesizeDualVoiceEdgeChunk(payloadText, config, voiceInfo)
            } else {
                EdgeTtsClient.synthesizeWithBoundaries(
                    text = payloadText,
                    voiceShortName = config.edgeVoice,
                    locale = voiceInfo.locale,
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: TtsSynthesisException) {
            throw e
        } catch (t: Throwable) {
            throw TtsSynthesisException(
                userMessage = "Edge TTS synthesis failed: ${t.message ?: "Unknown error"}",
                isNetworkIssue = true,
                cause = t,
            )
        }
        if (config.bookId > 0L) {
            val maxBytes = if (config.audioPoolMaxMb > 0) config.audioPoolMaxMb.toLong() * 1024L * 1024L else 0L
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
        return SynthesizedChunk(result.audio, result.boundaries, TTSEngineType.EDGE_TTS)
    }

    private suspend fun prepareTtsPayloadText(
        rawText: String,
        config: Config,
        isEdgeTarget: Boolean = false,
    ): String {
        var text = TtsTextPreprocessor.applyCustomPronunciations(rawText, config.customPronunciationsJson)
        val bypassDevanagari = isEdgeTarget && TtsVoiceCatalog.isNonMultilingualEnglishEdgeVoice(config.edgeVoice)
        if (config.devanagariHinglishAudio && !bypassDevanagari) {
            val ctx = chunkCache?.context
            val keys = config.resolvedGeminiApiKeys()
            if (ctx != null && keys.isNotEmpty()) {
                text = TtsTextPreprocessor.convertHinglishToDevanagariCached(ctx, text, keys)
            }
        }
        return text
    }

    private fun hasLocalAudioForChunk(
        config: Config,
        chapterIndex: Int,
        chunkIndex: Int,
    ): Boolean {
        if (config.bookId <= 0L) return false
        val key = cacheKeyFor(config, chapterIndex, chunkIndex, config.engineType)
        if (offlineRepo?.loadChunkAudio(config.bookId, chapterIndex, chunkIndex, key.engine, key.voice) != null) {
            return true
        }
        return chunkCache?.contains(key) == true
    }

    private fun isCurrentChapterDownloadedOffline(): Boolean {
        val cfg = currentConfig ?: return false
        val chapterIdx = chunks.firstOrNull()?.locator?.chapterIndex ?: return false
        if (cfg.bookId <= 0L) return false
        val key = cacheKeyFor(cfg, chapterIdx, 0, cfg.engineType)
        return offlineRepo?.isChapterDownloaded(cfg.bookId, chapterIdx, key.engine, key.voice) == true
    }

    private fun cacheKeyFor(
        config: Config,
        chapterIndex: Int,
        chunkIndex: Int,
        engine: TTSEngineType,
    ): TtsChunkCache.CacheKey {
        val voiceKey = when (engine) {
            TTSEngineType.GEMINI -> {
                val styleTag = if (config.geminiStylePrompt.isBlank()) {
                    "nostyle"
                } else {
                    sha256Short(config.geminiStylePrompt)
                }
                "${config.geminiModel}_${config.geminiVoice}_$styleTag"
            }
            else -> config.edgeVoice
        }
        val finalVoiceKey = if (config.dualVoiceHindiDialogue) {
            "${voiceKey}_dv_${config.hindiDialogueVoice.replace(Regex("[^A-Za-z0-9._-]"), "_")}"
        } else {
            voiceKey
        }
        return TtsChunkCache.CacheKey(
            bookId = config.bookId,
            chapterIndex = chapterIndex,
            chunkIndex = chunkIndex,
            engine = engine.name,
            voice = finalVoiceKey,
        )
    }

    private suspend fun synthesizeDualVoiceGeminiChunk(
        text: String,
        config: Config,
    ): PcmAudio {
        val keys = config.resolvedGeminiApiKeys()
        val spans = HinglishDialogueRouter.splitForDualVoice(text)
        if (spans.none { it.isHindiDialogue }) {
            return GeminiTtsClient.synthesizeWithRotation(
                text = text,
                apiKeys = keys,
                model = config.geminiModel,
                voice = config.geminiVoice,
                stylePrompt = config.geminiStylePrompt,
                alternateModel = true,
                onStatus = { status -> listener?.onNonBlockingNotice(status) },
            )
        }
        val pcms = ArrayList<PcmAudio>(spans.size)
        for (span in spans) {
            if (span.isHindiDialogue) {
                pcms.add(synthesizeHindiSpanAudio(span.text, config))
            } else {
                pcms.add(
                    GeminiTtsClient.synthesizeWithRotation(
                        text = span.text,
                        apiKeys = keys,
                        model = config.geminiModel,
                        voice = config.geminiVoice,
                        stylePrompt = config.geminiStylePrompt,
                        alternateModel = true,
                        onStatus = { status -> listener?.onNonBlockingNotice(status) },
                    )
                )
            }
        }
        return HinglishDialogueRouter.concatenatePcm(pcms)
    }

    private suspend fun synthesizeDualVoiceEdgeChunk(
        text: String,
        config: Config,
        primaryVoice: EdgeVoiceOption,
    ): EdgeSynthesisResult {
        val spans = HinglishDialogueRouter.splitForDualVoice(text)
        if (spans.none { it.isHindiDialogue }) {
            return EdgeTtsClient.synthesizeWithBoundaries(
                text = text,
                voiceShortName = config.edgeVoice,
                locale = primaryVoice.locale,
            )
        }
        val pcms = ArrayList<PcmAudio>(spans.size)
        val mergedBoundaries = ArrayList<EdgeBoundary>()
        var elapsedMs = 0L
        for (span in spans) {
            if (span.isHindiDialogue) {
                val pcm = synthesizeHindiSpanAudio(span.text, config)
                pcms.add(pcm)
                val bytesPerFrame = 2 * pcm.channelCount.coerceIn(1, 2)
                val frames = (pcm.pcmBytes.size / bytesPerFrame).toLong()
                val spanDurMs = ((frames * 1000L) / pcm.sampleRate.coerceAtLeast(8000)).coerceAtLeast(0L)
                mergedBoundaries.add(EdgeBoundary(elapsedMs, spanDurMs, span.text, isWord = true))
                elapsedMs += spanDurMs
            } else {
                val res = EdgeTtsClient.synthesizeWithBoundaries(
                    text = span.text,
                    voiceShortName = config.edgeVoice,
                    locale = primaryVoice.locale,
                )
                pcms.add(res.audio)
                for (b in res.boundaries) {
                    mergedBoundaries.add(b.copy(offsetMs = elapsedMs + b.offsetMs))
                }
                val bytesPerFrame = 2 * res.audio.channelCount.coerceIn(1, 2)
                val frames = (res.audio.pcmBytes.size / bytesPerFrame).toLong()
                val spanDurMs = ((frames * 1000L) / res.audio.sampleRate.coerceAtLeast(8000)).coerceAtLeast(0L)
                elapsedMs += spanDurMs
            }
        }
        return EdgeSynthesisResult(
            audio = HinglishDialogueRouter.concatenatePcm(pcms),
            boundaries = mergedBoundaries,
        )
    }

    private suspend fun synthesizeHindiSpanAudio(
        text: String,
        config: Config,
    ): PcmAudio {
        val targetVoice = config.hindiDialogueVoice.ifBlank { "hi-IN-SwaraNeural" }
        val isEdge = TtsVoiceCatalog.isEdgeVoiceId(targetVoice)
        val keys = config.resolvedGeminiApiKeys()
        if (!isEdge && keys.isNotEmpty()) {
            return GeminiTtsClient.synthesizeWithRotation(
                text = text,
                apiKeys = keys,
                model = config.geminiModel,
                voice = targetVoice,
                stylePrompt = config.geminiStylePrompt,
                alternateModel = true,
                onStatus = { status -> listener?.onNonBlockingNotice(status) },
            )
        }
        val edgeOption = TtsVoiceCatalog.edgeVoices.find { it.shortName == targetVoice }
            ?: TtsVoiceCatalog.findEdgeVoice("hi-IN-SwaraNeural")
        return EdgeTtsClient.synthesizeWithBoundaries(
            text = text,
            voiceShortName = edgeOption.shortName,
            locale = edgeOption.locale,
        ).audio
    }

    private fun sha256Short(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return bytes.take(6).joinToString("") { "%02x".format(it) }
    }

    private fun estimateChunkDurationMs(chunkIdx: Int): Long {
        observedChunkDurationsMs[chunkIdx]?.let { return it }
        val cfg = currentConfig
        val chapterIdx = chunks.firstOrNull()?.locator?.chapterIndex ?: 0
        if (cfg != null && cfg.bookId > 0L) {
            offlineRepo?.loadManifest(cfg.bookId, chapterIdx)?.chunks
                ?.firstOrNull { it.chunkIndex == chunkIdx }
                ?.let { return it.durationMs.coerceAtLeast(500L) }
        }
        val chunkChars = chunks.getOrNull(chunkIdx)?.text?.length ?: 0
        val msPerChar = computeCalibratedMsPerChar()
        return (chunkChars * msPerChar).toLong().coerceAtLeast(1000L)
    }

    private fun estimateChapterDurationMs(): Long {
        val cfg = currentConfig
        val chapterIdx = chunks.firstOrNull()?.locator?.chapterIndex ?: 0
        if (cfg != null && cfg.bookId > 0L) {
            offlineRepo?.loadManifest(cfg.bookId, chapterIdx)?.let {
                if (it.totalDurationMs > 0L) return it.totalDurationMs
            }
        }
        if (chunks.isEmpty()) return 0L
        var sum = 0L
        for (c in chunks) {
            sum += estimateChunkDurationMs(c.chunkIndex)
        }
        return sum.coerceAtLeast(1000L)
    }

    private fun estimateChapterPositionMs(): Long {
        val cfg = currentConfig
        val chapterIdx = chunks.firstOrNull()?.locator?.chapterIndex ?: 0
        if (cfg != null && cfg.bookId > 0L) {
            offlineRepo?.loadManifest(cfg.bookId, chapterIdx)?.let { manifest ->
                val chunkEntry = manifest.chunks.firstOrNull { it.chunkIndex == currentChunkIndex }
                if (chunkEntry != null) {
                    return (chunkEntry.startMsInChapter + currentChunkPositionMs)
                        .coerceIn(0L, manifest.totalDurationMs.coerceAtLeast(1L))
                }
            }
        }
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

    private fun ensureAudioTrack(sampleRate: Int, channelCount: Int, speed: Float): AudioTrack? {
        synchronized(trackLock) {
            try {
                val safeRate = sampleRate.coerceIn(8000, 192000)
                val safeChannels = channelCount.coerceIn(1, 2)
                val existing = audioTrack
                if (existing != null &&
                    existing.state == AudioTrack.STATE_INITIALIZED &&
                    trackSampleRate == safeRate &&
                    trackChannelCount == safeChannels
                ) {
                    applySpeedInternal(existing, speed)
                    if (existing.playState != AudioTrack.PLAYSTATE_PLAYING) {
                        existing.play()
                    }
                    return existing
                }

                releaseTrackInternal()

                val channelMask = if (safeChannels == 2) {
                    AudioFormat.CHANNEL_OUT_STEREO
                } else {
                    AudioFormat.CHANNEL_OUT_MONO
                }
                val minBuf = AudioTrack.getMinBufferSize(
                    safeRate,
                    channelMask,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(8192)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(safeRate)
                            .setChannelMask(channelMask)
                            .build(),
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(minBuf * 2)
                    .build()

                if (track.state != AudioTrack.STATE_INITIALIZED) {
                    runCatching { track.release() }
                    return null
                }

                applySpeedInternal(track, speed)
                track.play()
                audioTrack = track
                trackSampleRate = safeRate
                trackChannelCount = safeChannels
                totalFramesWritten = 0L
                return track
            } catch (t: Throwable) {
                Logger.e("CloudTtsAudioEngine: ensureAudioTrack failed: ${t.message}", t)
                releaseTrackInternal()
                return null
            }
        }
    }

    private fun applySpeedToTrack(speed: Float) {
        synchronized(trackLock) {
            val track = audioTrack ?: return
            if (track.state == AudioTrack.STATE_INITIALIZED) {
                applySpeedInternal(track, speed)
            }
        }
    }

    private fun applySpeedInternal(track: AudioTrack, speed: Float) {
        try {
            val clampedSpeed = speed.coerceIn(0.25f, 3.0f)
            val params = PlaybackParams().setSpeed(clampedSpeed)
            track.playbackParams = params
        } catch (t: Throwable) {
            Logger.w("CloudTtsAudioEngine: PlaybackParams speed failed (${t.message})")
        }
    }

    private fun pauseAndFlushTrack() {
        synchronized(trackLock) {
            val track = audioTrack ?: return
            try {
                if (track.state == AudioTrack.STATE_INITIALIZED) {
                    track.pause()
                    track.flush()
                    totalFramesWritten = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                }
            } catch (t: Throwable) {
                Logger.w("CloudTtsAudioEngine: pauseAndFlushTrack error: ${t.message}")
            }
        }
    }

    private fun releaseTrack() {
        synchronized(trackLock) {
            releaseTrackInternal()
        }
    }

    private fun releaseTrackInternal() {
        val track = audioTrack ?: return
        audioTrack = null
        trackSampleRate = 0
        trackChannelCount = 0
        totalFramesWritten = 0L
        try {
            if (track.state == AudioTrack.STATE_INITIALIZED) {
                track.pause()
                track.flush()
                track.stop()
            }
        } catch (_: Throwable) {
        }
        try {
            track.release()
        } catch (_: Throwable) {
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

    companion object {
        private const val DEFAULT_MS_PER_CHAR = 66.7
        private const val LAZY_PREFETCH_THRESHOLD = 0.70f
    }
}
