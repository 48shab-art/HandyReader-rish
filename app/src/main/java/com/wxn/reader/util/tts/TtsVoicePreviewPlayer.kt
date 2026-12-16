package com.wxn.reader.util.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.wxn.base.util.Logger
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
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Generates, caches on disk, and plays short personality-matched preview clips
 * for Gemini 3.8 and Edge TTS voices so users can audition voices before selecting.
 */
@Singleton
class TtsVoicePreviewPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val geminiCredentialStore: GeminiTtsCredentialStore,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val previewDir: File by lazy {
        // Store permanently in filesDir so Android cache trimming doesn't force re-synthesis and burn Gemini quota
        File(context.filesDir, "tts_voice_previews").apply { mkdirs() }
    }

    @Volatile
    private var lastPreviewTapMs: Long = 0L

    private val _playingVoiceId = MutableStateFlow<String?>(null)
    val playingVoiceId: StateFlow<String?> = _playingVoiceId.asStateFlow()

    private val _loadingVoiceId = MutableStateFlow<String?>(null)
    val loadingVoiceId: StateFlow<String?> = _loadingVoiceId.asStateFlow()

    private val _previewError = MutableStateFlow<String?>(null)
    val previewError: StateFlow<String?> = _previewError.asStateFlow()

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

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
        model: String,
        stylePrompt: String,
    ) {
        val previewKey = "gemini:${voice.id}"
        if (_playingVoiceId.value == previewKey || _loadingVoiceId.value == previewKey) {
            stop()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastPreviewTapMs < PREVIEW_DEBOUNCE_MS) return
        lastPreviewTapMs = now
        stop()
        _previewError.value = null
        _loadingVoiceId.value = previewKey

        activeJob = scope.launch {
            try {
                val styleTag = if (stylePrompt.isBlank()) "default" else sha8(stylePrompt.trim())
                val cacheFile = File(previewDir, "gemini_${sanitize(voice.id)}_$styleTag.wav")
                val audio = if (cacheFile.exists() && cacheFile.length() > 44L) {
                    TtsChunkCache.readWavFile(cacheFile)
                } else {
                    null
                } ?: run {
                    val apiKeys = geminiCredentialStore.getApiKeys()
                    if (apiKeys.isEmpty()) {
                        throw TtsSynthesisException(
                            userMessage = "Add a Gemini API key to preview Gemini voices.",
                            isApiKeyIssue = true,
                        )
                    }
                    val clipText = TtsVoiceCatalog.sampleLineForGeminiVoice(voice)
                    val synthesized = GeminiTtsClient.synthesizeWithRotation(
                        text = clipText,
                        apiKeys = apiKeys,
                        model = model,
                        voice = voice.id,
                        stylePrompt = stylePrompt.trim(),
                        alternateModel = true,
                    )
                    TtsChunkCache.writeWavFile(cacheFile, synthesized)
                    synthesized
                }
                if (!isActive) return@launch
                _loadingVoiceId.value = null
                _playingVoiceId.value = previewKey
                playPcm(audio)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: TtsSynthesisException) {
                Logger.w("TtsVoicePreviewPlayer Gemini preview failed: ${e.userMessage}")
                _previewError.value = e.userMessage
            } catch (t: Throwable) {
                Logger.w("TtsVoicePreviewPlayer Gemini preview error: ${t.message}")
                _previewError.value = "Preview unavailable: ${t.message ?: "Unknown error"}"
            } finally {
                if (_loadingVoiceId.value == previewKey) _loadingVoiceId.value = null
                if (_playingVoiceId.value == previewKey) _playingVoiceId.value = null
            }
        }
    }

    fun toggleEdgePreview(voice: EdgeVoiceOption) {
        val previewKey = "edge:${voice.shortName}"
        if (_playingVoiceId.value == previewKey || _loadingVoiceId.value == previewKey) {
            stop()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastPreviewTapMs < PREVIEW_DEBOUNCE_MS) return
        lastPreviewTapMs = now
        stop()
        _previewError.value = null
        _loadingVoiceId.value = previewKey

        activeJob = scope.launch {
            try {
                val cacheFile = File(previewDir, "edge_${sanitize(voice.shortName)}.wav")
                val audio = if (cacheFile.exists() && cacheFile.length() > 44L) {
                    TtsChunkCache.readWavFile(cacheFile)
                } else {
                    null
                } ?: run {
                    val clipText = TtsVoiceCatalog.sampleLineForEdgeVoice(voice)
                    val synthesized = EdgeTtsClient.synthesizeWithBoundaries(
                        text = clipText,
                        voiceShortName = voice.shortName,
                        locale = voice.locale,
                    ).audio
                    TtsChunkCache.writeWavFile(cacheFile, synthesized)
                    synthesized
                }
                if (!isActive) return@launch
                _loadingVoiceId.value = null
                _playingVoiceId.value = previewKey
                playPcm(audio)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: TtsSynthesisException) {
                Logger.w("TtsVoicePreviewPlayer Edge preview failed: ${e.userMessage}")
                _previewError.value = e.userMessage
            } catch (t: Throwable) {
                Logger.w("TtsVoicePreviewPlayer Edge preview error: ${t.message}")
                _previewError.value = "Preview unavailable: ${t.message ?: "Unknown error"}"
            } finally {
                if (_loadingVoiceId.value == previewKey) _loadingVoiceId.value = null
                if (_playingVoiceId.value == previewKey) _playingVoiceId.value = null
            }
        }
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
                // Allow remaining buffered tail to drain briefly
                val bytesPerFrame = 2 * audio.channelCount.coerceIn(1, 2)
                val totalFrames = (audio.pcmBytes.size / bytesPerFrame).toLong()
                var waited = 0
                while (waited < 40 && activeJob?.isActive == true) {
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

    private fun sanitize(input: String): String =
        input.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun sha8(input: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
            .take(4)
            .joinToString("") { "%02x".format(it) }

    companion object {
        private const val PREVIEW_DEBOUNCE_MS = 1200L
    }
}
