package com.wxn.reader.presentation.sharedComponents

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

val LocalFloatingMenuExpanded = compositionLocalOf { false }

/**
 * Universal Material 3 Expressive detached floating card container (28dp corner radius).
 * Supports two-stop content-capped detents: opens compact (~40% height) and expands
 * cleanly to a hard cap (~60-70% height) where content ends, never stretching full-screen.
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
    maxHeightFraction: Float = 0.68f,
    horizontalMargin: Dp = 16.dp,
    showScrim: Boolean = true,
    header: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var isMounted by remember { mutableStateOf(visible) }
    var isExpanded by remember { mutableStateOf(false) }
    val progress = remember { Animatable(if (visible) 1f else 0f) }
    val dragOffsetAnim = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    BackHandler(enabled = visible) {
        if (isExpanded) {
            isExpanded = false
        } else {
            onDismiss()
        }
    }

    LaunchedEffect(visible) {
        if (visible) {
            isExpanded = false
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
    val targetFraction = if (isExpanded) maxHeightFraction else compactHeightFraction.coerceAtMost(maxHeightFraction)
    val animatedHeightFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(
            dampingRatio = 0.86f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "floatingMenuHeightFraction",
    )
    val maxCardHeight = minOf(screenHeightDp * animatedHeightFraction, availableHeight)

    val liftDistancePx = with(density) { 12.dp.toPx() }
    val expandThresholdPx = with(density) { 28.dp.toPx() }
    val collapseThresholdPx = with(density) { 36.dp.toPx() }
    val dismissThresholdPx = with(density) { 64.dp.toPx() }
    val cardShape = RoundedCornerShape(28.dp)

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
                                val dragFade = (1f - (dragOffsetAnim.value / 500f)).coerceIn(0f, 1f)
                                alpha = 0.16f * clampedP * dragFade
                            }
                            .background(MaterialTheme.colorScheme.scrim)
                    } else {
                        Modifier
                    }
                )
                .pointerInput(Unit) {
                    detectTapGestures { onDismiss() }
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
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 6.dp,
                shadowElevation = 14.dp,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
                ),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxCardHeight)
                    .graphicsLayer {
                        val p = progress.value
                        val clampedP = p.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        alpha = (clampedP / 0.35f).coerceIn(0f, 1f)
                        scaleX = 0.88f + 0.12f * clampedP
                        scaleY = 0.80f + 0.20f * p.coerceAtLeast(0f)
                        translationY = (1f - clampedP) * liftDistancePx + dragOffsetAnim.value * clampedP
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
                        )
                        .padding(bottom = 16.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        val currentOffset = dragOffsetAnim.value
                                        when {
                                            !isExpanded && currentOffset <= -expandThresholdPx -> {
                                                isExpanded = true
                                            }
                                            isExpanded && currentOffset >= collapseThresholdPx -> {
                                                isExpanded = false
                                            }
                                            !isExpanded && currentOffset >= dismissThresholdPx -> {
                                                onDismiss()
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
                                    },
                                    onDragCancel = {
                                        coroutineScope.launch {
                                            dragOffsetAnim.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                    stiffness = Spring.StiffnessMedium,
                                                ),
                                            )
                                        }
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        val minOffset = if (isExpanded) 0f else -expandThresholdPx * 1.4f
                                        val next = (dragOffsetAnim.value + dragAmount).coerceAtLeast(minOffset)
                                        change.consume()
                                        coroutineScope.launch {
                                            dragOffsetAnim.snapTo(next)
                                        }
                                    },
                                )
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .clickable { isExpanded = !isExpanded }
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

                    CompositionLocalProvider(LocalFloatingMenuExpanded provides isExpanded) {
                        content()
                    }
                }
            }
        }
    }
}
