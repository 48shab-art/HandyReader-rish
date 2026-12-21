package com.wxn.reader.util.tts

import android.content.Context
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Aligns Gemini TTS chunk segments to real inter-paragraph silence troughs (~300-800ms) in the
 * decoded PCM waveform, using actual spoken-text weights (accounting for custom pronunciations
 * and Devanagari Hinglish conversion).
 */
object GeminiTimingAligner {

    private const val FRAME_MS = 20
    private const val TROUGH_WINDOW_FRAMES = 18 // 18 * 20ms = 360ms moving window (~300-800ms pause)
    private const val MIN_SEGMENT_MS = 150L

    suspend fun alignBoundaries(
        chunk: SpeakChunk,
        audio: PcmAudio,
        context: Context?,
        devanagariHinglishAudio: Boolean,
        customPronunciationsJson: String,
        geminiApiKeys: List<String>,
    ): List<EdgeBoundary> {
        val segments = chunk.segments
        if (segments.isEmpty()) return emptyList()

        val bytesPerFrame = 2 * audio.channelCount.coerceIn(1, 2)
        val totalFrames = (audio.pcmBytes.size / bytesPerFrame).toLong()
        val safeRate = audio.sampleRate.coerceAtLeast(8000)
        val totalDurationMs = ((totalFrames * 1000L) / safeRate).coerceAtLeast(1L)

        // 1. Compute spoken text weight for each segment (accounting for Devanagari pre-pass & pronunciations)
        val weights = DoubleArray(segments.size)
        for (i in segments.indices) {
            val seg = segments[i]
            val raw = chunk.text.substring(
                seg.charStartInChunk.coerceIn(0, chunk.text.length),
                seg.charEndInChunk.coerceIn(0, chunk.text.length),
            )
            var spoken = TtsTextPreprocessor.applyCustomPronunciations(raw, customPronunciationsJson)
            if (devanagariHinglishAudio && context != null && geminiApiKeys.isNotEmpty()) {
                spoken = TtsTextPreprocessor.convertHinglishToDevanagariCached(
                    context = context,
                    text = spoken,
                    apiKeys = geminiApiKeys,
                    writeLog = false,
                )
            }
            weights[i] = computeSpokenWeight(spoken)
        }
        val totalWeight = weights.sum().coerceAtLeast(1.0)

        // 2. Group segments into paragraph blocks
        data class ParaGroup(
            val paragraphIndex: Int,
            val firstSegIdx: Int,
            val lastSegIdx: Int,
            val weightSum: Double,
        )

        val paraGroups = ArrayList<ParaGroup>()
        var gStart = 0
        while (gStart < segments.size) {
            val pIdx = segments[gStart].paragraphIndex
            var gEnd = gStart
            var wSum = weights[gStart]
            while (gEnd + 1 < segments.size && segments[gEnd + 1].paragraphIndex == pIdx) {
                gEnd++
                wSum += weights[gEnd]
            }
            paraGroups.add(ParaGroup(pIdx, gStart, gEnd, wSum))
            gStart = gEnd + 1
        }

        // 3. Build 20ms RMS energy envelope from PCM bytes
        val rmsEnvelope = computeRmsEnvelope(audio.pcmBytes, safeRate, audio.channelCount.coerceIn(1, 2))

        // 4. Snap each inter-paragraph boundary to the deepest real silence trough near expected split
        val paraStartsMs = LongArray(paraGroups.size)
        paraStartsMs[0] = 0L
        var cumulativeWeight = 0.0
        for (p in 0 until paraGroups.lastIndex) {
            cumulativeWeight += paraGroups[p].weightSum
            val expectedMs = ((totalDurationMs * cumulativeWeight) / totalWeight).toLong()
            val expectedParaDurMs = ((totalDurationMs * paraGroups[p].weightSum) / totalWeight).toLong()
            val nextParaDurMs = ((totalDurationMs * paraGroups[p + 1].weightSum) / totalWeight).toLong()
            val searchRadiusMs = maxOf(
                2500L,
                (minOf(expectedParaDurMs, nextParaDurMs) * 0.40).toLong(),
            ).coerceAtMost(8000L)

            val minAllowedMs = paraStartsMs[p] + MIN_SEGMENT_MS
            val remainingParas = paraGroups.lastIndex - p
            val maxAllowedMs = (totalDurationMs - remainingParas * MIN_SEGMENT_MS).coerceAtLeast(minAllowedMs)

            val snapped = snapToSilenceTrough(
                rmsEnvelope = rmsEnvelope,
                expectedMs = expectedMs,
                searchRadiusMs = searchRadiusMs,
                minMs = minAllowedMs,
                maxMs = maxAllowedMs,
            )
            paraStartsMs[p + 1] = snapped
        }

        // 5. Distribute intra-paragraph segments proportionally within each snapped paragraph window
        val boundaries = ArrayList<EdgeBoundary>(segments.size)
        for (p in paraGroups.indices) {
            val group = paraGroups[p]
            val pStartMs = paraStartsMs[p]
            val pEndMs = if (p < paraGroups.lastIndex) paraStartsMs[p + 1] else totalDurationMs
            val pDurMs = (pEndMs - pStartMs).coerceAtLeast(1L)
            val pWeight = group.weightSum.coerceAtLeast(1.0)

            var runningWeight = 0.0
            for (s in group.firstSegIdx..group.lastSegIdx) {
                val segStart = pStartMs + ((pDurMs * runningWeight) / pWeight).toLong()
                runningWeight += weights[s]
                val segEnd = if (s == group.lastSegIdx) {
                    pEndMs
                } else {
                    (pStartMs + ((pDurMs * runningWeight) / pWeight).toLong()).coerceIn(segStart, pEndMs)
                }
                val raw = chunk.text.substring(
                    segments[s].charStartInChunk.coerceIn(0, chunk.text.length),
                    segments[s].charEndInChunk.coerceIn(0, chunk.text.length),
                )
                boundaries.add(
                    EdgeBoundary(
                        offsetMs = segStart.coerceIn(0L, totalDurationMs),
                        durationMs = (segEnd - segStart).coerceAtLeast(0L),
                        text = raw,
                        isWord = false,
                    )
                )
            }
        }
        return boundaries
    }

    private fun computeSpokenWeight(text: String): Double {
        if (text.isBlank()) return 1.0
        var weight = 0.0
        for (ch in text) {
            when {
                ch.isWhitespace() -> weight += 0.15
                ch == '.' || ch == '!' || ch == '?' || ch == '।' -> weight += 3.5
                ch == ',' || ch == ';' || ch == ':' || ch == '—' -> weight += 1.8
                else -> weight += 1.0
            }
        }
        return weight.coerceAtLeast(1.0)
    }

    private fun computeRmsEnvelope(
        pcmBytes: ByteArray,
        sampleRate: Int,
        channels: Int,
    ): FloatArray {
        val bytesPerFrame = 2 * channels
        val framesPerWindow = ((sampleRate * FRAME_MS) / 1000).coerceAtLeast(1)
        val bytesPerWindow = framesPerWindow * bytesPerFrame
        val windowCount = (pcmBytes.size / bytesPerWindow).coerceAtLeast(1)
        val envelope = FloatArray(windowCount)

        for (w in 0 until windowCount) {
            val startByte = w * bytesPerWindow
            val endByte = (startByte + bytesPerWindow).coerceAtMost(pcmBytes.size - 1)
            var sumSq = 0.0
            var sampleCount = 0
            var b = startByte
            while (b + 1 <= endByte) {
                val lo = pcmBytes[b].toInt() and 0xFF
                val hi = pcmBytes[b + 1].toInt()
                val sample = (hi shl 8) or lo
                val norm = sample / 32768.0
                sumSq += norm * norm
                sampleCount++
                b += bytesPerFrame
            }
            envelope[w] = if (sampleCount > 0) sqrt(sumSq / sampleCount).toFloat() else 0f
        }
        return envelope
    }

    private fun snapToSilenceTrough(
        rmsEnvelope: FloatArray,
        expectedMs: Long,
        searchRadiusMs: Long,
        minMs: Long,
        maxMs: Long,
    ): Long {
        if (rmsEnvelope.size < TROUGH_WINDOW_FRAMES + 2) {
            return expectedMs.coerceIn(minMs, maxMs)
        }
        val halfWin = TROUGH_WINDOW_FRAMES / 2
        val minCenterIdx = ((minMs / FRAME_MS).toInt()).coerceIn(halfWin, rmsEnvelope.size - halfWin - 1)
        val maxCenterIdx = ((maxMs / FRAME_MS).toInt()).coerceIn(minCenterIdx, rmsEnvelope.size - halfWin - 1)

        val searchMinIdx = (((expectedMs - searchRadiusMs) / FRAME_MS).toInt()).coerceIn(minCenterIdx, maxCenterIdx)
        val searchMaxIdx = (((expectedMs + searchRadiusMs) / FRAME_MS).toInt()).coerceIn(searchMinIdx, maxCenterIdx)
        val expectedIdx = (expectedMs / FRAME_MS).toInt().coerceIn(searchMinIdx, searchMaxIdx)
        val radiusFrames = ((searchMaxIdx - searchMinIdx) / 2).coerceAtLeast(1)

        var bestCenterIdx = expectedIdx
        var bestScore = Double.MAX_VALUE

        for (center in searchMinIdx..searchMaxIdx) {
            var sum = 0.0
            for (k in (center - halfWin)..(center + halfWin)) {
                sum += rmsEnvelope[k]
            }
            val meanRms = sum / (halfWin * 2 + 1)
            val distFraction = abs(center - expectedIdx).toDouble() / radiusFrames.toDouble()
            // Prefer the deepest real silence trough, with a mild tie-breaker toward expectedMs
            val score = meanRms * (1.0 + 0.15 * distFraction) + 0.0005 * distFraction
            if (score < bestScore) {
                bestScore = score
                bestCenterIdx = center
            }
        }

        return (bestCenterIdx.toLong() * FRAME_MS.toLong()).coerceIn(minMs, maxMs)
    }
}
