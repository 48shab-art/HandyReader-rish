package com.wxn.reader.util.tts

import com.wxn.base.bean.Locator
import com.wxn.base.bean.SpeakSentence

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
)

data class SegmentTiming(
    val sentenceIndex: Int,
    val paragraphIndex: Int,
    val locator: Locator,
    val startMs: Long,
    val endMs: Long,
)

/**
 * Deterministic paragraph-batching chunker shared by streaming playback and offline chapter
 * downloading. Batches whole paragraphs into ~1,200-1,800 character chunks (~1.5-2 min) for Edge
 * TTS and ~4,500-5,500 character chunks (~4.5-6 min) for Gemini 3.8 TTS while tracking exact
 * segment offsets for live paragraph highlighting and tap-to-jump sync.
 */
object TtsChunker {

    const val TARGET_MIN_CHUNK_CHARS = 1200
    const val TARGET_MAX_CHUNK_CHARS = 1800

    const val GEMINI_TARGET_MIN_CHUNK_CHARS = 4500
    const val GEMINI_TARGET_MAX_CHUNK_CHARS = 5500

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
            currentItems.add(IndexedSentence(idx, s, trimmed))
            currentLen += sep + trimmed.length
        }
        flushPara()

        if (paragraphBlocks.isEmpty()) return emptyList()

        val chunks = ArrayList<SpeakChunk>()
        var pendingSentences = ArrayList<IndexedSentence>()
        var pendingChars = 0

        fun flushChunk() {
            if (pendingSentences.isEmpty()) return
            val sb = StringBuilder(pendingChars + 16)
            val segments = ArrayList<ChunkSegment>(pendingSentences.size)
            var currentSegPara = -1
            var currentSegFirstSentenceIdx = -1
            var currentSegCharStart = 0
            var currentSegFirstLocator: Locator? = null
            var currentSegEndOffset = 0

            fun finishParagraphSegment(charEnd: Int) {
                val firstLoc = currentSegFirstLocator ?: return
                val alignedStart = if (currentSegFirstSentenceIdx > 0 &&
                    pendingSentences.any {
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
            for (item in pendingSentences) {
                if (sb.isNotEmpty()) {
                    val samePara = item.sentence.locator.startParagraphIndex == prevPara
                    sb.append(if (samePara) ' ' else '\n')
                }
                val startOffset = sb.length
                sb.append(item.trimmedText)
                val endOffset = sb.length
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
            if (chunkText.isNotEmpty() && segments.isNotEmpty()) {
                val first = pendingSentences.first().sentence
                val last = pendingSentences.last().sentence
                val combinedLocator = first.locator.copy(
                    endParagraphIndex = last.locator.endParagraphIndex,
                    endTextOffset = last.locator.endTextOffset,
                )
                chunks.add(
                    SpeakChunk(
                        chunkIndex = chunks.size,
                        firstSentenceIndex = segments.first().sentenceIndex,
                        lastSentenceIndex = segments.last().sentenceIndex,
                        firstParagraphIndex = segments.first().paragraphIndex,
                        lastParagraphIndex = segments.last().paragraphIndex,
                        text = chunkText,
                        locator = combinedLocator,
                        segments = segments,
                    )
                )
            }
            pendingSentences = ArrayList()
            pendingChars = 0
        }

        for (block in paragraphBlocks) {
            if (block.totalCharCount > maxChunkChars) {
                // Flush what we have if it already has content so paragraphs remain clean boundaries
                if (pendingChars >= minChunkChars || pendingChars > 0) {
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
        if (alignmentBoundaries.size >= 2) {
            val totalBoundaryChars = alignmentBoundaries.sumOf { it.text.trim().length.coerceAtLeast(1) }.toDouble()
            val chunkChars = chunk.text.length.coerceAtLeast(1).toDouble()
            val boundaryFractions = DoubleArray(alignmentBoundaries.size)
            var runningChars = 0.0
            for (i in alignmentBoundaries.indices) {
                boundaryFractions[i] = runningChars / totalBoundaryChars
                runningChars += alignmentBoundaries[i].text.trim().length.coerceAtLeast(1)
            }

            val result = ArrayList<SegmentTiming>(segments.size)
            var bCursor = 0
            for (i in segments.indices) {
                val seg = segments[i]
                val segFrac = seg.charStartInChunk.toDouble() / chunkChars
                while (bCursor + 1 < alignmentBoundaries.size && boundaryFractions[bCursor + 1] <= segFrac + 0.01) {
                    bCursor++
                }
                val start = alignmentBoundaries[bCursor].offsetMs.coerceIn(0L, safeTotalMs)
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

        // Proportional character timing (Gemini / fallback)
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
}
