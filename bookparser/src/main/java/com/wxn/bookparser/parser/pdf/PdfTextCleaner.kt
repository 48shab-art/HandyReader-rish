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
    private val skippedTypoRegex = Regex("""\[\s*Symbol\s*/\s*Table\s*skipped\s*]""", RegexOption.IGNORE_CASE)

    fun isSkippedPlaceholder(text: String): Boolean {
        val trimmed = text.trim()
        return trimmed == SKIPPED_PLACEHOLDER || skippedTypoRegex.matches(trimmed)
    }

    fun cleanDisplayParagraph(text: String): String {
        return skippedTypoRegex.replace(text) { "" }.trim()
    }

    private val lonePageNumberRegex = Regex(
        """^\s*(?:[-–—·•|]\s*)?(?:page|pg\.?|p\.?)?\s*\d{1,5}(?:\s*(?:of|/)\s*\d{1,5})?(?:\s*[-–—·•|])?\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val footnoteStartRegex = Regex(
        """^\s*(?:\[\d{1,3}\]|\(\d{1,3}\)|\d{1,3}[.)\]]|\*|†|‡|§)\s+\S+"""
    )

    private val sentenceEndChars = setOf('.', '!', '?', '।', '॥', ':', ';', '"', '\'', '”', '’', '»', ')')

    private val wordBreakHyphenRegex = Regex("""(\p{L})-\s*$""")

    private val inlineSplitWordRegex = Regex("""\b(\p{L}{2,16}) (\p{L}{1,14})\b""")

    private val boundSuffixes = setOf(
        "teenth", "tieth", "ieth",
        "iting", "ating", "eting", "oting", "uting",
        "izing", "ising", "ifying",
        "fulness", "lessness", "nesses",
        "ments", "ment", "tions", "sions", "tion", "sion",
        "ative", "itive", "ously", "iously", "eously",
        "ically", "ences", "ances", "ncies",
        "ology", "ologies", "graphy", "alities",
        "ibility", "ability", "elihood",
        "ement", "ements", "ingly", "edly", "ering",
        "ated", "ized", "ised", "ified", "ifies",
        "ables", "ibles", "ighteenth",
    )

    // Words that must NEVER absorb a trailing 1-letter label like "Part b" or "Figure c"
    private val sectionLabelWords = setOf(
        "part", "section", "chapter", "figure", "fig", "table", "appendix",
        "option", "item", "vitamin", "type", "class", "grade", "phase",
        "step", "stage", "level", "group", "tier", "plan", "form", "schedule",
        "column", "row", "clause", "article", "note", "exhibit", "annex",
    )

    // Valid common short words / function words / verbs that are real standalone words (never left-split fragments)
    private val validShortWords = setOf(
        // 1-2 letter words & abbreviations
        "a", "i", "am", "an", "as", "at", "be", "by", "do", "go", "he", "if",
        "in", "is", "it", "me", "my", "no", "of", "on", "or", "ox", "so", "to",
        "up", "us", "we", "dr", "mr", "ms", "st", "vs", "eg", "ie", "ok", "tv",
        "id", "ad", "pm", "cf", "ed", "pp", "ch", "pt", "et", "al", "de", "la",
        "le", "el", "un", "en", "du", "re", "oh", "ah", "ha", "hi", "ho", "yo",
        // Common 3-letter words
        "act", "add", "age", "ago", "aid", "aim", "air", "all", "and", "any",
        "are", "arm", "art", "ash", "ask", "ate", "awe", "axe", "bad", "bag",
        "ban", "bar", "bat", "bay", "bed", "bee", "beg", "bet", "bid", "big",
        "bit", "bow", "box", "boy", "bud", "bug", "bus", "but", "buy", "bye",
        "cab", "can", "cap", "car", "cat", "cop", "cow", "cry", "cub", "cup",
        "cut", "dad", "dam", "day", "den", "dew", "did", "die", "dig", "dim",
        "dip", "dog", "dot", "dry", "dub", "due", "dug", "ear", "eat", "ebb",
        "eel", "egg", "ego", "elf", "elk", "elm", "end", "era", "err", "eve",
        "eye", "fab", "fad", "fan", "far", "fat", "fax", "fed", "fee", "few",
        "fig", "fin", "fir", "fit", "fix", "fly", "foe", "fog", "for", "fox",
        "fry", "fun", "fur", "gag", "gal", "gap", "gas", "gay", "gel", "gem",
        "get", "gig", "gin", "god", "got", "gum", "gun", "gut", "guy", "gym",
        "had", "hag", "ham", "has", "hat", "hay", "hem", "hen", "her", "hew",
        "hex", "hey", "hid", "him", "hip", "his", "hit", "hob", "hod", "hoe",
        "hog", "hop", "hot", "how", "hub", "hue", "hug", "hum", "hut", "ice",
        "icy", "ill", "imp", "ink", "inn", "ion", "ire", "irk", "its", "ivy",
        "jab", "jag", "jam", "jar", "jaw", "jay", "jet", "jig", "job", "jog",
        "jot", "joy", "jug", "jut", "keg", "ken", "key", "kid", "kin", "kit",
        "lab", "lac", "lad", "lag", "lap", "law", "lax", "lay", "lea", "led",
        "leg", "let", "lid", "lie", "lip", "lit", "lob", "log", "lot", "low",
        "lug", "lye", "mad", "man", "map", "mar", "mat", "maw", "max", "may",
        "men", "met", "mew", "mid", "mix", "mob", "mod", "mom", "mop", "mow",
        "mud", "mug", "mum", "nab", "nag", "nap", "nay", "net", "new", "nib",
        "nil", "nip", "nit", "nod", "nor", "not", "now", "nub", "nun", "nut",
        "oak", "oar", "oat", "odd", "ode", "off", "oft", "ohm", "oil", "old",
        "one", "opt", "orb", "ore", "our", "out", "ova", "owe", "owl", "own",
        "pad", "pal", "pan", "pap", "par", "pat", "paw", "pay", "pea", "peg",
        "pen", "pep", "per", "pet", "pew", "pie", "pig", "pin", "pit", "ply",
        "pod", "pop", "pot", "pow", "pro", "pry", "pub", "pug", "pun", "pup",
        "pus", "put", "rag", "ram", "ran", "rap", "rat", "raw", "ray", "red",
        "rib", "rid", "rig", "rim", "rip", "rob", "rod", "roe", "rot", "row",
        "rub", "rug", "rum", "run", "rut", "rye", "sac", "sad", "sag", "sap",
        "sat", "saw", "say", "sea", "see", "set", "sew", "she", "shy", "sin",
        "sip", "sir", "sis", "sit", "six", "ski", "sky", "sly", "sob", "sod",
        "son", "sop", "sot", "sow", "soy", "spa", "spy", "sty", "sub", "sue",
        "sum", "sun", "sup", "tab", "tad", "tag", "tan", "tap", "tar", "tat",
        "tax", "tea", "tee", "ten", "the", "thy", "tic", "tie", "tin", "tip",
        "tit", "toe", "tog", "ton", "too", "top", "tor", "tot", "tow", "toy",
        "try", "tub", "tug", "two", "urn", "use", "van", "vat", "vet", "vex",
        "via", "vie", "vow", "wad", "wag", "wan", "war", "was", "wax", "way",
        "web", "wed", "wee", "wet", "who", "why", "wig", "win", "wit", "woe",
        "wok", "won", "woo", "wow", "wry", "yak", "yam", "yap", "yaw", "yea",
        "yes", "yet", "yew", "yin", "yip", "you", "yow", "zap", "zed", "zen",
        "zig", "zip", "zit", "zoo", "vol", "sec", "art", "ref", "app", "jan",
        "feb", "mar", "apr", "jun", "jul", "aug", "sep", "oct", "nov", "dec",
        "mon", "tue", "wed", "thu", "fri", "sat", "sun",
        // Common 4-5 letter standalone words
        "able", "also", "been", "book", "both", "came", "come", "does", "done",
        "down", "each", "even", "ever", "fact", "feel", "felt", "find", "five",
        "four", "from", "gave", "give", "goes", "good", "grow", "hand", "have",
        "hear", "held", "help", "here", "high", "hold", "home", "hope", "hour",
        "into", "just", "keep", "kept", "knew", "know", "last", "late", "left",
        "less", "life", "like", "line", "live", "long", "look", "lost", "love",
        "made", "make", "many", "mean", "meet", "mind", "more", "most", "move",
        "much", "must", "name", "near", "need", "next", "nine", "none", "note",
        "only", "open", "over", "page", "part", "past", "play", "read", "real",
        "rest", "room", "said", "same", "seen", "self", "send", "sent", "show",
        "side", "some", "soon", "stay", "step", "stop", "such", "sure", "take",
        "talk", "tell", "than", "that", "them", "then", "they", "this", "thus",
        "time", "told", "took", "tree", "true", "turn", "upon", "used", "very",
        "wait", "walk", "want", "warm", "week", "well", "went", "were", "what",
        "when", "whom", "wide", "wife", "will", "wind", "wise", "wish", "with",
        "word", "work", "year", "your", "zero",
        "about", "after", "again", "being", "below", "could", "every", "first",
        "found", "great", "house", "large", "might", "never", "other", "place",
        "plant", "point", "right", "shall", "should", "since", "small", "sound",
        "still", "study", "their", "there", "these", "thing", "think", "those",
        "three", "under", "water", "where", "which", "while", "world", "would",
        "write", "years",
    )

    // Real standalone words on the right side that must NOT be merged into an unfamiliar left token
    private val standaloneRightWords = validShortWords + setOf(
        "always", "among", "another", "around", "away", "back", "because",
        "before", "between", "called", "cannot", "change", "children", "comes",
        "coming", "during", "either", "enough", "family", "father", "formed",
        "further", "getting", "giving", "going", "having", "having", "however",
        "inside", "itself", "known", "knows", "later", "little", "living",
        "looked", "looking", "makes", "making", "matter", "means", "mother",
        "nearly", "needed", "neither", "nothing", "number", "often", "others",
        "outside", "people", "person", "possible", "present", "probably",
        "rather", "really", "second", "seeing", "several", "should", "simply",
        "something", "sometimes", "started", "states", "story", "taking",
        "things", "thinking", "though", "thought", "through", "together",
        "towards", "turned", "until", "using", "wanted", "waters", "without",
        "woman", "women", "worked", "working", "written", "young",
    )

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

    fun shouldRejoinSplitWord(
        left: String,
        right: String,
        acrossLineBreak: Boolean = false,
    ): Boolean {
        if (left.length < 2 || right.isEmpty()) return false
        if (!left.all { it.isLetter() } || !right.all { it.isLetter() }) return false
        if (!right.first().isLowerCase()) return false
        if (left.all { it.isUpperCase() }) return false

        val leftLower = left.lowercase()
        val rightLower = right.lowercase()

        if (rightLower in boundSuffixes) {
            return leftLower !in validShortWords
        }

        if (right.length == 1) {
            return rightLower != "a" &&
                rightLower != "i" &&
                leftLower !in sectionLabelWords &&
                leftLower !in validShortWords
        }

        val maxLeftLen = if (acrossLineBreak) 10 else 5
        if (left.length in 2..maxLeftLen &&
            leftLower !in validShortWords &&
            rightLower !in standaloneRightWords &&
            rightLower.any { it in "aeiouy" }
        ) {
            return true
        }
        return false
    }

    /**
     * Rejoins mid-word splits left inside a single line or paragraph by PDF glyph spacing
     * (e.g., "Eigh teenth" -> "Eighteenth", "Ser pent" -> "Serpent", "Vom iting" -> "Vomiting").
     */
    fun rejoinInlineSplitWords(text: String): String {
        var current = text
        repeat(2) {
            var changed = false
            val updated = inlineSplitWordRegex.replace(current) { match ->
                val left = match.groupValues[1]
                val right = match.groupValues[2]
                if (shouldRejoinSplitWord(left, right, acrossLineBreak = false)) {
                    changed = true
                    "$left$right"
                } else {
                    match.value
                }
            }
            current = updated
            if (!changed) return current
        }
        return current
    }

    private fun mergeIntoParagraphs(lines: List<String>): List<String> {
        val paragraphs = mutableListOf<String>()
        val buffer = StringBuilder()

        fun flush() {
            val text = rejoinInlineSplitWords(buffer.toString().trim())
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

            // Rejoin non-hyphenated mid-word line-wrap splits (e.g., "Eigh\nteenth" -> "Eighteenth")
            val trailingWord = current.takeLastWhile { it.isLetter() }
            val leadingWord = line.takeWhile { it.isLetter() }
            val hasWordBoundaryBeforeTrailing = trailingWord.isNotEmpty() &&
                (current.length == trailingWord.length ||
                    current[current.length - trailingWord.length - 1].isWhitespace())
            if (trailingWord.length >= 2 &&
                hasWordBoundaryBeforeTrailing &&
                leadingWord.isNotEmpty() &&
                shouldRejoinSplitWord(trailingWord, leadingWord, acrossLineBreak = true)
            ) {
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
