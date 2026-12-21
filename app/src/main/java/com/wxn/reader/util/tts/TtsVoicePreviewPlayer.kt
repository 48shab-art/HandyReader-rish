package com.wxn.reader.util.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.base.util.Logger
import com.wxn.reader.service.TtsStateHolder
import com.wxn.reader.util.TtsServiceController
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt

/**
 * Plays real-book 6-8 second preview clips from the protected `filesDir/voice_previews/` folder
 * (never touched by Clear Auto-Cache, zero API calls, zero Android System TTS fallback).
 *
 * Whenever any voice plays a real chapter, the cleanest ~6-8s sentence/segment clip is sliced
 * once into `filesDir/voice_previews/{engine}_{voice}.wav`.
 * Tapping play on any preview immediately pauses active chapter playback and stops any prior preview.
 */
@OptIn(UnstableApi::class)
@Singleton
class TtsVoicePreviewPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ttsServiceController: TtsServiceController,
    private val ttsStateHolder: TtsStateHolder,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val previewDir: File by lazy {
        File(context.filesDir, VOICE_PREVIEWS_DIR).apply { mkdirs() }
    }
    private val ioLock = Any()

    @Volatile
    private var lastPreviewTapMs: Long = 0L

    private val _playingVoiceId = MutableStateFlow<String?>(null)
    val playingVoiceId: StateFlow<String?> = _playingVoiceId.asStateFlow()

    private val _loadingVoiceId = MutableStateFlow<String?>(null)
    val loadingVoiceId: StateFlow<String?> = _loadingVoiceId.asStateFlow()

    private val _previewError = MutableStateFlow<String?>(null)
    val previewError: StateFlow<String?> = _previewError.asStateFlow()

    private val _availablePreviewKeys = MutableStateFlow<Set<String>>(emptySet())
    val availablePreviewKeys: StateFlow<Set<String>> = _availablePreviewKeys.asStateFlow()

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    init {
        refreshAvailableClips()
    }

    fun refreshAvailableClips() {
        val dir = previewDir
        if (!dir.exists()) {
            _availablePreviewKeys.value = emptySet()
            return
        }
        val keys = dir.listFiles().orEmpty()
            .filter { it.isFile && it.name.endsWith(".wav") && it.length() > 44L }
            .map { it.name.removeSuffix(".wav") }
            .toSet()
        _availablePreviewKeys.value = keys
    }

    fun clipKeyFor(engine: TTSEngineType, voiceId: String): String {
        return clipKey(engine, voiceId)
    }

    fun hasBookPreviewClip(engine: TTSEngineType, voiceId: String): Boolean {
        val file = clipFileFor(engine, voiceId)
        return file.exists() && file.length() > 44L
    }

    fun clipFileFor(engine: TTSEngineType, voiceId: String): File {
        return File(previewDir, "${clipKeyFor(engine, voiceId)}.wav")
    }

    /**
     * Automatically slices a clean ~6-8 second clip from a real chapter chunk into
     * `filesDir/voice_previews/{engine}_{voice}.wav` if no clip exists yet for that voice.
     */
    fun saveBookPreviewClipIfMissing(
        engine: TTSEngineType,
        voiceId: String,
        audio: PcmAudio,
        timings: List<SegmentTiming> = emptyList(),
    ) {
        if (voiceId.isBlank() || audio.pcmBytes.isEmpty()) return
        val dest = clipFileFor(engine, voiceId)
        if (dest.exists() && dest.length() > 44L) return

        scope.launch {
            synchronized(ioLock) {
                if (dest.exists() && dest.length() > 44L) return@synchronized
                val sliced = sliceCleanestClip(audio, timings) ?: return@synchronized
                val faded = GeminiPcmPolish.applyEdgeFades(sliced, fadeMs = 15)
                val tmp = File(previewDir, "${dest.name}.tmp")
                runCatching {
                    TtsChunkCache.writeWavFile(tmp, faded)
                    if (dest.exists()) dest.delete()
                    if (!tmp.renameTo(dest)) {
                        tmp.copyTo(dest, overwrite = true)
                        tmp.delete()
                    }
                    refreshAvailableClips()
                }.onFailure { t ->
                    tmp.delete()
                    Logger.w("TtsVoicePreviewPlayer: failed saving book clip ${dest.name}: ${t.message}")
                }
            }
        }
    }

    fun clearError() {
        _previewError.value = null
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
        releaseTrack()
        _loadingVoiceId.value = null
        _playingVoiceId.value = null
    }

    fun toggleGeminiPreview(
        voice: GeminiVoiceOption,
        model: String = "",
        stylePrompt: String = "",
    ) {
        toggleBookClipPreview(
            previewKey = "gemini:${voice.id}",
            engine = TTSEngineType.GEMINI,
            voiceId = voice.id,
        )
    }

    fun toggleEdgePreview(voice: EdgeVoiceOption) {
        toggleBookClipPreview(
            previewKey = "edge:${voice.shortName}",
            engine = TTSEngineType.EDGE_TTS,
            voiceId = voice.shortName,
        )
    }

    fun toggleOfflineNeuralPreview(modelName: String, speakerId: Int) {
        val voiceId = "${modelName}_spk$speakerId"
        toggleBookClipPreview(
            previewKey = "offline:$voiceId",
            engine = TTSEngineType.OFFLINE_NEURAL_AI,
            voiceId = voiceId,
        )
    }

    private fun toggleBookClipPreview(
        previewKey: String,
        engine: TTSEngineType,
        voiceId: String,
    ) {
        if (_playingVoiceId.value == previewKey || _loadingVoiceId.value == previewKey) {
            stop()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastPreviewTapMs < PREVIEW_DEBOUNCE_MS) return
        lastPreviewTapMs = now

        // Pause active chapter playback and stop any previous preview clip before playing
        pauseActiveChapterPlayback()
        stop()
        _previewError.value = null

        val clipFile = clipFileFor(engine, voiceId)
        if (!clipFile.exists() || clipFile.length() <= 44L) {
            // Unheard voice: zero API calls, zero System TTS fallback
            return
        }

        _loadingVoiceId.value = previewKey
        activeJob = scope.launch {
            try {
                val audio = TtsChunkCache.readWavFile(clipFile)
                if (!isActive || audio == null || audio.pcmBytes.isEmpty()) {
                    return@launch
                }
                _loadingVoiceId.value = null
                _playingVoiceId.value = previewKey
                playPcm(audio)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Logger.w("TtsVoicePreviewPlayer book clip error: ${t.message}")
                _previewError.value = "Preview unavailable: ${t.message ?: "Unknown error"}"
            } finally {
                if (_loadingVoiceId.value == previewKey) _loadingVoiceId.value = null
                if (_playingVoiceId.value == previewKey) _playingVoiceId.value = null
            }
        }
    }

    private fun pauseActiveChapterPlayback() {
        val status = ttsStateHolder.state.value.ttsPlayerStatus
        if (status.isPlaying || status == TtsPlaybackStatus.PENDING_PLAYING) {
            runCatching { ttsServiceController.pause(context) }
        }
    }

    internal fun sliceCleanestClip(
        audio: PcmAudio,
        timings: List<SegmentTiming>,
    ): PcmAudio? {
        val sampleRate = audio.sampleRate.coerceAtLeast(8000)
        val channels = audio.channelCount.coerceIn(1, 2)
        val bytesPerFrame = 2 * channels
        val totalFrames = audio.pcmBytes.size / bytesPerFrame
        if (totalFrames <= 0) return null

        val totalMs = (totalFrames.toLong() * 1000L) / sampleRate
        if (totalMs <= MAX_CLIP_MS) {
            return audio
        }

        // Prefer a mid-chunk segment with strong speech energy in the 5.5s-8s sweet spot
        val candidateSegments = timings.filter { seg ->
            val dur = seg.endMs - seg.startMs
            dur in 3500L..MAX_CLIP_MS
        }

        var startMs = 0L
        var endMs = TARGET_CLIP_MS

        if (candidateSegments.isNotEmpty()) {
            val picked = candidateSegments[candidateSegments.size / 2]
            startMs = picked.startMs
            endMs = minOf(picked.endMs, startMs + MAX_CLIP_MS)
            if (endMs - startMs < MIN_CLIP_MS) {
                endMs = minOf(totalMs, startMs + TARGET_CLIP_MS)
            }
        } else if (timings.size >= 2) {
            // Accumulate 1-2 clean segments starting from a non-leading segment when possible
            val anchorIdx = if (timings.size >= 3) 1 else 0
            startMs = timings[anchorIdx].startMs
            var accEnd = timings[anchorIdx].endMs
            var cursor = anchorIdx + 1
            while (cursor < timings.size && (timings[cursor].endMs - startMs) <= MAX_CLIP_MS) {
                accEnd = timings[cursor].endMs
                if (accEnd - startMs >= MIN_CLIP_MS) break
                cursor++
            }
            endMs = (accEnd - startMs).let { dur ->
                if (dur in MIN_CLIP_MS..MAX_CLIP_MS) accEnd else minOf(totalMs, startMs + TARGET_CLIP_MS)
            }
        } else {
            // Skip any initial silence and slice up to TARGET_CLIP_MS
            startMs = findFirstSpeechMs(audio, sampleRate, channels, totalFrames)
            endMs = minOf(totalMs, startMs + TARGET_CLIP_MS)
        }

        val startFrame = ((startMs * sampleRate) / 1000L).toInt().coerceIn(0, (totalFrames - 1).coerceAtLeast(0))
        val endFrame = ((endMs * sampleRate) / 1000L).toInt().coerceIn(startFrame + 1, totalFrames)
        val startByte = startFrame * bytesPerFrame
        val endByte = endFrame * bytesPerFrame
        if (endByte <= startByte) return null

        return PcmAudio(
            pcmBytes = audio.pcmBytes.copyOfRange(startByte, endByte),
            sampleRate = sampleRate,
            channelCount = channels,
        )
    }

    private fun findFirstSpeechMs(
        audio: PcmAudio,
        sampleRate: Int,
        channels: Int,
        totalFrames: Int,
    ): Long {
        val bytesPerFrame = 2 * channels
        val stepFrames = (sampleRate / 50).coerceAtLeast(1) // 20ms windows
        var frame = 0
        while (frame + stepFrames < totalFrames) {
            var sumSq = 0.0
            for (f in frame until (frame + stepFrames)) {
                val byteIdx = f * bytesPerFrame
                val lo = audio.pcmBytes[byteIdx].toInt() and 0xFF
                val hi = audio.pcmBytes[byteIdx + 1].toInt()
                val s = ((hi shl 8) or lo) / 32768.0
                sumSq += s * s
            }
            val rms = sqrt(sumSq / stepFrames)
            if (rms >= 0.02) {
                return (frame.toLong() * 1000L) / sampleRate
            }
            frame += stepFrames
        }
        return 0L
    }

    private fun playPcm(audio: PcmAudio) {
        if (audio.pcmBytes.isEmpty()) return
        val sampleRate = audio.sampleRate.coerceAtLeast(8000)
        val channelConfig = if (audio.channelCount == 2) {
            AudioFormat.CHANNEL_OUT_STEREO
        } else {
            AudioFormat.CHANNEL_OUT_MONO
        }
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            channelConfig,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setChannelMask(channelConfig)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, 8192))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        activeTrack = track
        try {
            track.play()
            var offset = 0
            val chunk = 4096
            while (offset < audio.pcmBytes.size && activeJob?.isActive == true) {
                val len = minOf(chunk, audio.pcmBytes.size - offset)
                val written = track.write(audio.pcmBytes, offset, len, AudioTrack.WRITE_BLOCKING)
                if (written <= 0) break
                offset += written
            }
            if (activeJob?.isActive == true) {
                val bytesPerFrame = 2 * audio.channelCount.coerceIn(1, 2)
                val totalFrames = (audio.pcmBytes.size / bytesPerFrame).toLong()
                var waited = 0
                while (waited < 60 && activeJob?.isActive == true) {
                    val head = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                    if (head >= totalFrames - (sampleRate / 25)) break
                    Thread.sleep(40L)
                    waited++
                }
            }
        } finally {
            releaseTrack()
        }
    }

    private fun releaseTrack() {
        val track = activeTrack
        activeTrack = null
        if (track != null) {
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                }
                track.flush()
                track.release()
            }
        }
    }

    companion object {
        const val VOICE_PREVIEWS_DIR = "voice_previews"
        private const val PREVIEW_DEBOUNCE_MS = 450L
        private const val MIN_CLIP_MS = 5500L
        private const val TARGET_CLIP_MS = 7000L
        private const val MAX_CLIP_MS = 8000L

        fun sanitizeKey(input: String): String =
            input.replace(Regex("[^A-Za-z0-9._-]"), "_")

        fun clipKey(engine: TTSEngineType, voiceId: String): String {
            return "${sanitizeKey(engine.name)}_${sanitizeKey(voiceId)}"
        }
    }
}
