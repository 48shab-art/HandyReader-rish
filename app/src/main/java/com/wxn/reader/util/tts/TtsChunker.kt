package com.wxn.reader.util.tts

import com.wxn.base.bean.Locator
import com.wxn.base.bean.SpeakSentence
import java.security.MessageDigest

data class ChunkSegment(
    val sentenceIndex: Int,
    val paragraphIndex: Int,
    val locator: Locator,
    val charStartInChunk: Int,
    val charEndInChunk: Int,
)

data class SpeakChunk(
    val chunkIndex: Int,
    val firstSentenceIndex: Int,
    val lastSentenceIndex: Int,
    val firstParagraphIndex: Int,
    val lastParagraphIndex: Int,
    val text: String,
    val locator: Locator,
    val segments: List<ChunkSegment>,
    val isProbeChunk: Boolean = false,
) {
    val contentHash: String by lazy {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$firstParagraphIndex:$lastParagraphIndex:$text".toByteArray(Charsets.UTF_8))
        digest.take(8).joinToString("") { "%02x".format(it) }
    }
}

data class SegmentTiming(
    val sentenceIndex: Int,
    val paragraphIndex: Int,
    val locator: Locator,
    val startMs: Long,
    val endMs: Long,
)

/**
 * Deterministic paragraph-batching chunker shared by streaming playback and offline chapter
 * downloading:
 * - Edge TTS: ~1,200-1,800 char chunks (~1.5-2 min).
 * - Gemini Gear 1 Probe: ~75-100 words (~450-650 chars) on uncached fresh play / voice switch / jump.
 * - Gemini Gear 2 Immersion: ~2,800-3,400 chars (~450-550 words) snapped strictly to paragraph breaks.
 */
object TtsChunker {

    const val TARGET_MIN_CHUNK_CHARS = 1200
    const val TARGET_MAX_CHUNK_CHARS = 1800

    const val GEMINI_PROBE_MIN_WORDS = 75
    const val GEMINI_PROBE_MAX_WORDS = 100
    const val GEMINI_TARGET_MIN_CHUNK_CHARS = 2800
    const val GEMINI_TARGET_MAX_CHUNK_CHARS = 3400

    private data class IndexedSentence(
        val index: Int,
        val sentence: SpeakSentence,
        val trimmedText: String,
    )

    private data class ParagraphBlock(
        val chapterIndex: Int,
        val paragraphIndex: Int,
        val items: List<IndexedSentence>,
        val totalCharCount: Int,
    )

    fun buildChunks(
        sentences: List<SpeakSentence>,
        targetMinChars: Int = TARGET_MIN_CHUNK_CHARS,
        targetMaxChars: Int = TARGET_MAX_CHUNK_CHARS,
    ): List<SpeakChunk> {
        return buildParagraphSnappedChunks(
            sentences = sentences,
            targetMinChars = targetMinChars,
            targetMaxChars = targetMaxChars,
            chunkIndexOffset = 0,
            isProbe = false,
        )
    }

    /**
     * Builds Gemini Gear 1 Probe + Gear 2 Immersion chunks around [startSentenceIndex].
     * When [probeAlreadyCached] is true (e.g. offline-downloaded chapter), uses pure Gear 2 chunks
     * so deterministic `seg_XXX.wav` slots align 1:1 with zero re-synthesis.
     */
    fun buildGeminiAdaptiveChunks(
        sentences: List<SpeakSentence>,
        startSentenceIndex: Int,
        probeAlreadyCached: Boolean = false,
    ): Pair<List<SpeakChunk>, Int> {
        if (sentences.isEmpty()) return emptyList<SpeakChunk>() to 0
        if (probeAlreadyCached) {
            val gear2 = buildChunks(
                sentences = sentences,
                targetMinChars = GEMINI_TARGET_MIN_CHUNK_CHARS,
                targetMaxChars = GEMINI_TARGET_MAX_CHUNK_CHARS,
            )
            return gear2 to findChunkForSentence(gear2, startSentenceIndex)
        }

        val clampedStart = startSentenceIndex.coerceIn(0, sentences.lastIndex)
        val startPara = sentences[clampedStart].locator.startParagraphIndex
        val paraStartIdx = sentences.indexOfFirst {
            it.locator.startParagraphIndex == startPara
        }.takeIf { it >= 0 } ?: clampedStart

        // Sentences before the starting paragraph (for backward scrubbing)
        val prefixSentences = if (paraStartIdx > 0) sentences.subList(0, paraStartIdx) else emptyList()
        val prefixChunks = buildParagraphSnappedChunks(
            sentences = prefixSentences,
            targetMinChars = GEMINI_TARGET_MIN_CHUNK_CHARS,
            targetMaxChars = GEMINI_TARGET_MAX_CHUNK_CHARS,
            chunkIndexOffset = 0,
            isProbe = false,
        )

        // Gear 1 Probe: ~75-100 words starting from paraStartIdx (or clampedStart if paragraph is huge)
        val probeAnchorIdx = if (sentences[paraStartIdx].sentence.length > 900) clampedStart else paraStartIdx
        val probeList = ArrayList<IndexedSentence>()
        var wordCount = 0
        var cursor = probeAnchorIdx
        while (cursor < sentences.size) {
            val s = sentences[cursor]
            val trimmed = s.sentence.trim()
            if (trimmed.isNotEmpty()) {
                val words = countWords(trimmed)
                if (probeList.isNotEmpty() && wordCount >= GEMINI_PROBE_MIN_WORDS && wordCount + words > GEMINI_PROBE_MAX_WORDS) {
                    break
                }
                probeList.add(IndexedSentence(cursor, s, trimmed))
                wordCount += words
                if (wordCount >= GEMINI_PROBE_MIN_WORDS) {
                    // Prefer ending cleanly at paragraph break once we hit >=75 words
                    val nextPara = sentences.getOrNull(cursor + 1)?.locator?.startParagraphIndex
                    if (nextPara != s.locator.startParagraphIndex || wordCount >= GEMINI_PROBE_MAX_WORDS) {
                        cursor++
                        break
                    }
                }
            }
            cursor++
        }

        val probeChunk = buildChunkFromIndexed(
            items = probeList,
            chunkIndex = prefixChunks.size,
            isProbeChunk = true,
        )
        val suffixSentences = if (cursor < sentences.size) sentences.subList(cursor, sentences.size) else emptyList()
        val suffixOffset = prefixChunks.size + if (probeChunk != null) 1 else 0
        val suffixChunks = buildParagraphSnappedChunks(
            sentences = suffixSentences,
            targetMinChars = GEMINI_TARGET_MIN_CHUNK_CHARS,
            targetMaxChars = GEMINI_TARGET_MAX_CHUNK_CHARS,
            chunkIndexOffset = suffixOffset,
            isProbe = false,
            originalIndicesFrom = cursor,
        )

        val allChunks = ArrayList<SpeakChunk>(prefixChunks.size + 1 + suffixChunks.size)
        allChunks.addAll(prefixChunks)
        if (probeChunk != null) allChunks.add(probeChunk)
        allChunks.addAll(suffixChunks)

        val targetChunkIdx = if (probeChunk != null) prefixChunks.size else findChunkForSentence(allChunks, clampedStart)
        return allChunks to targetChunkIdx
    }

    private fun countWords(text: String): Int {
        if (text.isBlank()) return 0
        var count = 0
        var inWord = false
        for (ch in text) {
            if (ch.isWhitespace()) {
                inWord = false
            } else if (!inWord) {
                inWord = true
                count++
            }
        }
        return count.coerceAtLeast(1)
    }

    private fun buildParagraphSnappedChunks(
        sentences: List<SpeakSentence>,
        targetMinChars: Int,
        targetMaxChars: Int,
        chunkIndexOffset: Int,
        isProbe: Boolean,
        originalIndicesFrom: Int = 0,
    ): List<SpeakChunk> {
        if (sentences.isEmpty()) return emptyList()
        val minChunkChars = targetMinChars.coerceAtLeast(200)
        val maxChunkChars = targetMaxChars.coerceAtLeast(minChunkChars)

        val paragraphBlocks = ArrayList<ParagraphBlock>()
        var currentItems = ArrayList<IndexedSentence>()
        var currentLen = 0
        var currentChap = -1
        var currentPara = -1

        fun flushPara() {
            if (currentItems.isEmpty()) return
            paragraphBlocks.add(
                ParagraphBlock(
                    chapterIndex = currentChap,
                    paragraphIndex = currentPara,
                    items = currentItems,
                    totalCharCount = currentLen,
                )
            )
            currentItems = ArrayList()
            currentLen = 0
        }

        for ((idx, s) in sentences.withIndex()) {
            val trimmed = s.sentence.trim()
            if (trimmed.isEmpty()) continue
            val chap = s.locator.chapterIndex
            val para = s.locator.startParagraphIndex
            if (currentItems.isNotEmpty() && (chap != currentChap || para != currentPara)) {
                flushPara()
            }
            if (currentItems.isEmpty()) {
                currentChap = chap
                currentPara = para
            }
            val sep = if (currentItems.isEmpty()) 0 else 1
            currentItems.add(IndexedSentence(originalIndicesFrom + idx, s, trimmed))
            currentLen += sep + trimmed.length
        }
        flushPara()

        if (paragraphBlocks.isEmpty()) return emptyList()

        val chunks = ArrayList<SpeakChunk>()
        var pendingSentences = ArrayList<IndexedSentence>()
        var pendingChars = 0

        fun flushChunk() {
            val built = buildChunkFromIndexed(
                items = pendingSentences,
                chunkIndex = chunkIndexOffset + chunks.size,
                isProbeChunk = isProbe,
            )
            if (built != null) {
                chunks.add(built)
            }
            pendingSentences = ArrayList()
            pendingChars = 0
        }

        for (block in paragraphBlocks) {
            if (block.totalCharCount > maxChunkChars) {
                // Flush pending paragraphs first so chunks snap strictly to paragraph breaks
                if (pendingChars > 0) {
                    flushChunk()
                }
                for (item in block.items) {
                    val addLen = item.trimmedText.length + if (pendingSentences.isEmpty()) 0 else 1
                    if (pendingSentences.isNotEmpty() && pendingChars + addLen > maxChunkChars) {
                        flushChunk()
                    }
                    pendingSentences.add(item)
                    pendingChars += if (pendingSentences.size == 1) item.trimmedText.length else (1 + item.trimmedText.length)
                }
                if (pendingChars >= minChunkChars) {
                    flushChunk()
                }
            } else {
                val separator = if (pendingSentences.isEmpty()) 0 else 1
                val projected = pendingChars + separator + block.totalCharCount
                if (pendingSentences.isNotEmpty() && projected > maxChunkChars) {
                    flushChunk()
                }
                for (item in block.items) {
                    val itemSep = if (pendingSentences.isEmpty()) 0 else 1
                    pendingSentences.add(item)
                    pendingChars += itemSep + item.trimmedText.length
                }
                if (pendingChars >= minChunkChars) {
                    flushChunk()
                }
            }
        }
        flushChunk()

        return chunks
    }

    private fun buildChunkFromIndexed(
        items: List<IndexedSentence>,
        chunkIndex: Int,
        isProbeChunk: Boolean,
    ): SpeakChunk? {
        if (items.isEmpty()) return null
        val sb = StringBuilder(items.sumOf { it.trimmedText.length + 2 })
        val segments = ArrayList<ChunkSegment>(items.size)
        var currentSegPara = -1
        var currentSegFirstSentenceIdx = -1
        var currentSegCharStart = 0
        var currentSegFirstLocator: Locator? = null
        var currentSegEndOffset = 0

        fun finishParagraphSegment(charEnd: Int) {
            val firstLoc = currentSegFirstLocator ?: return
            val alignedStart = if (currentSegFirstSentenceIdx >= 0 &&
                items.any {
                    it.sentence.locator.startParagraphIndex == currentSegPara &&
                        it.sentence.locator.startTextOffset == 0
                }
            ) {
                0
            } else {
                firstLoc.startTextOffset
            }
            segments.add(
                ChunkSegment(
                    sentenceIndex = currentSegFirstSentenceIdx,
                    paragraphIndex = currentSegPara,
                    locator = firstLoc.copy(
                        startTextOffset = alignedStart,
                        endTextOffset = maxOf(alignedStart, currentSegEndOffset),
                    ),
                    charStartInChunk = currentSegCharStart,
                    charEndInChunk = charEnd,
                )
            )
        }

        var prevPara = -1
        for (item in items) {
            if (sb.isNotEmpty()) {
                val samePara = item.sentence.locator.startParagraphIndex == prevPara
                sb.append(if (samePara) ' ' else '\n')
            }
            val startOffset = sb.length
            sb.append(item.trimmedText)
            val itemPara = item.sentence.locator.startParagraphIndex
            if (prevPara != itemPara) {
                if (currentSegFirstLocator != null) {
                    finishParagraphSegment(startOffset - 1)
                }
                currentSegPara = itemPara
                currentSegFirstSentenceIdx = item.index
                currentSegCharStart = startOffset
                currentSegFirstLocator = item.sentence.locator
                currentSegEndOffset = item.sentence.locator.endTextOffset
            } else {
                currentSegEndOffset = maxOf(currentSegEndOffset, item.sentence.locator.endTextOffset)
            }
            prevPara = itemPara
        }
        if (currentSegFirstLocator != null) {
            finishParagraphSegment(sb.length)
        }
        val chunkText = sb.toString()
        if (chunkText.isEmpty() || segments.isEmpty()) return null
        val first = items.first().sentence
        val last = items.last().sentence
        val combinedLocator = first.locator.copy(
            endParagraphIndex = last.locator.endParagraphIndex,
            endTextOffset = last.locator.endTextOffset,
        )
        return SpeakChunk(
            chunkIndex = chunkIndex,
            firstSentenceIndex = segments.first().sentenceIndex,
            lastSentenceIndex = segments.last().sentenceIndex,
            firstParagraphIndex = segments.first().paragraphIndex,
            lastParagraphIndex = segments.last().paragraphIndex,
            text = chunkText,
            locator = combinedLocator,
            segments = segments,
            isProbeChunk = isProbeChunk,
        )
    }

    fun findChunkForSentence(chunks: List<SpeakChunk>, sentenceIndex: Int): Int {
        if (chunks.isEmpty()) return 0
        for (chunk in chunks) {
            if (sentenceIndex in chunk.firstSentenceIndex..chunk.lastSentenceIndex) {
                return chunk.chunkIndex
            }
            if (sentenceIndex < chunk.firstSentenceIndex) {
                return chunk.chunkIndex
            }
        }
        return chunks.lastIndex
    }

    fun findChunkForParagraph(chunks: List<SpeakChunk>, paragraphIndex: Int): Int {
        if (chunks.isEmpty()) return 0
        for (chunk in chunks) {
            if (paragraphIndex in chunk.firstParagraphIndex..chunk.lastParagraphIndex) {
                return chunk.chunkIndex
            }
            if (paragraphIndex < chunk.firstParagraphIndex) {
                return chunk.chunkIndex
            }
        }
        return chunks.lastIndex
    }

    fun computeSegmentTimings(
        chunk: SpeakChunk,
        totalDurationMs: Long,
        boundaries: List<EdgeBoundary> = emptyList(),
    ): List<SegmentTiming> {
        val segments = chunk.segments
        if (segments.isEmpty()) return emptyList()
        val safeTotalMs = totalDurationMs.coerceAtLeast(1L)
        val sentenceBoundaries = boundaries.filter { !it.isWord }
        val wordBoundaries = boundaries.filter { it.isWord }

        // Direct 1:1 SentenceBoundary mapping when boundary count matches segments
        // (Covers Gemini silence-trough boundaries and exact 1:1 Edge SentenceBoundaries)
        if (sentenceBoundaries.isNotEmpty() && sentenceBoundaries.size == segments.size) {
            val result = ArrayList<SegmentTiming>(segments.size)
            for (i in segments.indices) {
                val seg = segments[i]
                val start = sentenceBoundaries[i].offsetMs.coerceIn(0L, safeTotalMs)
                val nextStart = if (i + 1 < sentenceBoundaries.size) {
                    sentenceBoundaries[i + 1].offsetMs.coerceIn(start, safeTotalMs)
                } else {
                    safeTotalMs
                }
                result.add(
                    SegmentTiming(
                        sentenceIndex = seg.sentenceIndex,
                        paragraphIndex = seg.paragraphIndex,
                        locator = seg.locator,
                        startMs = start,
                        endMs = nextStart.coerceAtLeast(start),
                    )
                )
            }
            return result
        }

        // Prefer Edge WordBoundary timestamps when available; fall back to multi-sentence boundaries
        val alignmentBoundaries = when {
            wordBoundaries.size >= 2 -> wordBoundaries
            sentenceBoundaries.size >= 2 -> sentenceBoundaries
            else -> emptyList()
        }

        // Cumulative normalized boundary alignment using Edge WordBoundary / SentenceBoundary timestamps
        // Counts non-whitespace/non-punctuation characters consistently on both sides to prevent
        // whitespace/punctuation skew and removes premature forward bias.
        if (alignmentBoundaries.size >= 2) {
            val boundaryFractions = DoubleArray(alignmentBoundaries.size)
            var runningBChars = 0.0
            for (i in alignmentBoundaries.indices) {
                boundaryFractions[i] = runningBChars
                runningBChars += countAlignmentChars(alignmentBoundaries[i].text).coerceAtLeast(1)
            }
            val totalBoundaryChars = runningBChars.coerceAtLeast(1.0)
            for (i in boundaryFractions.indices) {
                boundaryFractions[i] /= totalBoundaryChars
            }

            // Build cumulative non-whitespace alignment char counts up to each segment start
            val segStartFrac = DoubleArray(segments.size)
            val totalChunkAlignChars = countAlignmentChars(chunk.text).coerceAtLeast(1).toDouble()
            for (i in segments.indices) {
                val prefixEnd = segments[i].charStartInChunk.coerceIn(0, chunk.text.length)
                segStartFrac[i] = countAlignmentChars(chunk.text, 0, prefixEnd).toDouble() / totalChunkAlignChars
            }

            val result = ArrayList<SegmentTiming>(segments.size)
            var bCursor = 0
            for (i in segments.indices) {
                val seg = segments[i]
                val segFrac = segStartFrac[i]
                while (bCursor + 1 < alignmentBoundaries.size && boundaryFractions[bCursor + 1] <= segFrac) {
                    bCursor++
                }
                val start = if (i == 0) 0L else alignmentBoundaries[bCursor].offsetMs.coerceIn(0L, safeTotalMs)
                val prevStart = result.lastOrNull()?.startMs ?: 0L
                val clampedStart = maxOf(start, prevStart)
                result.add(
                    SegmentTiming(
                        sentenceIndex = seg.sentenceIndex,
                        paragraphIndex = seg.paragraphIndex,
                        locator = seg.locator,
                        startMs = clampedStart,
                        endMs = clampedStart,
                    )
                )
            }
            for (i in result.indices) {
                val end = if (i + 1 < result.size) result[i + 1].startMs else safeTotalMs
                result[i] = result[i].copy(endMs = end.coerceAtLeast(result[i].startMs))
            }
            return result
        }

        // Proportional character timing fallback
        val totalChars = chunk.text.length.coerceAtLeast(1).toDouble()
        val result = ArrayList<SegmentTiming>(segments.size)
        for (i in segments.indices) {
            val seg = segments[i]
            val start = ((safeTotalMs * seg.charStartInChunk) / totalChars).toLong().coerceIn(0L, safeTotalMs)
            val end = if (i == segments.lastIndex) {
                safeTotalMs
            } else {
                val nextStart = ((safeTotalMs * segments[i + 1].charStartInChunk) / totalChars)
                    .toLong()
                    .coerceIn(start, safeTotalMs)
                nextStart
            }
            result.add(
                SegmentTiming(
                    sentenceIndex = seg.sentenceIndex,
                    paragraphIndex = seg.paragraphIndex,
                    locator = seg.locator,
                    startMs = start,
                    endMs = end,
                )
            )
        }
        return result
    }

    private fun countAlignmentChars(text: String, start: Int = 0, end: Int = text.length): Int {
        var count = 0
        for (i in start until end) {
            val ch = text[i]
            if (ch.isLetterOrDigit() || ch in '\u0900'..'\u097F') {
                count++
            }
        }
        return count
    }
}
