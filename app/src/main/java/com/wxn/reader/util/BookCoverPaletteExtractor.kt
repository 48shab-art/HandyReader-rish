package com.wxn.reader.util

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.annotation.ColorInt
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * Material 3 seed palette extracted from a real book cover bitmap.
 */
@Immutable
data class CoverColorSeed(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val surfaceTint: Color,
    val onPrimary: Color,
    val isDark: Boolean,
    @ColorInt val dominantArgb: Int,
) {
    val primaryArgb: Int get() = primary.toArgb()
    val secondaryArgb: Int get() = secondary.toArgb()
    val tertiaryArgb: Int get() = tertiary.toArgb()
    val surfaceTintArgb: Int get() = surfaceTint.toArgb()
}

/**
 * Safe, off-main-thread book cover palette extractor backed by [Palette].
 *
 * Handles null, recycled, zero-dimension, and Android O+ hardware bitmaps safely,
 * and decodes [File] / [ByteArray] covers with power-of-two `inSampleSize` so large
 * cover art never risks an `OutOfMemoryError`.
 */
object BookCoverPaletteExtractor {

    private const val DEFAULT_TARGET_SIZE_PX = 160
    private const val DEFAULT_MAX_COLORS = 16
    private const val DARK_LUMINANCE_THRESHOLD = 0.45

    /**
     * Extracts a [CoverColorSeed] from an in-memory [Bitmap] on [Dispatchers.IO].
     * Does not recycle the caller's [bitmap].
     */
    suspend fun extractFromBitmap(
        bitmap: Bitmap?,
        maxColors: Int = DEFAULT_MAX_COLORS,
    ): CoverColorSeed? = withContext(Dispatchers.IO) {
        extractFromBitmapBlocking(bitmap = bitmap, maxColors = maxColors)
    }

    /**
     * Decodes a cover [File] using downsampled `BitmapFactory.Options.inSampleSize`
     * on [Dispatchers.IO] and extracts its [CoverColorSeed].
     */
    suspend fun extractFromFile(
        file: File?,
        targetSizePx: Int = DEFAULT_TARGET_SIZE_PX,
        maxColors: Int = DEFAULT_MAX_COLORS,
    ): CoverColorSeed? = withContext(Dispatchers.IO) {
        if (file == null || !file.isFile || !file.canRead()) return@withContext null
        var decoded: Bitmap? = null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, targetSizePx)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            decoded = BitmapFactory.decodeFile(file.absolutePath, opts)
            extractFromBitmapBlocking(bitmap = decoded, maxColors = maxColors)
        } catch (_: Throwable) {
            null
        } finally {
            decoded?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    /**
     * Convenience wrapper around [extractFromFile] for nullable file paths.
     */
    suspend fun extractFromFilePath(
        path: String?,
        targetSizePx: Int = DEFAULT_TARGET_SIZE_PX,
        maxColors: Int = DEFAULT_MAX_COLORS,
    ): CoverColorSeed? {
        if (path.isNullOrBlank()) return null
        return extractFromFile(file = File(path), targetSizePx = targetSizePx, maxColors = maxColors)
    }

    /**
     * Decodes a cover [ByteArray] using downsampled `BitmapFactory.Options.inSampleSize`
     * on [Dispatchers.IO] and extracts its [CoverColorSeed].
     */
    suspend fun extractFromBytes(
        bytes: ByteArray?,
        targetSizePx: Int = DEFAULT_TARGET_SIZE_PX,
        maxColors: Int = DEFAULT_MAX_COLORS,
    ): CoverColorSeed? = withContext(Dispatchers.IO) {
        if (bytes == null || bytes.isEmpty()) return@withContext null
        var decoded: Bitmap? = null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, targetSizePx)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            extractFromBitmapBlocking(bitmap = decoded, maxColors = maxColors)
        } catch (_: Throwable) {
            null
        } finally {
            decoded?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    /**
     * Computes a power-of-two `inSampleSize` keeping the decoded cover close to [targetSizePx].
     */
    fun computeInSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        targetSizePx: Int = DEFAULT_TARGET_SIZE_PX,
    ): Int {
        if (rawWidth <= 0 || rawHeight <= 0 || targetSizePx <= 0) return 1
        var sampleSize = 1
        val maxDim = max(rawWidth, rawHeight)
        while ((maxDim / (sampleSize * 2)) >= targetSizePx) {
            sampleSize *= 2
        }
        return sampleSize.coerceAtLeast(1)
    }

    private fun extractFromBitmapBlocking(
        bitmap: Bitmap?,
        maxColors: Int,
    ): CoverColorSeed? {
        if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return null
        }

        var softwareCopy: Bitmap? = null
        var scaledCopy: Bitmap? = null
        return try {
            val readable: Bitmap = if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                bitmap.config == Bitmap.Config.HARDWARE
            ) {
                softwareCopy = bitmap.copy(Bitmap.Config.ARGB_8888, false)
                softwareCopy ?: return null
            } else {
                bitmap
            }

            val maxDim = max(readable.width, readable.height)
            val targetForPalette = if (maxDim > DEFAULT_TARGET_SIZE_PX) {
                val scale = DEFAULT_TARGET_SIZE_PX.toFloat() / maxDim.toFloat()
                val dstW = (readable.width * scale).toInt().coerceAtLeast(1)
                val dstH = (readable.height * scale).toInt().coerceAtLeast(1)
                scaledCopy = Bitmap.createScaledBitmap(readable, dstW, dstH, true)
                scaledCopy ?: readable
            } else {
                readable
            }

            if (targetForPalette.isRecycled) return null

            val palette = Palette.from(targetForPalette)
                .maximumColorCount(maxColors.coerceIn(4, 32))
                .generate()

            palette.toCoverColorSeed()
        } catch (_: Throwable) {
            null
        } finally {
            scaledCopy?.let { if (it !== softwareCopy && it !== bitmap && !it.isRecycled) it.recycle() }
            softwareCopy?.let { if (it !== bitmap && !it.isRecycled) it.recycle() }
        }
    }

    private fun Palette.toCoverColorSeed(): CoverColorSeed? {
        val dominant = dominantSwatch
        val vibrant = vibrantSwatch
        val darkVibrant = darkVibrantSwatch
        val lightVibrant = lightVibrantSwatch
        val muted = mutedSwatch
        val darkMuted = darkMutedSwatch
        val lightMuted = lightMutedSwatch

        val primarySwatch = vibrant
            ?: darkVibrant
            ?: lightVibrant
            ?: dominant
            ?: muted
            ?: darkMuted
            ?: lightMuted
            ?: swatches.maxByOrNull { it.population }
            ?: return null

        val primaryArgb = primarySwatch.rgb
        val secondaryArgb = sequenceOf(muted, darkMuted, lightMuted, dominant, darkVibrant, lightVibrant)
            .filterNotNull()
            .firstOrNull { it.rgb != primaryArgb }
            ?.rgb
            ?: shiftHue(primaryArgb, 28f)

        val tertiaryArgb = sequenceOf(lightVibrant, darkVibrant, muted, lightMuted, darkMuted)
            .filterNotNull()
            .firstOrNull { it.rgb != primaryArgb && it.rgb != secondaryArgb }
            ?.rgb
            ?: shiftHue(primaryArgb, -42f)

        val dominantArgb = dominant?.rgb ?: primaryArgb
        val surfaceTintArgb = muted?.rgb ?: dominantArgb
        val isDark = ColorUtils.calculateLuminance(dominantArgb) < DARK_LUMINANCE_THRESHOLD
        val onPrimaryArgb = if (ColorUtils.calculateLuminance(primaryArgb) < 0.5) {
            android.graphics.Color.WHITE
        } else {
            android.graphics.Color.rgb(0x1C, 0x1B, 0x1F)
        }

        return CoverColorSeed(
            primary = Color(primaryArgb),
            secondary = Color(secondaryArgb),
            tertiary = Color(tertiaryArgb),
            surfaceTint = Color(surfaceTintArgb),
            onPrimary = Color(onPrimaryArgb),
            isDark = isDark,
            dominantArgb = dominantArgb,
        )
    }

    @ColorInt
    private fun shiftHue(@ColorInt argb: Int, deltaDegrees: Float): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        hsl[0] = (hsl[0] + deltaDegrees + 360f) % 360f
        hsl[1] = hsl[1].coerceIn(0.22f, 0.78f)
        hsl[2] = hsl[2].coerceIn(0.32f, 0.68f)
        return ColorUtils.HSLToColor(hsl)
    }
}
