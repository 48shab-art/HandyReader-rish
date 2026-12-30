package com.wxn.reader.presentation.bookReader

import android.util.LruCache
import com.wxn.base.bean.Book
import com.wxn.base.bean.BookChapter
import com.wxn.bookread.data.model.TextChapter

/**
 * Tiered singleton in-memory cache inspired by feed pre-loading:
 * - Tier 1 (up to 5 books): full chapter list + paginated active TextChapter for instant warm opens.
 * - Tier 2 (up to 12 books total): lightweight chapter list & metadata so re-opens never stall on cold DB reads.
 */
object BookOpenMemoryCache {

    data class WarmBookEntry(
        val book: Book,
        val chapters: List<BookChapter>,
        val activeChapterIndex: Int,
        val activeTextChapter: TextChapter?,
        val styleVersion: Int,
        val layoutWidth: Int,
        val layoutHeight: Int,
    )

    private const val MAX_TIER1_PAGINATED = 5
    private const val MAX_BOOKS = 12
    private val cache = LruCache<Long, WarmBookEntry>(MAX_BOOKS)
    private val tier1Order = ArrayDeque<Long>()

    private fun trimTier1IfNeeded() {
        while (tier1Order.size > MAX_TIER1_PAGINATED) {
            val evictedId = tier1Order.removeFirst()
            val entry = cache.get(evictedId)
            if (entry != null && entry.activeTextChapter != null) {
                cache.put(evictedId, entry.copy(activeTextChapter = null))
            }
        }
    }

    private fun touchTier1(bookId: Long) {
        tier1Order.remove(bookId)
        tier1Order.addLast(bookId)
        trimTier1IfNeeded()
    }

    @Synchronized
    fun get(
        bookId: Long,
        expectedFilePath: String?,
        styleVersion: Int,
        layoutWidth: Int,
        layoutHeight: Int,
    ): WarmBookEntry? {
        if (bookId <= 0L) return null
        val entry = cache.get(bookId) ?: return null
        if (!expectedFilePath.isNullOrBlank()) {
            val cachedPath = entry.book.filePath
            val decodedExpected = runCatching { android.net.Uri.decode(expectedFilePath) }.getOrDefault(expectedFilePath)
            val decodedCached = runCatching { android.net.Uri.decode(cachedPath) }.getOrDefault(cachedPath)
            if (cachedPath != expectedFilePath && decodedCached != decodedExpected) {
                return null
            }
        }
        if (entry.chapters.isEmpty()) {
            return null
        }
        val styleMismatch = entry.styleVersion != styleVersion
        val layoutMismatch = layoutWidth > 0 && layoutHeight > 0 &&
            (entry.layoutWidth != layoutWidth || entry.layoutHeight != layoutHeight)
        if (styleMismatch || layoutMismatch) {
            return entry.copy(activeTextChapter = null)
        }
        return entry
    }

    @Synchronized
    fun put(
        book: Book,
        chapters: List<BookChapter>,
        activeChapterIndex: Int,
        activeTextChapter: TextChapter?,
        styleVersion: Int,
        layoutWidth: Int,
        layoutHeight: Int,
    ) {
        if (book.id <= 0L || chapters.isEmpty()) return
        val existing = cache.get(book.id)
        val resolvedChapter = activeTextChapter?.takeIf { it.pages.isNotEmpty() }
            ?: existing?.activeTextChapter?.takeIf {
                it.pages.isNotEmpty() && existing.activeChapterIndex == activeChapterIndex
            }
        cache.put(
            book.id,
            WarmBookEntry(
                book = book,
                chapters = chapters.toList(),
                activeChapterIndex = activeChapterIndex,
                activeTextChapter = resolvedChapter,
                styleVersion = styleVersion,
                layoutWidth = layoutWidth,
                layoutHeight = layoutHeight,
            ),
        )
        if (resolvedChapter != null) {
            touchTier1(book.id)
        }
    }

    @Synchronized
    fun updateProgress(
        bookId: Long,
        chapterIndex: Int,
        pageIndex: Int,
        progress: Float,
        activeTextChapter: TextChapter?,
        styleVersion: Int,
        layoutWidth: Int,
        layoutHeight: Int,
    ) {
        if (bookId <= 0L) return
        val existing = cache.get(bookId) ?: return
        val resolvedChapter = activeTextChapter?.takeIf { it.pages.isNotEmpty() }
            ?: existing.activeTextChapter?.takeIf {
                it.pages.isNotEmpty() && existing.activeChapterIndex == chapterIndex
            }
        cache.put(
            bookId,
            existing.copy(
                book = existing.book.copy(
                    scrollIndex = chapterIndex,
                    scrollOffset = pageIndex,
                    progress = progress,
                ),
                activeChapterIndex = chapterIndex,
                activeTextChapter = resolvedChapter,
                styleVersion = styleVersion,
                layoutWidth = layoutWidth,
                layoutHeight = layoutHeight,
            ),
        )
        if (resolvedChapter != null) {
            touchTier1(bookId)
        }
    }

    @Synchronized
    fun invalidate(bookId: Long) {
        if (bookId > 0L) {
            tier1Order.remove(bookId)
            cache.remove(bookId)
        }
    }
}
