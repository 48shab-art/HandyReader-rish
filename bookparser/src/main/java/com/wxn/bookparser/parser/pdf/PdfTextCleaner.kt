package com.wxn.bookparser.parser.pdf

/**
 * Pure-Kotlin lightweight embedded-text PDF cleanup utility (zero heavy OCR).
 *
 * Cleans text extracted via pdfbox-android before Translation and TTS:
 * - Strips repeated top/bottom running headers & footers across pages
 * - Strips lone page numbers (e.g. "12", "- 12 -", "Page 12 of 40")
 * - Rejoins broken end-of-line hyphens and narrow lines wrapped beside illustrations/seals
 * - Auto-skips high-symbol-density / corrupted non-prose lines with "[Symbol / Table skipped]"
 * - Optionally filters bottom numbered footnote/citation blocks during Audio/TTS playback
 *   while keeping them visible on screen.
 */
object PdfTextCleaner {

    const val SKIPPED_PLACEHOLDER = "[Symbol / Table skipped]"

    private val lonePageNumberRegex = Regex(
        """^\s*(?:[-–—·•|]\s*)?(?:page|pg\.?|p\.?)?\s*\d{1,5}(?:\s*(?:of|/)\s*\d{1,5})?(?:\s*[-–—·•|])?\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val footnoteStartRegex = Regex(
        """^\s*(?:\[\d{1,3}\]|\(\d{1,3}\)|\d{1,3}[.)\]]|\*|†|‡|§)\s+\S+"""
    )

    private val sentenceEndChars = setOf('.', '!', '?', '।', '॥', ':', ';', '"', '\'', '”', '’', '»', ')')

    private val wordBreakHyphenRegex = Regex("""(\p{L})-\s*$""")

    data class CleanedPage(
        val paragraphs: List<String>,
        val skippedNoiseLines: Int = 0,
    )

    /**
     * Identifies repeated running header/footer lines appearing at the top or bottom
     * of at least [minOccurrences] pages.
     */
    fun findRepeatedHeadersFooters(
        rawPages: List<String>,
        minOccurrences: Int = 3,
    ): Set<String> {
        if (rawPages.size < minOccurrences) return emptySet()
        val counts = mutableMapOf<String, Int>()
        for (page in rawPages) {
            val nonBlank = page.replace("\r", "").lines()
                .map { normalizeForComparison(it) }
                .filter { it.isNotEmpty() && it.length <= 90 }
            val candidates = buildSet {
                nonBlank.take(2).forEach { add(it) }
                nonBlank.takeLast(2).forEach { add(it) }
            }
            for (c in candidates) {
                counts[c] = (counts[c] ?: 0) + 1
            }
        }
        return counts.filterValues { it >= minOccurrences }.keys
    }

    /**
     * Cleans a single PDF page's extracted text into readable reflow paragraphs.
     */
    fun cleanPageText(
        rawText: String,
        repeatedHeadersFooters: Set<String> = emptySet(),
    ): CleanedPage {
        val rawLines = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .lines()

        var skippedNoise = 0
        val filteredLines = mutableListOf<String>()

        for (i in rawLines.indices) {
            val trimmed = rawLines[i].trim()
            if (trimmed.isEmpty()) {
                if (filteredLines.isNotEmpty() && filteredLines.last().isNotEmpty()) {
                    filteredLines.add("")
                }
                continue
            }

            // 1. Strip lone page numbers
            if (isLonePageNumber(trimmed)) {
                continue
            }

            // 2. Strip repeated top/bottom running headers & footers
            val isEdgeLine = i <= 2 || i >= rawLines.size - 3
            if (repeatedHeadersFooters.isNotEmpty() && isEdgeLine) {
                val normalized = normalizeForComparison(trimmed)
                if (normalized in repeatedHeadersFooters) {
                    continue
                }
            }

            // 3. Auto-skip high-symbol-density / corrupted glyph or rotated table noise
            if (isCorruptedOrTableNoise(trimmed)) {
                skippedNoise++
                if (filteredLines.lastOrNull() != SKIPPED_PLACEHOLDER) {
                    filteredLines.add(SKIPPED_PLACEHOLDER)
                }
                continue
            }

            // Collapse multiple spaces / weird PDF spacing
            val collapsed = trimmed.replace(Regex("""[ \t\u00A0]+"""), " ")
            filteredLines.add(collapsed)
        }

        // 4. Rejoin broken hyphens and narrow lines wrapped beside illustrations/seals
        val paragraphs = mergeIntoParagraphs(filteredLines)
        return CleanedPage(
            paragraphs = paragraphs,
            skippedNoiseLines = skippedNoise,
        )
    }

    /**
     * Convenience wrapper to return a single cleaned text block for a PDF page.
     */
    fun cleanToText(
        rawText: String,
        repeatedHeadersFooters: Set<String> = emptySet(),
    ): String {
        return cleanPageText(rawText, repeatedHeadersFooters).paragraphs.joinToString("\n\n")
    }

    /**
     * Filters out bottom numbered footnote/citation blocks for Audio/TTS playback
     * while leaving them intact for on-screen display.
     */
    fun filterFootnotesForAudio(
        paragraphs: List<String>,
        skipFootnotes: Boolean,
    ): List<String> {
        if (!skipFootnotes || paragraphs.isEmpty()) return paragraphs
        val result = paragraphs.toMutableList()
        var removedCount = 0
        // Walk backwards from the bottom of the page; only strip contiguous footnote blocks
        // near the bottom (never strip the entire page if everything is numbered).
        var idx = result.lastIndex
        while (idx > 0) {
            val p = result[idx].trim()
            if (p == SKIPPED_PLACEHOLDER) {
                idx--
                continue
            }
            if (isFootnoteBlock(p)) {
                result.removeAt(idx)
                removedCount++
                idx--
            } else {
                break
            }
        }
        return if (result.isEmpty()) paragraphs else result
    }

    /**
     * Strips skipped placeholders before sending text to TTS so the listener doesn't hear
     * "[Symbol / Table skipped]" spoken aloud repeatedly.
     */
    fun prepareForAudio(
        paragraphs: List<String>,
        skipFootnotes: Boolean,
    ): List<String> {
        return filterFootnotesForAudio(paragraphs, skipFootnotes)
            .filter { it.isNotBlank() && it.trim() != SKIPPED_PLACEHOLDER }
    }

    /**
     * Returns true when a paragraph looks like a numbered footnote or citation block.
     */
    fun isFootnoteBlock(paragraph: String): Boolean {
        val trimmed = paragraph.trim()
        if (trimmed.isEmpty()) return false
        if (!footnoteStartRegex.containsMatchIn(trimmed)) return false
        // Typical footnotes are concise or contain citation markers
        val lower = trimmed.lowercase()
        val hasCitationCue = lower.contains("ibid") ||
            lower.contains("op. cit") ||
            lower.contains("cf.") ||
            lower.contains("p.") ||
            lower.contains("pp.") ||
            lower.contains("vol.") ||
            lower.contains("see ") ||
            lower.contains("http") ||
            lower.contains("ed.") ||
            Regex("""\(\d{4}\)""").containsMatchIn(trimmed)
        return trimmed.length <= 420 || hasCitationCue
    }

    private fun isLonePageNumber(line: String): Boolean {
        return line.length <= 24 && lonePageNumberRegex.matches(line)
    }

    /**
     * Detects corrupted PDF glyph streams, rotated table fragments, or high-symbol-density lines.
     */
    internal fun isCorruptedOrTableNoise(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return false

        // Replacement chars / control chars
        val controlOrReplacement = trimmed.count {
            it == '\uFFFD' || (it.code in 0..31 && it != '\n' && it != '\t')
        }
        if (controlOrReplacement >= 2 || (trimmed.length <= 12 && controlOrReplacement >= 1)) {
            return true
        }

        // Single-character or heavily spaced rotated fragments (e.g. "T a b l e  |  |  |")
        val pipeCount = trimmed.count { it == '|' || it == '│' || it == '║' }
        if (pipeCount >= 3) return true

        val nonWhitespace = trimmed.filterNot { it.isWhitespace() }
        if (nonWhitespace.isEmpty()) return false

        // Keep standard short prose/headings or separators out of noise unless truly symbolic
        val letterCount = nonWhitespace.count { it.isLetter() }
        val digitCount = nonWhitespace.count { it.isDigit() }
        val alphaNumCount = letterCount + digitCount
        val symbolCount = nonWhitespace.length - alphaNumCount

        val symbolRatio = symbolCount.toFloat() / nonWhitespace.length.toFloat()

        // High symbol density (e.g. OCR artifacts, box-drawing, equation junk)
        if (nonWhitespace.length >= 6 && symbolRatio > 0.55f) return true
        if (nonWhitespace.length >= 12 && letterCount == 0 && symbolCount >= 4) return true

        // Repeated punctuation/symbol runs
        if (Regex("""[^\p{L}\p{N}\s]{6,}""").containsMatchIn(trimmed)) {
            // Allow classic scene breaks like "***" or "------" to not be flagged as corrupted
            val isSceneBreak = nonWhitespace.all { it == '*' || it == '-' || it == '—' || it == '–' || it == '•' }
            if (!isSceneBreak) return true
        }

        // Many tiny 1-char tokens (often rotated vertical table columns extracted horizontally)
        val tokens = trimmed.split(' ').filter { it.isNotEmpty() }
        if (tokens.size >= 6) {
            val singleCharTokens = tokens.count { it.length == 1 && !it[0].isDigit() }
            if (singleCharTokens.toFloat() / tokens.size.toFloat() > 0.6f) {
                return true
            }
        }

        return false
    }

    private fun mergeIntoParagraphs(lines: List<String>): List<String> {
        val paragraphs = mutableListOf<String>()
        val buffer = StringBuilder()

        fun flush() {
            val text = buffer.toString().trim()
            if (text.isNotEmpty()) {
                paragraphs.add(text)
            }
            buffer.clear()
        }

        for (i in lines.indices) {
            val line = lines[i]
            if (line.isEmpty()) {
                flush()
                continue
            }

            if (line == SKIPPED_PLACEHOLDER) {
                flush()
                if (paragraphs.lastOrNull() != SKIPPED_PLACEHOLDER) {
                    paragraphs.add(SKIPPED_PLACEHOLDER)
                }
                continue
            }

            if (buffer.isEmpty()) {
                buffer.append(line)
                continue
            }

            val current = buffer.toString()
            val lastChar = current.lastOrNull()
            val firstChar = line.firstOrNull()

            // Rejoin hyphenated word breaks (e.g., "transla-\ntion" -> "translation")
            val hyphenMatch = wordBreakHyphenRegex.find(current)
            if (hyphenMatch != null && firstChar != null && firstChar.isLetter() && firstChar.isLowerCase()) {
                buffer.setLength(buffer.length - 1) // drop trailing '-'
                buffer.append(line)
                continue
            }

            // Start a new paragraph for numbered footnotes or clear heading transitions
            if (footnoteStartRegex.containsMatchIn(line) && lastChar in sentenceEndChars) {
                flush()
                buffer.append(line)
                continue
            }

            // Rejoin narrow lines wrapped beside illustrations/seals or mid-sentence breaks
            val endsSentence = lastChar != null && lastChar in sentenceEndChars
            val isNarrowLine = current.substringAfterLast('\n').length < 58
            val startsContinuation = firstChar != null && (firstChar.isLowerCase() || firstChar == ',' || firstChar == ';' || firstChar == ')')

            if (startsContinuation || (!endsSentence && (isNarrowLine || line.length < 72))) {
                buffer.append(' ').append(line)
            } else {
                flush()
                buffer.append(line)
            }
        }

        flush()
        return paragraphs
    }

    private fun normalizeForComparison(line: String): String {
        return line.trim()
            .replace(Regex("""\d+"""), "#")
            .replace(Regex("""\s+"""), " ")
            .lowercase()
    }
}
