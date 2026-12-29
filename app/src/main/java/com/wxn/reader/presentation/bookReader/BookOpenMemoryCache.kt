package com.wxn.reader.presentation.bookReader

import android.util.LruCache
import com.wxn.base.bean.Book
import com.wxn.base.bean.BookChapter
import com.wxn.bookread.data.model.TextChapter

/**
 * Lightweight singleton in-memory LruCache of the last 3 opened books' chapter list
 * and paginated active chapter so warm re-opens skip disk parsing and cover spinner (<150ms).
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

    private const val MAX_BOOKS = 5
    private val cache = LruCache<Long, WarmBookEntry>(MAX_BOOKS)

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
    }

    @Synchronized
    fun invalidate(bookId: Long) {
        if (bookId > 0L) {
            cache.remove(bookId)
        }
    }
}
