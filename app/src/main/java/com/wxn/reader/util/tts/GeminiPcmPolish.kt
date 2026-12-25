package com.wxn.reader.util.tts

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Fast, zero-quota Kotlin PCM polish pass applied once when saving synthesized Gemini 24 kHz
 * 16-bit PCM chunks to disk:
 * 1. Trims dead-air leading/trailing silence while preserving natural breathing margins.
 * 2. Applies a gentle 5-7 kHz high-frequency de-harshing biquad shelf (-3 dB @ 6 kHz).
 * 3. Matches active-speech RMS loudness (~-16 LUFS / -16 dBFS) with a soft tanh peak limiter.
 * 4. Applies ~15 ms cosine fade-in / fade-out edge ramps to eliminate boundary clicks.
 */
object GeminiPcmPolish {

    const val POLISH_VERSION = 2

    private const val SILENCE_TRIM_THRESHOLD = 0.0025f // ~ -52 dBFS
    private const val ACTIVE_SPEECH_FLOOR = 0.01f     // ~ -40 dBFS
    private const val TARGET_ACTIVE_RMS = 0.1585f     // ~ -16 LUFS
    private const val MIN_GAIN = 0.55f
    private const val MAX_GAIN = 1.25f
    private const val LIMITER_KNEE = 0.80f
    private const val LIMITER_HEADROOM = 0.18f
    private const val DEHARSH_FREQ_HZ = 6000.0
    private const val DEHARSH_GAIN_DB = -3.0
    private const val DEHARSH_SLOPE = 0.85
    private const val FADE_MS = 15
    private const val LEAD_PAD_MS = 65
    private const val TRAIL_PAD_MS = 120
    private const val MIN_RETAINED_MS = 200

    fun polish(audio: PcmAudio): PcmAudio {
        if (audio.pcmBytes.size < 4) return audio
        val channels = audio.channelCount.coerceIn(1, 2)
        val sampleRate = audio.sampleRate.coerceAtLeast(8000)
        val bytesPerFrame = 2 * channels
        val totalFrames = audio.pcmBytes.size / bytesPerFrame
        if (totalFrames <= 0) return audio

        val totalSamples = totalFrames * channels
        val samples = FloatArray(totalSamples)
        val inBuf = ByteBuffer.wrap(audio.pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalSamples) {
            samples[i] = inBuf.getShort(i * 2).toFloat() / 32768f
        }

        // 1. Dead-air silence trim (preserve natural start/end breath margins)
        val (trimmedStartFrame, trimmedEndFrame) = findTrimRange(samples, channels, sampleRate, totalFrames)
        val frameCount = (trimmedEndFrame - trimmedStartFrame).coerceAtLeast(1)
        val trimmed = if (trimmedStartFrame == 0 && frameCount == totalFrames) {
            samples
        } else {
            samples.copyOfRange(trimmedStartFrame * channels, trimmedEndFrame * channels)
        }

        // 2. Gentle 5-7 kHz high-frequency de-harshing shelf (per channel)
        if (sampleRate >= 16000) {
            applyHighShelfPerChannel(trimmed, channels, sampleRate)
        }

        // 3. Active-speech RMS normalization (~ -16 LUFS) + soft tanh peak limiter
        val activeRms = measureActiveSpeechRms(trimmed, channels, sampleRate)
        val gain = if (activeRms > 0.001f) {
            (TARGET_ACTIVE_RMS / activeRms).coerceIn(MIN_GAIN, MAX_GAIN)
        } else {
            1.0f
        }
        for (i in trimmed.indices) {
            val scaled = trimmed[i] * gain
            trimmed[i] = softLimitTanh(scaled)
        }

        // 4. ~15 ms cosine edge fades
        val fadeFrames = ((sampleRate * FADE_MS) / 1000).coerceIn(1, (frameCount / 4).coerceAtLeast(1))
        if (frameCount > fadeFrames * 2) {
            for (f in 0 until fadeFrames) {
                val fadeIn = (0.5 * (1.0 - cos(PI * f / fadeFrames))).toFloat()
                val fadeOut = (0.5 * (1.0 - cos(PI * f / fadeFrames))).toFloat()
                val tailFrame = frameCount - 1 - f
                for (ch in 0 until channels) {
                    trimmed[f * channels + ch] *= fadeIn
                    trimmed[tailFrame * channels + ch] *= fadeOut
                }
            }
        }

        val outBytes = ByteArray(trimmed.size * 2)
        val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in trimmed.indices) {
            val clamped = trimmed[i].coerceIn(-1f, 1f)
            val s = (clamped * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            outBuf.putShort(i * 2, s)
        }

        return PcmAudio(
            pcmBytes = outBytes,
            sampleRate = sampleRate,
            channelCount = channels,
        )
    }

    internal fun findTrimRange(
        samples: FloatArray,
        channels: Int,
        sampleRate: Int,
        totalFrames: Int,
    ): Pair<Int, Int> {
        val minFrames = ((sampleRate * MIN_RETAINED_MS) / 1000).coerceAtMost(totalFrames)
        var firstActive = -1
        var lastActive = -1

        for (f in 0 until totalFrames) {
            var peak = 0f
            val base = f * channels
            for (ch in 0 until channels) {
                val v = abs(samples[base + ch])
                if (v > peak) peak = v
            }
            if (peak >= SILENCE_TRIM_THRESHOLD) {
                if (firstActive < 0) firstActive = f
                lastActive = f
            }
        }

        if (firstActive < 0 || lastActive <= firstActive) {
            return 0 to totalFrames
        }

        val leadPad = (sampleRate * LEAD_PAD_MS) / 1000
        val trailPad = (sampleRate * TRAIL_PAD_MS) / 1000
        var start = (firstActive - leadPad).coerceIn(0, totalFrames - 1)
        var end = (lastActive + 1 + trailPad).coerceIn(start + 1, totalFrames)

        if (end - start < minFrames) {
            val deficit = minFrames - (end - start)
            val addEnd = minOf(deficit, totalFrames - end)
            end += addEnd
            val remaining = deficit - addEnd
            start = (start - remaining).coerceAtLeast(0)
        }
        return start to end
    }

    private fun applyHighShelfPerChannel(
        samples: FloatArray,
        channels: Int,
        sampleRate: Int,
    ) {
        val fc = DEHARSH_FREQ_HZ.coerceAtMost(sampleRate * 0.42)
        val a = 10.0.pow(DEHARSH_GAIN_DB / 40.0)
        val w0 = 2.0 * PI * fc / sampleRate.toDouble()
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / DEHARSH_SLOPE - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
        val b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
        val b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
        val a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
        val a2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha

        val nb0 = b0 / a0
        val nb1 = b1 / a0
        val nb2 = b2 / a0
        val na1 = a1 / a0
        val na2 = a2 / a0

        val frames = samples.size / channels
        for (ch in 0 until channels) {
            var x1 = 0.0
            var x2 = 0.0
            var y1 = 0.0
            var y2 = 0.0
            for (f in 0 until frames) {
                val idx = f * channels + ch
                val x0 = samples[idx].toDouble()
                val y0 = nb0 * x0 + nb1 * x1 + nb2 * x2 - na1 * y1 - na2 * y2
                x2 = x1
                x1 = x0
                y2 = y1
                y1 = y0
                samples[idx] = y0.toFloat()
            }
        }
    }

    private fun measureActiveSpeechRms(
        samples: FloatArray,
        channels: Int,
        sampleRate: Int,
    ): Float {
        val windowFrames = ((sampleRate * 20) / 1000).coerceAtLeast(1)
        val totalFrames = samples.size / channels
        var activeSumSq = 0.0
        var activeCount = 0

        var startFrame = 0
        while (startFrame < totalFrames) {
            val endFrame = minOf(startFrame + windowFrames, totalFrames)
            var sumSq = 0.0
            var count = 0
            for (f in startFrame until endFrame) {
                val base = f * channels
                for (ch in 0 until channels) {
                    val v = samples[base + ch].toDouble()
                    sumSq += v * v
                    count++
                }
            }
            if (count > 0) {
                val winRms = sqrt(sumSq / count)
                if (winRms >= ACTIVE_SPEECH_FLOOR) {
                    activeSumSq += sumSq
                    activeCount += count
                }
            }
            startFrame = endFrame
        }

        if (activeCount == 0) {
            var allSq = 0.0
            for (s in samples) allSq += s.toDouble() * s.toDouble()
            return if (samples.isNotEmpty()) sqrt(allSq / samples.size).toFloat() else 0f
        }
        return sqrt(activeSumSq / activeCount).toFloat()
    }

    internal fun softLimitTanh(x: Float): Float {
        val ax = abs(x)
        if (ax <= LIMITER_KNEE) return x
        val compressed = LIMITER_KNEE + LIMITER_HEADROOM * tanh(((ax - LIMITER_KNEE) / LIMITER_HEADROOM).toDouble()).toFloat()
        return if (x >= 0f) compressed else -compressed
    }

    fun ensurePolished(
        audio: PcmAudio,
        polishVersion: Int,
        enabled: Boolean,
    ): PcmAudio {
        if (!enabled) {
            return applyEdgeFades(audio, fadeMs = FADE_MS)
        }
        if (polishVersion < POLISH_VERSION) {
            return polish(audio)
        }
        return applyEdgeFades(audio, fadeMs = FADE_MS)
    }

    fun ensurePolished(audio: PcmAudio, alreadyPolished: Boolean): PcmAudio {
        val version = if (alreadyPolished) 1 else 0
        return ensurePolished(audio = audio, polishVersion = version, enabled = true)
    }

    /**
     * Applies ~15ms cosine fade-in and fade-out ramps on an arbitrary 16-bit PCM clip
     * (used for voice preview slicing).
     */
    fun applyEdgeFades(audio: PcmAudio, fadeMs: Int = FADE_MS): PcmAudio {
        val channels = audio.channelCount.coerceIn(1, 2)
        val sampleRate = audio.sampleRate.coerceAtLeast(8000)
        val bytesPerFrame = 2 * channels
        val frameCount = audio.pcmBytes.size / bytesPerFrame
        if (frameCount < 4) return audio

        val fadeFrames = ((sampleRate * fadeMs) / 1000).coerceIn(1, (frameCount / 4).coerceAtLeast(1))
        val out = audio.pcmBytes.copyOf()
        val buf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)
        for (f in 0 until fadeFrames) {
            val fadeGain = (0.5 * (1.0 - cos(PI * f / fadeFrames))).toFloat()
            val tailFrame = frameCount - 1 - f
            for (ch in 0 until channels) {
                val headIdx = (f * channels + ch) * 2
                val tailIdx = (tailFrame * channels + ch) * 2
                buf.putShort(headIdx, (buf.getShort(headIdx) * fadeGain).toInt().toShort())
                buf.putShort(tailIdx, (buf.getShort(tailIdx) * fadeGain).toInt().toShort())
            }
        }
        return audio.copy(pcmBytes = out)
    }
}
