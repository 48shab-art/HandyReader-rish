package com.wxn.reader.util.tts

import com.wxn.base.util.Logger
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Result of comparing two versions of a chapter/document split into logical paragraphs.
 *
 * - [unchangedIndices], [modifiedIndices], and [addedIndices] are 0-based indices into `newParagraphs`
 *   and form a disjoint partition of `newParagraphs.indices`.
 * - [removedIndices] are 0-based indices into `oldParagraphs` that have no corresponding paragraph
 *   in `newParagraphs`.
 * - [newHashes] holds the SHA-256 hash for each paragraph in `newParagraphs`.
 */
data class ParagraphDiffResult(
    val unchangedIndices: Set<Int>,
    val modifiedIndices: Set<Int>,
    val addedIndices: Set<Int>,
    val removedIndices: Set<Int>,
    val newHashes: List<String>,
)

/**
 * Lightweight per-paragraph SHA-256 hash matching helper used to preserve untouched
 * TTS audio chunks across in-place Markdown edits and chapter appends.
 *
 * Note on TTS cache discipline: this helper only tracks paragraph text identity and never
 * mutates audio polish metadata (`pcmPolished` / `polishVersion`).
 */
object ParagraphHashCacheGuard {

    private const val HASH_DIR_NAME = "paragraph_hashes"
    private const val SCHEMA_VERSION = 1
    private const val MAX_LCS_CELLS = 250_000

    private val FENCE_REGEX = Regex("""^\s{0,3}(`{3,}|~{3,})(.*)$""")
    private val HEADING_REGEX = Regex("""^\s{0,3}#{1,6}\s+.*$""")
    private val HR_REGEX = Regex("""^\s{0,3}(?:(\*\s*){3,}|(-\s*){3,}|(_\s*){3,})$""")
    private val TABLE_OPEN_REGEX = Regex("""<table\b""", RegexOption.IGNORE_CASE)
    private val TABLE_CLOSE_REGEX = Regex("""</table\s*>""", RegexOption.IGNORE_CASE)

    /**
     * Computes lowercase SHA-256 hex digest after normalizing CRLF/CR line endings and
     * trimming trailing whitespace without altering meaningful punctuation or Unicode text
     * (including Gujarati/Devanagari characters).
     */
    fun sha256(text: String): String {
        val normalized = normalizeParagraphText(text)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        val hex = CharArray(digest.size * 2)
        val digits = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            hex[i * 2] = digits[v ushr 4]
            hex[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(hex)
    }

    /**
     * Computes SHA-256 hashes for each paragraph in order.
     */
    fun hashParagraphs(paragraphs: List<String>): List<String> {
        if (paragraphs.isEmpty()) return emptyList()
        return paragraphs.map { sha256(it) }
    }

    /**
     * Splits Markdown (or hybrid Markdown + inline HTML table) content into logical paragraph
     * blocks on blank lines and structural block boundaries while preserving:
     * - ATX headings (`#` .. `######`) as standalone blocks
     * - Horizontal rules (`---`, `***`, `___`) as standalone blocks
     * - Fenced code blocks (` ``` ` / `~~~`) intact
     * - GFM pipe tables intact as single blocks
     * - Inline HTML `<table>...</table>` blocks (including nested tables) intact
     */
    fun splitMarkdownParagraphs(content: String): List<String> {
        if (content.isBlank()) return emptyList()
        val lines = content.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val blocks = ArrayList<String>()
        val buffer = ArrayList<String>()

        var fenceChar: Char? = null
        var fenceLength = 0
        var htmlTableDepth = 0
        var inPipeTable = false

        fun flushBuffer() {
            if (buffer.isEmpty()) return
            val block = buffer.joinToString("\n") { it.trimEnd() }.trim('\n').trimEnd()
            if (block.isNotBlank()) {
                blocks.add(block)
            }
            buffer.clear()
        }

        for (line in lines) {
            // 1. Inside fenced code block
            if (fenceChar != null) {
                buffer.add(line)
                val fenceMatch = FENCE_REGEX.matchEntire(line)
                if (fenceMatch != null) {
                    val marker = fenceMatch.groupValues[1]
                    val trailing = fenceMatch.groupValues[2]
                    if (marker[0] == fenceChar && marker.length >= fenceLength && trailing.isBlank()) {
                        fenceChar = null
                        fenceLength = 0
                        flushBuffer()
                    }
                }
                continue
            }

            // 2. Inside inline HTML <table> block
            if (htmlTableDepth > 0) {
                buffer.add(line)
                htmlTableDepth += TABLE_OPEN_REGEX.findAll(line).count()
                htmlTableDepth -= TABLE_CLOSE_REGEX.findAll(line).count()
                if (htmlTableDepth <= 0) {
                    htmlTableDepth = 0
                    flushBuffer()
                }
                continue
            }

            // 3. Check blank line boundary
            if (line.isBlank()) {
                inPipeTable = false
                flushBuffer()
                continue
            }

            // 4. Start of fenced code block
            val fenceMatch = FENCE_REGEX.matchEntire(line)
            if (fenceMatch != null) {
                val marker = fenceMatch.groupValues[1]
                val info = fenceMatch.groupValues[2]
                if (marker[0] != '`' || !info.contains('`')) {
                    inPipeTable = false
                    flushBuffer()
                    fenceChar = marker[0]
                    fenceLength = marker.length
                    buffer.add(line)
                    continue
                }
            }

            // 5. Start of inline HTML <table> block
            val opens = TABLE_OPEN_REGEX.findAll(line).count()
            if (opens > 0) {
                inPipeTable = false
                flushBuffer()
                val closes = TABLE_CLOSE_REGEX.findAll(line).count()
                buffer.add(line)
                val net = opens - closes
                if (net > 0) {
                    htmlTableDepth = net
                } else {
                    flushBuffer()
                }
                continue
            }

            // 6. Standalone ATX heading or horizontal rule
            if (HEADING_REGEX.matches(line) || HR_REGEX.matches(line)) {
                inPipeTable = false
                flushBuffer()
                buffer.add(line)
                flushBuffer()
                continue
            }

            // 7. GFM pipe table row grouping
            val looksLikeTableRow = isPipeTableLine(line)
            if (looksLikeTableRow) {
                if (!inPipeTable && buffer.isNotEmpty()) {
                    flushBuffer()
                }
                inPipeTable = true
                buffer.add(line)
                continue
            } else if (inPipeTable) {
                inPipeTable = false
                flushBuffer()
            }

            buffer.add(line)
        }

        flushBuffer()
        return blocks
    }

    /**
     * Diffs [oldParagraphs] against [newParagraphs] using SHA-256 content hashes with
     * prefix/suffix trimming and bounded LCS anchor matching so insertions or appends do
     * not falsely mark untouched subsequent paragraphs as modified.
     */
    fun diffParagraphs(
        oldParagraphs: List<String>,
        newParagraphs: List<String>,
    ): ParagraphDiffResult {
        val oldHashes = hashParagraphs(oldParagraphs)
        val newHashes = hashParagraphs(newParagraphs)

        if (oldHashes.isEmpty() && newHashes.isEmpty()) {
            return ParagraphDiffResult(
                unchangedIndices = emptySet(),
                modifiedIndices = emptySet(),
                addedIndices = emptySet(),
                removedIndices = emptySet(),
                newHashes = emptyList(),
            )
        }
        if (oldHashes.isEmpty()) {
            return ParagraphDiffResult(
                unchangedIndices = emptySet(),
                modifiedIndices = emptySet(),
                addedIndices = newHashes.indices.toSet(),
                removedIndices = emptySet(),
                newHashes = newHashes,
            )
        }
        if (newHashes.isEmpty()) {
            return ParagraphDiffResult(
                unchangedIndices = emptySet(),
                modifiedIndices = emptySet(),
                addedIndices = emptySet(),
                removedIndices = oldHashes.indices.toSet(),
                newHashes = emptyList(),
            )
        }

        val anchors = computeMatchedPairs(oldHashes, newHashes)
        val unchanged = LinkedHashSet<Int>(anchors.size)
        val modified = LinkedHashSet<Int>()
        val added = LinkedHashSet<Int>()
        val removed = LinkedHashSet<Int>()

        var oldCursor = 0
        var newCursor = 0
        for ((oldIdx, newIdx) in anchors) {
            classifyGap(oldCursor, oldIdx, newCursor, newIdx, modified, added, removed)
            unchanged.add(newIdx)
            oldCursor = oldIdx + 1
            newCursor = newIdx + 1
        }
        classifyGap(oldCursor, oldHashes.size, newCursor, newHashes.size, modified, added, removed)

        return ParagraphDiffResult(
            unchangedIndices = unchanged,
            modifiedIndices = modified,
            addedIndices = added,
            removedIndices = removed,
            newHashes = newHashes,
        )
    }

    /**
     * Returns SHA-256 hashes of paragraphs present in [oldContent] that were modified or
     * removed in [newContent]. Untouched paragraphs (including all paragraphs still present
     * unchanged after an append or insertion) are excluded so their cached audio stays valid.
     */
    fun findDirtyParagraphHashes(oldContent: String, newContent: String): Set<String> {
        val oldParagraphs = splitMarkdownParagraphs(oldContent)
        val newParagraphs = splitMarkdownParagraphs(newContent)
        val oldHashes = hashParagraphs(oldParagraphs)
        val newHashes = hashParagraphs(newParagraphs)
        if (oldHashes.isEmpty()) return emptySet()

        val anchors = computeMatchedPairs(oldHashes, newHashes)
        val matchedOld = HashSet<Int>(anchors.size)
        val matchedNewHashes = HashSet<String>(anchors.size)
        for ((oldIdx, newIdx) in anchors) {
            matchedOld.add(oldIdx)
            matchedNewHashes.add(newHashes[newIdx])
        }

        val dirty = LinkedHashSet<String>()
        for (i in oldHashes.indices) {
            if (i !in matchedOld) {
                val hash = oldHashes[i]
                if (hash !in matchedNewHashes) {
                    dirty.add(hash)
                }
            }
        }
        return dirty
    }

    /**
     * Returns 0-based paragraph indices in [oldContent] that were modified or removed in
     * [newContent]. Useful for mapping chapter-scoped edits to legacy chunk paragraph ranges.
     */
    fun findDirtyOldParagraphIndices(oldContent: String, newContent: String): Set<Int> {
        val oldParagraphs = splitMarkdownParagraphs(oldContent)
        val newParagraphs = splitMarkdownParagraphs(newContent)
        val oldHashes = hashParagraphs(oldParagraphs)
        val newHashes = hashParagraphs(newParagraphs)
        if (oldHashes.isEmpty()) return emptySet()

        val matchedOld = computeMatchedPairs(oldHashes, newHashes).mapTo(HashSet()) { it.first }
        return oldHashes.indices.filterTo(LinkedHashSet()) { it !in matchedOld }
    }

    /**
     * Persists a chapter's paragraph SHA-256 hash list atomically under [cacheDir].
     * Never throws on I/O failure.
     */
    fun persistChapterHashes(
        cacheDir: File,
        bookId: Long,
        chapterIndex: Int,
        hashes: List<String>,
    ) {
        if (bookId <= 0L || chapterIndex < 0) return
        try {
            val targetFile = hashFileFor(cacheDir, bookId, chapterIndex)
            targetFile.parentFile?.mkdirs()
            val arr = JSONArray()
            for (h in hashes) {
                arr.put(h)
            }
            val payload = JSONObject().apply {
                put("version", SCHEMA_VERSION)
                put("bookId", bookId)
                put("chapterIndex", chapterIndex)
                put("updatedAtMs", System.currentTimeMillis())
                put("hashes", arr)
            }.toString()

            val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
            tmpFile.writeText(payload, Charsets.UTF_8)
            if (targetFile.exists()) targetFile.delete()
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
        } catch (t: Throwable) {
            Logger.w("ParagraphHashCacheGuard: failed persisting hashes for book=$bookId ch=$chapterIndex: ${t.message}")
        }
    }

    /**
     * Loads a previously persisted paragraph SHA-256 hash list for a chapter.
     * Returns an empty list if absent, corrupt, or unreadable.
     */
    fun loadChapterHashes(
        cacheDir: File,
        bookId: Long,
        chapterIndex: Int,
    ): List<String> {
        if (bookId <= 0L || chapterIndex < 0) return emptyList()
        return try {
            val targetFile = hashFileFor(cacheDir, bookId, chapterIndex)
            if (!targetFile.exists() || !targetFile.isFile) return emptyList()
            val root = JSONObject(targetFile.readText(Charsets.UTF_8))
            val arr = root.optJSONArray("hashes") ?: return emptyList()
            val out = ArrayList<String>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "")
                if (item.isNotEmpty()) {
                    out.add(item)
                }
            }
            out
        } catch (t: Throwable) {
            Logger.w("ParagraphHashCacheGuard: failed loading hashes for book=$bookId ch=$chapterIndex: ${t.message}")
            emptyList()
        }
    }

    private fun hashFileFor(cacheDir: File, bookId: Long, chapterIndex: Int): File {
        return File(File(File(cacheDir, HASH_DIR_NAME), "$bookId"), "ch_$chapterIndex.json")
    }

    private fun normalizeParagraphText(text: String): String {
        return text
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
            .joinToString("\n") { it.trimEnd() }
            .trimEnd()
    }

    private fun isPipeTableLine(line: String): Boolean {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return false
        return trimmed.startsWith('|') && trimmed.indexOf('|', 1) > 0
    }

    private fun classifyGap(
        oldStart: Int,
        oldEnd: Int,
        newStart: Int,
        newEnd: Int,
        modified: MutableSet<Int>,
        added: MutableSet<Int>,
        removed: MutableSet<Int>,
    ) {
        val oldCount = (oldEnd - oldStart).coerceAtLeast(0)
        val newCount = (newEnd - newStart).coerceAtLeast(0)
        val paired = minOf(oldCount, newCount)
        for (i in 0 until paired) {
            modified.add(newStart + i)
        }
        for (i in paired until newCount) {
            added.add(newStart + i)
        }
        for (i in paired until oldCount) {
            removed.add(oldStart + i)
        }
    }

    /**
     * Returns sorted pairs of `(oldIndex, newIndex)` whose paragraph SHA-256 hashes match.
     */
    private fun computeMatchedPairs(
        oldHashes: List<String>,
        newHashes: List<String>,
    ): List<Pair<Int, Int>> {
        val pairs = ArrayList<Pair<Int, Int>>()

        // 1. Common prefix
        var prefix = 0
        val minSize = minOf(oldHashes.size, newHashes.size)
        while (prefix < minSize && oldHashes[prefix] == newHashes[prefix]) {
            pairs.add(prefix to prefix)
            prefix++
        }

        // 2. Common suffix
        var suffix = 0
        while (
            suffix < oldHashes.size - prefix &&
            suffix < newHashes.size - prefix &&
            oldHashes[oldHashes.size - 1 - suffix] == newHashes[newHashes.size - 1 - suffix]
        ) {
            suffix++
        }

        val oldMidStart = prefix
        val oldMidEnd = oldHashes.size - suffix
        val newMidStart = prefix
        val newMidEnd = newHashes.size - suffix

        val m = oldMidEnd - oldMidStart
        val n = newMidEnd - newMidStart

        // 3. Middle slice matching
        if (m > 0 && n > 0) {
            if (m.toLong() * n.toLong() <= MAX_LCS_CELLS.toLong()) {
                val cols = n + 1
                val dp = IntArray((m + 1) * cols)
                for (i in m - 1 downTo 0) {
                    val rowOffset = i * cols
                    val nextRowOffset = (i + 1) * cols
                    val oh = oldHashes[oldMidStart + i]
                    for (j in n - 1 downTo 0) {
                        dp[rowOffset + j] = if (oh == newHashes[newMidStart + j]) {
                            dp[nextRowOffset + j + 1] + 1
                        } else {
                            maxOf(dp[nextRowOffset + j], dp[rowOffset + j + 1])
                        }
                    }
                }
                var i = 0
                var j = 0
                while (i < m && j < n) {
                    if (oldHashes[oldMidStart + i] == newHashes[newMidStart + j]) {
                        pairs.add((oldMidStart + i) to (newMidStart + j))
                        i++
                        j++
                    } else if (dp[(i + 1) * cols + j] >= dp[i * cols + j + 1]) {
                        i++
                    } else {
                        j++
                    }
                }
            } else {
                // Bounded fallback for very large chapters: positional hash match
                val limit = minOf(m, n)
                for (k in 0 until limit) {
                    if (oldHashes[oldMidStart + k] == newHashes[newMidStart + k]) {
                        pairs.add((oldMidStart + k) to (newMidStart + k))
                    }
                }
            }
        }

        // 4. Append suffix matches in ascending order
        for (k in suffix downTo 1) {
            pairs.add((oldHashes.size - k) to (newHashes.size - k))
        }

        return pairs
    }
}
