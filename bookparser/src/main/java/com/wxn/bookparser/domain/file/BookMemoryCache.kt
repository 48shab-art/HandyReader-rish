package com.wxn.bookparser.domain.file

import android.util.LruCache
import com.wxn.base.bean.BookChapter
import com.wxn.base.bean.ReaderText

/**
 * Lightweight singleton in-memory LRU cache holding the last 3 opened books'
 * chapter list and parsed active chapter so warm re-opens skip disk parsing.
 */
object BookMemoryCache {

    data class Entry(
        val bookId: Long,
        val filePath: String,
        val chapters: List<BookChapter>,
        val activeChapterIndex: Int,
        val activeChapterData: List<ReaderText>,
    )

    private const val MAX_BOOKS = 3
    private val cache = LruCache<Long, Entry>(MAX_BOOKS)

    @Synchronized
    fun getChapters(bookId: Long, filePath: String? = null): List<BookChapter>? {
        if (bookId <= 0L) return null
        val entry = cache.get(bookId) ?: return null
        if (!filePath.isNullOrBlank() && entry.filePath.isNotBlank() && entry.filePath != filePath) {
            return null
        }
        return entry.chapters.takeIf { it.isNotEmpty() }
    }

    @Synchronized
    fun putChapters(bookId: Long, filePath: String, chapters: List<BookChapter>) {
        if (bookId <= 0L || chapters.isEmpty()) return
        val existing = cache.get(bookId)
        val updated = if (existing != null && existing.filePath == filePath) {
            existing.copy(chapters = chapters.toList())
        } else {
            Entry(
                bookId = bookId,
                filePath = filePath,
                chapters = chapters.toList(),
                activeChapterIndex = -1,
                activeChapterData = emptyList(),
            )
        }
        cache.put(bookId, updated)
    }

    @Synchronized
    fun getActiveChapterData(
        bookId: Long,
        chapterIndex: Int,
        filePath: String? = null,
    ): List<ReaderText>? {
        if (bookId <= 0L || chapterIndex < 0) return null
        val entry = cache.get(bookId) ?: return null
        if (!filePath.isNullOrBlank() && entry.filePath.isNotBlank() && entry.filePath != filePath) {
            return null
        }
        if (entry.activeChapterIndex != chapterIndex || entry.activeChapterData.isEmpty()) {
            return null
        }
        return entry.activeChapterData
    }

    @Synchronized
    fun putActiveChapterData(
        bookId: Long,
        filePath: String,
        chapterIndex: Int,
        data: List<ReaderText>,
    ) {
        if (bookId <= 0L || chapterIndex < 0 || data.isEmpty()) return
        val existing = cache.get(bookId)
        val updated = if (existing != null && existing.filePath == filePath) {
            existing.copy(
                activeChapterIndex = chapterIndex,
                activeChapterData = data.toList(),
            )
        } else {
            Entry(
                bookId = bookId,
                filePath = filePath,
                chapters = emptyList(),
                activeChapterIndex = chapterIndex,
                activeChapterData = data.toList(),
            )
        }
        cache.put(bookId, updated)
    }

    @Synchronized
    fun invalidate(bookId: Long) {
        if (bookId > 0L) {
            cache.remove(bookId)
        }
    }

    @Synchronized
    fun invalidateByPath(filePath: String?) {
        if (filePath.isNullOrBlank()) return
        val snapshot = cache.snapshot()
        for ((key, entry) in snapshot) {
            if (entry.filePath == filePath) {
                cache.remove(key)
            }
        }
    }
}
