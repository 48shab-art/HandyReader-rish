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
 * 2. Gently tames 3.5-6.5 kHz phone-speaker resonance (peaking EQ + light treble shelf).
 * 3. Matches active-speech RMS loudness (~-18.5 dBFS) with a soft tanh peak limiter (~0.82 ceiling).
 * 4. Applies ~15 ms cosine fade-in / fade-out edge ramps to eliminate boundary clicks.
 */
object GeminiPcmPolish {

    const val POLISH_VERSION = 3

    private const val SILENCE_TRIM_THRESHOLD = 0.0025f // ~ -52 dBFS
    private const val ACTIVE_SPEECH_FLOOR = 0.01f     // ~ -40 dBFS
    private const val TARGET_ACTIVE_RMS = 0.118f      // ~ -18.5 dBFS (clean phone-speaker headroom)
    private const val MIN_GAIN = 0.55f
    private const val MAX_GAIN = 1.10f
    private const val LIMITER_KNEE = 0.68f
    private const val LIMITER_HEADROOM = 0.14f        // asymptotic ceiling ~0.82 (-1.7 dBFS)
    private const val DEHARSH_FREQ_HZ = 6200.0
    private const val DEHARSH_GAIN_DB = -1.8
    private const val DEHARSH_SLOPE = 0.90
    private const val SPEAKER_RESONANCE_FREQ_HZ = 4600.0
    private const val SPEAKER_RESONANCE_GAIN_DB = -2.0
    private const val SPEAKER_RESONANCE_Q = 1.10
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

        // 2. Gently tame harsh 3.5-6.5 kHz phone-speaker resonance + light treble shelf (per channel)
        if (sampleRate >= 16000) {
            applyPeakingEqPerChannel(
                samples = trimmed,
                channels = channels,
                sampleRate = sampleRate,
                freqHz = SPEAKER_RESONANCE_FREQ_HZ,
                gainDb = SPEAKER_RESONANCE_GAIN_DB,
                q = SPEAKER_RESONANCE_Q,
            )
            applyHighShelfPerChannel(trimmed, channels, sampleRate)
        }

        // 3. Active-speech RMS normalization (~ -18.5 dBFS) + soft tanh peak limiter (~0.82 ceiling)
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

    /**
     * Gentle peaking EQ biquad filter (Audio EQ Cookbook) to soften harsh 3.5-6.5 kHz
     * phone-speaker resonance while keeping speech intelligible and crisp.
     */
    private fun applyPeakingEqPerChannel(
        samples: FloatArray,
        channels: Int,
        sampleRate: Int,
        freqHz: Double,
        gainDb: Double,
        q: Double,
    ) {
        val fc = freqHz.coerceAtMost(sampleRate * 0.42)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * fc / sampleRate.toDouble()
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.1))

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW0
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW0
        val a2 = 1.0 - alpha / a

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

    private fun repolishFromV2(audio: PcmAudio): PcmAudio {
        if (audio.pcmBytes.size < 4) return audio
        val channels = audio.channelCount.coerceIn(1, 2)
        val sampleRate = audio.sampleRate.coerceAtLeast(8000)
        val bytesPerFrame = 2 * channels
        val frameCount = audio.pcmBytes.size / bytesPerFrame
        if (frameCount <= 0) return audio

        val totalSamples = frameCount * channels
        val samples = FloatArray(totalSamples)
        val inBuf = ByteBuffer.wrap(audio.pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalSamples) {
            samples[i] = inBuf.getShort(i * 2).toFloat() / 32768f
        }

        // Cached v2 chunks already received the 6 kHz shelf; apply only the gentle
        // speaker-resonance peaking dip and re-normalize to v3 headroom without muffling.
        if (sampleRate >= 16000) {
            applyPeakingEqPerChannel(
                samples = samples,
                channels = channels,
                sampleRate = sampleRate,
                freqHz = SPEAKER_RESONANCE_FREQ_HZ,
                gainDb = -1.5,
                q = 1.15,
            )
        }

        val activeRms = measureActiveSpeechRms(samples, channels, sampleRate)
        val gain = if (activeRms > 0.001f) {
            (TARGET_ACTIVE_RMS / activeRms).coerceIn(MIN_GAIN, MAX_GAIN)
        } else {
            1.0f
        }
        for (i in samples.indices) {
            samples[i] = softLimitTanh(samples[i] * gain)
        }

        val fadeFrames = ((sampleRate * FADE_MS) / 1000).coerceIn(1, (frameCount / 4).coerceAtLeast(1))
        if (frameCount > fadeFrames * 2) {
            for (f in 0 until fadeFrames) {
                val fadeGain = (0.5 * (1.0 - cos(PI * f / fadeFrames))).toFloat()
                val tailFrame = frameCount - 1 - f
                for (ch in 0 until channels) {
                    samples[f * channels + ch] *= fadeGain
                    samples[tailFrame * channels + ch] *= fadeGain
                }
            }
        }

        val outBytes = ByteArray(samples.size * 2)
        val outBuf = ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in samples.indices) {
            val s = (samples[i].coerceIn(-1f, 1f) * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            outBuf.putShort(i * 2, s)
        }
        return PcmAudio(pcmBytes = outBytes, sampleRate = sampleRate, channelCount = channels)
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
        return when {
            polishVersion >= POLISH_VERSION -> applyEdgeFades(audio, fadeMs = FADE_MS)
            polishVersion == 2 -> repolishFromV2(audio)
            else -> polish(audio)
        }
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

    /**
     * Fast on-device waveform pause detector for decoded 16-bit PCM (e.g. Gemini 24 kHz).
     * Returns sorted midpoint timestamps (ms) of real spoken silence gaps >= [minSilenceMs]
     * so sentence highlight boundaries snap to audible pauses instead of raw char ratios.
     */
    fun detectPauseBoundariesMs(
        audio: PcmAudio,
        minSilenceMs: Int = 180,
        silenceThreshold: Float = 0.008f,
    ): List<Long> {
        val channels = audio.channelCount.coerceIn(1, 2)
        val sampleRate = audio.sampleRate.coerceAtLeast(8000)
        val bytesPerFrame = 2 * channels
        val totalFrames = audio.pcmBytes.size / bytesPerFrame
        if (totalFrames <= 0) return emptyList()

        val windowFrames = ((sampleRate * 15) / 1000).coerceAtLeast(1) // 15 ms RMS window
        val minSilentWindows = ((minSilenceMs + 14) / 15).coerceAtLeast(2)
        val buf = ByteBuffer.wrap(audio.pcmBytes).order(ByteOrder.LITTLE_ENDIAN)

        val pauses = ArrayList<Long>()
        var silentRunStartWin = -1
        var silentRunCount = 0
        var sawSpeech = false
        val totalWindows = (totalFrames + windowFrames - 1) / windowFrames

        for (w in 0 until totalWindows) {
            val startFrame = w * windowFrames
            val endFrame = minOf(startFrame + windowFrames, totalFrames)
            var sumSq = 0.0
            var count = 0
            for (f in startFrame until endFrame) {
                val base = f * channels
                for (ch in 0 until channels) {
                    val v = buf.getShort((base + ch) * 2).toDouble() / 32768.0
                    sumSq += v * v
                    count++
                }
            }
            val rms = if (count > 0) sqrt(sumSq / count).toFloat() else 0f
            if (rms >= silenceThreshold) {
                if (sawSpeech && silentRunCount >= minSilentWindows) {
                    val gapStartMs = (silentRunStartWin.toLong() * windowFrames * 1000L) / sampleRate
                    val gapEndMs = (startFrame.toLong() * 1000L) / sampleRate
                    pauses.add((gapStartMs + gapEndMs) / 2L)
                }
                sawSpeech = true
                silentRunStartWin = -1
                silentRunCount = 0
            } else if (sawSpeech) {
                if (silentRunStartWin < 0) silentRunStartWin = w
                silentRunCount++
            }
        }
        return pauses
    }

    /**
     * Snaps estimated segment boundaries to the closest real silence gap within [maxSnapWindowMs],
     * preserving strictly monotonic start/end ordering.
     */
    fun snapTimingsToPauses(
        timings: List<SegmentTiming>,
        pausesMs: List<Long>,
        maxSnapWindowMs: Long = 1200L,
    ): List<SegmentTiming> {
        if (timings.size <= 1 || pausesMs.isEmpty()) return timings
        val mutable = timings.toMutableList()
        var lastUsedPauseIdx = -1
        for (i in 0 until mutable.lastIndex) {
            val current = mutable[i]
            val next = mutable[i + 1]
            val estBoundary = current.endMs
            val minAllowed = current.startMs + 150L
            val maxAllowed = next.endMs - 150L
            if (maxAllowed <= minAllowed) continue

            var bestIdx = -1
            var bestDist = maxSnapWindowMs + 1L
            for (pIdx in (lastUsedPauseIdx + 1) until pausesMs.size) {
                val p = pausesMs[pIdx]
                if (p < minAllowed) continue
                if (p > estBoundary + maxSnapWindowMs || p > maxAllowed) break
                val dist = abs(p - estBoundary)
                if (dist < bestDist) {
                    bestDist = dist
                    bestIdx = pIdx
                }
            }
            if (bestIdx >= 0) {
                val snapped = pausesMs[bestIdx].coerceIn(minAllowed, maxAllowed)
                mutable[i] = current.copy(endMs = snapped)
                mutable[i + 1] = next.copy(startMs = snapped)
                lastUsedPauseIdx = bestIdx
            }
        }
        return mutable
    }

    /**
     * Lightweight local CPU scan (~1-2 ms, zero API quota) for brief internal breath/clause
     * troughs (~90-420 ms) strictly inside a single sentence segment [segStartMs..segEndMs].
     * Returned timestamps are relative to [segStartMs].
     */
    fun detectInternalPauseAnchorsMs(
        audio: PcmAudio,
        segStartMs: Long,
        segEndMs: Long,
        minSilenceMs: Int = 90,
        maxSilenceMs: Int = 420,
        silenceThreshold: Float = 0.011f,
    ): List<Long> {
        val segDurationMs = segEndMs - segStartMs
        if (segDurationMs < 1400L || audio.pcmBytes.size < 4) return emptyList()
        val channels = audio.channelCount.coerceIn(1, 2)
        val sampleRate = audio.sampleRate.coerceAtLeast(8000)
        val bytesPerFrame = 2 * channels
        val totalFrames = audio.pcmBytes.size / bytesPerFrame
        if (totalFrames <= 0) return emptyList()

        val innerStartMs = (segStartMs + 160L).coerceAtLeast(0L)
        val innerEndMs = (segEndMs - 160L).coerceAtLeast(innerStartMs)
        val startFrameBound = ((innerStartMs * sampleRate) / 1000L).toInt().coerceIn(0, totalFrames)
        val endFrameBound = ((innerEndMs * sampleRate) / 1000L).toInt().coerceIn(startFrameBound, totalFrames)
        if (endFrameBound - startFrameBound <= 0) return emptyList()

        val windowFrames = ((sampleRate * 15) / 1000).coerceAtLeast(1) // 15 ms RMS window
        val minSilentWindows = ((minSilenceMs + 14) / 15).coerceAtLeast(4)
        val maxSilentWindows = ((maxSilenceMs + 14) / 15).coerceAtLeast(minSilentWindows)
        val buf = ByteBuffer.wrap(audio.pcmBytes).order(ByteOrder.LITTLE_ENDIAN)

        val pauses = ArrayList<Long>(6)
        var silentStartFrame = -1
        var silentWindows = 0
        var sawSpeech = false
        var frame = startFrameBound

        while (frame < endFrameBound) {
            val winEnd = minOf(frame + windowFrames, endFrameBound)
            var sumSq = 0.0
            var count = 0
            for (f in frame until winEnd) {
                val base = f * channels
                for (ch in 0 until channels) {
                    val v = buf.getShort((base + ch) * 2).toDouble() / 32768.0
                    sumSq += v * v
                    count++
                }
            }
            val rms = if (count > 0) sqrt(sumSq / count).toFloat() else 0f
            if (rms >= silenceThreshold) {
                if (sawSpeech && silentWindows in minSilentWindows..maxSilentWindows && silentStartFrame >= 0) {
                    val midFrame = (silentStartFrame + frame) / 2L
                    val absMs = (midFrame * 1000L) / sampleRate
                    val relMs = (absMs - segStartMs).coerceIn(120L, segDurationMs - 120L)
                    pauses.add(relMs)
                }
                sawSpeech = true
                silentStartFrame = -1
                silentWindows = 0
            } else if (sawSpeech) {
                if (silentStartFrame < 0) silentStartFrame = frame
                silentWindows++
            }
            frame = winEnd
        }
        return pauses
    }

    /**
     * Builds monotonic piecewise-linear anchor pairs (audioFrac -> textFrac) aligning internal
     * clause punctuation in long sentences (>12 words) to real local PCM breath troughs.
     */
    fun buildClausePauseWarp(
        segmentText: String,
        segDurationMs: Long,
        internalPauseRelMs: List<Long>,
        maxSnapFraction: Float = 0.18f,
    ): List<Pair<Float, Float>> {
        if (segDurationMs < 1400L || internalPauseRelMs.isEmpty()) return emptyList()
        val trimmed = segmentText.trim()
        if (trimmed.isEmpty()) return emptyList()
        val words = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size <= 12) return emptyList()

        // Compute weighted cumulative progress after each word + punctuation pause weight
        val cumulativeWeights = FloatArray(words.size)
        var totalWeight = 0f
        val candidateBreakFracs = ArrayList<Float>(6)
        for (i in words.indices) {
            val w = words[i]
            val lastChar = w.lastOrNull()
            val wordWeight = w.length.coerceAtLeast(1).toFloat()
            val isClauseBreak = i < words.lastIndex && (
                lastChar == ',' || lastChar == ';' || lastChar == ':' ||
                    lastChar == '—' || lastChar == '–' || lastChar == '।'
                )
            val pauseWeight = when {
                isClauseBreak && (lastChar == ';' || lastChar == ':' || lastChar == '—') -> 3.0f
                isClauseBreak -> 2.0f
                else -> 0.5f
            }
            totalWeight += wordWeight + pauseWeight
            cumulativeWeights[i] = totalWeight
            if (isClauseBreak) {
                candidateBreakFracs.add(i.toFloat()) // store word index temporarily
            }
        }
        if (totalWeight <= 0f || candidateBreakFracs.isEmpty()) return emptyList()

        val textFracs = candidateBreakFracs
            .map { idx -> (cumulativeWeights[idx.toInt()] / totalWeight).coerceIn(0.08f, 0.92f) }
        val anchors = ArrayList<Pair<Float, Float>>(textFracs.size)
        var lastAudioFrac = 0.04f
        var lastTextFrac = 0.04f
        var lastPauseIdx = -1

        for (tFrac in textFracs) {
            if (tFrac <= lastTextFrac + 0.06f || tFrac >= 0.94f) continue
            var bestIdx = -1
            var bestDist = maxSnapFraction + 0.001f
            for (pIdx in (lastPauseIdx + 1) until internalPauseRelMs.size) {
                val aFrac = (internalPauseRelMs[pIdx].toFloat() / segDurationMs.toFloat()).coerceIn(0.05f, 0.95f)
                if (aFrac <= lastAudioFrac + 0.06f) continue
                if (aFrac > tFrac + maxSnapFraction) break
                val dist = abs(aFrac - tFrac)
                if (dist < bestDist) {
                    bestDist = dist
                    bestIdx = pIdx
                }
            }
            if (bestIdx >= 0) {
                val aFrac = (internalPauseRelMs[bestIdx].toFloat() / segDurationMs.toFloat()).coerceIn(0.05f, 0.95f)
                anchors.add(aFrac to tFrac)
                lastAudioFrac = aFrac
                lastTextFrac = tFrac
                lastPauseIdx = bestIdx
            }
        }
        return anchors
    }

    /**
     * Maps raw playback position [rawPosMs] inside a sentence of length [durationMs] through
     * monotonic (audioFrac -> textFrac) clause-pause anchors.
     */
    fun applyClausePauseWarp(
        rawPosMs: Long,
        durationMs: Long,
        anchors: List<Pair<Float, Float>>,
    ): Long {
        if (durationMs <= 0L) return 0L
        val clamped = rawPosMs.coerceIn(0L, durationMs)
        if (anchors.isEmpty()) return clamped
        val audioFrac = clamped.toFloat() / durationMs.toFloat()
        var prevA = 0f
        var prevT = 0f
        for ((a, t) in anchors) {
            if (audioFrac <= a) {
                val span = (a - prevA).coerceAtLeast(0.0001f)
                val local = ((audioFrac - prevA) / span).coerceIn(0f, 1f)
                val warpedFrac = prevT + local * (t - prevT)
                return (warpedFrac * durationMs).toLong().coerceIn(0L, durationMs)
            }
            prevA = a
            prevT = t
        }
        val tailSpan = (1f - prevA).coerceAtLeast(0.0001f)
        val local = ((audioFrac - prevA) / tailSpan).coerceIn(0f, 1f)
        val warpedFrac = prevT + local * (1f - prevT)
        return (warpedFrac * durationMs).toLong().coerceIn(0L, durationMs)
    }
}
