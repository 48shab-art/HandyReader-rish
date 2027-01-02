package com.wxn.reader.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.view.RoundedCorner
import android.view.View
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Scale
import com.wxn.reader.BuildConfig
import com.wxn.reader.data.source.local.PerfColorTelemetry
import com.wxn.reader.data.source.local.ScrollPhysicsPref
import com.wxn.reader.data.source.local.UiLabPreferences
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class BookOpenAnimationStyle(val key: String) {
    ORIGIN_ZOOM("origin_zoom"),
    APPLE_BOOKS_HINGE("apple_books");

    companion object {
        fun fromKey(raw: String?): BookOpenAnimationStyle =
            entries.firstOrNull { it.key == raw } ?: ORIGIN_ZOOM
    }
}

private val HingeCoverShape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
private val CachedRoundedShapes = Array(65) { RoundedCornerShape(it.dp) }
private val CloseFlightDecelerate = CubicBezierEasing(0.18f, 0.88f, 0.24f, 1.0f)

private const val MAX_BEZEL_CORNER_DP = 22f
private const val TARGET_COVER_CORNER_DP = 16f
private const val DEFAULT_BEZEL_CORNER_DP = 22f
private const val CLOSE_FLIGHT_DURATION_MS = 335
private const val CLOSE_ARC_LIFT_DP = 42f
private const val CATCH_SHIFT_DP = 8f

enum class CoverSlotPriority(val rank: Int) {
    SHELF(1),
    RECENT(2),
    HERO(3),
}

val LocalCoverSlotPriority = compositionLocalOf { CoverSlotPriority.SHELF }
val LocalIsCoverTabActive = compositionLocalOf { true }
val LocalIsBookOpenInFlight = compositionLocalOf { false }

private fun cachedRoundedShape(radiusDp: Float): RoundedCornerShape {
    val idx = radiusDp.roundToInt().coerceIn(0, CachedRoundedShapes.lastIndex)
    return CachedRoundedShapes[idx]
}

private fun resolveDeviceBezelCornerDp(view: View?, density: Float): Float {
    if (view == null || density <= 0f || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return DEFAULT_BEZEL_CORNER_DP
    }
    val topLeftPx = view.rootWindowInsets
        ?.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)
        ?.radius ?: 0
    return if (topLeftPx > 0) {
        min(topLeftPx / density, MAX_BEZEL_CORNER_DP).coerceAtLeast(12f)
    } else {
        DEFAULT_BEZEL_CORNER_DP
    }
}

fun resolveBookFormatTag(fileType: String?, filePath: String?): String {
    val normalizedType = fileType?.trim()?.uppercase(Locale.US).orEmpty()
    val decodedPath = filePath?.let { runCatching { Uri.decode(it) }.getOrDefault(it) }.orEmpty()
    val ext = decodedPath
        .substringBefore('?')
        .substringBefore('#')
        .substringAfterLast('.', "")
        .trim()
        .uppercase(Locale.US)
    return when {
        normalizedType == "PDF" || ext == "PDF" -> "PDF"
        normalizedType == "MD" || normalizedType == "MARKDOWN" || ext == "MD" || ext == "MARKDOWN" -> "MD"
        normalizedType == "TXT" || normalizedType == "TEXT" || ext == "TXT" -> "TXT"
        normalizedType == "HTML" || normalizedType == "HTM" || ext == "HTML" || ext == "HTM" -> "HTML"
        normalizedType == "EPUB" || ext == "EPUB" -> "EPUB"
        normalizedType.isNotBlank() && normalizedType != "UNKNOWN" -> normalizedType
        ext.isNotBlank() && ext.length <= 5 -> ext
        else -> "EPUB"
    }
}

/**
 * Shared cover-coordinate registry & animation state across EPUB, PDF, MD, HTML & TXT.
 * Uses pure GPU transforms (`graphicsLayer`) with zero `SharedTransitionLayout` / `sharedBounds`.
 */
object BookTransitionState {
    @Volatile
    var isReturningFromBook: Boolean = false

    @Volatile
    var isCloseInFlight: Boolean = false

    @Volatile
    var activeBookId: Long = -1L

    @Volatile
    var activeCoverPath: String? = null

    @Volatile
    var activeBookTitle: String = ""

    @Volatile
    var activeBookFormat: String = ""

    @Volatile
    var activeSourceRect: Rect? = null

    val coverBoundsByBookId: MutableMap<Long, Rect> = ConcurrentHashMap()

    private class LiveCoverEntry(
        val token: Any,
        val rect: Rect,
        val priority: Int,
        val isOnActiveTab: Boolean,
        val updatedSeq: Long,
    )

    private val slotsLock = Any()
    private val liveSlotsByBookId = HashMap<Long, MutableList<LiveCoverEntry>>()
    private var slotSeq: Long = 0L

    var catchingBookId: Long by mutableLongStateOf(-1L)
        private set

    var catchIncomingOffsetX: Float = 0f
        private set

    var catchIncomingOffsetY: Float = 0f
        private set

    var catchTriggerSeq: Int by mutableIntStateOf(0)
        private set

    @Volatile
    var catchTriggerTimestampMs: Long = 0L
        private set

    var animationStyle: BookOpenAnimationStyle by mutableStateOf(BookOpenAnimationStyle.ORIGIN_ZOOM)

    /**
     * Snapshot progress of how open the book overlay currently is:
     * `0f` = fully closed on Home/Library, `1f` = fully open in Reader.
     * Read strictly inside `Modifier.graphicsLayer { ... }` so Home/Library never recompose per frame.
     */
    var bookOverlayProgress: Float by mutableFloatStateOf(0f)

    private fun isValidRect(rect: Rect?): Boolean =
        rect != null &&
            rect.width > 1f &&
            rect.height > 1f &&
            rect.left.isFinite() &&
            rect.top.isFinite() &&
            rect.right.isFinite() &&
            rect.bottom.isFinite()

    private fun pickBestLocked(entries: List<LiveCoverEntry>?): LiveCoverEntry? {
        if (entries.isNullOrEmpty()) return null
        var best = entries[0]
        for (i in 1 until entries.size) {
            val e = entries[i]
            val better = when {
                e.isOnActiveTab != best.isOnActiveTab -> e.isOnActiveTab
                e.priority != best.priority -> e.priority > best.priority
                else -> e.updatedSeq > best.updatedSeq
            }
            if (better) best = e
        }
        return best
    }

    fun registerCoverBounds(bookId: Long, rect: Rect) {
        registerLiveCoverBounds(
            bookId = bookId,
            rect = rect,
            token = DEFAULT_SLOT_TOKEN,
            priority = CoverSlotPriority.SHELF,
            isOnActiveTab = true,
        )
    }

    private val DEFAULT_SLOT_TOKEN = Any()

    fun registerLiveCoverBounds(
        bookId: Long,
        rect: Rect,
        token: Any,
        priority: CoverSlotPriority,
        isOnActiveTab: Boolean,
    ) {
        if (bookId <= 0L || !isValidRect(rect)) return
        val bestRect: Rect?
        synchronized(slotsLock) {
            val list = liveSlotsByBookId.getOrPut(bookId) { ArrayList(2) }
            val seq = ++slotSeq
            val newEntry = LiveCoverEntry(
                token = token,
                rect = rect,
                priority = priority.rank,
                isOnActiveTab = isOnActiveTab,
                updatedSeq = seq,
            )
            var replaced = false
            for (i in 0 until list.size) {
                if (list[i].token === token) {
                    list[i] = newEntry
                    replaced = true
                    break
                }
            }
            if (!replaced) list.add(newEntry)
            bestRect = pickBestLocked(list)?.rect
        }
        if (bestRect != null) {
            coverBoundsByBookId[bookId] = bestRect
        }
    }

    fun unregisterLiveCoverBounds(bookId: Long, token: Any) {
        if (bookId <= 0L) return
        val bestRect: Rect?
        val removeBook: Boolean
        synchronized(slotsLock) {
            val list = liveSlotsByBookId[bookId] ?: return
            for (i in list.lastIndex downTo 0) {
                if (list[i].token === token) {
                    list.removeAt(i)
                }
            }
            if (list.isEmpty()) {
                liveSlotsByBookId.remove(bookId)
                bestRect = null
                removeBook = true
            } else {
                bestRect = pickBestLocked(list)?.rect
                removeBook = false
            }
        }
        if (removeBook) {
            coverBoundsByBookId.remove(bookId)
        } else if (bestRect != null) {
            coverBoundsByBookId[bookId] = bestRect
        }
    }

    fun prepareOpen(
        bookId: Long,
        coverPath: String?,
        title: String,
        fileType: String = "",
        filePath: String = "",
        sourceRect: Rect? = null,
    ) {
        isReturningFromBook = false
        isCloseInFlight = false
        bookOverlayProgress = 0f
        activeBookId = bookId
        activeCoverPath = coverPath
        activeBookTitle = title
        activeBookFormat = resolveBookFormatTag(fileType, filePath)
        val resolvedRect = sourceRect?.takeIf { isValidRect(it) }
            ?: coverBoundsByBookId[bookId]?.takeIf { isValidRect(it) }
        activeSourceRect = resolvedRect
    }

    /**
     * Used when opening a book: prefers live cover bounds, falls back to the tapped sourceRect.
     */
    fun resolveTargetRect(bookId: Long): Rect? {
        if (bookId > 0L) {
            val liveRect = synchronized(slotsLock) {
                pickBestLocked(liveSlotsByBookId[bookId])?.rect
            } ?: coverBoundsByBookId[bookId]
            if (isValidRect(liveRect)) {
                return liveRect
            }
        }
        val fallback = activeSourceRect
        return if (bookId > 0L && bookId == activeBookId && isValidRect(fallback)) {
            fallback
        } else {
            null
        }
    }

    /**
     * Used exclusively when closing a book (tap-back or edge-swipe):
     * queries ONLY currently live, mounted, on-screen cover bounds for [bookId] with slot priority
     * (`HERO > RECENT > SHELF` on the active tab). NEVER falls back to stale tap-time `activeSourceRect`.
     */
    fun resolveLiveCloseTargetRect(
        bookId: Long,
        viewportW: Float,
        viewportH: Float,
    ): Rect? {
        if (bookId <= 0L) return null
        val safeW = viewportW.coerceAtLeast(1f)
        val safeH = viewportH.coerceAtLeast(1f)
        synchronized(slotsLock) {
            val entries = liveSlotsByBookId[bookId] ?: return null
            var best: LiveCoverEntry? = null
            for (i in 0 until entries.size) {
                val e = entries[i]
                val r = e.rect
                if (!isValidRect(r)) continue
                val onScreen = r.right > 1f && r.left < safeW - 1f &&
                    r.bottom > 1f && r.top < safeH - 1f
                if (!onScreen) continue
                val prev = best
                if (prev == null ||
                    (e.isOnActiveTab && !prev.isOnActiveTab) ||
                    (e.isOnActiveTab == prev.isOnActiveTab && e.priority > prev.priority) ||
                    (e.isOnActiveTab == prev.isOnActiveTab && e.priority == prev.priority && e.updatedSeq > prev.updatedSeq)
                ) {
                    best = e
                }
            }
            return best?.rect
        }
    }

    fun triggerCoverCatch(
        bookId: Long,
        incomingOffsetX: Float = 0f,
        incomingOffsetY: Float = 0f,
    ) {
        if (bookId <= 0L) return
        catchIncomingOffsetX = incomingOffsetX
        catchIncomingOffsetY = incomingOffsetY
        catchingBookId = bookId
        catchTriggerTimestampMs = SystemClock.elapsedRealtime()
        catchTriggerSeq++
    }
}

/**
 * Registers a visible Home/Library cover tile's root bounds with slot priority and plays a
 * directional receiving-cover catch motion when a closing reader card lands in its slot.
 * Clears bounds immediately when leaving composition or scrolling off-screen.
 */
fun Modifier.sharedBookCoverBounds(
    bookId: Long,
    onBoundsUpdated: ((Rect) -> Unit)? = null,
    slotPriority: CoverSlotPriority? = null,
): Modifier = composed {
    if (bookId <= 0L) return@composed this
    val density = LocalDensity.current.density
    val defaultPriority = LocalCoverSlotPriority.current
    val isTabActive = LocalIsCoverTabActive.current
    val slotToken = remember(bookId) { Any() }
    val lastValidRef = remember(bookId, slotToken) {
        object {
            var rect: Rect? = null
            var priority: CoverSlotPriority = slotPriority ?: defaultPriority
        }
    }

    val catchScale = remember(bookId) { Animatable(1f) }
    val catchTx = remember(bookId) { Animatable(0f) }
    val catchTy = remember(bookId) { Animatable(0f) }
    var consumedCatchSeq by remember(bookId) {
        val pendingForThisBook = BookTransitionState.catchingBookId == bookId &&
            (SystemClock.elapsedRealtime() - BookTransitionState.catchTriggerTimestampMs) in 0L..200L
        mutableIntStateOf(
            if (pendingForThisBook) (BookTransitionState.catchTriggerSeq - 1).coerceAtLeast(0)
            else BookTransitionState.catchTriggerSeq
        )
    }
    val targetBookId = BookTransitionState.catchingBookId
    val currentSeq = BookTransitionState.catchTriggerSeq

    DisposableEffect(bookId, slotToken) {
        onDispose {
            BookTransitionState.unregisterLiveCoverBounds(bookId, slotToken)
        }
    }

    LaunchedEffect(isTabActive) {
        val r = lastValidRef.rect
        if (r != null) {
            BookTransitionState.registerLiveCoverBounds(
                bookId = bookId,
                rect = r,
                token = slotToken,
                priority = slotPriority ?: lastValidRef.priority,
                isOnActiveTab = isTabActive,
            )
        }
    }

    LaunchedEffect(currentSeq, targetBookId) {
        if (currentSeq > consumedCatchSeq) {
            consumedCatchSeq = currentSeq
            if (targetBookId == bookId && isTabActive) {
                val ageMs = SystemClock.elapsedRealtime() - BookTransitionState.catchTriggerTimestampMs
                if (ageMs in 0L..500L) {
                    val maxShiftPx = 7f * density
                    val rawX = BookTransitionState.catchIncomingOffsetX
                    val rawY = BookTransitionState.catchIncomingOffsetY
                    val shiftX = rawX.coerceIn(-maxShiftPx, maxShiftPx)
                    val shiftY = rawY.coerceIn(-maxShiftPx, maxShiftPx)
                    val cushionSpec = tween<Float>(durationMillis = 70, easing = FastOutSlowInEasing)
                    val settleSpec = spring<Float>(dampingRatio = 0.72f, stiffness = 420f)

                    // Inward cushioned catch (1.0f -> 0.975f -> 1.0f) so cover never expands outside closing bounds.
                    catchScale.snapTo(1f)
                    val cushionScale = launch { catchScale.animateTo(0.975f, cushionSpec) }
                    val cushionX = launch { catchTx.animateTo(shiftX * 0.28f, cushionSpec) }
                    val cushionY = launch { catchTy.animateTo(shiftY * 0.28f, cushionSpec) }
                    cushionScale.join()
                    cushionX.join()
                    cushionY.join()

                    val settleScale = launch { catchScale.animateTo(1f, settleSpec) }
                    val settleX = launch { catchTx.animateTo(0f, settleSpec) }
                    val settleY = launch { catchTy.animateTo(0f, settleSpec) }
                    settleScale.join()
                    settleX.join()
                    settleY.join()
                }
            }
        }
    }

    this
        .onGloballyPositioned { coords ->
            if (!coords.isAttached) {
                lastValidRef.rect = null
                BookTransitionState.unregisterLiveCoverBounds(bookId, slotToken)
                return@onGloballyPositioned
            }
            val rect = coords.boundsInRoot()
            val rootSize = coords.findRootCoordinates().size
            val rootW = rootSize.width.toFloat()
            val rootH = rootSize.height.toFloat()
            val validSize = rect.width > 1f && rect.height > 1f && rect.left.isFinite() && rect.top.isFinite()
            val onScreen = validSize &&
                (rootW <= 1f || (rect.right > 1f && rect.left < rootW - 1f)) &&
                (rootH <= 1f || (rect.bottom > 1f && rect.top < rootH - 1f))
            if (onScreen) {
                val resolvedPriority = slotPriority ?: defaultPriority
                lastValidRef.rect = rect
                lastValidRef.priority = resolvedPriority
                BookTransitionState.registerLiveCoverBounds(
                    bookId = bookId,
                    rect = rect,
                    token = slotToken,
                    priority = resolvedPriority,
                    isOnActiveTab = isTabActive,
                )
                onBoundsUpdated?.invoke(rect)
            } else {
                lastValidRef.rect = null
                BookTransitionState.unregisterLiveCoverBounds(bookId, slotToken)
            }
        }
        .graphicsLayer {
            val s = catchScale.value
            scaleX = s
            scaleY = s
            translationX = catchTx.value
            translationY = catchTy.value
        }
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private class FrameStatsAccumulator {
    var startMs: Long = SystemClock.elapsedRealtime()
    var lastFrameNanos: Long = -1L
    var framesDrawn: Int = 0
    var droppedOver16ms: Int = 0
    var maxFrameMs: Double = 0.0

    fun onFrame(frameTimeNanos: Long) {
        framesDrawn++
        if (lastFrameNanos > 0L && frameTimeNanos > lastFrameNanos) {
            val deltaMs = (frameTimeNanos - lastFrameNanos) / 1_000_000.0
            if (deltaMs > 16.7) droppedOver16ms++
            if (deltaMs > maxFrameMs) maxFrameMs = deltaMs
        }
        lastFrameNanos = frameTimeNanos
    }

    fun elapsedMs(): Long = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
}

@Stable
class BookTransitionController internal constructor(
    private val scope: CoroutineScope,
) {
    internal var closeHandler: ((trigger: String, peakProgress: Float?) -> Unit)? = null
    internal var isClosingHinge by mutableStateOf(false)
    internal var closeInProgress by mutableStateOf(false)

    fun requestClose(trigger: String = "BACK_BUTTON", peakProgress: Float? = null) {
        val handler = closeHandler
        if (handler != null) {
            handler(trigger, peakProgress)
        }
    }
}

@Composable
fun rememberBookTransitionController(): BookTransitionController {
    val scope = rememberCoroutineScope()
    return remember(scope) { BookTransitionController(scope) }
}

/**
 * Shared GPU-only open, 2D finger-driven predictive-back drag, and receiving-cover close engine
 * for ALL reader formats (PDF, EPUB, MD, TXT, HTML).
 *
 * - Open: Always plays the intentional ~360ms expansion from `activeSourceRect` (or center zoom
 *   fallback) using `graphicsLayer` with opaque reader background from Frame 1.
 * - Drag: Moves 100% solid reading content freely in 2D with the thumb over the live Home/Library
 *   screen (zero cover shown while dragging).
 * - Commit / Back button: Single ~310ms GPU flight toward `coverBoundsByBookId[bookId]`, fading
 *   only in the final ~55ms, triggering `BookTransitionState.triggerCoverCatch(bookId)` on land.
 */
@Composable
fun BookTransitionContainer(
    bookId: Long,
    format: String,
    opaqueCardBackground: Color,
    predictiveBackEnabled: Boolean,
    onCloseComplete: () -> Unit,
    controller: BookTransitionController = rememberBookTransitionController(),
    coverPath: String? = null,
    title: String = "",
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val view = LocalView.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val effectiveBookId = if (bookId > 0L) bookId else BookTransitionState.activeBookId
    val resolvedFormat = remember(format) {
        format.trim().uppercase(Locale.US).ifBlank {
            BookTransitionState.activeBookFormat.ifBlank { "EPUB" }
        }
    }
    val initialStyle = remember { BookTransitionState.animationStyle }
    val initialSourceRect = remember { BookTransitionState.resolveTargetRect(effectiveBookId) }
    val initialBezelCornerDp = remember(view, density) { resolveDeviceBezelCornerDp(view, density) }

    // Transform state read strictly inside graphicsLayer (0 recompositions & 0 allocations per frame).
    var cardTx by remember { mutableFloatStateOf(0f) }
    var cardTy by remember { mutableFloatStateOf(0f) }
    var cardScale by remember { mutableFloatStateOf(1f) }
    var cardCornerDp by remember { mutableFloatStateOf(initialBezelCornerDp) }
    var cardRotationZ by remember { mutableFloatStateOf(0f) }
    var scrimAlpha by remember { mutableFloatStateOf(0f) }
    var cardVerticalInsetPx by remember { mutableFloatStateOf(0f) }
    var hasStartedOpen by rememberSaveable { mutableStateOf(false) }
    var transitionCoverAlpha by remember {
        mutableFloatStateOf(
            if (!hasStartedOpen && initialStyle == BookOpenAnimationStyle.ORIGIN_ZOOM && initialSourceRect != null) 1f else 0f
        )
    }
    var transitionVeilAlpha by remember {
        mutableFloatStateOf(
            if (!hasStartedOpen && initialStyle == BookOpenAnimationStyle.ORIGIN_ZOOM && initialSourceRect != null) 1f else 0f
        )
    }
    var isTransitionCoverMatched by remember { mutableStateOf(initialSourceRect != null) }
    var openPoseInitialized by remember {
        mutableStateOf(hasStartedOpen || initialStyle != BookOpenAnimationStyle.ORIGIN_ZOOM)
    }
    var isAnimating by remember {
        mutableStateOf(!hasStartedOpen && initialStyle == BookOpenAnimationStyle.ORIGIN_ZOOM)
    }
    var isOpenFlightInProgress by remember {
        mutableStateOf(!hasStartedOpen && initialStyle == BookOpenAnimationStyle.ORIGIN_ZOOM)
    }
    var isDragging by remember { mutableStateOf(false) }

    var viewportW by remember { mutableFloatStateOf(1f) }
    var viewportH by remember { mutableFloatStateOf(1f) }
    var activeMotionJob by remember { mutableStateOf<Job?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            val shouldClearOverlay = BookTransitionState.activeBookId == effectiveBookId ||
                BookTransitionState.isCloseInFlight
            BookTransitionState.isCloseInFlight = false
            if (shouldClearOverlay) {
                BookTransitionState.bookOverlayProgress = 0f
            }
        }
    }

    // Swallow duplicate system back presses while close flight is finishing so NavHost cannot slide Home.
    BackHandler(enabled = controller.closeInProgress) {}

    fun currentBezelCornerDp(): Float = resolveDeviceBezelCornerDp(view, density)

    fun computeCoverPose(targetRect: Rect?, w: Float, h: Float): Triple<Float, Float, Float> {
        val safeW = w.coerceAtLeast(1f)
        val safeH = h.coerceAtLeast(1f)
        return if (targetRect != null && targetRect.width > 1f && targetRect.height > 1f) {
            val endTx = targetRect.center.x - safeW / 2f
            val endTy = targetRect.center.y - safeH / 2f
            val endScale = (targetRect.width / safeW).coerceIn(0.16f, 0.50f)
            Triple(endTx, endTy, endScale)
        } else {
            Triple(0f, safeH * 0.06f, 0.72f)
        }
    }

    fun runCloseFlight(trigger: String, peakProgress: Float?) {
        if (controller.closeInProgress) return
        controller.closeInProgress = true
        isDragging = false
        isAnimating = true
        isOpenFlightInProgress = false
        openPoseInitialized = true
        activeMotionJob?.cancel()
        BookTransitionState.isCloseInFlight = true
        BookTransitionState.isReturningFromBook = true

        if (BookTransitionState.animationStyle == BookOpenAnimationStyle.APPLE_BOOKS_HINGE &&
            trigger == "BACK_BUTTON"
        ) {
            controller.isClosingHinge = true
            scope.launch {
                PerfColorTelemetry.setActiveSurface("Anim_Close")
                val stats = FrameStatsAccumulator()
                val tracker = launch {
                    while (true) {
                        withFrameNanos { stats.onFrame(it) }
                    }
                }
                val coverMatched = BookTransitionState.resolveLiveCloseTargetRect(
                    effectiveBookId,
                    viewportW,
                    viewportH,
                ) != null
                val startOverlayProgress = BookTransitionState.bookOverlayProgress.coerceIn(0f, 1f)
                val hingeClose = Animatable(0f)
                hingeClose.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                ) {
                    BookTransitionState.bookOverlayProgress = lerp(startOverlayProgress, 0f, value).coerceIn(0f, 1f)
                }
                BookTransitionState.bookOverlayProgress = 0f
                tracker.cancel()
                PerfColorTelemetry.setActiveSurface(PerfColorTelemetry.lastHomeSurface)
                PerfColorTelemetry.recordAnimationDiagnostic(
                    type = "CLOSE",
                    format = resolvedFormat,
                    trigger = trigger,
                    coverMatched = coverMatched,
                    animMs = stats.elapsedMs(),
                    framesDrawn = stats.framesDrawn,
                    droppedOver16ms = stats.droppedOver16ms,
                    maxFrameMs = stats.maxFrameMs,
                    swipePeakProgress = peakProgress,
                    outcome = "COMMITTED",
                )
                onCloseComplete()
            }
            return
        }

        // Re-query LIVE currently mounted on-screen bounds for bookId at the exact moment close starts.
        // Never fall back to stale tap-time activeSourceRect (fixes empty-slot collision after Hero promotion).
        val targetRect = BookTransitionState.resolveLiveCloseTargetRect(
            effectiveBookId,
            viewportW,
            viewportH,
        )
        val coverMatched = targetRect != null
        isTransitionCoverMatched = coverMatched
        val (endTx, endTy, endScale) = computeCoverPose(targetRect, viewportW, viewportH)
        val bezelCornerDp = currentBezelCornerDp()
        val startTx = cardTx
        val startTy = cardTy
        val startScale = cardScale
        val startRot = cardRotationZ
        val startCornerDp = if (cardCornerDp > 0.5f) min(cardCornerDp, bezelCornerDp) else bezelCornerDp
        val endCornerDp = if (coverMatched) TARGET_COVER_CORNER_DP else 18f
        val startVisualH = (viewportH * startScale).coerceAtLeast(1f)
        val endVisualH = targetRect?.height?.coerceAtLeast(1f) ?: (viewportH * endScale)
        val arcLiftPx = CLOSE_ARC_LIFT_DP * density

        val dirDx = endTx - startTx
        val dirDy = endTy - startTy
        val dirLen = hypot(dirDx, dirDy)
        val catchShiftPx = CATCH_SHIFT_DP * density
        val (catchOffsetX, catchOffsetY) = if (dirLen > 1f) {
            (dirDx / dirLen) * catchShiftPx to (dirDy / dirLen) * catchShiftPx
        } else {
            0f to (6f * density)
        }

        cardCornerDp = startCornerDp
        cardVerticalInsetPx = 0f
        transitionCoverAlpha = 0f
        transitionVeilAlpha = 0f
        scrimAlpha = 0f

        val startOverlayProgress = BookTransitionState.bookOverlayProgress.coerceIn(0f, 1f)
        scope.launch {
            PerfColorTelemetry.setActiveSurface("Anim_Close")
            val stats = FrameStatsAccumulator()
            val flight = Animatable(0f)
            val tracker = launch {
                while (true) {
                    withFrameNanos { stats.onFrame(it) }
                }
            }
            try {
                flight.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = CLOSE_FLIGHT_DURATION_MS,
                        easing = CloseFlightDecelerate,
                    ),
                ) {
                    val t = value
                    BookTransitionState.bookOverlayProgress = lerp(startOverlayProgress, 0f, t).coerceIn(0f, 1f)
                    val arcOffsetY = -4f * t * (1f - t) * arcLiftPx
                    val currentScale = lerp(startScale, endScale, t)
                    cardTx = lerp(startTx, endTx, t)
                    cardTy = lerp(startTy, endTy, t) + arcOffsetY
                    cardScale = currentScale
                    cardRotationZ = lerp(startRot, 0f, t)
                    cardCornerDp = lerp(startCornerDp, endCornerDp, t)
                    if (coverMatched) {
                        val desiredVisualH = lerp(startVisualH, endVisualH, t)
                        val localH = (desiredVisualH / currentScale.coerceAtLeast(0.05f))
                            .coerceIn(1f, viewportH)
                        cardVerticalInsetPx = ((viewportH - localH) * 0.5f).coerceAtLeast(0f)
                        // Clean 2-stage paper-veil cross-reveal (zero text-over-cover double exposure).
                        transitionVeilAlpha = when {
                            t <= 0.36f -> 0f
                            t >= 0.54f -> 1f
                            else -> ((t - 0.36f) / (0.54f - 0.36f)).coerceIn(0f, 1f)
                        }
                        transitionCoverAlpha = when {
                            t <= 0.54f -> 0f
                            t >= 0.74f -> 1f
                            else -> ((t - 0.54f) / (0.74f - 0.54f)).coerceIn(0f, 1f)
                        }
                    } else {
                        cardVerticalInsetPx = 0f
                        transitionVeilAlpha = 0f
                        transitionCoverAlpha = 0f
                    }
                }
                // Hold exact final settled pose while triggering receiving-cover catch and popping route.
                cardTx = endTx
                cardTy = endTy
                cardScale = endScale
                cardRotationZ = 0f
                cardCornerDp = endCornerDp
                if (coverMatched) {
                    val endLocalH = (endVisualH / endScale.coerceAtLeast(0.05f)).coerceIn(1f, viewportH)
                    cardVerticalInsetPx = ((viewportH - endLocalH) * 0.5f).coerceAtLeast(0f)
                    transitionVeilAlpha = 1f
                    transitionCoverAlpha = 1f
                }
                BookTransitionState.triggerCoverCatch(
                    bookId = effectiveBookId,
                    incomingOffsetX = catchOffsetX,
                    incomingOffsetY = catchOffsetY,
                )
            } finally {
                BookTransitionState.bookOverlayProgress = 0f
                tracker.cancel()
                PerfColorTelemetry.setActiveSurface(PerfColorTelemetry.lastHomeSurface)
                PerfColorTelemetry.recordAnimationDiagnostic(
                    type = "CLOSE",
                    format = resolvedFormat,
                    trigger = trigger,
                    coverMatched = coverMatched,
                    animMs = stats.elapsedMs(),
                    framesDrawn = stats.framesDrawn,
                    droppedOver16ms = stats.droppedOver16ms,
                    maxFrameMs = stats.maxFrameMs,
                    swipePeakProgress = peakProgress,
                    outcome = "COMMITTED",
                )
            }
            onCloseComplete()
        }
    }

    controller.closeHandler = { trigger, peakProgress ->
        runCloseFlight(trigger, peakProgress)
    }

    // 2D Finger-Driven Predictive Back (zero cover shown while dragging; disabled while IME is visible).
    val bookTransitionIsImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    PredictiveBackHandler(enabled = predictiveBackEnabled && !controller.closeInProgress && !bookTransitionIsImeVisible) { progressFlow ->
        if (controller.closeInProgress) return@PredictiveBackHandler
        activeMotionJob?.cancel()
        isOpenFlightInProgress = false
        val bezelCornerDp = currentBezelCornerDp()
        val maxDragTxPx = 18f * density
        val maxDragTyPx = 92f * density
        var startTouchX = Float.NaN
        var startTouchY = Float.NaN
        var swipeEdge = 0
        var peakProgress = 0f
        var committed = false
        val stats = FrameStatsAccumulator()
        val tracker = scope.launch {
            while (true) {
                withFrameNanos { stats.onFrame(it) }
            }
        }
        try {
            progressFlow.collect { event ->
                if (controller.closeInProgress) return@collect
                if (startTouchX.isNaN()) {
                    startTouchX = event.touchX
                    startTouchY = event.touchY
                    swipeEdge = event.swipeEdge
                }
                val p = event.progress.coerceIn(0f, 1f)
                if (p > peakProgress) peakProgress = p
                if (!isDragging && p > 0f) {
                    isDragging = true
                    isAnimating = false
                    openPoseInitialized = true
                    cardVerticalInsetPx = 0f
                    transitionCoverAlpha = 0f
                    transitionVeilAlpha = 0f
                    PerfColorTelemetry.setActiveSurface("Anim_Close")
                }
                val rawDx = event.touchX - startTouchX
                val rawDy = event.touchY - startTouchY
                // Natural vertical finger tracking with subtle damped horizontal tracking and zero tilt.
                cardTx = (rawDx * 0.10f).coerceIn(-maxDragTxPx, maxDragTxPx)
                cardTy = (rawDy * 0.38f).coerceIn(-maxDragTyPx, maxDragTyPx)
                cardScale = lerp(1.0f, 0.85f, p)
                cardCornerDp = lerp(bezelCornerDp, 18f, p).coerceIn(18f, 22f)
                cardRotationZ = 0f
                scrimAlpha = lerp(0.12f, 0.02f, p)
                BookTransitionState.bookOverlayProgress = lerp(1f, 0.35f, p).coerceIn(0f, 1f)
            }
            if (controller.closeInProgress) {
                tracker.cancel()
                return@PredictiveBackHandler
            }
            committed = true
            isDragging = false
            tracker.cancel()
            runCloseFlight(trigger = "EDGE_SWIPE", peakProgress = peakProgress)
        } catch (cancel: CancellationException) {
            tracker.cancel()
            // Never reset transforms or run spring-back if the gesture committed or close is already in flight.
            if (committed || controller.closeInProgress) {
                throw cancel
            }
            isDragging = false
            PerfColorTelemetry.recordAnimationDiagnostic(
                type = "CLOSE",
                format = resolvedFormat,
                trigger = "EDGE_SWIPE",
                coverMatched = BookTransitionState.resolveLiveCloseTargetRect(
                    effectiveBookId,
                    viewportW,
                    viewportH,
                ) != null,
                animMs = stats.elapsedMs(),
                framesDrawn = stats.framesDrawn,
                droppedOver16ms = stats.droppedOver16ms,
                maxFrameMs = stats.maxFrameMs,
                swipePeakProgress = peakProgress,
                outcome = "CANCELLED",
            )
            // Smoothly spring back to full-screen reading pose only on genuine gesture cancel.
            val fromTx = cardTx
            val fromTy = cardTy
            val fromScale = cardScale
            val fromRot = cardRotationZ
            val fromScrim = scrimAlpha
            val fromOverlayProgress = BookTransitionState.bookOverlayProgress.coerceIn(0f, 1f)
            isAnimating = true
            cardCornerDp = bezelCornerDp
            cardVerticalInsetPx = 0f
            transitionCoverAlpha = 0f
            transitionVeilAlpha = 0f
            activeMotionJob = scope.launch {
                if (controller.closeInProgress) return@launch
                val settle = Animatable(0f)
                try {
                    settle.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 460f),
                    ) {
                        if (controller.closeInProgress) return@animateTo
                        val t = value
                        cardTx = lerp(fromTx, 0f, t)
                        cardTy = lerp(fromTy, 0f, t)
                        cardScale = lerp(fromScale, 1f, t)
                        cardCornerDp = bezelCornerDp
                        cardRotationZ = lerp(fromRot, 0f, t)
                        scrimAlpha = lerp(fromScrim, 0f, t).coerceAtLeast(0f)
                        BookTransitionState.bookOverlayProgress = lerp(fromOverlayProgress, 1f, t).coerceIn(0f, 1f)
                    }
                    if (!controller.closeInProgress) {
                        cardTx = 0f
                        cardTy = 0f
                        cardScale = 1f
                        cardRotationZ = 0f
                        scrimAlpha = 0f
                        cardCornerDp = 0f
                        BookTransitionState.bookOverlayProgress = 1f
                    }
                } finally {
                    if (!controller.closeInProgress) {
                        isAnimating = false
                        PerfColorTelemetry.setActiveSurface(if (resolvedFormat == "PDF") "Pdf_Idle" else "Reader_Idle")
                    }
                }
            }
            throw cancel
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
    ) {
        val currentW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val currentH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        viewportW = currentW
        viewportH = currentH

        // Guarantee intentional GPU opening glide at most ONCE per BookTransitionContainer instance.
        LaunchedEffect(Unit) {
            if (hasStartedOpen || controller.closeInProgress) {
                isOpenFlightInProgress = false
                if (!controller.closeInProgress) {
                    BookTransitionState.bookOverlayProgress = 1f
                }
                return@LaunchedEffect
            }
            hasStartedOpen = true
            val openStyle = initialStyle
            val sourceRect = initialSourceRect ?: BookTransitionState.resolveTargetRect(effectiveBookId)
            val coverMatched = sourceRect != null
            val bezelCornerDp = currentBezelCornerDp()

            if (openStyle == BookOpenAnimationStyle.APPLE_BOOKS_HINGE) {
                openPoseInitialized = true
                isAnimating = false
                isOpenFlightInProgress = false
                isDragging = false
                cardTx = 0f
                cardTy = 0f
                cardScale = 1f
                cardCornerDp = 0f
                cardVerticalInsetPx = 0f
                transitionCoverAlpha = 0f
                transitionVeilAlpha = 0f
                scrimAlpha = 0f
                BookTransitionState.bookOverlayProgress = 0f
                PerfColorTelemetry.setActiveSurface("Anim_Open")
                val stats = FrameStatsAccumulator()
                val tracker = launch {
                    while (true) {
                        withFrameNanos { stats.onFrame(it) }
                    }
                }
                val hingeOpen = Animatable(0f)
                hingeOpen.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                ) {
                    if (!controller.closeInProgress) {
                        BookTransitionState.bookOverlayProgress = value.coerceIn(0f, 1f)
                    }
                }
                tracker.cancel()
                if (!controller.closeInProgress) {
                    BookTransitionState.bookOverlayProgress = 1f
                    PerfColorTelemetry.setActiveSurface(if (resolvedFormat == "PDF") "Pdf_Idle" else "Reader_Idle")
                }
                PerfColorTelemetry.recordAnimationDiagnostic(
                    type = "OPEN",
                    format = resolvedFormat,
                    trigger = "TAP_OPEN",
                    coverMatched = coverMatched,
                    animMs = stats.elapsedMs(),
                    framesDrawn = stats.framesDrawn,
                    droppedOver16ms = stats.droppedOver16ms,
                    maxFrameMs = stats.maxFrameMs,
                    swipePeakProgress = null,
                    outcome = "COMMITTED",
                )
                return@LaunchedEffect
            }

            while (viewportW <= 1f || viewportH <= 1f) {
                withFrameNanos { }
            }
            if (controller.closeInProgress) {
                isOpenFlightInProgress = false
                return@LaunchedEffect
            }

            val (startTx, startTy, startScale) = computeCoverPose(sourceRect, viewportW, viewportH)
            val startVisualH = sourceRect?.height?.coerceAtLeast(1f) ?: (viewportH * startScale)
            val startCornerDp = if (coverMatched) TARGET_COVER_CORNER_DP else bezelCornerDp
            val startLocalH = (startVisualH / startScale.coerceAtLeast(0.05f)).coerceIn(1f, viewportH)
            val startInsetPx = if (coverMatched) ((viewportH - startLocalH) * 0.5f).coerceAtLeast(0f) else 0f

            isTransitionCoverMatched = coverMatched
            isAnimating = true
            isOpenFlightInProgress = true
            isDragging = false
            cardTx = startTx
            cardTy = startTy
            cardScale = startScale
            cardCornerDp = startCornerDp
            cardVerticalInsetPx = startInsetPx
            cardRotationZ = 0f
            scrimAlpha = 0f
            transitionCoverAlpha = if (coverMatched) 1f else 0f
            transitionVeilAlpha = if (coverMatched) 1f else 0f
            BookTransitionState.bookOverlayProgress = 0f
            openPoseInitialized = true

            activeMotionJob = launch {
                PerfColorTelemetry.setActiveSurface("Anim_Open")
                val stats = FrameStatsAccumulator()
                val tracker = launch {
                    while (true) {
                        withFrameNanos { stats.onFrame(it) }
                    }
                }
                val openAnim = Animatable(0f)
                var openOutcome = "CANCELLED"
                try {
                    openAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                    ) {
                        if (controller.closeInProgress) return@animateTo
                        val t = value
                        BookTransitionState.bookOverlayProgress = t.coerceIn(0f, 1f)
                        val currentScale = lerp(startScale, 1f, t)
                        cardTx = lerp(startTx, 0f, t)
                        cardTy = lerp(startTy, 0f, t)
                        cardScale = currentScale
                        cardCornerDp = lerp(startCornerDp, bezelCornerDp, t)
                        if (coverMatched) {
                            val desiredVisualH = lerp(startVisualH, viewportH, t)
                            val localH = (desiredVisualH / currentScale.coerceAtLeast(0.05f))
                                .coerceIn(1f, viewportH)
                            cardVerticalInsetPx = ((viewportH - localH) * 0.5f).coerceAtLeast(0f)
                            // Stage 1 (0.00..0.28): opaque cover. Stage 2 (0.28..0.46): cover dissolves onto paper.
                            transitionCoverAlpha = when {
                                t <= 0.28f -> 1f
                                t >= 0.46f -> 0f
                                else -> 1f - ((t - 0.28f) / (0.46f - 0.28f)).coerceIn(0f, 1f)
                            }
                            // Stage 3 (0.46..0.68): paper veil dissolves onto active reader surface.
                            transitionVeilAlpha = when {
                                t <= 0.46f -> 1f
                                t >= 0.68f -> 0f
                                else -> 1f - ((t - 0.46f) / (0.68f - 0.46f)).coerceIn(0f, 1f)
                            }
                        } else {
                            cardVerticalInsetPx = 0f
                            transitionCoverAlpha = 0f
                            transitionVeilAlpha = 0f
                        }
                        scrimAlpha = if (t > 0.96f) 0f else lerp(0f, 0.14f, t)
                    }
                    if (!controller.closeInProgress) {
                        cardTx = 0f
                        cardTy = 0f
                        cardScale = 1f
                        cardCornerDp = 0f
                        cardVerticalInsetPx = 0f
                        transitionCoverAlpha = 0f
                        transitionVeilAlpha = 0f
                        scrimAlpha = 0f
                        BookTransitionState.bookOverlayProgress = 1f
                        openOutcome = "COMMITTED"
                    }
                } finally {
                    tracker.cancel()
                    isOpenFlightInProgress = false
                    if (!controller.closeInProgress && !isDragging) {
                        isAnimating = false
                        PerfColorTelemetry.setActiveSurface(if (resolvedFormat == "PDF") "Pdf_Idle" else "Reader_Idle")
                    }
                    PerfColorTelemetry.recordAnimationDiagnostic(
                        type = "OPEN",
                        format = resolvedFormat,
                        trigger = "TAP_OPEN",
                        coverMatched = coverMatched,
                        animMs = stats.elapsedMs(),
                        framesDrawn = stats.framesDrawn,
                        droppedOver16ms = stats.droppedOver16ms,
                        maxFrameMs = stats.maxFrameMs,
                        swipePeakProgress = null,
                        outcome = openOutcome,
                    )
                }
            }
        }

        // Lightweight GPU-alpha backdrop scrim shown only during open/drag (omitted during close flight to cut overdraw).
        if (!controller.closeInProgress && (isAnimating || isDragging)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = scrimAlpha }
                    .background(Color.Black),
            )
        }

        // Swallow taps underneath while close flight is running so Home doesn't register stray clicks.
        if (controller.closeInProgress) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                            }
                        }
                    },
            )
        }

        val solidCardBg = remember(opaqueCardBackground) { opaqueCardBackground.copy(alpha = 1f) }

        // Single solid GPU-transformed reader card with opaque theme/reader background from Frame 1.
        // No drawWithContent border stroke, no dynamic shadowElevation, no Offscreen saveLayer.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val useOpeningPose = !openPoseInitialized &&
                        initialStyle == BookOpenAnimationStyle.ORIGIN_ZOOM &&
                        !controller.closeInProgress
                    if (useOpeningPose) {
                        val safeW = size.width.coerceAtLeast(1f)
                        val safeH = size.height.coerceAtLeast(1f)
                        val (initTx, initTy, initScale) = computeCoverPose(
                            initialSourceRect,
                            safeW,
                            safeH,
                        )
                        val initCornerDp = if (initialSourceRect != null) TARGET_COVER_CORNER_DP else initialBezelCornerDp
                        val initInsetPx = if (initialSourceRect != null && initialSourceRect.height > 1f) {
                            val localH = (initialSourceRect.height / initScale.coerceAtLeast(0.05f)).coerceIn(1f, safeH)
                            ((safeH - localH) * 0.5f).coerceAtLeast(0f)
                        } else {
                            0f
                        }
                        translationX = initTx
                        translationY = initTy
                        scaleX = initScale
                        scaleY = initScale
                        rotationZ = 0f
                        alpha = 1f
                        shadowElevation = 0f
                        transformOrigin = TransformOrigin.Center
                        if (initInsetPx > 0.5f) {
                            val localCornerPx = (initCornerDp * density) / initScale.coerceAtLeast(0.16f)
                            shape = CloseAspectClipShape(
                                verticalInsetPx = initInsetPx,
                                cornerRadiusPx = localCornerPx,
                            )
                        } else {
                            val targetShape = cachedRoundedShape(initCornerDp)
                            if (shape !== targetShape) shape = targetShape
                        }
                        clip = true
                        return@graphicsLayer
                    }
                    val settledFullScreen = cardScale >= 0.9999f && !isAnimating && !isDragging && !controller.closeInProgress
                    val activeCornerDp = if (cardCornerDp > 0.5f) cardCornerDp else initialBezelCornerDp
                    translationX = cardTx
                    translationY = cardTy
                    scaleX = cardScale
                    scaleY = cardScale
                    rotationZ = cardRotationZ
                    // Always solid opaque (1f) — eliminates full-screen offscreen alpha saveLayer on HWUI.
                    alpha = 1f
                    shadowElevation = 0f
                    transformOrigin = TransformOrigin.Center
                    if (!settledFullScreen) {
                        if (cardVerticalInsetPx > 0.5f) {
                            val localCornerPx = (activeCornerDp * density) / cardScale.coerceAtLeast(0.16f)
                            shape = CloseAspectClipShape(
                                verticalInsetPx = cardVerticalInsetPx,
                                cornerRadiusPx = localCornerPx,
                            )
                        } else {
                            val targetShape = cachedRoundedShape(activeCornerDp)
                            if (shape !== targetShape) shape = targetShape
                        }
                        clip = true
                    } else {
                        clip = false
                    }
                }
                .background(solidCardBg),
        ) {
            CompositionLocalProvider(LocalIsBookOpenInFlight provides isOpenFlightInProgress) {
                content()
            }

            if (transitionVeilAlpha > 0.001f || (!openPoseInitialized && initialStyle == BookOpenAnimationStyle.ORIGIN_ZOOM && initialSourceRect != null)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val veilA = if (!openPoseInitialized && initialStyle == BookOpenAnimationStyle.ORIGIN_ZOOM && !controller.closeInProgress) {
                        1f
                    } else {
                        transitionVeilAlpha
                    }
                    if (veilA > 0.001f) {
                        drawRect(color = solidCardBg.copy(alpha = veilA.coerceIn(0f, 1f)))
                    }
                }
            }

            if ((isOpenFlightInProgress || controller.closeInProgress || !openPoseInitialized) &&
                isTransitionCoverMatched &&
                (transitionCoverAlpha > 0.001f || !openPoseInitialized)
            ) {
                CloseCoverCatchOverlay(
                    coverPath = coverPath,
                    title = title,
                    backdropColor = solidCardBg,
                    alphaProvider = {
                        if (!openPoseInitialized && initialStyle == BookOpenAnimationStyle.ORIGIN_ZOOM && !controller.closeInProgress) {
                            1f
                        } else {
                            transitionCoverAlpha
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .layout { measurable, constraints ->
                            val w = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                            val h = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                            val inset = if (!openPoseInitialized && initialStyle == BookOpenAnimationStyle.ORIGIN_ZOOM && !controller.closeInProgress) {
                                if (initialSourceRect != null && initialSourceRect.height > 1f) {
                                    val (_, _, initScale) = computeCoverPose(initialSourceRect, w, h)
                                    val localH = (initialSourceRect.height / initScale.coerceAtLeast(0.05f)).coerceIn(1f, h)
                                    ((h - localH) * 0.5f).coerceAtLeast(0f)
                                } else {
                                    0f
                                }
                            } else {
                                cardVerticalInsetPx
                            }
                            val clipH = (constraints.maxHeight - 2f * inset)
                                .roundToInt()
                                .coerceIn(1, constraints.maxHeight.coerceAtLeast(1))
                            val placeable = measurable.measure(
                                Constraints.fixed(width = constraints.maxWidth, height = clipH)
                            )
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.place(0, ((constraints.maxHeight - clipH) / 2f).roundToInt())
                            }
                        },
                )
            }

            if (initialStyle == BookOpenAnimationStyle.APPLE_BOOKS_HINGE) {
                BookCoverHingeOverlay(
                    bookId = effectiveBookId,
                    isClosing = controller.isClosingHinge,
                    fallbackCoverPath = coverPath,
                    fallbackTitle = title,
                )
            }
        }
    }
}

private data class CloseAspectClipShape(
    val verticalInsetPx: Float,
    val cornerRadiusPx: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val inset = verticalInsetPx.coerceIn(0f, (size.height * 0.5f) - 1f)
        val top = inset
        val bottom = (size.height - inset).coerceAtLeast(top + 1f)
        val r = cornerRadiusPx.coerceIn(0f, min(size.width, bottom - top) * 0.5f)
        return Outline.Rounded(
            RoundRect(
                left = 0f,
                top = top,
                right = size.width,
                bottom = bottom,
                cornerRadius = CornerRadius(r, r),
            )
        )
    }
}

@Composable
private fun CloseCoverCatchOverlay(
    coverPath: String?,
    title: String,
    backdropColor: Color,
    alphaProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resolvedCover = coverPath?.takeIf { it.isNotBlank() }
        ?: BookTransitionState.activeCoverPath?.takeIf { it.isNotBlank() }
    val resolvedTitle = BookTransitionState.activeBookTitle.ifBlank { title }
    var coverLoadFailed by remember(resolvedCover) { mutableStateOf(false) }

    val fallbackTop = MaterialTheme.colorScheme.primaryContainer
    val fallbackBottom = MaterialTheme.colorScheme.surfaceContainerHighest
    val fallbackText = MaterialTheme.colorScheme.onPrimaryContainer

    Box(
        modifier = modifier
            .graphicsLayer { alpha = alphaProvider() }
            .background(backdropColor),
    ) {
        if (!resolvedCover.isNullOrBlank() && !coverLoadFailed) {
            val request = remember(resolvedCover, context) {
                ImageRequest.Builder(context)
                    .data(resolvedCover)
                    .size(320, 480)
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
    }
}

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
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
            )
        } else if (!hasOpened || isDifferentBook) {
            hingeProgress.snapTo(0f)
            hingeProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
            )
            hasOpened = true
        }
    }

    val isFullyOpen by remember(isClosing) {
        derivedStateOf { !isClosing && hingeProgress.value >= 0.99f }
    }
    if (isFullyOpen) return

    val resolvedCover = BookTransitionState.activeCoverPath?.takeIf { it.isNotBlank() }
        ?: fallbackCoverPath?.takeIf { it.isNotBlank() }
    val resolvedTitle = BookTransitionState.activeBookTitle.ifBlank { fallbackTitle }
    var coverLoadFailed by remember(resolvedCover) { mutableStateOf(false) }

    val fallbackTop = MaterialTheme.colorScheme.primaryContainer
    val fallbackBottom = MaterialTheme.colorScheme.surfaceContainerHighest
    val fallbackText = MaterialTheme.colorScheme.onPrimaryContainer
    val spineTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = hingeProgress.value
                transformOrigin = TransformOrigin(0f, 0.5f)
                cameraDistance = 18f * density
                rotationY = lerp(0f, -110f, p)
                alpha = if (p < 0.82f) 1f else lerp(1f, 0f, (p - 0.82f) / 0.18f)
            }
            .clip(HingeCoverShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .drawWithContent {
                drawContent()
                val p = hingeProgress.value
                val shadowPeak = sin(p.toDouble() * Math.PI).toFloat().coerceIn(0f, 1f)
                if (shadowPeak > 0.01f) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0f to Color.Black.copy(alpha = 0.36f * shadowPeak),
                            0.18f to Color.Black.copy(alpha = 0.14f * shadowPeak),
                            0.5f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.08f * shadowPeak),
                        ),
                    )
                }
            },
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
