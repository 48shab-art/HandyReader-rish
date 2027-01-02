package com.wxn.reader.presentation.sharedComponents

import androidx.activity.compose.PredictiveBackHandler
import kotlinx.coroutines.CancellationException
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

val LocalFloatingMenuExpanded = compositionLocalOf { false }
val LocalFloatingMenuCanScroll = compositionLocalOf { true }

/**
 * Universal Material 3 Expressive detached floating card container (28dp corner radius).
 * Gemini-style two-stop expand-before-scroll behavior: opens compact (~40% height, wrapping
 * tightly if content does not overflow) and expands smoothly to 75% height via drag handle OR
 * nested scroll before inner scrollable content begins scrolling.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FloatingMenuCard(
    visible: Boolean,
    onDismiss: () -> Unit,
    bottomClearance: Dp,
    modifier: Modifier = Modifier,
    topClearance: Dp = 16.dp,
    compactHeightFraction: Float = 0.40f,
    maxHeightFraction: Float = 0.75f,
    horizontalMargin: Dp = 16.dp,
    showScrim: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    onExited: (() -> Unit)? = null,
    header: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var isMounted by remember { mutableStateOf(visible) }
    var isExpanded by remember { mutableStateOf(false) }
    var nestedExpandAccumPx by remember { mutableFloatStateOf(0f) }
    var nestedCollapseAccumPx by remember { mutableFloatStateOf(0f) }
    val progress = remember { Animatable(if (visible) 1f else 0f) }
    val dragOffsetAnim = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnExited by rememberUpdatedState(onExited)

    PredictiveBackHandler(enabled = visible) { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                dragOffsetAnim.snapTo(backEvent.progress * 96f)
            }
            dragOffsetAnim.snapTo(0f)
            if (isExpanded) {
                isExpanded = false
            } else {
                currentOnDismiss()
            }
        } catch (_: CancellationException) {
            dragOffsetAnim.animateTo(0f)
        }
    }

    LaunchedEffect(visible) {
        if (visible) {
            isExpanded = false
            nestedExpandAccumPx = 0f
            nestedCollapseAccumPx = 0f
            dragOffsetAnim.snapTo(0f)
            isMounted = true
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        } else if (isMounted) {
            coroutineScope {
                launch {
                    progress.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.94f,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    )
                }
                launch {
                    dragOffsetAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    )
                }
            }
            isMounted = false
            currentOnExited?.invoke()
        }
    }

    if (!isMounted) return

    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
    val topSafeInset = WindowInsets.statusBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .asPaddingValues()
        .calculateTopPadding()
    val availableHeight = (screenHeightDp - topSafeInset - topClearance - bottomClearance)
        .coerceAtLeast(220.dp)
    val baseCompactFraction = compactHeightFraction.coerceAtMost(maxHeightFraction)
    val canExpand = maxHeightFraction > baseCompactFraction + 0.001f
    val dragExpandPx = with(density) { 110.dp.toPx() }
    val dragFractionBoost = if (!isExpanded && dragOffsetAnim.value < 0f) {
        ((-dragOffsetAnim.value) / dragExpandPx).coerceIn(0f, 1f) * (maxHeightFraction - baseCompactFraction)
    } else if (isExpanded && dragOffsetAnim.value > 0f) {
        -((dragOffsetAnim.value / dragExpandPx).coerceIn(0f, 1f) * (maxHeightFraction - baseCompactFraction))
    } else {
        0f
    }
    val targetFraction = (
        if (isExpanded) maxHeightFraction + dragFractionBoost else baseCompactFraction + dragFractionBoost
        ).coerceIn(baseCompactFraction, maxHeightFraction)
    val animatedHeightFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = 0.84f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "floatingMenuHeightFraction",
    )
    // Strict two-phase lock: inner scroll unlocks ONLY once the sheet has finished expanding to its cap.
    val canScrollContent = if (canExpand) {
        isExpanded &&
            animatedHeightFraction >= (maxHeightFraction - 0.015f) &&
            dragOffsetAnim.value <= 2f
    } else {
        true
    }
    val currentCanScroll by rememberUpdatedState(canScrollContent)
    val currentIsExpanded by rememberUpdatedState(isExpanded)
    val maxCardHeight = minOf(screenHeightDp * animatedHeightFraction, availableHeight)

    val liftDistancePx = with(density) { 24.dp.toPx() }
    val expandThresholdPx = with(density) { 28.dp.toPx() }
    val collapseThresholdPx = with(density) { 36.dp.toPx() }
    val dismissThresholdPx = with(density) { 64.dp.toPx() }
    val cardShape = RoundedCornerShape(28.dp)

    val handleSheetDragDelta: (Float) -> Unit = { dragAmount ->
        val minOffset = if (isExpanded || !canExpand) 0f else -dragExpandPx
        val next = (dragOffsetAnim.value + dragAmount).coerceAtLeast(minOffset)
        coroutineScope.launch {
            dragOffsetAnim.snapTo(next)
        }
    }
    val handleSheetDragEnd: (Float) -> Unit = { velocity ->
        val currentOffset = dragOffsetAnim.value
        when {
            !isExpanded && canExpand && (currentOffset <= -expandThresholdPx || (velocity < -300f && currentOffset <= 0f)) -> {
                isExpanded = true
            }
            isExpanded && (currentOffset >= collapseThresholdPx || (velocity > 550f && currentOffset >= 0f)) -> {
                isExpanded = false
            }
            !isExpanded && (currentOffset >= dismissThresholdPx || (velocity > 550f && currentOffset >= 0f)) -> {
                currentOnDismiss()
            }
        }
        coroutineScope.launch {
            dragOffsetAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
    }

    // Strict Gemini-style expand-before-scroll NestedScrollConnection:
    // Phase 1 (!canScrollContent): onPreScroll intercepts 100% of upward drag (available.y < 0)
    // and onPreFling consumes upward flings so inner content NEVER scrolls simultaneously.
    // Phase 2 (canScrollContent): inner content scrolls freely; once back at top, downward
    // unconsumed drag (available.y > 0) collapses expanded -> compact.
    val expandBeforeScrollConnection = remember(expandThresholdPx, collapseThresholdPx, dismissThresholdPx, canExpand) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && !currentCanScroll && available.y < 0f) {
                    nestedCollapseAccumPx = 0f
                    if (canExpand && !currentIsExpanded) {
                        nestedExpandAccumPx += -available.y
                        if (nestedExpandAccumPx >= expandThresholdPx * 0.65f) {
                            isExpanded = true
                            nestedExpandAccumPx = 0f
                        }
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    nestedExpandAccumPx = 0f
                    nestedCollapseAccumPx += available.y
                    if (currentIsExpanded && nestedCollapseAccumPx >= collapseThresholdPx) {
                        isExpanded = false
                        nestedCollapseAccumPx = 0f
                    } else if (!currentIsExpanded && nestedCollapseAccumPx >= dismissThresholdPx) {
                        nestedCollapseAccumPx = 0f
                        currentOnDismiss()
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!currentCanScroll && available.y < 0f) {
                    if (canExpand && !currentIsExpanded && available.y < -250f) {
                        isExpanded = true
                    }
                    nestedExpandAccumPx = 0f
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                nestedExpandAccumPx = 0f
                nestedCollapseAccumPx = 0f
                return Velocity.Zero
            }
        }
    }

    val headerDragState = rememberDraggableState { delta -> handleSheetDragDelta(delta) }
    val bodyDragState = rememberDraggableState { delta -> handleSheetDragDelta(delta) }

    Box(
        modifier = modifier.fillMaxSize(),
    ) {
        // Lightweight scrim without heavy blur (optional so callers can keep toolbars unshadowed)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (showScrim) {
                        Modifier
                            .graphicsLayer {
                                val clampedP = progress.value.coerceIn(0f, 1f)
                                val dragFade = if (isExpanded) {
                                    1f
                                } else {
                                    (1f - (dragOffsetAnim.value / 500f)).coerceIn(0f, 1f)
                                }
                                alpha = 0.16f * clampedP * dragFade
                            }
                            .background(MaterialTheme.colorScheme.scrim)
                    } else {
                        Modifier
                    }
                )
                .pointerInput(Unit) {
                    detectTapGestures { currentOnDismiss() }
                },
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(
                    start = horizontalMargin,
                    end = horizontalMargin,
                    top = topSafeInset + topClearance,
                    bottom = bottomClearance,
                ),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = cardShape,
                color = containerColor,
                tonalElevation = tonalElevation,
                shadowElevation = shadowElevation,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxCardHeight)
                    .nestedScroll(expandBeforeScrollConnection)
                    .graphicsLayer {
                        val p = progress.value
                        val clampedP = p.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        alpha = (clampedP / 0.35f).coerceIn(0f, 1f)
                        scaleX = 0.88f + 0.12f * clampedP
                        scaleY = 0.80f + 0.20f * p.coerceAtLeast(0f)
                        val dismissTranslateY = if (isExpanded) 0f else dragOffsetAnim.value.coerceAtLeast(0f) * clampedP
                        translationY = (1f - clampedP) * liftDistancePx + dismissTranslateY
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { }
                    },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium,
                            ),
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(1f)
                            .background(containerColor)
                            .draggable(
                                state = headerDragState,
                                orientation = Orientation.Vertical,
                                onDragStopped = { velocity -> handleSheetDragEnd(velocity) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .clickable(enabled = canExpand) { isExpanded = !isExpanded }
                                .padding(top = 12.dp, bottom = 10.dp, start = 24.dp, end = 24.dp)
                                .width(36.dp)
                                .height(4.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f),
                                    shape = CircleShape,
                                ),
                        )
                        header?.invoke(this)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .clipToBounds()
                            .draggable(
                                state = bodyDragState,
                                orientation = Orientation.Vertical,
                                enabled = !canScrollContent,
                                onDragStopped = { velocity -> handleSheetDragEnd(velocity) },
                            )
                            .padding(bottom = 16.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CompositionLocalProvider(
                                LocalFloatingMenuExpanded provides isExpanded,
                                LocalFloatingMenuCanScroll provides canScrollContent,
                            ) {
                                content()
                            }
                        }
                    }
                }
            }
        }
    }
}
