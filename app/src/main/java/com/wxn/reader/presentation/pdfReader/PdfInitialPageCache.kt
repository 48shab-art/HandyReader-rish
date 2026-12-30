package com.wxn.reader.presentation.pdfReader

import android.graphics.Bitmap
import android.util.LruCache

/**
 * Byte-bounded in-memory LRU cache holding pre-warmed PDF page snapshots
 * (sharp 0.85x for Tier 1 daily PDFs, compact 0.42x for Tier 2 recent PDFs)
 * so PDF opens paint immediately on Frame 1 without risking OOM crashes.
 */
object PdfInitialPageCache {
    private val maxCacheBytes: Int by lazy {
        val heapBytes = Runtime.getRuntime().maxMemory().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        (heapBytes / 8).coerceIn(12 * 1024 * 1024, 32 * 1024 * 1024)
    }

    private val cache by lazy {
        object : LruCache<Long, Pair<Int, Bitmap>>(maxCacheBytes) {
            override fun sizeOf(key: Long, value: Pair<Int, Bitmap>): Int =
                value.second.allocationByteCount.coerceAtLeast(1)
        }
    }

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
        // Skip absurdly large bitmaps so one huge page never evicts the whole cache.
        if (bitmap.allocationByteCount > maxCacheBytes / 2) return
        cache.put(bookId, pageIndex to bitmap)
    }

    @Synchronized
    fun invalidate(bookId: Long) {
        if (bookId > 0L) {
            cache.remove(bookId)
        }
    }
}
