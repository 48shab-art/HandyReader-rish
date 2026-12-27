package com.wxn.reader.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import com.wxn.base.bean.Book
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Generates an editorial cover Bitmap (theme gradient + crisp serif title + subtle spine/frame)
 * for coverless books (including .epub, .pdf, .mobi, .txt, .md) and MediaSession artwork fallback.
 */
object EditorialCoverGenerator {

    private const val REGISTRY_PREFS = "handyreader_editorial_cover_registry"
    private const val KEY_AUTO_COVERS = "auto_generated_cover_names"
    private val autoCoverCache = ConcurrentHashMap<String, Boolean>()

    private data class GradientPalette(
        val topColor: Int,
        val bottomColor: Int,
        val accentColor: Int,
    )

    private val editorialPalettes = listOf(
        GradientPalette(0xFF1E293B.toInt(), 0xFF0F172A.toInt(), 0xFFE2E8F0.toInt()), // Midnight Slate
        GradientPalette(0xFF1F3A3D.toInt(), 0xFF0F2022.toInt(), 0xFFD9E8E5.toInt()), // Deep Forest Teal
        GradientPalette(0xFF3E2723.toInt(), 0xFF1F120F.toInt(), 0xFFF3E5AB.toInt()), // Espresso Parchment
        GradientPalette(0xFF312E59.toInt(), 0xFF1A1833.toInt(), 0xFFE0DEFA.toInt()), // Indigo Ink
        GradientPalette(0xFF4A2535.toInt(), 0xFF26111B.toInt(), 0xFFF7D9E3.toInt()), // Burgundy Linen
        GradientPalette(0xFF2D3A2E.toInt(), 0xFF162017.toInt(), 0xFFDCE8DC.toInt()), // Moss Folio
        GradientPalette(0xFF3C3226.toInt(), 0xFF1F1912.toInt(), 0xFFF0DFC8.toInt()), // Warm Umber
    )

    /**
     * Exposes the deterministic hash palette (`topColor, bottomColor, accentColor`) so Compose
     * 1:1 square auto-covers match [EditorialCoverGenerator] bitmaps exactly.
     */
    fun resolvePaletteColors(
        title: String,
        themeStartColor: Int? = null,
        themeEndColor: Int? = null,
    ): Triple<Int, Int, Int> {
        val p = pickPalette(title, themeStartColor, themeEndColor)
        return Triple(p.topColor, p.bottomColor, p.accentColor)
    }

    fun generateCoverBitmap(
        title: String,
        author: String = "",
        fileType: String = "",
        themeStartColor: Int? = null,
        themeEndColor: Int? = null,
        width: Int = 600,
        height: Int = 900,
    ): Bitmap {
        val safeW = width.coerceAtLeast(240)
        val safeH = height.coerceAtLeast(360)
        val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val palette = pickPalette(title, themeStartColor, themeEndColor)

        // 1. Background editorial gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                safeW.toFloat() * 0.35f,
                safeH.toFloat(),
                palette.topColor,
                palette.bottomColor,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, safeW.toFloat(), safeH.toFloat(), bgPaint)

        // 2. Subtle top-right ambient glow
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                safeW.toFloat(),
                0f,
                0f,
                safeH * 0.55f,
                Color.argb(38, 255, 255, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, safeW.toFloat(), safeH.toFloat(), glowPaint)

        // 3. Subtle book spine crease on the left edge
        val spinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                safeW * 0.07f,
                0f,
                Color.argb(65, 0, 0, 0),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, safeW * 0.07f, safeH.toFloat(), spinePaint)

        // 4. Thin editorial inset frame
        val inset = safeW * 0.085f
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (safeW * 0.004f).coerceAtLeast(1.5f)
            color = Color.argb(68, Color.red(palette.accentColor), Color.green(palette.accentColor), Color.blue(palette.accentColor))
        }
        canvas.drawRoundRect(
            RectF(inset, inset, safeW - inset, safeH - inset),
            safeW * 0.02f,
            safeW * 0.02f,
            borderPaint,
        )

        val contentLeft = inset + safeW * 0.07f
        val contentWidth = (safeW - contentLeft * 2f).toInt().coerceAtLeast(100)

        // 5. Top format label / editorial rule
        val badgeText = fileType.trim().uppercase().takeIf { it.isNotEmpty() } ?: "READER"
        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(190, Color.red(palette.accentColor), Color.green(palette.accentColor), Color.blue(palette.accentColor))
            textSize = safeW * 0.036f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.18f
        }
        val badgeY = inset + safeH * 0.085f
        canvas.drawText(badgeText, contentLeft, badgeY, badgePaint)

        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(115, Color.red(palette.accentColor), Color.green(palette.accentColor), Color.blue(palette.accentColor))
            strokeWidth = (safeW * 0.005f).coerceAtLeast(2f)
        }
        val topRuleY = badgeY + safeH * 0.028f
        canvas.drawLine(contentLeft, topRuleY, contentLeft + safeW * 0.16f, topRuleY, rulePaint)

        // 6. Editorial Serif Title (centered vertically in upper-middle band)
        val displayTitle = title.trim().ifEmpty { "Untitled" }
        val titleSize = when {
            displayTitle.length <= 16 -> safeW * 0.105f
            displayTitle.length <= 36 -> safeW * 0.088f
            else -> safeW * 0.072f
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 246, 240)
            textSize = titleSize
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            setShadowLayer(safeW * 0.01f, 0f, safeW * 0.004f, Color.argb(90, 0, 0, 0))
        }
        val titleLayout = StaticLayout.Builder
            .obtain(displayTitle, 0, displayTitle.length, titlePaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.15f)
            .setMaxLines(5)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        val titleTop = topRuleY + safeH * 0.09f
        canvas.save()
        canvas.translate(contentLeft, titleTop)
        titleLayout.draw(canvas)
        canvas.restore()

        // 7. Bottom author / footer rule
        val bottomRuleY = safeH - inset - safeH * 0.11f
        canvas.drawLine(contentLeft, bottomRuleY, safeW - contentLeft, bottomRuleY, rulePaint)

        val footerText = author.trim().ifEmpty { "HandyReader Edition" }
        val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(205, Color.red(palette.accentColor), Color.green(palette.accentColor), Color.blue(palette.accentColor))
            textSize = safeW * 0.042f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val authorLayout = StaticLayout.Builder
            .obtain(footerText, 0, footerText.length, authorPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(1)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
        canvas.save()
        canvas.translate(contentLeft, bottomRuleY + safeH * 0.025f)
        authorLayout.draw(canvas)
        canvas.restore()

        return bitmap
    }

    /**
     * Dedicated 1:1 square centered-title editorial cover for Outer Player & Mini-Bar masking.
     * Reserves >=20% safe padding on all 4 sides so scalloped shapes (SoftBurst, Clover, Cookie)
     * never clip or slice the title text.
     */
    fun generateSquareCoverBitmap(
        title: String,
        author: String = "",
        fileType: String = "",
        themeStartColor: Int? = null,
        themeEndColor: Int? = null,
        size: Int = 600,
    ): Bitmap {
        val safeSize = size.coerceAtLeast(240)
        val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val palette = pickPalette(title, themeStartColor, themeEndColor)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                safeSize.toFloat() * 0.7f,
                safeSize.toFloat(),
                palette.topColor,
                palette.bottomColor,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, safeSize.toFloat(), safeSize.toFloat(), bgPaint)

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                safeSize.toFloat(),
                0f,
                0f,
                safeSize * 0.75f,
                Color.argb(44, 255, 255, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, safeSize.toFloat(), safeSize.toFloat(), glowPaint)

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (safeSize * 0.004f).coerceAtLeast(1.5f)
            color = Color.argb(
                64,
                Color.red(palette.accentColor),
                Color.green(palette.accentColor),
                Color.blue(palette.accentColor),
            )
        }
        canvas.drawCircle(safeSize * 0.5f, safeSize * 0.5f, safeSize * 0.36f, ringPaint)

        // Safe zone >= 20% padding on all sides
        val pad = safeSize * 0.20f
        val contentWidth = (safeSize - pad * 2f).toInt().coerceAtLeast(80)

        val displayTitle = title.trim().ifEmpty { "Untitled" }
        val titleSize = when {
            displayTitle.length <= 14 -> safeSize * 0.095f
            displayTitle.length <= 32 -> safeSize * 0.076f
            else -> safeSize * 0.062f
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 246, 240)
            textSize = titleSize
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            setShadowLayer(safeSize * 0.01f, 0f, safeSize * 0.004f, Color.argb(95, 0, 0, 0))
        }
        val titleLayout = StaticLayout.Builder
            .obtain(displayTitle, 0, displayTitle.length, titlePaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.15f)
            .setMaxLines(4)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        val subtitleText = author.trim().ifEmpty { fileType.trim().uppercase() }
        val subtitleHeight = if (subtitleText.isNotEmpty()) safeSize * 0.068f else 0f
        val blockHeight = titleLayout.height + subtitleHeight
        val startY = ((safeSize - blockHeight) * 0.5f).coerceAtLeast(pad)

        canvas.save()
        canvas.translate(pad, startY)
        titleLayout.draw(canvas)
        canvas.restore()

        if (subtitleText.isNotEmpty()) {
            val ruleY = startY + titleLayout.height + safeSize * 0.024f
            val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(
                    115,
                    Color.red(palette.accentColor),
                    Color.green(palette.accentColor),
                    Color.blue(palette.accentColor),
                )
                strokeWidth = (safeSize * 0.0045f).coerceAtLeast(1.5f)
            }
            canvas.drawLine(safeSize * 0.42f, ruleY, safeSize * 0.58f, ruleY, rulePaint)

            val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(
                    205,
                    Color.red(palette.accentColor),
                    Color.green(palette.accentColor),
                    Color.blue(palette.accentColor),
                )
                textSize = safeSize * 0.034f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val subLayout = StaticLayout.Builder
                .obtain(subtitleText, 0, subtitleText.length, subPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(1)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
            canvas.save()
            canvas.translate(pad, ruleY + safeSize * 0.018f)
            subLayout.draw(canvas)
            canvas.restore()
        }

        return bitmap
    }

    fun needsGeneratedCover(coverImage: String?): Boolean {
        val trimmed = coverImage?.trim().orEmpty()
        if (trimmed.isEmpty()) return true
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("content://", ignoreCase = true)
        ) {
            return false
        }
        val path = if (trimmed.startsWith("file://")) trimmed.removePrefix("file://") else trimmed
        val file = File(path)
        return !file.exists() || file.length() <= 0L
    }

    /**
     * Detects whether [coverImage] is missing or was auto-generated by [EditorialCoverGenerator]
     * (including pre-Stage-3 600x900 editorial covers inside `filesDir/covers/`).
     */
    fun isAutoGeneratedCover(
        context: Context,
        coverImage: String?,
        fileType: String = "",
    ): Boolean {
        if (needsGeneratedCover(coverImage)) return true
        val trimmed = coverImage!!.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("content://", ignoreCase = true)
        ) {
            return false
        }
        val path = if (trimmed.startsWith("file://")) trimmed.removePrefix("file://") else trimmed
        val cacheKey = "$path|${fileType.lowercase()}"
        autoCoverCache[cacheKey]?.let { return it }

        val file = File(path)
        val name = file.name
        val prefs = context.applicationContext.getSharedPreferences(REGISTRY_PREFS, Context.MODE_PRIVATE)
        val registered = prefs.getStringSet(KEY_AUTO_COVERS, emptySet()).orEmpty()
        val ext = fileType.trim().lowercase()
        val inCoversDir = path.contains("/covers/")
        val detected = when {
            name in registered -> true
            inCoversDir && ext in setOf("txt", "md", "markdown") -> true
            inCoversDir -> runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, opts)
                opts.outWidth == 600 && opts.outHeight == 900
            }.getOrDefault(false)
            else -> false
        }
        autoCoverCache[cacheKey] = detected
        return detected
    }

    private fun recordAutoGeneratedCover(context: Context, savedPath: String) {
        val name = File(savedPath).name
        if (name.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(REGISTRY_PREFS, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_AUTO_COVERS, emptySet()).orEmpty().toMutableSet()
        if (existing.add(name)) {
            prefs.edit().putStringSet(KEY_AUTO_COVERS, existing).apply()
        }
        autoCoverCache.keys.removeAll { it.startsWith("$savedPath|") }
    }

    /**
     * Ensures any coverless book (including .epub, .pdf, .mobi, .fb2, .html, .txt, .md)
     * has a generated editorial cover saved to disk.
     * Returns the existing valid cover path, or the newly saved cover file path.
     */
    fun ensureCoverForBook(
        context: Context,
        book: Book,
        themeStartColor: Int? = null,
        themeEndColor: Int? = null,
    ): String? {
        if (!needsGeneratedCover(book.coverImage)) {
            return book.coverImage
        }
        val ext = book.fileType.trim().lowercase()
        val pathExt = book.filePath.substringAfterLast('.', "").substringBefore('?').lowercase()
        val bmp = generateCoverBitmap(
            title = book.title,
            author = book.author,
            fileType = ext.ifEmpty { pathExt },
            themeStartColor = themeStartColor,
            themeEndColor = themeEndColor,
        )
        return try {
            ImageUtils.saveCoverImage(bmp, book.filePath, context)?.also { savedPath ->
                recordAutoGeneratedCover(context, savedPath)
            }
        } finally {
            bmp.recycle()
        }
    }

    /**
     * Backwards-compatible delegate for [ensureCoverForBook].
     */
    fun ensureCoverForTextBook(
        context: Context,
        book: Book,
        themeStartColor: Int? = null,
        themeEndColor: Int? = null,
    ): String? = ensureCoverForBook(
        context = context,
        book = book,
        themeStartColor = themeStartColor,
        themeEndColor = themeEndColor,
    )

    private fun pickPalette(
        title: String,
        themeStartColor: Int?,
        themeEndColor: Int?,
    ): GradientPalette {
        if (themeStartColor != null && themeEndColor != null) {
            return GradientPalette(
                topColor = darkenForContrast(themeStartColor),
                bottomColor = darkenForContrast(themeEndColor),
                accentColor = 0xFFF2EDE4.toInt(),
            )
        }
        val hash = abs(title.hashCode().let { if (it == Int.MIN_VALUE) 0 else it })
        return editorialPalettes[hash % editorialPalettes.size]
    }

    private fun darkenForContrast(color: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hsv[2] = hsv[2].coerceIn(0.14f, 0.42f)
        hsv[1] = hsv[1].coerceAtLeast(0.18f)
        return Color.HSVToColor(255, hsv)
    }
}
