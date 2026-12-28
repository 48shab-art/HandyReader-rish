package com.wxn.reader.presentation.pdfReader

import android.graphics.Bitmap
import android.util.LruCache

/**
 * Lightweight in-memory LRU cache holding pre-warmed initial PDF page bitmaps
 * so PDF opens paint immediately on Frame 1 during the open transition.
 */
object PdfInitialPageCache {
    private const val MAX_BOOKS = 3
    private val cache = LruCache<Long, Pair<Int, Bitmap>>(MAX_BOOKS)

    @Synchronized
    fun get(bookId: Long, pageIndex: Int): Bitmap? {
        if (bookId <= 0L || pageIndex < 0) return null
        val entry = cache.get(bookId) ?: return null
        if (entry.first != pageIndex) return null
        val bmp = entry.second
        if (bmp.isRecycled) {
            cache.remove(bookId)
            return null
        }
        return bmp
    }

    @Synchronized
    fun has(bookId: Long, pageIndex: Int): Boolean = get(bookId, pageIndex) != null

    @Synchronized
    fun put(bookId: Long, pageIndex: Int, bitmap: Bitmap) {
        if (bookId <= 0L || pageIndex < 0 || bitmap.isRecycled) return
        cache.put(bookId, pageIndex to bitmap)
    }

    @Synchronized
    fun invalidate(bookId: Long) {
        if (bookId > 0L) {
            cache.remove(bookId)
        }
    }
}
