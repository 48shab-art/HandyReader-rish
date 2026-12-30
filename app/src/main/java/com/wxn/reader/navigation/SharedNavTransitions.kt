package com.wxn.reader.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Scale
import com.wxn.reader.BuildConfig
import com.wxn.reader.data.source.local.ScrollPhysicsPref
import com.wxn.reader.data.source.local.UiLabPreferences
import kotlin.math.abs
import kotlin.math.sin

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

val LocalAnimatedContentScope = compositionLocalOf<AnimatedContentScope?> { null }

enum class BookOpenAnimationStyle(val key: String) {
    ORIGIN_ZOOM("origin_zoom"),
    APPLE_BOOKS_HINGE("apple_books");

    companion object {
        fun fromKey(raw: String?): BookOpenAnimationStyle =
            entries.firstOrNull { it.key == raw } ?: ORIGIN_ZOOM
    }
}

enum class BookOpenAnimationSpeed(
    val key: String,
    val label: String,
    val openMs: Int,
    val closeMs: Int,
    val springStiffness: Float,
    val springDamping: Float,
) {
    FAST(
        key = "fast",
        label = "Fast",
        openMs = 280,
        closeMs = 200,
        springStiffness = 460f,
        springDamping = 0.88f,
    ),
    MEDIUM(
        key = "medium",
        label = "Medium",
        openMs = 380,
        closeMs = 270,
        springStiffness = 280f,
        springDamping = 0.88f,
    ),
    COMFORTABLE(
        key = "comfortable",
        label = "Comfortable",
        openMs = 500,
        closeMs = 360,
        springStiffness = 175f,
        springDamping = 0.90f,
    );

    companion object {
        fun fromKey(raw: String?): BookOpenAnimationSpeed =
            entries.firstOrNull { it.key == raw } ?: COMFORTABLE
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
private fun bookCoverBoundsTransform(speed: BookOpenAnimationSpeed): BoundsTransform =
    BoundsTransform { _, _ ->
        spring(
            dampingRatio = speed.springDamping,
            stiffness = speed.springStiffness,
        )
    }

/**
 * Shared transition state for book open/close animations across EPUB, PDF, MD, HTML & TXT.
 */
object BookTransitionState {
    @Volatile
    var isReturningFromBook: Boolean = false

    @Volatile
    var activeCoverPath: String? = null

    @Volatile
    var activeBookTitle: String = ""

    var animationStyle: BookOpenAnimationStyle by mutableStateOf(BookOpenAnimationStyle.ORIGIN_ZOOM)

    var animationSpeed: BookOpenAnimationSpeed by mutableStateOf(BookOpenAnimationSpeed.COMFORTABLE)
}

@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.sharedBookCoverBounds(
    bookId: Long,
    drawTransitionBorder: Boolean = false,
): Modifier = composed {
    if (bookId <= 0L) return@composed this
    val sharedScope = LocalSharedTransitionScope.current ?: return@composed this
    val animScope = LocalAnimatedContentScope.current ?: return@composed this
    val morphShape = RoundedCornerShape(16.dp)
    val hairlineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val activeSpeed = BookTransitionState.animationSpeed
    val boundsTransform = remember(activeSpeed) { bookCoverBoundsTransform(activeSpeed) }
    with(sharedScope) {
        val base = this@composed.sharedBounds(
            sharedContentState = rememberSharedContentState(key = "book_cover_$bookId"),
            animatedVisibilityScope = animScope,
            enter = EnterTransition.None,
            exit = ExitTransition.None,
            boundsTransform = boundsTransform,
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
                contentScale = ContentScale.FillWidth,
                alignment = Alignment.TopCenter,
            ),
            clipInOverlayDuringTransition = OverlayClip(morphShape),
        )
        if (!drawTransitionBorder) {
            base
        } else {
            // Static modifier chain: read isTransitionActive inside drawWithContent only
            // to prevent SharedTransitionLayout deadlocks.
            base.drawWithContent {
                drawContent()
                if (sharedScope.isTransitionActive &&
                    BookTransitionState.animationStyle == BookOpenAnimationStyle.ORIGIN_ZOOM
                ) {
                    val strokeWidthPx = 1.dp.toPx()
                    val inset = strokeWidthPx / 2f
                    val radiusPx = 16.dp.toPx()
                    drawRoundRect(
                        color = hairlineColor,
                        topLeft = Offset(inset, inset),
                        size = Size(
                            width = (size.width - strokeWidthPx).coerceAtLeast(0f),
                            height = (size.height - strokeWidthPx).coerceAtLeast(0f),
                        ),
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = strokeWidthPx),
                    )
                }
            }
        }
    }
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

/**
 * Lightweight GPU-accelerated 3D hardcover spine flip overlay for Style B (`APPLE_BOOKS_HINGE`).
 * Stops composing completely once opened (`progress >= 0.99f`) so steady-state reading has 0% GPU cost.
 */
@Composable
fun BookCoverHingeOverlay(
    bookId: Long,
    isClosing: Boolean,
    fallbackCoverPath: String? = null,
    fallbackTitle: String = "",
    modifier: Modifier = Modifier,
) {
    if (BookTransitionState.animationStyle != BookOpenAnimationStyle.APPLE_BOOKS_HINGE) return

    val context = LocalContext.current
    val activeSpeed = BookTransitionState.animationSpeed
    val hingeProgress = remember { Animatable(0f) }
    var hasOpened by remember { mutableStateOf(false) }
    var lastRealBookId by remember { mutableLongStateOf(-1L) }

    LaunchedEffect(bookId, isClosing) {
        val isDifferentBook = bookId > 0L && lastRealBookId > 0L && lastRealBookId != bookId
        if (bookId > 0L) lastRealBookId = bookId

        if (isClosing) {
            hasOpened = false
            hingeProgress.snapTo(0.85f)
            hingeProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = activeSpeed.closeMs, easing = FastOutSlowInEasing),
            )
        } else if (!hasOpened || isDifferentBook) {
            hingeProgress.snapTo(0f)
            hingeProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = activeSpeed.openMs, easing = FastOutSlowInEasing),
            )
            hasOpened = true
        }
    }

    val progress = hingeProgress.value
    if (!isClosing && progress >= 0.99f) return

    val resolvedCover = BookTransitionState.activeCoverPath?.takeIf { it.isNotBlank() }
        ?: fallbackCoverPath?.takeIf { it.isNotBlank() }
    val resolvedTitle = BookTransitionState.activeBookTitle.ifBlank { fallbackTitle }
    var coverLoadFailed by remember(resolvedCover) { mutableStateOf(false) }

    val shadowPeak = sin(progress.toDouble() * Math.PI).toFloat().coerceIn(0f, 1f)
    val coverAlpha = if (progress < 0.82f) 1f else lerp(1f, 0f, (progress - 0.82f) / 0.18f)
    val coverShape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
    val fallbackTop = MaterialTheme.colorScheme.primaryContainer
    val fallbackBottom = MaterialTheme.colorScheme.surfaceContainerHighest
    val fallbackText = MaterialTheme.colorScheme.onPrimaryContainer
    val spineTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                transformOrigin = TransformOrigin(0f, 0.5f)
                cameraDistance = 18f * density
                rotationY = lerp(0f, -110f, progress)
                alpha = coverAlpha
            }
            .clip(coverShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        if (!resolvedCover.isNullOrBlank() && !coverLoadFailed) {
            val request = remember(resolvedCover, context) {
                ImageRequest.Builder(context)
                    .data(resolvedCover)
                    .size(600)
                    .scale(Scale.FILL)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onError = { coverLoadFailed = true },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(fallbackTop, fallbackBottom))),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(12.dp)
                        .fillMaxHeight()
                        .background(spineTint),
                )
                if (resolvedTitle.isNotBlank()) {
                    Text(
                        text = resolvedTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = fallbackText,
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 36.dp),
                    )
                }
            }
        }

        if (shadowPeak > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to Color.Black.copy(alpha = 0.36f * shadowPeak),
                            0.18f to Color.Black.copy(alpha = 0.14f * shadowPeak),
                            0.5f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.08f * shadowPeak),
                        ),
                    ),
            )
        }
    }
}

@Composable
fun rememberConfiguredFlingBehavior(): FlingBehavior {
    val uiLabState by UiLabPreferences.state.collectAsStateWithLifecycle()
    val useWeightedGlide = BuildConfig.ENABLE_UI_LAB &&
        uiLabState.unlocked &&
        uiLabState.scrollPhysics == ScrollPhysicsPref.WEIGHTED_GLIDE
    val defaultFling = ScrollableDefaults.flingBehavior()
    if (!useWeightedGlide) return defaultFling

    val glideDecay = remember { exponentialDecay<Float>(frictionMultiplier = 0.55f) }
    return remember(glideDecay) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                if (abs(initialVelocity) < 1f) return initialVelocity
                var velocityLeft = initialVelocity
                var prev = 0f
                AnimationState(
                    initialValue = 0f,
                    initialVelocity = initialVelocity,
                ).animateDecay(glideDecay) {
                    val delta = value - prev
                    val consumed = scrollBy(delta)
                    prev = value
                    velocityLeft = velocity
                    if (abs(delta - consumed) > 0.5f) cancelAnimation()
                }
                return velocityLeft
            }
        }
    }
}
