package com.wxn.reader.util.tts

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import com.wxn.base.bean.Locator
import com.wxn.base.bean.SpeakSentence
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.util.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Unified cloud TTS playback engine for Gemini 3.8 TTS and Microsoft Edge TTS.
 * Groups sentences by paragraph for natural prosody, prefetches the next 1-2 paragraphs
 * concurrently so there are no awkward gaps, and streams decoded PCM into a persistent
 * AudioTrack with live PlaybackParams speed control.
 */
class CloudTtsAudioEngine {

    data class Config(
        val engineType: TTSEngineType,
        val speed: Float,
        val geminiApiKey: String,
        val geminiModel: String,
        val geminiVoice: String,
        val geminiStylePrompt: String,
        val edgeVoice: String,
    )

    interface Listener {
        fun onCheckTimer(): Boolean
        fun onTimerExpired()
        fun onSpeakLocator(locator: Locator, sentenceIndex: Int)
        fun onNeedNextChapter(nextChapterIndex: Int): Boolean
        fun onFinishedNormal()
        fun onError(message: String, isApiKeyMissing: Boolean, isNetworkIssue: Boolean)
    }

    private data class SpeakGroup(
        val groupIndex: Int,
        val firstSentenceIndex: Int,
        val lastSentenceIndex: Int,
        val text: String,
        val locator: Locator,
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefetchCache = ConcurrentHashMap<Int, Deferred<PcmAudio>>()
    private val trackLock = Any()

    @Volatile
    private var groups: List<SpeakGroup> = emptyList()

    @Volatile
    private var currentGroupIndex: Int = 0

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

    private var playJob: Job? = null
    private var waitingChapterDeferred: CompletableDeferred<Boolean>? = null

    fun setListener(listener: Listener?) {
        this.listener = listener
    }

    fun updateConfig(config: Config) {
        val old = currentConfig
        currentConfig = config
        if (old != null && (
                old.engineType != config.engineType ||
                    old.geminiModel != config.geminiModel ||
                    old.geminiVoice != config.geminiVoice ||
                    old.geminiStylePrompt != config.geminiStylePrompt ||
                    old.edgeVoice != config.edgeVoice
                )
        ) {
            clearPrefetchCache()
        }
        applySpeedToTrack(config.speed)
    }

    fun setSentences(sentences: List<SpeakSentence>, startSentenceIndex: Int) {
        val newGroups = buildGroups(sentences)
        val targetGroupIdx = findGroupForSentence(newGroups, startSentenceIndex)
        clearPrefetchCache()
        groups = newGroups
        currentGroupIndex = targetGroupIdx
        waitingChapterDeferred?.complete(newGroups.isNotEmpty())
        waitingChapterDeferred = null
        // Warm prefetch for initial paragraph if we are about to play
        if (isPlayingFlag && newGroups.isNotEmpty()) {
            triggerPrefetch(targetGroupIdx)
            triggerPrefetch(targetGroupIdx + 1)
        }
    }

    fun setSpeed(speed: Float) {
        currentConfig = currentConfig?.copy(speed = speed)
        applySpeedToTrack(speed)
    }

    fun isPlaying(): Boolean = isPlayingFlag && playJob?.isActive == true

    fun play() {
        val config = currentConfig ?: return
        if (config.engineType == TTSEngineType.GEMINI && config.geminiApiKey.isBlank()) {
            isPlayingFlag = false
            listener?.onError(
                message = "Gemini API key is missing. Add it in TTS Settings.",
                isApiKeyMissing = true,
                isNetworkIssue = false,
            )
            return
        }

        playJob?.cancel()
        isPlayingFlag = true
        playJob = scope.launch {
            runPlaybackLoop()
        }
    }

    fun pause() {
        isPlayingFlag = false
        playJob?.cancel()
        playJob = null
        pauseAndFlushTrack()
    }

    fun stop() {
        isPlayingFlag = false
        playJob?.cancel()
        playJob = null
        waitingChapterDeferred?.cancel()
        waitingChapterDeferred = null
        clearPrefetchCache()
        groups = emptyList()
        currentGroupIndex = 0
        releaseTrack()
    }

    fun shutdown() {
        stop()
        listener = null
        scope.cancel()
    }

    fun skipToPreviousParagraph(): Boolean {
        val list = groups
        if (list.isEmpty() || currentGroupIndex <= 0) return false
        val target = (currentGroupIndex - 1).coerceAtLeast(0)
        jumpToGroup(target)
        return true
    }

    fun skipToNextParagraph(): Boolean {
        val list = groups
        if (list.isEmpty() || currentGroupIndex >= list.lastIndex) return false
        val target = (currentGroupIndex + 1).coerceAtMost(list.lastIndex)
        jumpToGroup(target)
        return true
    }

    fun seekToSentenceIndex(sentenceIndex: Int): Boolean {
        val list = groups
        if (list.isEmpty()) return false
        val target = findGroupForSentence(list, sentenceIndex)
        jumpToGroup(target)
        return true
    }

    private fun jumpToGroup(targetGroupIndex: Int) {
        val list = groups
        if (targetGroupIndex !in list.indices) return
        val wasPlaying = isPlayingFlag
        playJob?.cancel()
        playJob = null
        pauseAndFlushTrack()
        currentGroupIndex = targetGroupIndex
        val targetGroup = list[targetGroupIndex]
        listener?.onSpeakLocator(targetGroup.locator, targetGroup.firstSentenceIndex)
        if (wasPlaying) {
            play()
        }
    }

    private suspend fun runPlaybackLoop() {
        while (scope.isActive && isPlayingFlag) {
            val list = groups
            val idx = currentGroupIndex
            if (list.isEmpty() || idx !in list.indices) {
                break
            }

            if (listener?.onCheckTimer() == false) {
                isPlayingFlag = false
                pauseAndFlushTrack()
                listener?.onTimerExpired()
                return
            }

            val group = list[idx]

            // Prefetch current + next 2 paragraphs concurrently for gapless transitions
            val currentDeferred = getOrStartPrefetch(idx)
            triggerPrefetch(idx + 1)
            triggerPrefetch(idx + 2)
            evictCacheOutsideWindow(minIdx = idx, maxIdx = idx + 3)

            val pcmAudio = try {
                currentDeferred.await()
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: TtsSynthesisException) {
                Logger.w("CloudTtsAudioEngine synthesis error at group=$idx: ${e.userMessage}")
                isPlayingFlag = false
                pauseAndFlushTrack()
                listener?.onError(e.userMessage, e.isApiKeyIssue, e.isNetworkIssue)
                return
            } catch (t: Throwable) {
                Logger.e("CloudTtsAudioEngine unexpected error: ${t.message}")
                isPlayingFlag = false
                pauseAndFlushTrack()
                listener?.onError("Audio synthesis failed: ${t.message ?: "Unknown error"}", false, false)
                return
            }

            if (!scope.isActive || !isPlayingFlag) return

            listener?.onSpeakLocator(group.locator, group.firstSentenceIndex)

            val playedCleanly = streamPcmToTrack(pcmAudio)
            if (!playedCleanly || !scope.isActive || !isPlayingFlag) {
                return
            }

            val nextIdx = idx + 1
            if (nextIdx < list.size) {
                currentGroupIndex = nextIdx
            } else {
                // Reached end of chapter — request next chapter
                val nextChapterIndex = group.locator.chapterIndex + 1
                val chapterDeferred = CompletableDeferred<Boolean>()
                waitingChapterDeferred = chapterDeferred
                val hasNext = listener?.onNeedNextChapter(nextChapterIndex) == true
                if (!hasNext) {
                    waitingChapterDeferred = null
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

    private suspend fun streamPcmToTrack(audio: PcmAudio): Boolean {
        val speed = currentConfig?.speed ?: 1.0f
        val track = ensureAudioTrack(audio.sampleRate, audio.channelCount, speed) ?: run {
            listener?.onError("Unable to initialize audio output.", false, false)
            return false
        }

        val bytesPerFrame = 2 * audio.channelCount.coerceIn(1, 2)
        val framesInClip = audio.pcmBytes.size / bytesPerFrame
        if (framesInClip <= 0) return true

        val clipStartFrame = totalFramesWritten
        val clipEndFrame = clipStartFrame + framesInClip

        var offset = 0
        val chunkSize = 4096
        while (offset < audio.pcmBytes.size && scope.isActive && isPlayingFlag) {
            val toWrite = minOf(chunkSize, audio.pcmBytes.size - offset)
            val written = track.write(audio.pcmBytes, offset, toWrite, AudioTrack.WRITE_BLOCKING)
            if (written < 0) {
                Logger.w("CloudTtsAudioEngine: AudioTrack write returned $written")
                return false
            }
            if (written > 0) {
                totalFramesWritten += (written / bytesPerFrame)
                offset += written
            }
        }

        if (!scope.isActive || !isPlayingFlag) return false

        // Wait until playback reaches near the end of this paragraph (leave a 30ms buffer so
        // the already-prefetched next paragraph queues smoothly with zero audible gap).
        val leadMarginFrames = (audio.sampleRate * 0.03f).roundToInt().toLong()
        val targetHead = (clipEndFrame - leadMarginFrames).coerceAtLeast(clipStartFrame)
        val estimatedClipMs = ((framesInClip * 1000.0) / audio.sampleRate / speed.coerceAtLeast(0.25f)).toLong()
        val deadlineMs = System.currentTimeMillis() + estimatedClipMs + 3000L
        while (scope.isActive && isPlayingFlag && System.currentTimeMillis() < deadlineMs) {
            val head = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
            if (head >= targetHead) break
            delay(20L)
        }
        return scope.isActive && isPlayingFlag
    }

    private fun ensureAudioTrack(sampleRate: Int, channelCount: Int, speed: Float): AudioTrack? {
        synchronized(trackLock) {
            val existing = audioTrack
            if (existing != null &&
                existing.state == AudioTrack.STATE_INITIALIZED &&
                trackSampleRate == sampleRate &&
                trackChannelCount == channelCount
            ) {
                applySpeedInternal(existing, speed)
                if (existing.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    existing.play()
                }
                return existing
            }

            releaseTrackInternal()

            val channelMask = if (channelCount == 2) {
                AudioFormat.CHANNEL_OUT_STEREO
            } else {
                AudioFormat.CHANNEL_OUT_MONO
            }
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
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
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelMask)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(minBuf * 2)
                .build()

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                track.release()
                return null
            }

            applySpeedInternal(track, speed)
            track.play()
            audioTrack = track
            trackSampleRate = sampleRate
            trackChannelCount = channelCount
            totalFramesWritten = 0L
            return track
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

    private fun triggerPrefetch(groupIdx: Int) {
        if (groupIdx !in groups.indices) return
        getOrStartPrefetch(groupIdx)
    }

    private fun getOrStartPrefetch(groupIdx: Int): Deferred<PcmAudio> {
        prefetchCache[groupIdx]?.let { existing ->
            if (!existing.isCancelled) return existing
        }
        val group = groups[groupIdx]
        val config = currentConfig ?: error("CloudTtsAudioEngine config not set")
        val job = scope.async {
            when (config.engineType) {
                TTSEngineType.GEMINI -> GeminiTtsClient.synthesize(
                    text = group.text,
                    apiKey = config.geminiApiKey,
                    model = config.geminiModel,
                    voice = config.geminiVoice,
                    stylePrompt = config.geminiStylePrompt,
                )
                TTSEngineType.EDGE_TTS -> {
                    val voiceInfo = TtsVoiceCatalog.findEdgeVoice(config.edgeVoice)
                    EdgeTtsClient.synthesize(
                        text = group.text,
                        voiceShortName = config.edgeVoice,
                        locale = voiceInfo.locale,
                    )
                }
                else -> throw TtsSynthesisException("Unsupported cloud engine: ${config.engineType}")
            }
        }
        prefetchCache[groupIdx] = job
        return job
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

    private fun buildGroups(sentences: List<SpeakSentence>): List<SpeakGroup> {
        if (sentences.isEmpty()) return emptyList()
        val result = ArrayList<SpeakGroup>()
        var chunkSentences = ArrayList<SpeakSentence>()
        var chunkStartIdx = 0
        var currentLen = 0

        fun flushChunk(endIdx: Int) {
            if (chunkSentences.isEmpty()) return
            val first = chunkSentences.first()
            val last = chunkSentences.last()
            val combinedText = chunkSentences.joinToString(" ") { it.sentence.trim() }.trim()
            if (combinedText.isNotEmpty()) {
                val combinedLocator = first.locator.copy(
                    endTextOffset = last.locator.endTextOffset,
                )
                result.add(
                    SpeakGroup(
                        groupIndex = result.size,
                        firstSentenceIndex = chunkStartIdx,
                        lastSentenceIndex = endIdx,
                        text = combinedText,
                        locator = combinedLocator,
                    ),
                )
            }
            chunkSentences = ArrayList()
            currentLen = 0
        }

        for ((index, sentence) in sentences.withIndex()) {
            val prev = chunkSentences.lastOrNull()
            val sameParagraph = prev != null &&
                prev.locator.chapterIndex == sentence.locator.chapterIndex &&
                prev.locator.startParagraphIndex == sentence.locator.startParagraphIndex
            val nextLen = currentLen + sentence.sentence.length + 1
            if (chunkSentences.isNotEmpty() && (!sameParagraph || nextLen > MAX_GROUP_CHARS)) {
                flushChunk(index - 1)
                chunkStartIdx = index
            } else if (chunkSentences.isEmpty()) {
                chunkStartIdx = index
            }
            chunkSentences.add(sentence)
            currentLen += sentence.sentence.length + 1
        }
        flushChunk(sentences.lastIndex)
        return result
    }

    private fun findGroupForSentence(list: List<SpeakGroup>, sentenceIndex: Int): Int {
        if (list.isEmpty()) return 0
        for (g in list) {
            if (sentenceIndex in g.firstSentenceIndex..g.lastSentenceIndex) {
                return g.groupIndex
            }
            if (sentenceIndex < g.firstSentenceIndex) {
                return g.groupIndex
            }
        }
        return list.lastIndex
    }

    companion object {
        private const val MAX_GROUP_CHARS = 900
    }
}
