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
    private const val TROUGH_WINDOW_FRAMES = 14 // 14 * 20ms = 280ms moving window (>250ms silence trough)
    private const val MIN_SEGMENT_MS = 180L
    private const val SHORT_BEAT_MIN_MS = 650L

    private const val PAUSE_PARAGRAPH_MS = 450L
    private const val PAUSE_SENTENCE_MS = 300L
    private const val PAUSE_CLAUSE_DIALOGUE_MS = 150L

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

        // 1. Compute pause-weighted spoken weight and inter-segment pause gap for each 2-3 line sub-block
        val spokenTexts = Array<String>(segments.size) { "" }
        val weights = DoubleArray(segments.size)
        val interSegPauseMs = LongArray(segments.size)
        for (i in segments.indices) {
            val seg = segments[i]
            val raw = chunk.text.substring(
                seg.charStartInChunk.coerceIn(0, chunk.text.length),
                seg.charEndInChunk.coerceIn(0, chunk.text.length),
            )
            spokenTexts[i] = raw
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
            interSegPauseMs[i] = if (i < segments.lastIndex) {
                classifyInterSegmentPauseMs(
                    currentText = raw,
                    sameParagraph = segments[i + 1].paragraphIndex == seg.paragraphIndex,
                )
            } else {
                0L
            }
        }

        // 2. Compute pause-weighted expected durations with >= 650ms floor for short 1-2 line beats
        val expectedSegDurMs = computePauseWeightedDurations(
            weights = weights,
            interSegPauseMs = interSegPauseMs,
            totalDurationMs = totalDurationMs,
        )

        // Group segments into paragraph blocks using pause-weighted expected durations
        data class ParaGroup(
            val paragraphIndex: Int,
            val firstSegIdx: Int,
            val lastSegIdx: Int,
            val expectedDurationMs: Long,
        )

        val paraGroups = ArrayList<ParaGroup>()
        var gStart = 0
        while (gStart < segments.size) {
            val pIdx = segments[gStart].paragraphIndex
            var gEnd = gStart
            var pDurSum = expectedSegDurMs[gStart] + interSegPauseMs[gStart]
            while (gEnd + 1 < segments.size && segments[gEnd + 1].paragraphIndex == pIdx) {
                gEnd++
                pDurSum += expectedSegDurMs[gEnd] + interSegPauseMs[gEnd]
            }
            paraGroups.add(ParaGroup(pIdx, gStart, gEnd, pDurSum.coerceAtLeast(MIN_SEGMENT_MS)))
            gStart = gEnd + 1
        }

        // 3. Build 20ms RMS energy envelope from PCM bytes
        val rmsEnvelope = computeRmsEnvelope(audio.pcmBytes, safeRate, audio.channelCount.coerceIn(1, 2))

        // 4. Snap each inter-paragraph boundary to the deepest >250ms silence trough near its pause-weighted expected time
        val paraStartsMs = LongArray(paraGroups.size)
        paraStartsMs[0] = 0L
        val expectedTotalParaMs = paraGroups.sumOf { it.expectedDurationMs }.coerceAtLeast(1L)
        var cumulativeParaExpectedMs = 0L
        for (p in 0 until paraGroups.lastIndex) {
            cumulativeParaExpectedMs += paraGroups[p].expectedDurationMs
            val expectedMs = ((totalDurationMs * cumulativeParaExpectedMs) / expectedTotalParaMs)
                .coerceIn(0L, totalDurationMs)
            val expectedParaDurMs = paraGroups[p].expectedDurationMs
            val nextParaDurMs = paraGroups[p + 1].expectedDurationMs
            val searchRadiusMs = maxOf(
                2200L,
                (minOf(expectedParaDurMs, nextParaDurMs) * 0.40).toLong(),
            ).coerceAtMost(7500L)

            val minAllowedMs = paraStartsMs[p] + minSegmentFloorForGroup(paraGroups[p].lastSegIdx - paraGroups[p].firstSegIdx + 1, totalDurationMs, segments.size)
            val remainingMinMs = ((segments.size - 1 - paraGroups[p].lastSegIdx).coerceAtLeast(0)) *
                effectiveBeatFloor(totalDurationMs, segments.size)
            val maxAllowedMs = (totalDurationMs - remainingMinMs).coerceAtLeast(minAllowedMs)

            paraStartsMs[p + 1] = snapToSilenceTrough(
                rmsEnvelope = rmsEnvelope,
                expectedMs = expectedMs,
                searchRadiusMs = searchRadiusMs,
                minMs = minAllowedMs,
                maxMs = maxAllowedMs,
            )
        }

        // 5. Within each paragraph window, use pause-weighted sub-block timestamps + >250ms silence trough snapping
        val boundaries = ArrayList<EdgeBoundary>(segments.size)
        for (p in paraGroups.indices) {
            val group = paraGroups[p]
            val pStartMs = paraStartsMs[p]
            val pEndMs = if (p < paraGroups.lastIndex) paraStartsMs[p + 1] else totalDurationMs
            val pDurMs = (pEndMs - pStartMs).coerceAtLeast(1L)
            val subCount = group.lastSegIdx - group.firstSegIdx + 1

            val subStartsMs = LongArray(subCount)
            subStartsMs[0] = pStartMs
            if (subCount > 1) {
                var groupExpectedSum = 0L
                for (s in group.firstSegIdx..group.lastSegIdx) {
                    val trailingPause = if (s < group.lastSegIdx) interSegPauseMs[s] else 0L
                    groupExpectedSum += expectedSegDurMs[s] + trailingPause
                }
                groupExpectedSum = groupExpectedSum.coerceAtLeast(1L)
                val beatFloor = effectiveBeatFloor(pDurMs, subCount)
                var runningSubExpected = 0L
                for (localIdx in 0 until subCount - 1) {
                    val segIdx = group.firstSegIdx + localIdx
                    val prevSegExpected = expectedSegDurMs[segIdx] + interSegPauseMs[segIdx]
                    val nextSegExpected = expectedSegDurMs[segIdx + 1]
                    runningSubExpected += prevSegExpected
                    val expectedBoundaryMs = pStartMs + ((pDurMs * runningSubExpected) / groupExpectedSum)
                    val searchRadiusMs = maxOf(
                        650L,
                        (minOf(prevSegExpected, nextSegExpected) * 0.35).toLong(),
                    ).coerceAtMost(1800L)
                    val minAllowedMs = subStartsMs[localIdx] + beatFloor
                    val remainingSubs = (subCount - 1) - localIdx
                    val maxAllowedMs = (pEndMs - remainingSubs * beatFloor).coerceAtLeast(minAllowedMs)
                    subStartsMs[localIdx + 1] = snapToSilenceTrough(
                        rmsEnvelope = rmsEnvelope,
                        expectedMs = expectedBoundaryMs,
                        searchRadiusMs = searchRadiusMs,
                        minMs = minAllowedMs,
                        maxMs = maxAllowedMs,
                    )
                }
            }

            for (localIdx in 0 until subCount) {
                val segIdx = group.firstSegIdx + localIdx
                val segStart = subStartsMs[localIdx].coerceIn(pStartMs, pEndMs)
                val segEnd = if (localIdx == subCount - 1) {
                    pEndMs
                } else {
                    subStartsMs[localIdx + 1].coerceIn(segStart, pEndMs)
                }
                boundaries.add(
                    EdgeBoundary(
                        offsetMs = segStart.coerceIn(0L, totalDurationMs),
                        durationMs = (segEnd - segStart).coerceAtLeast(0L),
                        text = spokenTexts[segIdx],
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
                ch == '.' || ch == '!' || ch == '?' || ch == '।' || ch == '॥' -> weight += 4.5
                ch == ',' || ch == ';' || ch == ':' || ch == '—' || ch == '–' || ch == '"' || ch == '”' -> weight += 2.2
                else -> weight += 1.0
            }
        }
        return weight.coerceAtLeast(1.0)
    }

    private fun classifyInterSegmentPauseMs(currentText: String, sameParagraph: Boolean): Long {
        if (!sameParagraph) return PAUSE_PARAGRAPH_MS
        val trimmed = currentText.trimEnd()
        if (trimmed.isEmpty()) return PAUSE_CLAUSE_DIALOGUE_MS
        val tailChar = trimmed.last()
        val effectiveChar = if ((tailChar == '"' || tailChar == '”' || tailChar == '\'' || tailChar == '’') && trimmed.length >= 2) {
            trimmed[trimmed.length - 2]
        } else {
            tailChar
        }
        return when (effectiveChar) {
            '.', '!', '?', '।', '॥' -> PAUSE_SENTENCE_MS
            else -> PAUSE_CLAUSE_DIALOGUE_MS
        }
    }

    private fun computePauseWeightedDurations(
        weights: DoubleArray,
        interSegPauseMs: LongArray,
        totalDurationMs: Long,
    ): LongArray {
        val n = weights.size
        val result = LongArray(n)
        if (n == 0) return result

        val totalRawPauseMs = interSegPauseMs.sum().coerceAtLeast(0L)
        val pauseScale = if (totalRawPauseMs > 0L && totalRawPauseMs > (totalDurationMs * 0.45)) {
            (totalDurationMs * 0.45) / totalRawPauseMs.toDouble()
        } else {
            1.0
        }
        val scaledPauses = LongArray(n) { (interSegPauseMs[it] * pauseScale).toLong() }
        val speechBudgetMs = (totalDurationMs - scaledPauses.sum()).coerceAtLeast(n * MIN_SEGMENT_MS)
        val totalWeight = weights.sum().coerceAtLeast(1.0)
        val floorMs = effectiveBeatFloor(speechBudgetMs, n)

        val locked = BooleanArray(n)
        var lockedSum = 0L
        var unlockedWeight = 0.0
        for (i in 0 until n) {
            val rawMs = ((speechBudgetMs * weights[i]) / totalWeight).toLong()
            if (rawMs < floorMs) {
                result[i] = floorMs
                locked[i] = true
                lockedSum += floorMs
            } else {
                unlockedWeight += weights[i]
            }
        }

        val remainingBudget = (speechBudgetMs - lockedSum).coerceAtLeast(0L)
        for (i in 0 until n) {
            if (!locked[i]) {
                result[i] = if (unlockedWeight > 0.0) {
                    ((remainingBudget * weights[i]) / unlockedWeight).toLong().coerceAtLeast(floorMs)
                } else {
                    floorMs
                }
            }
        }
        return result
    }

    private fun effectiveBeatFloor(totalMs: Long, count: Int): Long {
        if (count <= 0) return SHORT_BEAT_MIN_MS
        val maxFeasible = (totalMs / count).coerceAtLeast(1L)
        return minOf(SHORT_BEAT_MIN_MS, maxFeasible).coerceAtLeast(minOf(MIN_SEGMENT_MS, maxFeasible))
    }

    private fun minSegmentFloorForGroup(subCount: Int, totalDurationMs: Long, totalSegs: Int): Long {
        return subCount * effectiveBeatFloor(totalDurationMs, totalSegs)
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
