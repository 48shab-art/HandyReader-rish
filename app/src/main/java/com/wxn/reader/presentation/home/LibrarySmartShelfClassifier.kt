package com.wxn.reader.presentation.home

import android.net.Uri
import com.wxn.base.bean.Book

data class SmartAutoShelf(
    val id: String,
    val label: String,
    val bookIds: Set<Long>,
)

data class LibraryFilterState(
    val formats: Set<String> = emptySet(),
    val origins: Set<String> = emptySet(),
    val offlineAudioOnly: Boolean = false,
) {
    val isEmpty: Boolean
        get() = formats.isEmpty() && origins.isEmpty() && !offlineAudioOnly

    val activeCount: Int
        get() = formats.size + origins.size + (if (offlineAudioOnly) 1 else 0)
}

data class LibraryFilterOptions(
    val availableFormats: List<String> = emptyList(),
    val availableOrigins: List<String> = emptyList(),
    val hasOfflineAudioBooks: Boolean = false,
)

object LibrarySmartShelfClassifier {

    const val AUTO_WHATSAPP_ID = "auto_whatsapp"
    const val AUTO_STUDY_ID = "auto_study"
    const val AUTO_NOVELS_ID = "auto_novels"
    const val AUTO_DOCUMENTS_ID = "auto_documents"

    private val STUDY_KEYWORDS = listOf(
        "ncert", "class", "sem", "b.com", "bcom", "accounts", "stat",
        "civics", "notes", "unit", "syllabus", "exam", "question",
        "assignment", "textbook",
    )

    private val NOVEL_KEYWORDS = listOf(
        "volume", "vol", "book", "part",
    )

    private val DOCUMENT_KEYWORDS = listOf(
        "receipt", "ticket", "invoice", "bill", "marksheet", "form", "resume",
    )

    fun classifyFormat(book: Book): String {
        val rawType = book.fileType.trim().lowercase()
        val ext = book.filePath
            .substringBefore('?')
            .substringAfterLast('.', "")
            .trim()
            .lowercase()
        val normalized = when {
            rawType == "markdown" || ext == "md" || ext == "markdown" -> "md"
            rawType.isNotEmpty() && rawType != "unknown" -> rawType
            ext.isNotEmpty() -> ext
            else -> ""
        }
        return when (normalized) {
            "epub" -> "EPUB"
            "pdf" -> "PDF"
            "md" -> "MD"
            "txt" -> "TXT"
            "html", "htm", "xhtml" -> "HTML"
            "mobi" -> "MOBI"
            "azw3", "azw" -> "AZW3"
            "fb2" -> "FB2"
            "" -> "OTHER"
            else -> normalized.uppercase()
        }
    }

    fun classifyOrigin(book: Book): String {
        val decodedPath = runCatching { Uri.decode(book.filePath) }.getOrDefault(book.filePath)
        val combined = "$decodedPath ${book.source}".lowercase()
        if (combined.contains("whatsapp")) {
            return "WhatsApp"
        }
        val src = book.source.trim().lowercase()
        if (src == "created" || src == "note" || src == "new" || decodedPath.contains("/created_books/", ignoreCase = true)) {
            return "Created Notes"
        }
        if (combined.contains("download")) {
            return "Downloads"
        }
        val clean = decodedPath.substringBefore('?').substringBefore('#')
        val parentSegment = clean
            .substringBeforeLast('/', "")
            .substringAfterLast('/', "")
            .substringAfterLast(':', "")
            .trim()
        if (parentSegment.isNotBlank() &&
            !parentSegment.equals("files", ignoreCase = true) &&
            !parentSegment.equals("imported_books", ignoreCase = true) &&
            !parentSegment.equals("books", ignoreCase = true) &&
            !parentSegment.equals("primary", ignoreCase = true) &&
            !parentSegment.equals("document", ignoreCase = true) &&
            parentSegment.length <= 24
        ) {
            return parentSegment
        }
        return if (src == "opds") "Online Library" else "Local Files"
    }

    fun computeFilterOptions(
        books: List<Book>,
        downloadedAudioBookIds: Set<Long>,
    ): LibraryFilterOptions {
        if (books.isEmpty()) return LibraryFilterOptions()
        val formats = books.mapTo(LinkedHashSet()) { classifyFormat(it) }
            .filter { it != "OTHER" }
            .sorted()
        val origins = books.mapTo(LinkedHashSet()) { classifyOrigin(it) }
            .sorted()
        val hasAudio = books.any { it.id in downloadedAudioBookIds }
        return LibraryFilterOptions(
            availableFormats = formats,
            availableOrigins = origins,
            hasOfflineAudioBooks = hasAudio,
        )
    }

    /**
     * Generates at most 2 lightweight on-device smart auto-chips when Library has >= 3 books.
     * Zero AI/API calls; runs cleanly on Dispatchers.Default.
     */
    fun computeSmartAutoShelves(
        books: List<Book>,
        dismissedIds: Set<String>,
    ): List<SmartAutoShelf> {
        if (books.size < 3) return emptyList()
        val result = ArrayList<SmartAutoShelf>(2)

        // 1. Source-first auto-chip: WhatsApp
        if (AUTO_WHATSAPP_ID !in dismissedIds) {
            val waIds = books.filter { classifyOrigin(it) == "WhatsApp" }.map { it.id }.toSet()
            if (waIds.isNotEmpty()) {
                result.add(SmartAutoShelf(AUTO_WHATSAPP_ID, "✦ WhatsApp", waIds))
            }
        }
        if (result.size >= 2) return result

        // Precompute shared 2-word title prefixes for series detection ("Novels")
        val prefixCounts = HashMap<String, Int>()
        val bookPrefix = HashMap<Long, String>(books.size)
        for (book in books) {
            val words = book.title
                .lowercase()
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .trim()
                .split(Regex("\\s+"))
                .filter { it.length >= 2 }
            if (words.size >= 2) {
                val p2 = words.take(2).joinToString(" ")
                bookPrefix[book.id] = p2
                prefixCounts[p2] = (prefixCounts[p2] ?: 0) + 1
            }
        }

        val candidates = ArrayList<SmartAutoShelf>(3)

        if (AUTO_STUDY_ID !in dismissedIds) {
            val studyIds = books.filter { book ->
                val text = "${book.title} ${book.filePath}".lowercase()
                STUDY_KEYWORDS.any { kw -> matchesWordOrSub(text, kw) }
            }.map { it.id }.toSet()
            if (studyIds.size >= 2) {
                candidates.add(SmartAutoShelf(AUTO_STUDY_ID, "✦ Study", studyIds))
            }
        }

        if (AUTO_NOVELS_ID !in dismissedIds) {
            val novelIds = books.filter { book ->
                val fmt = classifyFormat(book)
                val text = "${book.title} ${book.filePath}".lowercase()
                val prefixShared = (bookPrefix[book.id]?.let { (prefixCounts[it] ?: 0) >= 2 }) == true
                fmt == "EPUB" || prefixShared || NOVEL_KEYWORDS.any { kw -> matchesWordOrSub(text, kw) }
            }.map { it.id }.toSet()
            if (novelIds.size >= 2) {
                candidates.add(SmartAutoShelf(AUTO_NOVELS_ID, "✦ Novels", novelIds))
            }
        }

        if (AUTO_DOCUMENTS_ID !in dismissedIds) {
            val docIds = books.filter { book ->
                val fmt = classifyFormat(book)
                val text = "${book.title} ${book.filePath}".lowercase()
                val shortPdf = fmt == "PDF" && (book.numberOfPages ?: 0) in 1..3
                shortPdf || DOCUMENT_KEYWORDS.any { kw -> matchesWordOrSub(text, kw) }
            }.map { it.id }.toSet()
            if (docIds.size >= 2) {
                candidates.add(SmartAutoShelf(AUTO_DOCUMENTS_ID, "✦ Documents", docIds))
            }
        }

        // Fill remaining slots (total strictly <= 2) with the largest matching groups
        val remainingSlots = 2 - result.size
        candidates
            .sortedByDescending { it.bookIds.size }
            .take(remainingSlots)
            .forEach { result.add(it) }

        return result
    }

    private fun matchesWordOrSub(haystack: String, keyword: String): Boolean {
        if (keyword.length <= 4) {
            return Regex("(^|[^a-z0-9])${Regex.escape(keyword)}([^a-z0-9]|$)").containsMatchIn(haystack)
        }
        return haystack.contains(keyword)
    }
}
