package com.wxn.reader.presentation.home.components

import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.activity.compose.PredictiveBackHandler
import androidx.palette.graphics.Palette
import java.io.File
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Subject
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import com.wxn.base.bean.MiniBarThumbnailShape
import com.wxn.base.bean.NowPlayingSheetDefaultMode
import com.wxn.base.bean.PlayerButtonStyle
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.bookread.data.model.preference.TtsPreferences
import com.wxn.reader.R
import com.wxn.reader.presentation.bookReader.components.GboardSpeedPill
import com.wxn.reader.presentation.bookReader.components.modals.ConnectedOptionButtonGroup
import com.wxn.reader.presentation.bookReader.components.rememberTintedSurfaceTokens
import com.wxn.reader.presentation.sharedComponents.BookCover
import com.wxn.reader.service.TtsState
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.LocalAmoledBlack
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.ui.theme.Slider
import com.wxn.reader.ui.theme.SystemBarContrastEffect
import com.wxn.reader.util.EditorialCoverGenerator
import com.wxn.reader.util.tts.TtsChunkCache
import com.wxn.reader.util.tts.TtsVoiceCatalog
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Parametric scalloped radial M3 Expressive shapes for the Mini-Bar thumbnail & auto-covers.
 */
private fun radialScallopedShape(
    lobes: Int,
    baseRadiusFraction: Float,
    amplitudeFraction: Float,
    steps: Int = 120,
): Shape = object : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f
        val minDim = minOf(w, h)
        val baseR = minDim * baseRadiusFraction
        val lobeAmp = minDim * amplitudeFraction
        val path = Path()
        for (i in 0..steps) {
            val theta = (2.0 * Math.PI * i) / steps
            val r = baseR + lobeAmp * cos(lobes * theta).toFloat()
            val x = cx + r * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

val Clover4LeafShape: Shape = radialScallopedShape(lobes = 4, baseRadiusFraction = 0.44f, amplitudeFraction = 0.085f)
val Flower6LobeShape: Shape = radialScallopedShape(lobes = 6, baseRadiusFraction = 0.44f, amplitudeFraction = 0.068f)
val CookieShape: Shape = radialScallopedShape(lobes = 8, baseRadiusFraction = 0.45f, amplitudeFraction = 0.045f)
val SoftBurstShape: Shape = radialScallopedShape(lobes = 10, baseRadiusFraction = 0.43f, amplitudeFraction = 0.065f)
val SunnyShape: Shape = radialScallopedShape(lobes = 12, baseRadiusFraction = 0.42f, amplitudeFraction = 0.070f)
val SquircleShape: Shape = RoundedCornerShape(32)
val ArchShape: Shape = RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomStartPercent = 18, bottomEndPercent = 18)

val CuratedCoverArtShapes: List<Shape> = listOf(
    Clover4LeafShape,
    CookieShape,
    SoftBurstShape,
    SunnyShape,
    CircleShape,
    SquircleShape,
    ArchShape,
    Flower6LobeShape,
)

fun miniBarShapeFor(shape: MiniBarThumbnailShape): Shape = when (shape) {
    MiniBarThumbnailShape.CLOVER_4_LEAF -> Clover4LeafShape
    MiniBarThumbnailShape.COOKIE -> CookieShape
    MiniBarThumbnailShape.SOFT_BURST -> SoftBurstShape
    MiniBarThumbnailShape.SUNNY -> SunnyShape
    MiniBarThumbnailShape.CIRCLE -> CircleShape
}

private enum class NowPlayingSheetMode {
    COVER,
    TEXT,
}

private enum class OuterDockPopover {
    NONE,
    ENGINE,
    SLEEP,
}

/**
 * Pure expressive cover stage with transparent backing (zero pale-grey bounding box behind shapes):
 * - Auto-generated editorial covers: 1:1 square centered-title variant masked directly into [thumbnailShape]
 *   at 1.0x scale (zero clipping/slicing of titles into "apter").
 * - Real 2:3 EPUB/PDF/custom covers: upright 2.5D Layered Cover Art Frame at 1.0x scale (0% ugly zooming).
 */
@Composable
private fun ExpressiveSpinningCoverFrame(
    coverImage: String?,
    title: String,
    fileType: String,
    thumbnailShape: Shape,
    spinDeg: Float,
    showText: Boolean,
    layered25D: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val isAutoCover = remember(coverImage, fileType) {
        EditorialCoverGenerator.isAutoGeneratedCover(context, coverImage, fileType)
    }
    val cs = MaterialTheme.colorScheme
    val isAmoled = LocalAmoledBlack.current || cs.background == Color.Black

    Box(
        modifier = modifier.background(Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        if (isAutoCover || !showText) {
            // 1:1 auto-generated cover (or compact 42dp Mini-Bar thumbnail):
            // Transparent backing + single clean clip with zero double-layer grey box or 1.45x zoom crop.
            val (topArgb, _, _) = remember(title) {
                EditorialCoverGenerator.resolvePaletteColors(title)
            }
            if (showText && layered25D) {
                Box(
                    modifier = Modifier
                        .fillMaxSize(0.94f)
                        .graphicsLayer {
                            rotationZ = spinDeg + 14f
                            translationX = 6.dp.toPx()
                            translationY = 8.dp.toPx()
                            alpha = if (isAmoled) 0.34f else 0.24f
                        }
                        .clip(thumbnailShape)
                        .background(Color(topArgb)),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationZ = spinDeg
                        shape = thumbnailShape
                        clip = true
                    }
                    .background(Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                BookCover(
                    coverImage = coverImage,
                    title = title,
                    author = "",
                    fileType = fileType,
                    isAudiobook = true,
                    squareAutoCover = true,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            rotationZ = -spinDeg
                            scaleX = 1f
                            scaleY = 1f
                        },
                    shape = thumbnailShape,
                    showText = showText,
                    contentScale = ContentScale.Crop,
                )
            }
        } else {
            // Real 2:3 EPUB/PDF/custom cover: crisp upright 2.5D Layered Cover Art Frame (0% ugly crop)
            val depthCardColor = if (isAmoled) {
                Color(0xFF1A1B20)
            } else {
                lerp(cs.surfaceContainerHighest, cs.primaryContainer, 0.38f)
            }
            val depthCardBackColor = if (isAmoled) {
                Color(0xFF121317)
            } else {
                lerp(cs.surfaceContainerHigh, cs.secondaryContainer, 0.30f)
            }
            if (layered25D) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight(0.94f)
                        .aspectRatio(2f / 3f)
                        .graphicsLayer {
                            rotationZ = -5.5f
                            translationX = (-14).dp.toPx()
                            translationY = 6.dp.toPx()
                        }
                        .clip(RoundedCornerShape(18.dp))
                        .background(depthCardBackColor.copy(alpha = 0.72f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxHeight(0.96f)
                        .aspectRatio(2f / 3f)
                        .graphicsLayer {
                            rotationZ = 4.2f
                            translationX = 12.dp.toPx()
                            translationY = 4.dp.toPx()
                        }
                        .clip(RoundedCornerShape(18.dp))
                        .background(depthCardColor.copy(alpha = 0.85f)),
                )
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Transparent,
                shadowElevation = if (isAmoled) 0.dp else 10.dp,
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(2f / 3f),
            ) {
                BookCover(
                    coverImage = coverImage,
                    title = title,
                    author = "",
                    fileType = fileType,
                    isAudiobook = false,
                    squareAutoCover = false,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(18.dp),
                    showText = true,
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

private fun resolveDisplayBookTitle(
    bookTitle: String,
    chapterTitle: String,
    fallback: String,
): String {
    val cleanBook = bookTitle.trim().takeUnless {
        it.isBlank() || it.equals("untitled", ignoreCase = true)
    }
    if (cleanBook != null) return cleanBook
    val cleanChapter = chapterTitle.trim().takeUnless {
        it.isBlank() || it.equals("untitled", ignoreCase = true)
    }
    return cleanChapter ?: fallback
}

private fun formatNowPlayingTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return "%d:%02d".format(mins, secs)
}

private fun computeSleepRemainingBadge(
    ttsState: TtsState,
    endOfChapterArmed: Boolean,
    nowMs: Long,
): String? {
    if (endOfChapterArmed) return "Ch"
    if (ttsState.timeDuration <= 0L) return null
    val sessionDelta = if (ttsState.playSessionStartMs > 0L && ttsState.ttsPlayerStatus.isPlaying) {
        (nowMs - ttsState.playSessionStartMs).coerceAtLeast(0L)
    } else {
        0L
    }
    val remainingMs = (ttsState.timeDuration - ttsState.timePlayedMs - sessionDelta).coerceAtLeast(0L)
    if (remainingMs <= 0L) return null
    val remainingMins = ((remainingMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
    return "${remainingMins}m"
}

private suspend fun extractCoverSeedColor(
    context: android.content.Context,
    coverImage: String?,
    bookTitle: String,
    fileType: String,
): Color? = withContext(Dispatchers.IO) {
    val isAuto = EditorialCoverGenerator.isAutoGeneratedCover(context, coverImage, fileType)
    if (isAuto) {
        val (topArgb, _, _) = EditorialCoverGenerator.resolvePaletteColors(bookTitle)
        return@withContext Color(topArgb)
    }
    val rawPath = coverImage?.trim().orEmpty()
    if (rawPath.isEmpty()) {
        val (topArgb, _, _) = EditorialCoverGenerator.resolvePaletteColors(bookTitle)
        return@withContext Color(topArgb)
    }
    val cleanPath = if (rawPath.startsWith("file://")) rawPath.removePrefix("file://") else rawPath
    val file = File(cleanPath)
    if (!file.exists() || file.length() <= 0L) {
        val (topArgb, _, _) = EditorialCoverGenerator.resolvePaletteColors(bookTitle)
        return@withContext Color(topArgb)
    }
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(cleanPath, bounds)
        var sample = 1
        while (bounds.outWidth / sample > 128 || bounds.outHeight / sample > 128) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeFile(cleanPath, opts) ?: return@runCatching null
        try {
            val palette = Palette.from(bmp).maximumColorCount(12).generate()
            val argb = palette.vibrantSwatch?.rgb
                ?: palette.mutedSwatch?.rgb
                ?: palette.dominantSwatch?.rgb
                ?: return@runCatching null
            Color(argb)
        } finally {
            bmp.recycle()
        }
    }.getOrNull()
}

private fun deriveCoverAccentButtonColors(
    seedColor: Color?,
    fallbackContainer: Color,
    fallbackContent: Color,
    isDarkSurface: Boolean,
): Pair<Color, Color> {
    if (seedColor == null) return fallbackContainer to fallbackContent
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.rgb(
            (seedColor.red * 255).toInt(),
            (seedColor.green * 255).toInt(),
            (seedColor.blue * 255).toInt(),
        ),
        hsv,
    )
    hsv[1] = hsv[1].coerceIn(0.32f, 0.72f)
    hsv[2] = if (isDarkSurface) hsv[2].coerceIn(0.58f, 0.80f) else hsv[2].coerceIn(0.34f, 0.52f)
    val accent = Color(android.graphics.Color.HSVToColor(hsv))
    val onAccent = if (accent.luminance() > 0.45f) Color(0xFF141418) else Color(0xFFFBFBFB)
    return accent to onAccent
}

private fun deriveUnifiedCoverCanvasColors(
    seedColor: Color?,
    cs: ColorScheme,
    isDarkSurface: Boolean,
    isAmoled: Boolean,
): Pair<Color, Color> {
    val hsv = FloatArray(3)
    val source = seedColor ?: cs.primary
    android.graphics.Color.colorToHSV(source.toArgb(), hsv)
    if (hsv[1] < 0.08f) {
        android.graphics.Color.colorToHSV(cs.primary.toArgb(), hsv)
    }
    val hue = hsv[0]
    val baseSat = hsv[1]

    if (isAmoled) {
        val amoledTint = Color(
            android.graphics.Color.HSVToColor(
                floatArrayOf(hue, baseSat.coerceIn(0.30f, 0.65f), 0.56f),
            ),
        )
        val miniBar = lerp(Color(0xFF111116), amoledTint, 0.28f)
        return miniBar to Color.Black
    }

    if (isDarkSurface) {
        val sat = baseSat.coerceIn(0.28f, 0.48f)
        var expanded = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, 0.21f)))
        if (expanded.luminance() > 0.09f) {
            expanded = lerp(expanded, Color(0xFF0E0E12), 0.35f)
        }
        val miniTint = Color(
            android.graphics.Color.HSVToColor(
                floatArrayOf(hue, (sat + 0.06f).coerceIn(0.32f, 0.54f), 0.27f),
            ),
        )
        val miniBar = lerp(expanded, miniTint, 0.45f)
        return miniBar to expanded
    }

    // Light Mode: unmistakable pastel cover-tinted canvas clamped for crisp dark ink contrast
    val lightSat = baseSat.coerceIn(0.22f, 0.35f)
    var expanded = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, lightSat, 0.94f)))
    if (expanded.luminance() < 0.72f) {
        expanded = lerp(expanded, Color(0xFFFDFCFE), 0.36f)
    }
    val miniPastel = Color(
        android.graphics.Color.HSVToColor(
            floatArrayOf(hue, (lightSat + 0.04f).coerceIn(0.24f, 0.40f), 0.91f),
        ),
    )
    var miniBar = lerp(expanded, miniPastel, 0.35f)
    if (miniBar.luminance() < 0.68f) {
        miniBar = lerp(miniBar, Color(0xFFFDFCFE), 0.30f)
    }
    return miniBar to expanded
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MiniNowPlayingBar(
    ttsState: TtsState,
    bottomClearance: Dp,
    onPillHeightChanged: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onClose: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    onSeekToSentence: (Int) -> Unit,
    onReadAlong: () -> Unit,
    onRememberSheetMode: (String) -> Unit = {},
    playerButtonStyle: PlayerButtonStyle = PlayerButtonStyle.CLASSIC_CENTERED,
    miniBarControlStyle: String = TtsPreferences.DEFAULT_MINI_BAR_CONTROL_STYLE,
    hasGeminiKeys: Boolean = true,
    endOfChapterSleepArmed: Boolean = false,
    coverSeedEnabled: Boolean = false,
    onSelectEngine: (TTSEngineType) -> Unit = {},
    onSelectGeminiModel: (String) -> Unit = {},
    onSelectGeminiVoice: (String) -> Unit = {},
    onSelectEdgeVoice: (String) -> Unit = {},
    onSelectSleepMinutes: (Int) -> Unit = {},
    onSelectSleepEndOfChapter: () -> Unit = {},
    onExpandProgressChanged: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val context = LocalContext.current
    val hostView = LocalView.current
    val isAmoled = LocalAmoledBlack.current || MaterialTheme.colorScheme.background == Color.Black

    // 0f = collapsed floating Mini-Bar pill, 1f = full-bleed Expanded Pixel Music Player
    val expandProgress = remember { Animatable(0f) }
    var isExpandedTarget by rememberSaveable { mutableStateOf(false) }
    var isActivelyDragging by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        snapshotFlow { expandProgress.value.coerceIn(0f, 1f) }
            .collect { progress ->
                onExpandProgressChanged(progress)
            }
    }

    // Sync target when restored after process death / rotation (never fights active drag)
    LaunchedEffect(isExpandedTarget) {
        if (isActivelyDragging) return@LaunchedEffect
        val target = if (isExpandedTarget) 1f else 0f
        if (abs(expandProgress.value - target) > 0.01f) {
            expandProgress.animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 580f,
                ),
            )
        }
    }

    LaunchedEffect(ttsState.ttsPlayerStatus) {
        if (ttsState.ttsPlayerStatus == TtsPlaybackStatus.IDLE) {
            isActivelyDragging = false
            isExpandedTarget = false
            expandProgress.snapTo(0f)
            onExpandProgressChanged(0f)
        }
    }

    val collapseToMiniBar: () -> Unit = {
        isActivelyDragging = false
        isExpandedTarget = false
        scope.launch {
            expandProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 580f,
                ),
            )
        }
    }

    val expandToFullBleed: () -> Unit = {
        isActivelyDragging = false
        isExpandedTarget = true
        scope.launch {
            expandProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 580f,
                ),
            )
        }
    }

    PredictiveBackHandler(enabled = expandProgress.value > 0.05f || isExpandedTarget) { progressFlow ->
        isActivelyDragging = true
        try {
            progressFlow.collect { backEvent ->
                val p = backEvent.progress.coerceIn(0f, 1f)
                expandProgress.snapTo((1f - p).coerceIn(0f, 1f))
            }
            collapseToMiniBar()
        } catch (_: CancellationException) {
            expandToFullBleed()
        }
    }

    val isPlaying = ttsState.ttsPlayerStatus.isPlaying
    val isPending = ttsState.ttsPlayerStatus == TtsPlaybackStatus.PENDING_PLAYING ||
        ttsState.ttsPlayerStatus == TtsPlaybackStatus.PENDING_PAUSE
    // 280 ms debounce for wavy loading ring (prevents flash on instant cache hits)
    var showLoadingRing by remember { mutableStateOf(false) }
    LaunchedEffect(isPending) {
        if (isPending) {
            delay(280L)
            showLoadingRing = true
        } else {
            showLoadingRing = false
        }
    }

    val thumbnailShape = remember(ttsState.miniBarThumbnailShape) {
        miniBarShapeFor(ttsState.miniBarThumbnailShape)
    }
    val spinActive = isPlaying && ttsState.miniBarSpinEnabled

    val liveEngineCode = if (ttsState.ttsPlayerStatus != TtsPlaybackStatus.IDLE) {
        ttsState.activeEngineType
    } else {
        ttsState.engineType
    }
    val liveEngineEnum = TTSEngineType.fromCode(liveEngineCode)
    val shortEngineLabel = when (liveEngineEnum) {
        TTSEngineType.GEMINI -> "Gemini"
        TTSEngineType.EDGE_TTS -> "Microsoft"
        TTSEngineType.OFFLINE_NEURAL_AI -> "Offline"
        TTSEngineType.SYSTEM -> "Offline"
    }
    val fullEngineLabel = when (liveEngineEnum) {
        TTSEngineType.GEMINI -> {
            val liveModel = if (ttsState.ttsPlayerStatus != TtsPlaybackStatus.IDLE && ttsState.activeGeminiModel.isNotBlank()) {
                ttsState.activeGeminiModel
            } else {
                ttsState.geminiModel
            }
            com.wxn.reader.util.tts.GeminiTtsClient.shortModelLabel(liveModel)
        }
        TTSEngineType.EDGE_TTS -> stringResource(R.string.tts_engine_edge)
        TTSEngineType.SYSTEM -> stringResource(R.string.tts_engine_system_short)
        TTSEngineType.OFFLINE_NEURAL_AI -> stringResource(R.string.tts_engine_offline_ai)
    }

    val totalSentences = ttsState.speakingSentences.size
    val chapterProgress = if (ttsState.chapterDurationMs > 0L) {
        (ttsState.chapterPositionMs.toFloat() / ttsState.chapterDurationMs.toFloat()).coerceIn(0f, 1f)
    } else if (totalSentences > 1) {
        (ttsState.currentSentenceIndex.toFloat() / (totalSentences - 1).toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    var cloverSpinDeg by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(spinActive) {
        if (!spinActive) {
            if (!ttsState.miniBarSpinEnabled) cloverSpinDeg = 0f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtSec = (frameNanos - lastNanos) / 1_000_000_000f
                    cloverSpinDeg = (cloverSpinDeg + dtSec * 16f) % 360f
                }
                lastNanos = frameNanos
            }
        }
    }

    val isExpandedEnough = expandProgress.value > 0.15f
    var bufferedRanges by remember { mutableStateOf<List<ClosedFloatingPointRange<Float>>>(emptyList()) }
    LaunchedEffect(
        isExpandedEnough,
        ttsState.bookId,
        ttsState.currentChapterIndex,
        liveEngineCode,
        ttsState.activeGeminiModel,
        ttsState.geminiVoice,
        ttsState.edgeVoice,
        ttsState.engineModel,
        ttsState.currentChunkIndex,
    ) {
        if (!isExpandedEnough || ttsState.bookId <= 0L) {
            bufferedRanges = emptyList()
            return@LaunchedEffect
        }
        val model = when (liveEngineEnum) {
            TTSEngineType.GEMINI -> ttsState.activeGeminiModel.ifBlank { ttsState.geminiModel }
            TTSEngineType.OFFLINE_NEURAL_AI -> ttsState.engineModel.ifBlank { "default" }
            else -> "default"
        }
        val voice = when (liveEngineEnum) {
            TTSEngineType.GEMINI -> ttsState.geminiVoice
            TTSEngineType.EDGE_TTS -> ttsState.edgeVoice
            TTSEngineType.OFFLINE_NEURAL_AI -> "spk${ttsState.modelSpeaker}"
            TTSEngineType.SYSTEM -> ttsState.language.toLanguageTag()
        }
        val spans = withContext(Dispatchers.IO) {
            TtsChunkCache(context.applicationContext).getCachedChunkSpans(
                bookId = ttsState.bookId,
                chapterIndex = ttsState.currentChapterIndex,
                engine = liveEngineEnum.name,
                model = model,
                voice = voice,
            )
        }
        bufferedRanges = spans
    }
    val effectiveBufferedRanges = remember(
        bufferedRanges,
        ttsState.ttsPlayerStatus,
        chapterProgress,
        ttsState.chapterDurationMs,
        ttsState.currentChunkDurationMs,
        ttsState.currentPositionMs,
    ) {
        val activeRemainingSpan = if (
            ttsState.ttsPlayerStatus != TtsPlaybackStatus.IDLE &&
            ttsState.chapterDurationMs > 0L &&
            ttsState.currentChunkDurationMs > 0L
        ) {
            val remainingMs = (ttsState.currentChunkDurationMs - ttsState.currentPositionMs).coerceAtLeast(0L)
            val endFrac = (chapterProgress + remainingMs.toFloat() / ttsState.chapterDurationMs.toFloat())
                .coerceIn(chapterProgress, 1f)
            if (endFrac - chapterProgress > 0.002f) chapterProgress..endFrac else null
        } else {
            null
        }
        val combined = if (activeRemainingSpan != null) bufferedRanges + activeRemainingSpan else bufferedRanges
        val merged = if (combined.size <= 1) {
            combined
        } else {
            val sorted = combined.sortedBy { it.start }
            val out = mutableListOf(sorted.first())
            for (i in 1 until sorted.size) {
                val cur = sorted[i]
                val last = out.last()
                if (cur.start <= last.endInclusive + 0.004f) {
                    out[out.lastIndex] = last.start..maxOf(last.endInclusive, cur.endInclusive)
                } else {
                    out.add(cur)
                }
            }
            out
        }
        val frontier = merged.firstOrNull { span ->
            span.start <= chapterProgress + 0.012f && span.endInclusive >= chapterProgress - 0.004f
        }
        if (frontier != null && frontier.endInclusive > chapterProgress + 0.002f) {
            listOf(chapterProgress.coerceIn(0f, 1f)..frontier.endInclusive.coerceIn(chapterProgress, 1f))
        } else {
            emptyList()
        }
    }

    if (expandProgress.value > 0.55f) {
        SystemBarContrastEffect()
    }

    // Horizontal bidirectional swipe-to-dismiss + 5s live draining inline undo state
    val swipeX = remember { Animatable(0f) }
    val unhookOffset = remember { Animatable(0f) }
    val undoDrainProgress = remember { Animatable(1f) }
    var miniBarWidthPx by remember { mutableFloatStateOf(with(density) { 360.dp.toPx() }) }
    var dismissedWithUndo by remember { mutableStateOf(false) }
    var wasPlayingBeforeDismiss by remember { mutableStateOf(false) }

    LaunchedEffect(dismissedWithUndo) {
        if (dismissedWithUndo) {
            undoDrainProgress.snapTo(1f)
            undoDrainProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 5000, easing = LinearEasing),
            )
            if (dismissedWithUndo) {
                dismissedWithUndo = false
                wasPlayingBeforeDismiss = false
                onClose()
            }
        } else {
            undoDrainProgress.snapTo(1f)
        }
    }

    // One-time subtle first-exit whisper hint ("Swipe left to close") + gentle ~14dp nudge
    val hintPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("app_ui_hints", android.content.Context.MODE_PRIVATE)
    }
    var showFirstExitSwipeHint by remember { mutableStateOf(false) }
    val nudgePx = with(density) { 14.dp.toPx() }
    LaunchedEffect(ttsState.ttsPlayerStatus, isExpandedTarget, dismissedWithUndo) {
        if (ttsState.ttsPlayerStatus == TtsPlaybackStatus.IDLE || isExpandedTarget || dismissedWithUndo) {
            return@LaunchedEffect
        }
        if (hintPrefs.getBoolean("minibar_swipe_hint_shown", false)) {
            return@LaunchedEffect
        }
        // Delay ~450ms so it never fights the book-to-cover closing animation
        delay(450L)
        if (isExpandedTarget || dismissedWithUndo || isActivelyDragging) return@LaunchedEffect
        hintPrefs.edit().putBoolean("minibar_swipe_hint_shown", true).apply()
        showFirstExitSwipeHint = true
        swipeX.animateTo(
            targetValue = -nudgePx,
            animationSpec = tween(durationMillis = 260),
        )
        swipeX.animateTo(
            targetValue = 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
        delay(3600L)
        showFirstExitSwipeHint = false
    }

    // Track POST_NOTIFICATIONS status on Android 13+ for subtle non-intrusive lock-screen controls pill
    var hasNotifPermission by remember {
        mutableStateOf(
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS,
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }
    val miniBarLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(miniBarLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME &&
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
            ) {
                hasNotifPermission = androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS,
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            }
        }
        miniBarLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { miniBarLifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val appNameFallback = stringResource(R.string.app_name)
    val displayBookTitle = resolveDisplayBookTitle(ttsState.bookTitle, ttsState.chapterTitle, appNameFallback)
    val resolvedMiniChapterTitle = ttsState.chapterTitle.trim().takeUnless {
        it.isBlank() || it.equals("untitled", ignoreCase = true)
    } ?: "Chapter ${ttsState.currentChapterIndex + 1}"

    var coverSeedColor by remember(coverSeedEnabled, ttsState.bookCover, displayBookTitle, ttsState.bookFileType) {
        mutableStateOf<Color?>(null)
    }
    LaunchedEffect(coverSeedEnabled, ttsState.bookCover, displayBookTitle, ttsState.bookFileType) {
        coverSeedColor = if (coverSeedEnabled) {
            extractCoverSeedColor(
                context = context,
                coverImage = ttsState.bookCover,
                bookTitle = displayBookTitle,
                fileType = ttsState.bookFileType,
            )
        } else {
            null
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullWidthDp = maxWidth
        val fullHeightDp = maxHeight
        val fullHeightPx = with(density) { fullHeightDp.toPx() }.coerceAtLeast(1f)
        val t = expandProgress.value.coerceIn(0f, 1f)

        // Strict Cover-Seed Guard: apply cover-derived palette ONLY when Cover Seed is active (NOW_PLAYING_ONLY or WHOLE_APP)
        val cs = MaterialTheme.colorScheme
        val isDarkSurface = isAmoled || cs.background.luminance() < 0.5f
        val effectiveCoverSeed = if (coverSeedEnabled) coverSeedColor else null
        val isCoverSeedActive = effectiveCoverSeed != null

        val (coverPlayBg, coverPlayFg) = remember(effectiveCoverSeed, isDarkSurface, isAmoled, cs.primary, cs.onPrimary) {
            if (effectiveCoverSeed != null) {
                deriveCoverAccentButtonColors(
                    seedColor = effectiveCoverSeed,
                    fallbackContainer = cs.primary,
                    fallbackContent = cs.onPrimary,
                    isDarkSurface = isDarkSurface,
                )
            } else {
                cs.primary to cs.onPrimary
            }
        }
        val (miniBarContainerColor, expandedCanvasColor) = remember(
            effectiveCoverSeed,
            cs,
            isDarkSurface,
            isAmoled,
        ) {
            if (effectiveCoverSeed != null) {
                deriveUnifiedCoverCanvasColors(
                    seedColor = effectiveCoverSeed,
                    cs = cs,
                    isDarkSurface = isDarkSurface,
                    isAmoled = isAmoled,
                )
            } else if (isAmoled) {
                Color(0xFF141418) to Color.Black
            } else {
                cs.surfaceContainerHigh to cs.surfaceContainerLow
            }
        }
        val liveCanvasColor = lerp(miniBarContainerColor, expandedCanvasColor, t)
        val miniBarOnSurface = if (isCoverSeedActive) {
            if (miniBarContainerColor.luminance() > 0.45f) Color(0xFF141418) else Color(0xFFF6F6F8)
        } else {
            cs.onSurface
        }
        val miniBarOnSurfaceVariant = if (isCoverSeedActive) {
            miniBarOnSurface.copy(alpha = 0.72f)
        } else {
            cs.onSurfaceVariant
        }
        val progressAccentColor = effectiveCoverSeed?.let {
            if (isDarkSurface) lerp(it, Color.White, 0.26f) else lerp(it, Color.Black, 0.22f)
        } ?: cs.primary
        val playerRippleConfig = remember {
            RippleConfiguration(
                rippleAlpha = RippleAlpha(
                    draggedAlpha = 0.18f,
                    focusedAlpha = 0.20f,
                    hoveredAlpha = 0.14f,
                    pressedAlpha = 0.24f,
                ),
            )
        }
        val playerIndication = remember { ripple() }

        val pillHeightDp = 74.dp
        val currentWidthPad = lerp(16.dp, 0.dp, t)
        val currentBottomPad = lerp(bottomClearance, 0.dp, t)
        val currentHeightDp = lerp(pillHeightDp, fullHeightDp, t)
        val currentCornerDp = lerp(37.dp, 0.dp, t)

        // Non-overlapping morph windows: Mini-Bar out (0.00->0.22), pure canvas stretch (0.22->0.52), Expanded in (0.52->0.88)
        val miniContentAlpha = (1f - (t / 0.22f)).coerceIn(0f, 1f)
        val expandedContentAlpha = ((t - 0.52f) / 0.36f).coerceIn(0f, 1f)

        // Scrim smoothly darkens Home underneath during mid-morph
        if (t > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (t * 0.45f).coerceIn(0f, 0.45f)))
                    .pointerInput(Unit) {
                        detectTapGestures { /* block taps from passing through to Home underneath */ }
                    },
            )
        }

        CompositionLocalProvider(
            LocalRippleConfiguration provides playerRippleConfig,
            LocalIndication provides playerIndication,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = currentWidthPad)
                    .padding(bottom = currentBottomPad),
                contentAlignment = Alignment.BottomCenter,
            ) {
                // One-time subtle first-exit whisper pill above Mini-Bar (no X close button)
                androidx.compose.animation.AnimatedVisibility(
                    visible = showFirstExitSwipeHint && t <= 0.02f && !dismissedWithUndo,
                    enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 2 },
                    exit = fadeOut(tween(180)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = pillHeightDp + 10.dp),
                ) {
                    Surface(
                        onClick = { showFirstExitSwipeHint = false },
                        shape = CircleShape,
                        color = if (isAmoled) Color(0xFF1F2028) else cs.inverseSurface,
                        contentColor = if (isAmoled) Color.White else cs.inverseOnSurface,
                        shadowElevation = if (isAmoled) 0.dp else 4.dp,
                    ) {
                        Text(
                            text = stringResource(R.string.minibar_swipe_left_hint),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }

                // Subtle non-intrusive pill if lock-screen controls permission is denied while playing
                androidx.compose.animation.AnimatedVisibility(
                    visible = !hasNotifPermission &&
                        !showFirstExitSwipeHint &&
                        t <= 0.02f &&
                        !dismissedWithUndo &&
                        ttsState.ttsPlayerStatus.isPlaying,
                    enter = fadeIn(tween(220)),
                    exit = fadeOut(tween(180)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = pillHeightDp + 10.dp),
                ) {
                    Surface(
                        onClick = {
                            runCatching {
                                val intent = android.content.Intent(
                                    android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS,
                                ).apply {
                                    putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                context.startActivity(intent)
                            }
                        },
                        shape = CircleShape,
                        color = if (isAmoled) Color(0xFF1F2028) else cs.secondaryContainer,
                        contentColor = if (isAmoled) cs.primary else cs.onSecondaryContainer,
                        shadowElevation = if (isAmoled) 0.dp else 3.dp,
                    ) {
                        Text(
                            text = stringResource(R.string.notif_enable_lockscreen_pill),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }

                if (dismissedWithUndo && t <= 0.02f) {
                    // 1:1 PixelMusic 2-piece Undo Row (exact 74dp height + live right-to-left draining fill + detached 74dp X)
                    val undoCapsuleBg = if (isAmoled) Color(0xFF1C1C22) else cs.surfaceContainerHigh
                    val undoDrainColor = if (isAmoled) {
                        Color(0xFF2B2B36)
                    } else if (isDarkSurface) {
                        lerp(undoCapsuleBg, Color.White, 0.11f)
                    } else {
                        lerp(undoCapsuleBg, cs.primary, 0.14f)
                    }
                    val undoPillBg = if (isAmoled) Color(0xFF2F2F3A) else cs.secondaryContainer
                    val undoPillFg = if (isAmoled) cs.primary else cs.onSecondaryContainer
                    val undoShape = RoundedCornerShape(24.dp)
                    val undoBtnInteraction = remember { MutableInteractionSource() }
                    val undoBtnPressed by undoBtnInteraction.collectIsPressedAsState()
                    val undoBtnScale by animateFloatAsState(
                        targetValue = if (undoBtnPressed) 0.96f else 1f,
                        animationSpec = M3Motion.spatialFast(),
                        label = "undoBtnScale",
                    )
                    val closeBtnInteraction = remember { MutableInteractionSource() }
                    val closeBtnPressed by closeBtnInteraction.collectIsPressedAsState()
                    val closeBtnScale by animateFloatAsState(
                        targetValue = if (closeBtnPressed) 0.96f else 1f,
                        animationSpec = M3Motion.spatialFast(),
                        label = "undoCloseBtnScale",
                    )
                    Row(
                        modifier = Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth()
                            .height(pillHeightDp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = undoShape,
                            color = undoCapsuleBg,
                            contentColor = cs.onSurface,
                            tonalElevation = if (isAmoled) 0.dp else 2.dp,
                            shadowElevation = if (isAmoled) 0.dp else 4.dp,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(undoShape),
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                // Live draining timer bar anchored left-to-right (drains cleanly from right to left over 5000ms)
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .fillMaxHeight()
                                        .fillMaxWidth(undoDrainProgress.value.coerceIn(0f, 1f))
                                        .background(undoDrainColor),
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = 20.dp, end = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Playback dismissed",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Surface(
                                        onClick = {
                                            val shouldResume = wasPlayingBeforeDismiss
                                            dismissedWithUndo = false
                                            wasPlayingBeforeDismiss = false
                                            scope.launch {
                                                swipeX.snapTo(0f)
                                                unhookOffset.snapTo(0f)
                                            }
                                            if (shouldResume && !ttsState.ttsPlayerStatus.isPlaying) {
                                                onTogglePlayPause()
                                            }
                                        },
                                        interactionSource = undoBtnInteraction,
                                        shape = CircleShape,
                                        color = undoPillBg,
                                        contentColor = undoPillFg,
                                        modifier = Modifier
                                            .scale(undoBtnScale)
                                            .clip(CircleShape),
                                    ) {
                                        Text(
                                            text = "Undo",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            onClick = {
                                dismissedWithUndo = false
                                wasPlayingBeforeDismiss = false
                                onClose()
                            },
                            interactionSource = closeBtnInteraction,
                            shape = CircleShape,
                            color = undoCapsuleBg,
                            contentColor = cs.onSurfaceVariant,
                            tonalElevation = if (isAmoled) 0.dp else 2.dp,
                            shadowElevation = if (isAmoled) 0.dp else 4.dp,
                            modifier = Modifier
                                .size(pillHeightDp)
                                .scale(closeBtnScale)
                                .clip(CircleShape),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.close),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                } else {
                    // Single morphing container: Pill (t=0) <-> Full-Bleed Edge-to-Edge Player (t=1)
                    val dismissThresholdPx = (miniBarWidthPx * 0.32f).coerceAtLeast(with(density) { 96.dp.toPx() })
                    val flyOffExtraPx = with(density) { 36.dp.toPx() }
                    val unhookPullPx = with(density) { 10.dp.toPx() }
                    val breakawayPx = with(density) { 36.dp.toPx() }
                    val dynamicShadowDp = when {
                        isAmoled -> 0.dp
                        t <= 0.10f -> lerp(6.dp, 8.dp, (t / 0.10f).coerceIn(0f, 1f))
                        else -> lerp(8.dp, 0.dp, ((t - 0.10f) / 0.90f).coerceIn(0f, 1f))
                    }
                    Surface(
                        shape = RoundedCornerShape(currentCornerDp),
                        color = liveCanvasColor,
                        tonalElevation = 0.dp,
                        shadowElevation = dynamicShadowDp,
                        modifier = Modifier
                            .then(if (t < 0.98f) Modifier.widthIn(max = lerp(520.dp, 1200.dp, t)) else Modifier)
                            .fillMaxWidth()
                            .height(currentHeightDp)
                            .graphicsLayer {
                                if (t < 0.05f) {
                                    translationX = swipeX.value + unhookOffset.value
                                    alpha = 1f
                                }
                            }
                            .onSizeChanged { sz ->
                                if (t <= 0.05f) {
                                    miniBarWidthPx = sz.width.toFloat().coerceAtLeast(1f)
                                    onPillHeightChanged(sz.height)
                                }
                            }
                            // CRITICAL: NEVER wrap pointerInput in `if (t < 0.05f)` — tearing down mid-drag cancels morph!
                            .pointerInput(fullHeightPx, breakawayPx, flyOffExtraPx, unhookPullPx, dismissThresholdPx, miniBarWidthPx) {
                                val touchSlop = viewConfiguration.touchSlop
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val pointerId = down.id
                                    val startExpanded = expandProgress.value >= 0.5f
                                    if (startExpanded || dismissedWithUndo) {
                                        return@awaitEachGesture
                                    }

                                    val velocityTracker = VelocityTracker()
                                    velocityTracker.addPointerInputChange(down)
                                    var totalDx = 0f
                                    var totalDy = 0f
                                    var lockedAxis = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
                                    var consumedByChild = false
                                    var rawUpPx = 0f
                                    var rawSwipeX = 0f
                                    var hasDetached = false
                                    var hasCrossedDismiss = false

                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                        if (change.changedToUpIgnoreConsumed()) {
                                            velocityTracker.addPointerInputChange(change)
                                            break
                                        }
                                        if (change.isConsumed && lockedAxis == 0) {
                                            consumedByChild = true
                                        }
                                        val delta = change.positionChange()
                                        velocityTracker.addPointerInputChange(change)
                                        totalDx += delta.x
                                        totalDy += delta.y

                                        if (lockedAxis == 0) {
                                            if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy)) {
                                                lockedAxis = 1
                                                isActivelyDragging = true
                                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                    swipeX.stop()
                                                    unhookOffset.stop()
                                                }
                                            } else if (abs(totalDy) > touchSlop && totalDy < 0f && abs(totalDy) >= abs(totalDx)) {
                                                lockedAxis = 2
                                                isActivelyDragging = true
                                                scope.launch(start = CoroutineStart.UNDISPATCHED) { expandProgress.stop() }
                                            }
                                        }

                                        if (lockedAxis == 1) {
                                            change.consume()
                                            rawSwipeX += delta.x
                                            // Symmetric bidirectional rubber-band tension (~0.60x) up to 32% detach threshold, then unhook
                                            val swipeDist = abs(rawSwipeX)
                                            val swipeSign = if (rawSwipeX >= 0f) 1f else -1f
                                            val mappedX = if (swipeDist <= dismissThresholdPx) {
                                                swipeSign * (swipeDist * 0.60f)
                                            } else {
                                                swipeSign * (dismissThresholdPx * 0.60f + (swipeDist - dismissThresholdPx))
                                            }
                                            val crossedNow = swipeDist >= dismissThresholdPx
                                            if (crossedNow != hasCrossedDismiss) {
                                                hasCrossedDismiss = crossedNow
                                                hostView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                    unhookOffset.animateTo(
                                                        if (crossedNow) swipeSign * unhookPullPx else 0f,
                                                        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 900f),
                                                    )
                                                }
                                            } else if (crossedNow) {
                                                scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                    unhookOffset.snapTo(swipeSign * unhookPullPx)
                                                }
                                            }
                                            scope.launch(start = CoroutineStart.UNDISPATCHED) { swipeX.snapTo(mappedX) }
                                        } else if (lockedAxis == 2) {
                                            change.consume()
                                            rawUpPx = (rawUpPx - delta.y).coerceAtLeast(0f)
                                            val detachedNow = rawUpPx >= breakawayPx
                                            if (detachedNow && !hasDetached) {
                                                hasDetached = true
                                                hostView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            } else if (!detachedNow && hasDetached) {
                                                hasDetached = false
                                                hostView.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                            }

                                            val nextProgress = if (rawUpPx <= breakawayPx) {
                                                val damped = (rawUpPx / breakawayPx).coerceIn(0f, 1f)
                                                damped * 0.10f
                                            } else {
                                                (0.10f + ((rawUpPx - breakawayPx) / (fullHeightPx * 0.62f)) * 0.90f)
                                                    .coerceIn(0.10f, 1f)
                                            }
                                            scope.launch(start = CoroutineStart.UNDISPATCHED) { expandProgress.snapTo(nextProgress) }
                                        }
                                    }

                                    val velocity = velocityTracker.calculateVelocity()
                                    when (lockedAxis) {
                                        1 -> {
                                            isActivelyDragging = false
                                            val swipeSign = if (rawSwipeX >= 0f) 1f else -1f
                                            val swipeDist = abs(rawSwipeX)
                                            val fastFlickMatchesDir = (rawSwipeX > 0f && velocity.x > 1200f) ||
                                                (rawSwipeX < 0f && velocity.x < -1200f)
                                            val dismissTriggered = hasCrossedDismiss ||
                                                (fastFlickMatchesDir && swipeDist > dismissThresholdPx * 0.45f)
                                            if (dismissTriggered) {
                                                wasPlayingBeforeDismiss = isPlaying
                                                if (isPlaying) onTogglePlayPause()
                                                scope.launch {
                                                    swipeX.animateTo(
                                                        swipeSign * (miniBarWidthPx + flyOffExtraPx),
                                                        tween(160),
                                                    )
                                                    unhookOffset.snapTo(0f)
                                                    dismissedWithUndo = true
                                                }
                                            } else {
                                                scope.launch {
                                                    unhookOffset.animateTo(
                                                        0f,
                                                        spring(
                                                            dampingRatio = 0.65f,
                                                            stiffness = 620f,
                                                        ),
                                                    )
                                                }
                                                scope.launch {
                                                    swipeX.animateTo(
                                                        0f,
                                                        spring(
                                                            dampingRatio = 0.65f,
                                                            stiffness = 620f,
                                                        ),
                                                    )
                                                }
                                            }
                                        }
                                        2 -> {
                                            val shouldExpand = expandProgress.value >= 0.22f || velocity.y < -650f
                                            if (shouldExpand) {
                                                expandToFullBleed()
                                            } else {
                                                collapseToMiniBar()
                                            }
                                        }
                                        else -> {
                                            if (!consumedByChild && expandProgress.value < 0.05f) {
                                                expandToFullBleed()
                                            }
                                        }
                                    }
                                }
                            },
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(liveCanvasColor)
                                .clipToBounds(),
                        ) {
                            // Layer 1: Crisp Pixel Music Mini-Bar content (52dp Thumbnail + Title/Subtitle + Customizable Controls)
                            if (miniContentAlpha > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(pillHeightDp)
                                        .align(Alignment.BottomCenter)
                                        .alpha(miniContentAlpha),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(start = 11.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        ExpressiveSpinningCoverFrame(
                                            coverImage = ttsState.bookCover,
                                            title = displayBookTitle,
                                            fileType = ttsState.bookFileType,
                                            thumbnailShape = thumbnailShape,
                                            spinDeg = cloverSpinDeg,
                                            showText = false,
                                            layered25D = false,
                                            modifier = Modifier.size(52.dp),
                                        )

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = resolvedMiniChapterTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = miniBarOnSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "$displayBookTitle · $fullEngineLabel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = miniBarOnSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            val showPrev = miniBarControlStyle == "PLAY_PREV" || miniBarControlStyle == "THREE_BUTTONS"
                                            val showNext = miniBarControlStyle == "PLAY_NEXT" || miniBarControlStyle == "THREE_BUTTONS"
                                            val miniPrevInteraction = remember { MutableInteractionSource() }
                                            val miniPlayInteraction = remember { MutableInteractionSource() }
                                            val miniNextInteraction = remember { MutableInteractionSource() }
                                            val miniPrevPressed by miniPrevInteraction.collectIsPressedAsState()
                                            val miniPlayPressed by miniPlayInteraction.collectIsPressedAsState()
                                            val miniNextPressed by miniNextInteraction.collectIsPressedAsState()
                                            val miniPrevScale by animateFloatAsState(
                                                targetValue = if (miniPrevPressed) 0.96f else 1f,
                                                animationSpec = M3Motion.spatialFast(),
                                                label = "miniPrevScale",
                                            )
                                            val miniPlayScale by animateFloatAsState(
                                                targetValue = if (miniPlayPressed) 0.96f else 1f,
                                                animationSpec = M3Motion.spatialFast(),
                                                label = "miniPlayScale",
                                            )
                                            val miniNextScale by animateFloatAsState(
                                                targetValue = if (miniNextPressed) 0.96f else 1f,
                                                animationSpec = M3Motion.spatialFast(),
                                                label = "miniNextScale",
                                            )

                                            if (showPrev) {
                                                Surface(
                                                    onClick = onSkipPrev,
                                                    enabled = ttsState.canSkipPrev,
                                                    interactionSource = miniPrevInteraction,
                                                    shape = CircleShape,
                                                    color = Color.Transparent,
                                                    contentColor = miniBarOnSurface.copy(alpha = if (ttsState.canSkipPrev) 1f else 0.36f),
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .scale(miniPrevScale)
                                                        .clip(CircleShape),
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.SkipPrevious,
                                                            contentDescription = stringResource(R.string.tts_action_prev),
                                                            modifier = Modifier.size(22.dp),
                                                        )
                                                    }
                                                }
                                            }

                                            Surface(
                                                onClick = onTogglePlayPause,
                                                interactionSource = miniPlayInteraction,
                                                shape = CircleShape,
                                                color = coverPlayBg,
                                                contentColor = coverPlayFg,
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .scale(miniPlayScale)
                                                    .clip(CircleShape),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    if (showLoadingRing) {
                                                        ExpressiveLoadingIndicator(
                                                            modifier = Modifier.size(20.dp),
                                                            strokeWidth = 2.dp,
                                                            color = coverPlayFg,
                                                        )
                                                    } else {
                                                        Icon(
                                                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                            contentDescription = stringResource(
                                                                if (isPlaying) R.string.tts_action_pause else R.string.tts_action_play,
                                                            ),
                                                            modifier = Modifier.size(24.dp),
                                                        )
                                                    }
                                                }
                                            }

                                            if (showNext) {
                                                Surface(
                                                    onClick = onSkipNext,
                                                    enabled = ttsState.canSkipNext,
                                                    interactionSource = miniNextInteraction,
                                                    shape = CircleShape,
                                                    color = Color.Transparent,
                                                    contentColor = miniBarOnSurface.copy(alpha = if (ttsState.canSkipNext) 1f else 0.36f),
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .scale(miniNextScale)
                                                        .clip(CircleShape),
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.SkipNext,
                                                            contentDescription = stringResource(R.string.tts_action_next),
                                                            modifier = Modifier.size(22.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Hairline progress bar along bottom edge
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .background(progressAccentColor.copy(alpha = 0.18f)),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(chapterProgress)
                                                .background(progressAccentColor),
                                        )
                                    }
                                }
                            }

                            // Layer 2: Full-Bleed Pure Pixel Music Expanded Player inside a fixed full-viewport inner box
                            if (expandedContentAlpha > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .wrapContentSize(align = Alignment.TopCenter, unbounded = true)
                                        .size(width = fullWidthDp, height = fullHeightDp)
                                        .graphicsLayer { alpha = expandedContentAlpha },
                                ) {
                                    ExpandedNowPlayingFloatingSheet(
                                        ttsState = ttsState,
                                        shortEngineLabel = shortEngineLabel,
                                        liveEngineEnum = liveEngineEnum,
                                        playerButtonStyle = playerButtonStyle,
                                        hasGeminiKeys = hasGeminiKeys,
                                        endOfChapterSleepArmed = endOfChapterSleepArmed,
                                        chapterProgress = chapterProgress,
                                        bufferedRanges = effectiveBufferedRanges,
                                        cloverSpinDeg = cloverSpinDeg,
                                        thumbnailShape = thumbnailShape,
                                        showLoadingRing = showLoadingRing,
                                        isCoverSeedActive = isCoverSeedActive,
                                        sheetBottomTint = liveCanvasColor,
                                        coverAccentBg = coverPlayBg,
                                        coverAccentFg = coverPlayFg,
                                        onDragDownDelta = { dragAmount ->
                                            isActivelyDragging = true
                                            val next = (expandProgress.value - dragAmount / (fullHeightPx * 0.62f))
                                                .coerceIn(0f, 1f)
                                            scope.launch(start = CoroutineStart.UNDISPATCHED) { expandProgress.snapTo(next) }
                                        },
                                        onDragDownFinished = { velocityY ->
                                            if (expandProgress.value <= 0.78f || velocityY > 650f) collapseToMiniBar()
                                            else expandToFullBleed()
                                        },
                                        onRememberSheetMode = onRememberSheetMode,
                                        onDismiss = collapseToMiniBar,
                                        onTogglePlayPause = onTogglePlayPause,
                                        onSkipPrev = onSkipPrev,
                                        onSkipNext = onSkipNext,
                                        onSpeedChange = onSpeedChange,
                                        onScrubFinished = onScrubFinished,
                                        onSeekToSentence = onSeekToSentence,
                                        onSelectEngine = onSelectEngine,
                                        onSelectGeminiModel = onSelectGeminiModel,
                                        onSelectGeminiVoice = onSelectGeminiVoice,
                                        onSelectEdgeVoice = onSelectEdgeVoice,
                                        onSelectSleepMinutes = onSelectSleepMinutes,
                                        onSelectSleepEndOfChapter = onSelectSleepEndOfChapter,
                                        onReadAlong = {
                                            collapseToMiniBar()
                                            onReadAlong()
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ExpandedNowPlayingFloatingSheet(
    ttsState: TtsState,
    shortEngineLabel: String,
    liveEngineEnum: TTSEngineType,
    playerButtonStyle: PlayerButtonStyle,
    hasGeminiKeys: Boolean,
    endOfChapterSleepArmed: Boolean,
    chapterProgress: Float,
    bufferedRanges: List<ClosedFloatingPointRange<Float>>,
    cloverSpinDeg: Float,
    thumbnailShape: Shape,
    showLoadingRing: Boolean,
    isCoverSeedActive: Boolean = false,
    sheetBottomTint: Color,
    coverAccentBg: Color = MaterialTheme.colorScheme.primary,
    coverAccentFg: Color = MaterialTheme.colorScheme.onPrimary,
    onDragDownDelta: (Float) -> Unit,
    onDragDownFinished: (Float) -> Unit,
    onRememberSheetMode: (String) -> Unit,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    onSeekToSentence: (Int) -> Unit,
    onSelectEngine: (TTSEngineType) -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    onSelectGeminiVoice: (String) -> Unit,
    onSelectEdgeVoice: (String) -> Unit,
    onSelectSleepMinutes: (Int) -> Unit,
    onSelectSleepEndOfChapter: () -> Unit,
    onReadAlong: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val initialMode = remember(ttsState.nowPlayingSheetDefaultMode, ttsState.nowPlayingLastSheetMode) {
        when (ttsState.nowPlayingSheetDefaultMode) {
            NowPlayingSheetDefaultMode.COVER -> NowPlayingSheetMode.COVER
            NowPlayingSheetDefaultMode.FADED_TEXT -> NowPlayingSheetMode.TEXT
            NowPlayingSheetDefaultMode.REMEMBER_LAST ->
                if (ttsState.nowPlayingLastSheetMode == NowPlayingSheetMode.TEXT.name) {
                    NowPlayingSheetMode.TEXT
                } else {
                    NowPlayingSheetMode.COVER
                }
        }
    }
    var mode by rememberSaveable(initialMode) { mutableStateOf(initialMode) }
    var shapeIdx by rememberSaveable(ttsState.bookId) { mutableIntStateOf(-1) }
    var activePopover by remember { mutableStateOf(OuterDockPopover.NONE) }
    val activeCoverShape = if (shapeIdx >= 0) {
        CuratedCoverArtShapes[shapeIdx % CuratedCoverArtShapes.size]
    } else {
        thumbnailShape
    }

    val isPlaying = ttsState.ttsPlayerStatus.isPlaying
    val totalSentences = ttsState.speakingSentences.size
    val isAmoled = LocalAmoledBlack.current || MaterialTheme.colorScheme.background == Color.Black
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(chapterProgress) }
    val displayedProgress = if (isScrubbing) scrubProgress else chapterProgress

    // Refresh countdown badge cleanly every 15s when a timed sleep timer is armed
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(ttsState.timeDuration, isPlaying) {
        if (ttsState.timeDuration <= 0L) return@LaunchedEffect
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val sleepBadge = computeSleepRemainingBadge(ttsState, endOfChapterSleepArmed, nowMs)

    val swipeDownModifier = Modifier.pointerInput(Unit) {
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val velocityTracker = VelocityTracker()
            velocityTracker.addPointerInputChange(down)
            var totalDy = 0f
            var totalDx = 0f
            var lockedVertical = false
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.changedToUpIgnoreConsumed()) {
                    velocityTracker.addPointerInputChange(change)
                    break
                }
                val delta = change.positionChange()
                velocityTracker.addPointerInputChange(change)
                totalDx += delta.x
                totalDy += delta.y
                if (!lockedVertical) {
                    if (change.isConsumed) {
                        return@awaitEachGesture
                    }
                    if (abs(totalDy) > touchSlop && totalDy > 0f && abs(totalDy) >= abs(totalDx)) {
                        lockedVertical = true
                    } else if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy)) {
                        return@awaitEachGesture
                    }
                }
                if (lockedVertical) {
                    change.consume()
                    onDragDownDelta(delta.y)
                }
            }
            if (lockedVertical) {
                val vy = velocityTracker.calculateVelocity().y
                onDragDownFinished(vy)
            }
        }
    }

    val appNameFallback = stringResource(R.string.app_name)
    val displayBookTitle = resolveDisplayBookTitle(ttsState.bookTitle, ttsState.chapterTitle, appNameFallback)
    val displayChapterTitle = ttsState.chapterTitle.trim().takeUnless {
        it.isBlank() || it.equals("untitled", ignoreCase = true)
    } ?: "Chapter ${ttsState.currentChapterIndex + 1}"
    val chapterHeaderSubtitle = if (ttsState.chapterSize > 0) {
        "Chapter ${ttsState.currentChapterIndex + 1} of ${ttsState.chapterSize}"
    } else {
        "Now Playing"
    }

    val toggleModeAction: () -> Unit = {
        val next = if (mode == NowPlayingSheetMode.COVER) NowPlayingSheetMode.TEXT else NowPlayingSheetMode.COVER
        mode = next
        onRememberSheetMode(next.name)
    }

    val cs = MaterialTheme.colorScheme
    val isLightCanvas = sheetBottomTint.luminance() > 0.45f
    val sheetOnSurface = if (isCoverSeedActive) {
        if (isLightCanvas) Color(0xFF141418) else Color(0xFFF5F5F8)
    } else {
        cs.onSurface
    }
    val sheetOnSurfaceVariant = if (isCoverSeedActive) {
        sheetOnSurface.copy(alpha = 0.70f)
    } else {
        cs.onSurfaceVariant
    }
    val sheetTonalPillBg = if (isAmoled) {
        Color(0xFF1A1A20)
    } else if (isCoverSeedActive) {
        lerp(sheetBottomTint, sheetOnSurface, if (isLightCanvas) 0.08f else 0.11f)
    } else {
        cs.surfaceContainerHigh
    }
    val readAlongBg = if (isAmoled) {
        Color(0xFF1E1E26)
    } else if (isCoverSeedActive) {
        lerp(sheetBottomTint, coverAccentBg, if (isLightCanvas) 0.18f else 0.28f)
    } else {
        cs.secondaryContainer
    }
    val readAlongFg = if (isCoverSeedActive || isAmoled) sheetOnSurface else cs.onSecondaryContainer
    val activeSyncTextColor = if (isCoverSeedActive) {
        if (isAmoled) {
            coverAccentBg
        } else if (isLightCanvas) {
            lerp(coverAccentBg, Color.Black, 0.16f)
        } else {
            lerp(coverAccentBg, Color.White, 0.22f)
        }
    } else {
        cs.primary
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (mode == NowPlayingSheetMode.COVER) swipeDownModifier else Modifier)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // === TOP BAR: [ ⌄ ] | "Now Playing" / Chapter X of Y | [ Read Along ] (ONLY Reader redirect) ===
            val collapseInteraction = remember { MutableInteractionSource() }
            val readAlongInteraction = remember { MutableInteractionSource() }
            val collapsePressed by collapseInteraction.collectIsPressedAsState()
            val readAlongPressed by readAlongInteraction.collectIsPressedAsState()
            val collapseScale by animateFloatAsState(
                targetValue = if (collapsePressed) 0.96f else 1f,
                animationSpec = M3Motion.spatialFast(),
                label = "outerCollapseScale",
            )
            val readAlongScale by animateFloatAsState(
                targetValue = if (readAlongPressed) 0.96f else 1f,
                animationSpec = M3Motion.spatialFast(),
                label = "outerReadAlongScale",
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(swipeDownModifier)
                    .padding(top = 2.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    onClick = onDismiss,
                    interactionSource = collapseInteraction,
                    shape = CircleShape,
                    color = sheetTonalPillBg,
                    contentColor = sheetOnSurface,
                    modifier = Modifier
                        .size(40.dp)
                        .scale(collapseScale)
                        .clip(CircleShape),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Collapse player",
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = chapterHeaderSubtitle,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = sheetOnSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Surface(
                    onClick = onReadAlong,
                    interactionSource = readAlongInteraction,
                    shape = CircleShape,
                    color = readAlongBg,
                    contentColor = readAlongFg,
                    modifier = Modifier
                        .scale(readAlongScale)
                        .clip(CircleShape),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.tts_read_along),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            if (isLandscape) {
                // Balanced 2-pane landscape layout
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                            .then(swipeDownModifier),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        ExpressiveSpinningCoverFrame(
                            coverImage = ttsState.bookCover,
                            title = displayBookTitle,
                            fileType = ttsState.bookFileType,
                            thumbnailShape = activeCoverShape,
                            spinDeg = cloverSpinDeg,
                            showText = true,
                            layered25D = true,
                            modifier = Modifier
                                .size(196.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(),
                                ) { shapeIdx = (shapeIdx + 1) % CuratedCoverArtShapes.size },
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = displayChapterTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = sheetOnSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = displayBookTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = sheetOnSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        FadedSyncedTextView(
                            ttsState = ttsState,
                            sheetBg = sheetBottomTint,
                            sheetOnSurface = sheetOnSurface,
                            activeTextColor = activeSyncTextColor,
                            onSeekToSentence = onSeekToSentence,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        ExpandedSheetPlaybackControls(
                            ttsState = ttsState,
                            shortEngineLabel = shortEngineLabel,
                            liveEngineEnum = liveEngineEnum,
                            playerButtonStyle = playerButtonStyle,
                            sleepBadge = sleepBadge,
                            activePopover = activePopover,
                            displayedProgress = displayedProgress,
                            bufferedRanges = bufferedRanges,
                            totalSentences = totalSentences,
                            isPlaying = isPlaying,
                            showLoadingRing = showLoadingRing,
                            sheetBg = sheetBottomTint,
                            sheetOnSurface = sheetOnSurface,
                            sheetOnSurfaceVariant = sheetOnSurfaceVariant,
                            coverAccentBg = coverAccentBg,
                            coverAccentFg = coverAccentFg,
                            isCoverSeedActive = isCoverSeedActive,
                            onScrubChange = { next ->
                                isScrubbing = true
                                scrubProgress = next
                            },
                            onScrubFinish = {
                                val committed = scrubProgress
                                isScrubbing = false
                                onScrubFinished(committed)
                            },
                            onSkipPrev = onSkipPrev,
                            onSkipNext = onSkipNext,
                            onTogglePlayPause = onTogglePlayPause,
                            onSpeedChange = onSpeedChange,
                            onToggleEnginePopover = {
                                activePopover = if (activePopover == OuterDockPopover.ENGINE) OuterDockPopover.NONE else OuterDockPopover.ENGINE
                            },
                            onToggleSleepPopover = {
                                activePopover = if (activePopover == OuterDockPopover.SLEEP) OuterDockPopover.NONE else OuterDockPopover.SLEEP
                            },
                        )
                    }
                }
            } else {
                // === PORTRAIT PURE PIXEL MUSIC STAGE (Balanced, zero giant voids) ===
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) {
                    val coverSizeDp = (maxHeight * 0.78f).coerceIn(220.dp, 310.dp)
                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = {
                            fadeIn(tween(M3Motion.Duration.SHORT)) togetherWith
                                fadeOut(tween(M3Motion.Duration.SHORT))
                        },
                        modifier = Modifier.fillMaxSize(),
                        label = "nowPlayingSheetMode",
                    ) { currentMode ->
                        if (currentMode == NowPlayingSheetMode.COVER) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(swipeDownModifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                ExpressiveSpinningCoverFrame(
                                    coverImage = ttsState.bookCover,
                                    title = displayBookTitle,
                                    fileType = ttsState.bookFileType,
                                    thumbnailShape = activeCoverShape,
                                    spinDeg = cloverSpinDeg,
                                    showText = true,
                                    layered25D = true,
                                    modifier = Modifier
                                        .size(coverSizeDp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = ripple(),
                                        ) { shapeIdx = (shapeIdx + 1) % CuratedCoverArtShapes.size },
                                )
                            }
                        } else {
                            FadedSyncedTextView(
                                ttsState = ttsState,
                                sheetBg = sheetBottomTint,
                                sheetOnSurface = sheetOnSurface,
                                activeTextColor = activeSyncTextColor,
                                onSeekToSentence = onSeekToSentence,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // === TITLE ROW (visible in BOTH Cover & Text modes) + SINGLE Cover/Text toggle ===
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = displayChapterTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = sheetOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = displayBookTitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = sheetOnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    val inTextMode = mode == NowPlayingSheetMode.TEXT
                    val modeToggleInteraction = remember { MutableInteractionSource() }
                    val modeTogglePressed by modeToggleInteraction.collectIsPressedAsState()
                    val modeToggleScale by animateFloatAsState(
                        targetValue = if (modeTogglePressed) 0.96f else 1f,
                        animationSpec = M3Motion.spatialFast(),
                        label = "modeToggleScale",
                    )
                    Surface(
                        onClick = toggleModeAction,
                        interactionSource = modeToggleInteraction,
                        shape = CircleShape,
                        color = if (inTextMode) coverAccentBg else sheetTonalPillBg,
                        contentColor = if (inTextMode) coverAccentFg else sheetOnSurfaceVariant,
                        modifier = Modifier
                            .size(42.dp)
                            .scale(modeToggleScale)
                            .clip(CircleShape),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Subject,
                                contentDescription = if (inTextMode) {
                                    stringResource(R.string.tts_now_playing_cover)
                                } else {
                                    stringResource(R.string.tts_now_playing_text)
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                ExpandedSheetPlaybackControls(
                    ttsState = ttsState,
                    shortEngineLabel = shortEngineLabel,
                    liveEngineEnum = liveEngineEnum,
                    playerButtonStyle = playerButtonStyle,
                    sleepBadge = sleepBadge,
                    activePopover = activePopover,
                    displayedProgress = displayedProgress,
                    bufferedRanges = bufferedRanges,
                    totalSentences = totalSentences,
                    isPlaying = isPlaying,
                    showLoadingRing = showLoadingRing,
                    sheetBg = sheetBottomTint,
                    sheetOnSurface = sheetOnSurface,
                    sheetOnSurfaceVariant = sheetOnSurfaceVariant,
                    coverAccentBg = coverAccentBg,
                    coverAccentFg = coverAccentFg,
                    isCoverSeedActive = isCoverSeedActive,
                    onScrubChange = { next ->
                        isScrubbing = true
                        scrubProgress = next
                    },
                    onScrubFinish = {
                        val committed = scrubProgress
                        isScrubbing = false
                        onScrubFinished(committed)
                    },
                    onSkipPrev = onSkipPrev,
                    onSkipNext = onSkipNext,
                    onTogglePlayPause = onTogglePlayPause,
                    onSpeedChange = onSpeedChange,
                    onToggleEnginePopover = {
                        activePopover = if (activePopover == OuterDockPopover.ENGINE) OuterDockPopover.NONE else OuterDockPopover.ENGINE
                    },
                    onToggleSleepPopover = {
                        activePopover = if (activePopover == OuterDockPopover.SLEEP) OuterDockPopover.NONE else OuterDockPopover.SLEEP
                    },
                )
            }
        }

        // Scrim + Anchored In-Sheet Popovers directly above the 3-Tile Pure Pixel Music Dock
        if (activePopover != OuterDockPopover.NONE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { activePopover = OuterDockPopover.NONE }
                    },
            )
        }

        val popoverColorScheme = remember(cs, isCoverSeedActive, isAmoled, isLightCanvas, sheetBottomTint, coverAccentBg, coverAccentFg, sheetOnSurface, sheetOnSurfaceVariant) {
            if (!isCoverSeedActive) {
                cs
            } else {
                val outerBg = if (isAmoled) {
                    Color(0xFF101014)
                } else if (isLightCanvas) {
                    lerp(sheetBottomTint, Color.Black, 0.08f)
                } else {
                    lerp(sheetBottomTint, Color.White, 0.07f)
                }
                val cardBg = if (isAmoled) {
                    Color(0xFF1E1E26)
                } else if (isLightCanvas) {
                    lerp(sheetBottomTint, Color.White, 0.65f)
                } else {
                    lerp(sheetBottomTint, Color.White, 0.14f)
                }
                val containerAccent = lerp(sheetBottomTint, coverAccentBg, if (isLightCanvas) 0.24f else 0.34f)
                cs.copy(
                    primary = coverAccentBg,
                    onPrimary = coverAccentFg,
                    primaryContainer = containerAccent,
                    onPrimaryContainer = sheetOnSurface,
                    secondaryContainer = containerAccent,
                    onSecondaryContainer = sheetOnSurface,
                    surface = outerBg,
                    onSurface = sheetOnSurface,
                    onSurfaceVariant = sheetOnSurfaceVariant,
                    surfaceContainerLowest = if (isLightCanvas) cardBg else outerBg,
                    surfaceContainerLow = cardBg,
                    surfaceContainer = outerBg,
                    surfaceContainerHigh = outerBg,
                    surfaceContainerHighest = if (isLightCanvas) outerBg else cardBg,
                )
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = activePopover == OuterDockPopover.ENGINE,
            enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 4 } + scaleIn(tween(200), initialScale = 0.94f),
            exit = fadeOut(tween(120)) + slideOutVertically(tween(140)) { it / 5 } + scaleOut(tween(140), targetScale = 0.95f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 18.dp)
                .padding(bottom = 86.dp),
        ) {
            MaterialTheme(
                colorScheme = popoverColorScheme,
                shapes = MaterialTheme.shapes,
                typography = MaterialTheme.typography,
            ) {
                OuterEngineVoicePopover(
                    liveEngineEnum = liveEngineEnum,
                    ttsState = ttsState,
                    hasGeminiKeys = hasGeminiKeys,
                    isCoverSeedActive = isCoverSeedActive,
                    onSelectEngine = onSelectEngine,
                    onSelectGeminiModel = onSelectGeminiModel,
                    onSelectGeminiVoice = onSelectGeminiVoice,
                    onSelectEdgeVoice = onSelectEdgeVoice,
                    onClose = { activePopover = OuterDockPopover.NONE },
                )
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = activePopover == OuterDockPopover.SLEEP,
            enter = fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 4 } + scaleIn(tween(200), initialScale = 0.94f),
            exit = fadeOut(tween(120)) + slideOutVertically(tween(140)) { it / 5 } + scaleOut(tween(140), targetScale = 0.95f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 18.dp)
                .padding(bottom = 86.dp),
        ) {
            MaterialTheme(
                colorScheme = popoverColorScheme,
                shapes = MaterialTheme.shapes,
                typography = MaterialTheme.typography,
            ) {
                OuterSleepTimerPopover(
                    currentDurationMs = ttsState.timeDuration,
                    endOfChapterArmed = endOfChapterSleepArmed,
                    isCoverSeedActive = isCoverSeedActive,
                    onSelectMinutes = { mins ->
                        onSelectSleepMinutes(mins)
                        activePopover = OuterDockPopover.NONE
                    },
                    onSelectEndOfChapter = {
                        onSelectSleepEndOfChapter()
                        activePopover = OuterDockPopover.NONE
                    },
                    onClose = { activePopover = OuterDockPopover.NONE },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ExpandedSheetPlaybackControls(
    ttsState: TtsState,
    shortEngineLabel: String,
    liveEngineEnum: TTSEngineType,
    playerButtonStyle: PlayerButtonStyle,
    sleepBadge: String?,
    activePopover: OuterDockPopover,
    displayedProgress: Float,
    bufferedRanges: List<ClosedFloatingPointRange<Float>>,
    totalSentences: Int,
    isPlaying: Boolean,
    showLoadingRing: Boolean,
    sheetBg: Color = MaterialTheme.colorScheme.surface,
    sheetOnSurface: Color = MaterialTheme.colorScheme.onSurface,
    sheetOnSurfaceVariant: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    coverAccentBg: Color = MaterialTheme.colorScheme.primary,
    coverAccentFg: Color = MaterialTheme.colorScheme.onPrimary,
    isCoverSeedActive: Boolean = false,
    onScrubChange: (Float) -> Unit,
    onScrubFinish: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleEnginePopover: () -> Unit,
    onToggleSleepPopover: () -> Unit,
) {
    val totalMs = if (ttsState.chapterDurationMs > 0L) ttsState.chapterDurationMs else (totalSentences.coerceAtLeast(1) * 4200L)
    val elapsedMs = (displayedProgress.coerceIn(0f, 1f) * totalMs).toLong()
    val elapsedText = formatNowPlayingTime(elapsedMs)
    val totalText = formatNowPlayingTime(totalMs)
    val isAmoled = LocalAmoledBlack.current || MaterialTheme.colorScheme.background == Color.Black
    val isClassic = playerButtonStyle == PlayerButtonStyle.CLASSIC_CENTERED

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Wavy-on-play buffered scrubber + timestamps (matches inner TtsPlayer wavy track)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Slider(
                value = displayedProgress,
                onValueChange = onScrubChange,
                onValueChangeFinished = onScrubFinish,
                enabled = totalSentences > 1,
                colors = SliderDefaults.colors(
                    thumbColor = coverAccentBg,
                    activeTrackColor = coverAccentBg,
                    inactiveTrackColor = sheetOnSurface.copy(alpha = 0.22f),
                ),
                wavyActiveTrack = true,
                animateWave = isPlaying && !showLoadingRing,
                bufferedRanges = bufferedRanges,
                thumbSize = 20.dp,
                trackHeight = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = elapsedText,
                    style = MaterialTheme.typography.labelSmall,
                    color = sheetOnSurfaceVariant,
                )
                Text(
                    text = totalText,
                    style = MaterialTheme.typography.labelSmall,
                    color = sheetOnSurfaceVariant,
                )
            }
        }

        // === HERO TRANSPORT (1:1 Parity With In-Reader Classic vs Asymmetric) ===
        val prevInteraction = remember { MutableInteractionSource() }
        val playInteraction = remember { MutableInteractionSource() }
        val nextInteraction = remember { MutableInteractionSource() }
        val prevPressed by prevInteraction.collectIsPressedAsState()
        val playPressed by playInteraction.collectIsPressedAsState()
        val nextPressed by nextInteraction.collectIsPressedAsState()
        val prevScale by animateFloatAsState(
            targetValue = if (prevPressed) 0.92f else 1f,
            animationSpec = M3Motion.spatialFast(),
            label = "outerPrevScale",
        )
        val playScale by animateFloatAsState(
            targetValue = if (playPressed) 0.94f else 1f,
            animationSpec = M3Motion.spatialFast(),
            label = "outerPlayScale",
        )
        val nextScale by animateFloatAsState(
            targetValue = if (nextPressed) 0.92f else 1f,
            animationSpec = M3Motion.spatialFast(),
            label = "outerNextScale",
        )
        val skipBg = if (isAmoled) {
            Color(0xFF1C1C22)
        } else if (isCoverSeedActive) {
            lerp(sheetBg, coverAccentBg, 0.22f)
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        }
        val skipFg = if (isCoverSeedActive || isAmoled) sheetOnSurface else MaterialTheme.colorScheme.onSecondaryContainer

        if (isClassic) {
            val heroHeight = 76.dp
            val skipHeight = 64.dp
            val playWidth by animateDpAsState(
                targetValue = if (isPlaying) 94.dp else 78.dp,
                animationSpec = M3Motion.spatialDefault(),
                label = "outerClassicPlayWidth",
            )
            val playCorner by animateDpAsState(
                targetValue = if (isPlaying) 24.dp else 38.dp,
                animationSpec = M3Motion.spatialDefault(),
                label = "outerClassicPlayCorner",
            )

            ButtonGroup(
                overflowIndicator = {},
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                customItem(
                    buttonGroupContent = {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(heroHeight)
                                .animateWidth(prevInteraction),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                onClick = onSkipPrev,
                                enabled = ttsState.canSkipPrev,
                                interactionSource = prevInteraction,
                                shape = CircleShape,
                                color = skipBg.copy(alpha = if (ttsState.canSkipPrev) 1f else 0.42f),
                                contentColor = skipFg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(skipHeight)
                                    .scale(prevScale),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipPrevious,
                                        contentDescription = stringResource(R.string.tts_action_prev),
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                        }
                    },
                    menuContent = {},
                )

                customItem(
                    buttonGroupContent = {
                        Surface(
                            onClick = onTogglePlayPause,
                            interactionSource = playInteraction,
                            shape = RoundedCornerShape(playCorner),
                            color = coverAccentBg,
                            contentColor = coverAccentFg,
                            tonalElevation = if (isAmoled) 0.dp else 2.dp,
                            modifier = Modifier
                                .width(playWidth)
                                .height(heroHeight)
                                .animateWidth(playInteraction)
                                .scale(playScale),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (showLoadingRing) {
                                    ExpressiveLoadingIndicator(
                                        modifier = Modifier.size(30.dp),
                                        strokeWidth = 3.dp,
                                        color = coverAccentFg,
                                        trackColor = coverAccentFg.copy(alpha = 0.34f),
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(
                                            if (isPlaying) R.string.tts_action_pause else R.string.tts_action_play,
                                        ),
                                        modifier = Modifier.size(36.dp),
                                    )
                                }
                            }
                        }
                    },
                    menuContent = {},
                )

                customItem(
                    buttonGroupContent = {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(heroHeight)
                                .animateWidth(nextInteraction),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                onClick = onSkipNext,
                                enabled = ttsState.canSkipNext,
                                interactionSource = nextInteraction,
                                shape = CircleShape,
                                color = skipBg.copy(alpha = if (ttsState.canSkipNext) 1f else 0.42f),
                                contentColor = skipFg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(skipHeight)
                                    .scale(nextScale),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = stringResource(R.string.tts_action_next),
                                        modifier = Modifier.size(30.dp),
                                    )
                                }
                            }
                        }
                    },
                    menuContent = {},
                )
            }
        } else {
            // Asymmetric 1:1 parity: wide primary Play/Pause pill + circular SkipPrev + circular SkipNext
            val asymHeight = 68.dp
            val asymCorner by animateDpAsState(
                targetValue = if (playPressed) 22.dp else 34.dp,
                animationSpec = M3Motion.spatialFast(),
                label = "outerAsymPlayCorner",
            )
            ButtonGroup(
                overflowIndicator = {},
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                customItem(
                    buttonGroupContent = {
                        Surface(
                            onClick = onTogglePlayPause,
                            interactionSource = playInteraction,
                            shape = RoundedCornerShape(asymCorner),
                            color = coverAccentBg,
                            contentColor = coverAccentFg,
                            tonalElevation = if (isAmoled) 0.dp else 2.dp,
                            modifier = Modifier
                                .weight(1f)
                                .height(asymHeight)
                                .animateWidth(playInteraction)
                                .scale(playScale),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            ) {
                                if (showLoadingRing) {
                                    ExpressiveLoadingIndicator(
                                        modifier = Modifier.size(26.dp),
                                        strokeWidth = 2.8.dp,
                                        color = coverAccentFg,
                                        trackColor = coverAccentFg.copy(alpha = 0.34f),
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = stringResource(
                                            if (isPlaying) R.string.tts_action_pause else R.string.tts_action_play,
                                        ),
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                                Text(
                                    text = when {
                                        showLoadingRing -> stringResource(R.string.tts_loading)
                                        isPlaying -> stringResource(R.string.tts_action_pause).uppercase()
                                        else -> stringResource(R.string.tts_action_play).uppercase()
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.6.sp,
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    },
                    menuContent = {},
                )
                customItem(
                    buttonGroupContent = {
                        Surface(
                            onClick = onSkipPrev,
                            enabled = ttsState.canSkipPrev,
                            interactionSource = prevInteraction,
                            shape = CircleShape,
                            color = skipBg.copy(alpha = if (ttsState.canSkipPrev) 1f else 0.42f),
                            contentColor = skipFg,
                            modifier = Modifier
                                .size(asymHeight)
                                .animateWidth(prevInteraction)
                                .scale(prevScale),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = stringResource(R.string.tts_action_prev),
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    },
                    menuContent = {},
                )
                customItem(
                    buttonGroupContent = {
                        Surface(
                            onClick = onSkipNext,
                            enabled = ttsState.canSkipNext,
                            interactionSource = nextInteraction,
                            shape = CircleShape,
                            color = skipBg.copy(alpha = if (ttsState.canSkipNext) 1f else 0.42f),
                            contentColor = skipFg,
                            modifier = Modifier
                                .size(asymHeight)
                                .animateWidth(nextInteraction)
                                .scale(nextScale),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = stringResource(R.string.tts_action_next),
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    },
                    menuContent = {},
                )
            }
        }

        // === BOTTOM 3-TILE PURE PIXEL MUSIC DOCK: [ 1.0x | Engine | Sleep ] (NO Stop X, NO redirects) ===
        val cs = MaterialTheme.colorScheme
        val isLightSheet = sheetBg.luminance() > 0.45f
        val dockOuterBg = if (isAmoled) {
            Color(0xFF0C0C10)
        } else if (isCoverSeedActive) {
            if (isLightSheet) lerp(sheetBg, Color.Black, 0.13f) else lerp(sheetBg, Color.Black, 0.28f)
        } else {
            if (isLightSheet) cs.surfaceContainerHighest else cs.surfaceContainerLowest
        }
        val dockTileBg = if (isAmoled) {
            if (isCoverSeedActive) lerp(Color(0xFF22222C), coverAccentBg, 0.16f) else Color(0xFF202028)
        } else if (isCoverSeedActive) {
            if (isLightSheet) {
                lerp(sheetBg, Color.White, 0.72f)
            } else {
                lerp(lerp(sheetBg, Color.White, 0.16f), coverAccentBg, 0.12f)
            }
        } else {
            if (isLightSheet) cs.surfaceContainerLowest else cs.surfaceContainerHighest
        }
        val engineIcon = when (liveEngineEnum) {
            TTSEngineType.GEMINI -> Icons.Rounded.AutoAwesome
            TTSEngineType.EDGE_TTS -> Icons.Rounded.GraphicEq
            else -> Icons.Rounded.Memory
        }
        val dockSpeedTypography = MaterialTheme.typography.copy(
            labelLarge = MaterialTheme.typography.labelLarge.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
        val leftTileShape = RoundedCornerShape(topStart = 27.dp, bottomStart = 27.dp, topEnd = 8.dp, bottomEnd = 8.dp)
        val centerTileShape = RoundedCornerShape(8.dp)
        val rightTileShape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 27.dp, bottomEnd = 27.dp)
        val speedInteraction = remember { MutableInteractionSource() }
        val engineInteraction = remember { MutableInteractionSource() }
        val sleepInteraction = remember { MutableInteractionSource() }
        val enginePressed by engineInteraction.collectIsPressedAsState()
        val sleepPressed by sleepInteraction.collectIsPressedAsState()
        val engineScale by animateFloatAsState(
            targetValue = if (enginePressed) 0.96f else 1f,
            animationSpec = M3Motion.spatialFast(),
            label = "outerDockEngineScale",
        )
        val sleepScale by animateFloatAsState(
            targetValue = if (sleepPressed) 0.96f else 1f,
            animationSpec = M3Motion.spatialFast(),
            label = "outerDockSleepScale",
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(27.dp),
                color = dockOuterBg,
                contentColor = sheetOnSurface,
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 356.dp)
                    .height(62.dp),
            ) {
                ButtonGroup(
                    overflowIndicator = {},
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp),
                ) {
                    // Tile 1: Hold-and-slide Speed control
                    customItem(
                        buttonGroupContent = {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .animateWidth(speedInteraction)
                                    .clip(leftTileShape),
                            ) {
                                MaterialTheme(
                                    colorScheme = cs,
                                    shapes = MaterialTheme.shapes,
                                    typography = dockSpeedTypography,
                                ) {
                                    GboardSpeedPill(
                                        speed = ttsState.speed,
                                        onSpeedChange = onSpeedChange,
                                        containerColor = dockTileBg,
                                        contentColor = sheetOnSurface,
                                        showIcon = false,
                                        shape = leftTileShape,
                                        fillTile = true,
                                        interactionSource = speedInteraction,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        },
                        menuContent = {},
                    )

                    // Tile 2: Real in-sheet Engine & Voice switcher
                    customItem(
                        buttonGroupContent = {
                            val engineOpen = activePopover == OuterDockPopover.ENGINE
                            Surface(
                                onClick = onToggleEnginePopover,
                                interactionSource = engineInteraction,
                                shape = centerTileShape,
                                color = if (engineOpen) coverAccentBg else dockTileBg,
                                contentColor = if (engineOpen) coverAccentFg else sheetOnSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .animateWidth(engineInteraction)
                                    .scale(engineScale)
                                    .clip(centerTileShape),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = engineIcon,
                                        contentDescription = "Engine",
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = shortEngineLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        },
                        menuContent = {},
                    )

                    // Tile 3: Real in-sheet Sleep Timer (with live countdown badge)
                    customItem(
                        buttonGroupContent = {
                            val sleepActive = sleepBadge != null || activePopover == OuterDockPopover.SLEEP
                            Surface(
                                onClick = onToggleSleepPopover,
                                interactionSource = sleepInteraction,
                                shape = rightTileShape,
                                color = if (sleepActive) coverAccentBg else dockTileBg,
                                contentColor = if (sleepActive) coverAccentFg else sheetOnSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .animateWidth(sleepInteraction)
                                    .scale(sleepScale)
                                    .clip(rightTileShape),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bedtime,
                                        contentDescription = "Sleep Timer",
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = sleepBadge ?: "Sleep",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        },
                        menuContent = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun OuterEngineVoicePopover(
    liveEngineEnum: TTSEngineType,
    ttsState: TtsState,
    hasGeminiKeys: Boolean,
    isCoverSeedActive: Boolean = false,
    onSelectEngine: (TTSEngineType) -> Unit,
    onSelectGeminiModel: (String) -> Unit,
    onSelectGeminiVoice: (String) -> Unit,
    onSelectEdgeVoice: (String) -> Unit,
    onClose: () -> Unit,
) {
    val isAmoled = LocalAmoledBlack.current || MaterialTheme.colorScheme.background == Color.Black
    val tintedSurfaces = rememberTintedSurfaceTokens()
    val popoverBg = when {
        isAmoled -> Color(0xFF101014)
        isCoverSeedActive -> MaterialTheme.colorScheme.surface
        else -> tintedSurfaces.popoverOuter
    }
    val chipBg = when {
        isAmoled -> Color(0xFF1C1C22)
        isCoverSeedActive -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> tintedSurfaces.popoverCard
    }

    val engineOptions = remember {
        listOf(TTSEngineType.GEMINI, TTSEngineType.EDGE_TTS, TTSEngineType.OFFLINE_NEURAL_AI)
    }
    val selectedEngine = if (liveEngineEnum in engineOptions) liveEngineEnum else TTSEngineType.EDGE_TTS
    val quickGeminiVoices = remember {
        TtsVoiceCatalog.geminiVoices.take(10)
    }
    val quickEdgeVoices = remember {
        TtsVoiceCatalog.edgeVoices.take(10)
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = popoverBg,
        tonalElevation = if (isAmoled) 0.dp else 6.dp,
        shadowElevation = 10.dp,
        modifier = Modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures { /* absorb inside popover */ } },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Engine & Voice",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            ConnectedOptionButtonGroup(
                options = engineOptions,
                selectedOption = selectedEngine,
                labelProvider = { engine ->
                    when (engine) {
                        TTSEngineType.GEMINI -> "Gemini"
                        TTSEngineType.EDGE_TTS -> "Edge"
                        TTSEngineType.OFFLINE_NEURAL_AI -> "Offline"
                        TTSEngineType.SYSTEM -> "System"
                    }
                },
                leadingIconProvider = { engine ->
                    when (engine) {
                        TTSEngineType.GEMINI -> Icons.Rounded.AutoAwesome
                        TTSEngineType.EDGE_TTS -> Icons.Rounded.GraphicEq
                        else -> Icons.Rounded.Memory
                    }
                },
                enabledProvider = { engine ->
                    !(engine == TTSEngineType.GEMINI && !hasGeminiKeys)
                },
                showSelectedCheck = false,
                onSelect = onSelectEngine,
            )

            when (selectedEngine) {
                TTSEngineType.GEMINI -> {
                    val activeModel = ttsState.activeGeminiModel.ifBlank { ttsState.geminiModel }
                    ConnectedOptionButtonGroup(
                        options = TtsVoiceCatalog.geminiModels,
                        selectedOption = TtsVoiceCatalog.geminiModels.firstOrNull { it.id == activeModel }
                            ?: TtsVoiceCatalog.geminiModels.last(),
                        labelProvider = { model ->
                            if (model.id.contains("lite", ignoreCase = true)) "Flash-Lite" else "Flash"
                        },
                        showSelectedCheck = true,
                        onSelect = { onSelectGeminiModel(it.id) },
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(quickGeminiVoices, key = { it.id }) { voice ->
                            val selected = ttsState.geminiVoice.equals(voice.id, ignoreCase = true)
                            PopoverVoiceChip(
                                label = voice.displayName,
                                selected = selected,
                                unselectedBg = chipBg,
                                onClick = { onSelectGeminiVoice(voice.id) },
                            )
                        }
                    }
                }

                TTSEngineType.EDGE_TTS -> {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(quickEdgeVoices, key = { it.shortName }) { voice ->
                            val selected = ttsState.edgeVoice.equals(voice.shortName, ignoreCase = true)
                            PopoverVoiceChip(
                                label = voice.displayName,
                                selected = selected,
                                unselectedBg = chipBg,
                                onClick = { onSelectEdgeVoice(voice.shortName) },
                            )
                        }
                    }
                }

                else -> {
                    Text(
                        text = if (ttsState.engineModel.isNotBlank()) {
                            "Offline model: ${ttsState.engineModel}"
                        } else {
                            "Using on-device offline narration"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PopoverVoiceChip(
    label: String,
    selected: Boolean,
    unselectedBg: Color,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = if (selected) RoundedCornerShape(12.dp) else CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else unselectedBg,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OuterSleepTimerPopover(
    currentDurationMs: Long,
    endOfChapterArmed: Boolean,
    isCoverSeedActive: Boolean = false,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfChapter: () -> Unit,
    onClose: () -> Unit,
) {
    val isAmoled = LocalAmoledBlack.current || MaterialTheme.colorScheme.background == Color.Black
    val tintedSurfaces = rememberTintedSurfaceTokens()
    val popoverBg = when {
        isAmoled -> Color(0xFF101014)
        isCoverSeedActive -> MaterialTheme.colorScheme.surface
        else -> tintedSurfaces.popoverOuter
    }
    val chipBg = when {
        isAmoled -> Color(0xFF1C1C22)
        isCoverSeedActive -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> tintedSurfaces.popoverCard
    }
    val currentMinutes = ((currentDurationMs + 30_000L) / 60_000L).toInt()
    val options = remember { listOf(0 to "Off", 15 to "15 min", 30 to "30 min", 45 to "45 min", 60 to "60 min") }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = popoverBg,
        tonalElevation = if (isAmoled) 0.dp else 6.dp,
        shadowElevation = 10.dp,
        modifier = Modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .pointerInput(Unit) { detectTapGestures { /* absorb inside popover */ } },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Sleep Timer",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                options.forEach { (mins, label) ->
                    val selected = if (mins == 0) {
                        !endOfChapterArmed && currentDurationMs <= 0L
                    } else {
                        !endOfChapterArmed && currentDurationMs > 0L && abs(currentMinutes - mins) <= 1
                    }
                    PopoverVoiceChip(
                        label = label,
                        selected = selected,
                        unselectedBg = chipBg,
                        onClick = { onSelectMinutes(mins) },
                    )
                }
                PopoverVoiceChip(
                    label = "End of Chapter",
                    selected = endOfChapterArmed,
                    unselectedBg = chipBg,
                    onClick = onSelectEndOfChapter,
                )
            }
        }
    }
}

private data class SyncedWordSlice(
    val text: String,
    val startFrac: Float,
    val endFrac: Float,
)

private data class SyncedLyricClause(
    val key: String,
    val parentSentenceIndex: Int,
    val displayText: String,
    val startFrac: Float,
    val endFrac: Float,
    val words: List<SyncedWordSlice>,
)

private fun wordTimingWeight(token: String): Float {
    val len = token.length.coerceAtLeast(1).toFloat()
    val last = token.lastOrNull()
    val pause = when (last) {
        '.', '!', '?', '।' -> 2.8f
        ';', ':', '—', '–' -> 2.4f
        ',' -> 1.6f
        else -> 0.45f
    }
    return len + pause
}

private fun splitSentenceIntoLyricClauses(
    sentenceIndex: Int,
    rawSentence: String,
): List<SyncedLyricClause> {
    val cleaned = rawSentence.trim()
    if (cleaned.isEmpty()) return emptyList()
    val tokens = cleaned.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return emptyList()

    val weights = FloatArray(tokens.size)
    var totalWeight = 0f
    for (i in tokens.indices) {
        val w = wordTimingWeight(tokens[i])
        weights[i] = w
        totalWeight += w
    }
    if (totalWeight <= 0f) totalWeight = tokens.size.toFloat()

    // Group words into crisp 1–2 line lyric clauses (~7–13 words / ~50–78 chars max)
    val groups = ArrayList<IntRange>()
    var start = 0
    while (start < tokens.size) {
        var end = start
        var charLen = 0
        var softBreakIdx = -1
        while (end < tokens.size) {
            val tok = tokens[end]
            val added = if (end == start) tok.length else tok.length + 1
            val wordCount = end - start + 1
            val nextCharLen = charLen + added
            if (wordCount > 1 && (wordCount > 13 || nextCharLen > 78)) {
                break
            }
            charLen = nextCharLen
            val lastCh = tok.lastOrNull()
            val isNaturalBreak = lastCh == ',' || lastCh == ';' || lastCh == ':' ||
                lastCh == '—' || lastCh == '–' || lastCh == '।'
            if (isNaturalBreak && (wordCount >= 6 || charLen >= 40)) {
                softBreakIdx = end
                if (wordCount >= 8 || charLen >= 50) {
                    end++
                    break
                }
            }
            end++
        }
        val groupEnd = when {
            end >= tokens.size -> tokens.lastIndex
            softBreakIdx >= start + 4 && (tokens.size - (softBreakIdx + 1)) >= 2 -> softBreakIdx
            else -> {
                val tentativeLast = (end - 1).coerceAtLeast(start)
                // Avoid leaving a tiny orphan 1–2 word tail clause
                if (tokens.size - (tentativeLast + 1) in 1..2 &&
                    tentativeLast - start + 1 <= 11
                ) {
                    tokens.lastIndex
                } else {
                    tentativeLast
                }
            }
        }
        groups.add(start..groupEnd)
        start = groupEnd + 1
    }

    var runningWeight = 0f
    return groups.mapIndexed { clauseIdx, range ->
        var clauseWeight = 0f
        for (i in range) clauseWeight += weights[i]
        val cStartFrac = (runningWeight / totalWeight).coerceIn(0f, 1f)
        val cEndFrac = ((runningWeight + clauseWeight) / totalWeight).coerceIn(cStartFrac, 1f)
        val safeClauseW = clauseWeight.coerceAtLeast(0.001f)
        var innerW = 0f
        val wordSlices = ArrayList<SyncedWordSlice>(range.last - range.first + 1)
        for (i in range) {
            val wStart = (innerW / safeClauseW).coerceIn(0f, 1f)
            innerW += weights[i]
            val wEnd = (innerW / safeClauseW).coerceIn(wStart, 1f)
            wordSlices.add(SyncedWordSlice(tokens[i], wStart, wEnd))
        }
        runningWeight += clauseWeight
        val clauseText = tokens.subList(range.first, range.last + 1).joinToString(" ")
        SyncedLyricClause(
            key = "${sentenceIndex}_$clauseIdx",
            parentSentenceIndex = sentenceIndex,
            displayText = clauseText,
            startFrac = cStartFrac,
            endFrac = cEndFrac,
            words = wordSlices,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FadedSyncedTextView(
    ttsState: TtsState,
    sheetBg: Color,
    sheetOnSurface: Color = MaterialTheme.colorScheme.onSurface,
    activeTextColor: Color = MaterialTheme.colorScheme.primary,
    onSeekToSentence: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sentences = ttsState.speakingSentences
    val activeIdx = ttsState.currentSentenceIndex.coerceIn(0, (sentences.size - 1).coerceAtLeast(0))
    val liveEnabled = ttsState.liveWordHighlightEnabled
    val listState = rememberLazyListState()

    if (!liveEnabled) {
        // Classic whole-sentence synced text view (100% unchanged when toggle is OFF)
        LaunchedEffect(activeIdx, sentences.size) {
            if (sentences.isNotEmpty() && activeIdx in sentences.indices) {
                val viewportHeight = listState.layoutInfo.viewportSize.height
                val scrollOffset = if (viewportHeight > 0) -(viewportHeight / 3) else 0
                listState.animateScrollToItem(index = activeIdx, scrollOffset = scrollOffset)
            }
        }

        Box(modifier = modifier.fillMaxWidth()) {
            if (sentences.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.tts_no_synced_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = sheetOnSurface.copy(alpha = 0.68f),
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = 42.dp, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(sentences) { index, speakSentence ->
                        val isActive = index == activeIdx
                        Text(
                            text = speakSentence.sentence,
                            style = if (isActive) {
                                MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 20.5.sp,
                                    lineHeight = 29.sp,
                                )
                            } else {
                                MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 17.sp,
                                    lineHeight = 25.sp,
                                )
                            },
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            color = if (isActive) {
                                activeTextColor
                            } else {
                                sheetOnSurface.copy(alpha = 0.45f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(),
                                ) { onSeekToSentence(index) }
                                .padding(horizontal = 2.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            SyncedTextEdgeFades(sheetBg = sheetBg)
        }
        return
    }

    // === Live Word-Fill & Dancing Lyric Clause Mode ===
    val clauses = remember(sentences) {
        buildList {
            sentences.forEachIndexed { idx, s ->
                addAll(splitSentenceIntoLyricClauses(idx, s.sentence))
            }
        }
    }

    val isPlaying = ttsState.isPlaying
    val timingSentenceIdx = ttsState.activeSentenceIndex
    val anchorPosMs = ttsState.activeSentencePositionMs
    val anchorDurMs = ttsState.activeSentenceDurationMs
    val anchorRate = ttsState.activeSentencePlaybackRate
    val anchorElapsedMs = ttsState.activeSentenceSyncedAtElapsedMs

    val liveSentenceProgressState = remember(activeIdx) {
        mutableFloatStateOf(
            if (timingSentenceIdx == activeIdx && anchorDurMs > 0L) {
                (anchorPosMs.toFloat() / anchorDurMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            },
        )
    }

    LaunchedEffect(activeIdx, isPlaying, timingSentenceIdx, anchorPosMs, anchorDurMs, anchorRate, anchorElapsedMs) {
        if (sentences.isEmpty()) {
            liveSentenceProgressState.floatValue = 0f
            return@LaunchedEffect
        }
        val activeSentenceLen = sentences.getOrNull(activeIdx)?.sentence?.length?.coerceAtLeast(1) ?: 40
        val effectiveDurMs = if (timingSentenceIdx == activeIdx && anchorDurMs > 0L) {
            anchorDurMs
        } else {
            (activeSentenceLen * 66.7).toLong().coerceAtLeast(450L)
        }
        val basePosMs = if (timingSentenceIdx == activeIdx) {
            anchorPosMs.coerceIn(0L, effectiveDurMs)
        } else {
            0L
        }
        val baseElapsedMs = if (timingSentenceIdx == activeIdx && anchorElapsedMs > 0L) {
            anchorElapsedMs
        } else {
            SystemClock.elapsedRealtime()
        }
        val rate = if (timingSentenceIdx == activeIdx && anchorRate > 0f) anchorRate else ttsState.speed.coerceIn(0.25f, 3.0f)

        if (!isPlaying) {
            // Freeze cleanly on the exact spoken word when paused
            liveSentenceProgressState.floatValue = (basePosMs.toFloat() / effectiveDurMs.toFloat()).coerceIn(0f, 1f)
            return@LaunchedEffect
        }

        while (true) {
            val nowElapsed = SystemClock.elapsedRealtime()
            val elapsedDeltaMs = ((nowElapsed - baseElapsedMs).coerceAtLeast(0L) * rate).toLong()
            val currentPosMs = (basePosMs + elapsedDeltaMs).coerceIn(0L, effectiveDurMs)
            val nextProgress = (currentPosMs.toFloat() / effectiveDurMs.toFloat()).coerceIn(0f, 1f)
            if (nextProgress >= 1f || abs(nextProgress - liveSentenceProgressState.floatValue) >= 0.006f) {
                liveSentenceProgressState.floatValue = nextProgress
            }
            if (nextProgress >= 1f) break
            delay(65L)
        }
    }

    val activeClauseIndex by remember(clauses, activeIdx) {
        derivedStateOf {
            if (clauses.isEmpty()) {
                -1
            } else {
                val progress = liveSentenceProgressState.floatValue
                val match = clauses.indexOfFirst { clause ->
                    clause.parentSentenceIndex == activeIdx &&
                        progress >= clause.startFrac &&
                        progress < clause.endFrac
                }
                if (match >= 0) {
                    match
                } else {
                    val lastForSentence = clauses.indexOfLast { it.parentSentenceIndex == activeIdx }
                    val firstForSentence = clauses.indexOfFirst { it.parentSentenceIndex == activeIdx }
                    when {
                        lastForSentence >= 0 && progress >= 0.99f -> lastForSentence
                        firstForSentence >= 0 -> firstForSentence
                        else -> clauses.indexOfFirst { it.parentSentenceIndex >= activeIdx }.takeIf { it >= 0 } ?: 0
                    }
                }
            }
        }
    }

    // Track manual user scroll so auto-centering yields cleanly while scrolling
    var userScrolledAtMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            if (scrolling) {
                userScrolledAtMs = SystemClock.elapsedRealtime()
            }
        }
    }
    LaunchedEffect(activeClauseIndex, clauses.size) {
        if (clauses.isNotEmpty() && activeClauseIndex in clauses.indices) {
            val sinceManualMs = SystemClock.elapsedRealtime() - userScrolledAtMs
            if (!listState.isScrollInProgress && (userScrolledAtMs == 0L || sinceManualMs > 2800L)) {
                val viewportHeight = listState.layoutInfo.viewportSize.height
                val scrollOffset = if (viewportHeight > 0) -(viewportHeight / 3) else 0
                listState.animateScrollToItem(index = activeClauseIndex, scrollOffset = scrollOffset)
            }
        }
    }

    val density = LocalDensity.current
    val danceLiftPx = with(density) { 2.2.dp.toPx() }

    Box(modifier = modifier.fillMaxWidth()) {
        if (clauses.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.tts_no_synced_text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = sheetOnSurface.copy(alpha = 0.68f),
                )
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 42.dp, bottom = 52.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(
                    items = clauses,
                    key = { _, clause -> clause.key },
                ) { index, clause ->
                    val isActive = index == activeClauseIndex
                    val isAlreadySpoken = index < activeClauseIndex

                    if (isActive) {
                        ActiveLyricClauseRow(
                            clause = clause,
                            liveSentenceProgressState = liveSentenceProgressState,
                            isPlaying = isPlaying,
                            activeTextColor = activeTextColor,
                            danceLiftPx = danceLiftPx,
                            onSeekToSentence = onSeekToSentence,
                        )
                    } else {
                        Text(
                            text = clause.displayText,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 17.5.sp,
                                lineHeight = 25.sp,
                            ),
                            fontWeight = FontWeight.Medium,
                            color = sheetOnSurface.copy(alpha = if (isAlreadySpoken) 0.52f else 0.36f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(),
                                ) { onSeekToSentence(clause.parentSentenceIndex) }
                                .padding(horizontal = 4.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }

        SyncedTextEdgeFades(sheetBg = sheetBg)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveLyricClauseRow(
    clause: SyncedLyricClause,
    liveSentenceProgressState: FloatState,
    isPlaying: Boolean,
    activeTextColor: Color,
    danceLiftPx: Float,
    onSeekToSentence: (Int) -> Unit,
) {
    val liveSentenceProgress = liveSentenceProgressState.floatValue
    val clauseSpan = (clause.endFrac - clause.startFrac).coerceAtLeast(0.001f)
    val clauseLocalProgress = ((liveSentenceProgress - clause.startFrac) / clauseSpan)
        .coerceIn(0f, 1f)
    val wordStyle = MaterialTheme.typography.titleLarge.copy(
        fontSize = 21.sp,
        lineHeight = 29.sp,
        fontWeight = FontWeight.Bold,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(),
            ) { onSeekToSentence(clause.parentSentenceIndex) }
            .padding(horizontal = 4.dp, vertical = 6.dp),
    ) {
        clause.words.forEach { word ->
            val wSpan = (word.endFrac - word.startFrac).coerceAtLeast(0.001f)
            val wordFill = ((clauseLocalProgress - word.startFrac) / wSpan).coerceIn(0f, 1f)
            val isCurrentWord = isPlaying &&
                clauseLocalProgress >= word.startFrac &&
                clauseLocalProgress < word.endFrac
            val liftTarget = if (isCurrentWord) {
                // Smooth arch peak in the middle of the word sweep, settling cleanly to 0
                sin(wordFill * Math.PI).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }
            val animatedLift by animateFloatAsState(
                targetValue = liftTarget,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 460f,
                ),
                label = "lyricWordLift",
            )
            Box(
                modifier = Modifier.graphicsLayer {
                    translationY = -danceLiftPx * animatedLift
                    val s = 1f + 0.045f * animatedLift
                    scaleX = s
                    scaleY = s
                },
            ) {
                Text(
                    text = word.text,
                    style = wordStyle,
                    color = activeTextColor.copy(alpha = 0.36f),
                    maxLines = 1,
                    softWrap = false,
                )
                if (wordFill > 0.005f) {
                    Text(
                        text = word.text,
                        style = wordStyle,
                        color = activeTextColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.drawWithContent {
                            clipRect(right = size.width * wordFill) {
                                this@drawWithContent.drawContent()
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.SyncedTextEdgeFades(sheetBg: Color) {
    // Smooth top edge fade using exact uniform canvas color
    Box(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(44.dp)
            .background(
                Brush.verticalGradient(
                    0.0f to sheetBg,
                    0.40f to sheetBg.copy(alpha = 0.72f),
                    1.0f to Color.Transparent,
                ),
            ),
    )

    // Smooth bottom edge fade using exact uniform canvas color
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(48.dp)
            .background(
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.60f to sheetBg.copy(alpha = 0.72f),
                    1.0f to sheetBg,
                ),
            ),
    )
}
