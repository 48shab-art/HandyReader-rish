package com.wxn.reader.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.wxn.base.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import kotlin.math.ceil
import kotlin.math.min

class PdfBitmapConverter @Inject constructor(
    private val context: Context
) {
    private val renderMutex = Mutex()
    private var openUri: Uri? = null
    private var openDescriptor: ParcelFileDescriptor? = null
    private var openRenderer: PdfRenderer? = null

    private fun closeSessionLocked() {
        runCatching { openRenderer?.close() }
        runCatching { openDescriptor?.close() }
        openRenderer = null
        openDescriptor = null
        openUri = null
    }

    private fun ensureRendererLocked(contentUri: Uri): PdfRenderer {
        val current = openRenderer
        if (current != null && openUri == contentUri) {
            return current
        }
        closeSessionLocked()
        val descriptor = context.contentResolver.openFileDescriptor(contentUri, "r")
            ?: throw IOException("Unable to open PDF file")
        return try {
            val renderer = PdfRenderer(descriptor)
            openUri = contentUri
            openDescriptor = descriptor
            openRenderer = renderer
            renderer
        } catch (t: Throwable) {
            runCatching { descriptor.close() }
            throw t
        }
    }

    suspend fun close() {
        withContext(Dispatchers.IO) {
            renderMutex.withLock {
                closeSessionLocked()
            }
        }
    }

    suspend fun getPageCount(contentUri: Uri): Int {
        return withContext(Dispatchers.IO) {
            renderMutex.withLock {
                try {
                    ensureRendererLocked(contentUri).pageCount
                } catch (e: Exception) {
                    closeSessionLocked()
                    try {
                        ensureRendererLocked(contentUri).pageCount
                    } catch (retryErr: Exception) {
                        throw IOException("Failed to get page count: ${retryErr.message}", retryErr)
                    }
                }
            }
        }
    }

    /**
     * Renders a PDF page into a Bitmap using a persistent [PdfRenderer] session so sequential
     * page renders avoid reopening the file descriptor every time.
     *
     * @param qualityScale Multiplier against display dimensions (`1.0f` for instant preview, `2.0f` for sharp text).
     */
    suspend fun pdfToBitmap(
        contentUri: Uri,
        pageIndex: Int,
        displayWidth: Int = 0,
        displayHeight: Int = 0,
        qualityScale: Float = 2.0f,
    ): Bitmap {
        return withContext(Dispatchers.IO) {
            renderMutex.withLock {
                renderPageLocked(contentUri, pageIndex, displayWidth, displayHeight, qualityScale)
            }
        }
    }

    private fun renderPageLocked(
        contentUri: Uri,
        pageIndex: Int,
        displayWidth: Int,
        displayHeight: Int,
        qualityScale: Float,
    ): Bitmap {
        val renderer = try {
            ensureRendererLocked(contentUri)
        } catch (e: Exception) {
            closeSessionLocked()
            ensureRendererLocked(contentUri)
        }
        if (pageIndex < 0 || pageIndex >= renderer.pageCount) {
            throw IndexOutOfBoundsException("Invalid page index: $pageIndex")
        }
        return try {
            renderer.openPage(pageIndex).use { page ->
                renderOpenedPage(page, pageIndex, displayWidth, displayHeight, qualityScale)
            }
        } catch (e: IllegalStateException) {
            // Reopen once if system/content provider invalidated the cached FD
            closeSessionLocked()
            val freshRenderer = ensureRendererLocked(contentUri)
            freshRenderer.openPage(pageIndex).use { page ->
                renderOpenedPage(page, pageIndex, displayWidth, displayHeight, qualityScale)
            }
        }
    }

    private fun renderOpenedPage(
        page: PdfRenderer.Page,
        pageIndex: Int,
        displayWidth: Int,
        displayHeight: Int,
        qualityScale: Float,
    ): Bitmap {
        val maxDim = getDeviceMaxBitmapDimension()
        val pageW = page.width.toFloat()
        val pageH = page.height.toFloat()
        val mult = qualityScale.coerceIn(0.5f, 2.5f)

        val targetW = if (displayWidth > 0) (displayWidth * mult) else maxDim.toFloat()
        val targetH = if (displayHeight > 0) (displayHeight * mult) else maxDim.toFloat()

        val scaleByDisplay = minOf(targetW / pageW, targetH / pageH)
        val scaleByMaxDim = maxDim.toFloat() / maxOf(pageW, pageH)
        val minScale = if (mult < 1.2f) 0.5f else 1f
        val scale = minOf(scaleByDisplay, scaleByMaxDim).coerceAtLeast(minScale)

        val safeWidth = ceil(pageW * scale).toInt().coerceIn(1, maxDim)
        val safeHeight = ceil(pageH * scale).toInt().coerceIn(1, maxDim)

        Logger.d(
            "PdfBitmapConverter::render page=$pageIndex " +
                "${page.width}x${page.height} mult=${"%.2f".format(mult)} -> ${safeWidth}x${safeHeight}"
        )

        val bitmap = Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        return bitmap
    }

    companion object {
        private const val FALLBACK_MAX_BITMAP_DIMENSION = 4096

        @Volatile
        private var cachedMaxBitmapDimension: Int = 0

        /**
         * 获取设备 Canvas 单张 bitmap 安全上限（最长边像素）。
         * 与 ImageProvider.getDeviceMaxBitmapDimension() 策略一致。
         * TODO(CR-14): 后续与 ImageProvider 一起抽取到 base 模块复用。
         */
        private fun getDeviceMaxBitmapDimension(): Int {
            cachedMaxBitmapDimension.takeIf { it > 0 }?.let { return it }
            val ret = try {
                val canvas = Canvas()
                val reported = maxOf(canvas.maximumBitmapWidth, canvas.maximumBitmapHeight)
                if (reported > 0) min(reported, FALLBACK_MAX_BITMAP_DIMENSION)
                else FALLBACK_MAX_BITMAP_DIMENSION
            } catch (e: Throwable) {
                FALLBACK_MAX_BITMAP_DIMENSION
            }
            cachedMaxBitmapDimension = ret
            return ret
        }
    }
}
