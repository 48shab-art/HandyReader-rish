package com.wxn.reader.presentation.home.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.wxn.reader.R
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private data class FloatingNavTab(
    val index: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

/**
 * Material 3 Expressive detached floating pill navigation capsule (Pixel Music style).
 * Active tab expands to show icon + label with crisp motion; swiping up on
 * the Library pill opens the unified Sort | Filter | Layout options sheet.
 */
@Composable
fun FloatingPillNavigationBar(
    selectedTabRow: Int,
    onTabSelected: (Int) -> Unit,
    onLibrarySwipeUp: () -> Unit,
    onPillBoundsChanged: (Rect) -> Unit = {},
    onLibraryTabBoundsChanged: (Rect) -> Unit = {},
    onBarHeightChanged: (Int) -> Unit = {},
    compactMode: Boolean = false,
    trailingContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val homeLabel = stringResource(R.string.home)
    val libraryLabel = stringResource(R.string.library)
    val mineLabel = stringResource(R.string.mine)
    val libraryOptionsCd = stringResource(R.string.cd_library_options)

    val tabs = remember(homeLabel, libraryLabel, mineLabel) {
        listOf(
            FloatingNavTab(
                index = 0,
                label = homeLabel,
                selectedIcon = Icons.Rounded.Home,
                unselectedIcon = Icons.Outlined.Home,
            ),
            FloatingNavTab(
                index = 1,
                label = libraryLabel,
                selectedIcon = Icons.AutoMirrored.Rounded.MenuBook,
                unselectedIcon = Icons.Outlined.MenuBook,
            ),
            FloatingNavTab(
                index = 2,
                label = mineLabel,
                selectedIcon = Icons.Rounded.Person,
                unselectedIcon = Icons.Outlined.Person,
            ),
        )
    }

    val isLightTheme = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val isAmoled = com.wxn.reader.ui.theme.LocalAmoledBlack.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestSelectedTab by rememberUpdatedState(selectedTabRow)
    val latestOnTabSelected by rememberUpdatedState(onTabSelected)

    val tabLefts = remember { mutableStateListOf(0f, 0f, 0f) }
    val tabWidths = remember { mutableStateListOf(0f, 0f, 0f) }
    val pillLeftPx = remember { Animatable(0f) }
    val pillWidthPx = remember { Animatable(0f) }
    val slideProgress = remember { Animatable(1f) }
    var prevSelectedTab by remember { mutableIntStateOf(selectedTabRow.coerceIn(0, tabs.lastIndex)) }
    var fromTabIndex by remember { mutableIntStateOf(selectedTabRow.coerceIn(0, tabs.lastIndex)) }
    var dragOriginLeft by remember { mutableFloatStateOf(0f) }
    var dragOriginWidth by remember { mutableFloatStateOf(0f) }
    var useDragOrigin by remember { mutableStateOf(false) }
    var isDraggingPill by remember { mutableStateOf(false) }
    var dragHoveredTab by remember { mutableIntStateOf(-1) }

    val pillColor = if (isLightTheme) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val tabHeight = if (compactMode) 46.dp else 54.dp

    LaunchedEffect(selectedTabRow) {
        val safeTarget = selectedTabRow.coerceIn(0, tabs.lastIndex)
        if (!isDraggingPill && safeTarget != prevSelectedTab) {
            if (!useDragOrigin) {
                fromTabIndex = prevSelectedTab.coerceIn(0, tabs.lastIndex)
            }
            prevSelectedTab = safeTarget
            if (tabWidths[fromTabIndex] > 1f || useDragOrigin) {
                slideProgress.snapTo(0f)
                slideProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                )
            } else {
                slideProgress.snapTo(1f)
            }
            useDragOrigin = false
            fromTabIndex = safeTarget
        } else if (!isDraggingPill && safeTarget == prevSelectedTab && !useDragOrigin) {
            fromTabIndex = safeTarget
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { onBarHeightChanged(it.height) }
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = if (compactMode) 12.dp else 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .onGloballyPositioned { coords ->
                        onPillBoundsChanged(coords.boundsInRoot())
                    },
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerHigh,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    border = null,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(
                                horizontal = if (compactMode) 6.dp else 8.dp,
                                vertical = if (compactMode) 6.dp else 8.dp,
                            )
                            .pointerInput(tabs.size) {
                                var fingerX = 0f
                                var lastHapticTab = -1
                                fun resolveNearestTab(x: Float): Int {
                                    var best = latestSelectedTab.coerceIn(0, tabs.lastIndex)
                                    var bestDist = Float.MAX_VALUE
                                    for (i in tabs.indices) {
                                        val w = tabWidths[i]
                                        if (w <= 1f) continue
                                        val c = tabLefts[i] + w / 2f
                                        val d = abs(x - c)
                                        if (d < bestDist) {
                                            bestDist = d
                                            best = i
                                        }
                                    }
                                    return best
                                }
                                fun updatePillForFinger(x: Float) {
                                    val c0 = tabLefts[0] + tabWidths[0] / 2f
                                    val cLast = tabLefts[tabs.lastIndex] + tabWidths[tabs.lastIndex] / 2f
                                    if (tabWidths[0] <= 1f || tabWidths[tabs.lastIndex] <= 1f || cLast <= c0) return
                                    val clamped = x.coerceIn(c0, cLast)
                                    var leftIdx = 0
                                    for (i in 0 until tabs.lastIndex) {
                                        val ci = tabLefts[i] + tabWidths[i] / 2f
                                        val cNext = tabLefts[i + 1] + tabWidths[i + 1] / 2f
                                        if (clamped >= ci && clamped <= cNext) {
                                            leftIdx = i
                                            break
                                        }
                                    }
                                    val rightIdx = (leftIdx + 1).coerceAtMost(tabs.lastIndex)
                                    val startC = tabLefts[leftIdx] + tabWidths[leftIdx] / 2f
                                    val endC = tabLefts[rightIdx] + tabWidths[rightIdx] / 2f
                                    val frac = if (endC > startC) ((clamped - startC) / (endC - startC)).coerceIn(0f, 1f) else 0f
                                    val targetLeft = tabLefts[leftIdx] + (tabLefts[rightIdx] - tabLefts[leftIdx]) * frac
                                    val targetWidth = tabWidths[leftIdx] + (tabWidths[rightIdx] - tabWidths[leftIdx]) * frac
                                    scope.launch {
                                        pillLeftPx.snapTo(targetLeft)
                                        pillWidthPx.snapTo(targetWidth)
                                    }
                                    val hovered = resolveNearestTab(clamped)
                                    if (hovered != lastHapticTab) {
                                        lastHapticTab = hovered
                                        dragHoveredTab = hovered
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                                detectHorizontalDragGestures(
                                    onDragStart = { startOffset ->
                                        scope.launch { slideProgress.stop() }
                                        useDragOrigin = false
                                        isDraggingPill = true
                                        fingerX = startOffset.x
                                        lastHapticTab = latestSelectedTab.coerceIn(0, tabs.lastIndex)
                                        dragHoveredTab = lastHapticTab
                                        updatePillForFinger(fingerX)
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        fingerX += dragAmount
                                        updatePillForFinger(fingerX)
                                    },
                                    onDragEnd = {
                                        val target = if (dragHoveredTab in tabs.indices) {
                                            dragHoveredTab
                                        } else {
                                            resolveNearestTab(fingerX)
                                        }
                                        dragOriginLeft = pillLeftPx.value
                                        dragOriginWidth = pillWidthPx.value
                                        useDragOrigin = true
                                        isDraggingPill = false
                                        dragHoveredTab = -1
                                        if (target != latestSelectedTab) {
                                            latestOnTabSelected(target)
                                        } else {
                                            scope.launch {
                                                slideProgress.snapTo(0f)
                                                slideProgress.animateTo(
                                                    targetValue = 1f,
                                                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f),
                                                )
                                                useDragOrigin = false
                                                fromTabIndex = target
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        val fallback = latestSelectedTab.coerceIn(0, tabs.lastIndex)
                                        dragOriginLeft = pillLeftPx.value
                                        dragOriginWidth = pillWidthPx.value
                                        useDragOrigin = true
                                        isDraggingPill = false
                                        dragHoveredTab = -1
                                        scope.launch {
                                            slideProgress.snapTo(0f)
                                            slideProgress.animateTo(
                                                targetValue = 1f,
                                                animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f),
                                            )
                                            useDragOrigin = false
                                            fromTabIndex = fallback
                                        }
                                    },
                                )
                            },
                    ) {
                        // Continuous sliding active indicator pill rendered directly behind tabs.
                        val safeSelectedIdx = selectedTabRow.coerceIn(0, tabs.lastIndex)
                        if (tabWidths[safeSelectedIdx] > 1f || isDraggingPill) {
                            Box(
                                modifier = Modifier
                                    .layout { measurable, _ ->
                                        val safeFrom = fromTabIndex.coerceIn(0, tabs.lastIndex)
                                        val safeTo = selectedTabRow.coerceIn(0, tabs.lastIndex)
                                        val p = slideProgress.value.coerceIn(0f, 1f)
                                        val curLeft = when {
                                            isDraggingPill -> pillLeftPx.value
                                            useDragOrigin -> lerp(dragOriginLeft, tabLefts[safeTo], p)
                                            else -> lerp(tabLefts[safeFrom], tabLefts[safeTo], p)
                                        }
                                        val curWidth = when {
                                            isDraggingPill -> pillWidthPx.value
                                            useDragOrigin -> lerp(dragOriginWidth, tabWidths[safeTo], p)
                                            else -> lerp(tabWidths[safeFrom], tabWidths[safeTo], p)
                                        }
                                        val w = curWidth.roundToInt().coerceAtLeast(0)
                                        val h = tabHeight.roundToPx()
                                        val placeable = measurable.measure(
                                            Constraints.fixed(width = w, height = h)
                                        )
                                        layout(0, 0) {
                                            placeable.place(curLeft.roundToInt(), 0)
                                        }
                                    }
                                    .clip(CircleShape)
                                    .background(pillColor),
                            )
                        }

                        Row(
                            modifier = Modifier.animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = 0.95f,
                                    stiffness = 850f,
                                )
                            ),
                            horizontalArrangement = Arrangement.spacedBy(if (compactMode) 6.dp else 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            tabs.forEach { tab ->
                                Box(
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        val idx = tab.index
                                        if (idx in tabLefts.indices) {
                                            val left = coords.positionInParent().x
                                            val width = coords.size.width.toFloat()
                                            if (width > 1f) {
                                                if (abs(tabLefts[idx] - left) > 0.5f) tabLefts[idx] = left
                                                if (abs(tabWidths[idx] - width) > 0.5f) tabWidths[idx] = width
                                            }
                                        }
                                        if (idx == 1) {
                                            onLibraryTabBoundsChanged(coords.boundsInRoot())
                                        }
                                    },
                                ) {
                                    val isHighlighted = if (isDraggingPill && dragHoveredTab >= 0) {
                                        dragHoveredTab == tab.index
                                    } else {
                                        selectedTabRow == tab.index
                                    }
                                    FloatingPillTabItem(
                                        tab = tab,
                                        isSelected = selectedTabRow == tab.index,
                                        isHighlighted = isHighlighted,
                                        isLightTheme = isLightTheme,
                                        compactMode = compactMode,
                                        extraAccessibilityLabel = if (tab.index == 1) libraryOptionsCd else null,
                                        onClick = { onTabSelected(tab.index) },
                                        onSwipeUp = if (tab.index == 1) onLibrarySwipeUp else null,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            trailingContent?.invoke()
        }
    }
}

/**
 * Subtle, dismissible one-time tooltip pill shown above the Library tab
 * to teach the upward swipe gesture for Sort, Filter & Layout.
 */
@Composable
fun LibrarySwipeHintPill(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAmoled = com.wxn.reader.ui.theme.LocalAmoledBlack.current
    Surface(
        onClick = onDismiss,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shadowElevation = if (isAmoled) 0.dp else 3.dp,
        tonalElevation = 0.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.library_swipe_hint),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FloatingPillTabItem(
    tab: FloatingNavTab,
    isSelected: Boolean,
    isHighlighted: Boolean,
    isLightTheme: Boolean,
    compactMode: Boolean = false,
    extraAccessibilityLabel: String?,
    onClick: () -> Unit,
    onSwipeUp: (() -> Unit)?,
) {
    val haptics = LocalHapticFeedback.current
    val swipeThresholdPx = with(LocalDensity.current) { 28.dp.toPx() }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val animatedDragY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "pillSwipeLift",
    )

    val contentColor by animateColorAsState(
        targetValue = if (isHighlighted) {
            if (isLightTheme) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            }
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 150),
        label = "pillContentColor",
    )

    val iconScale by animateFloatAsState(
        targetValue = if (isHighlighted) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "pillIconScale",
    )

    val swipeModifier = if (onSwipeUp != null) {
        Modifier.pointerInput(onSwipeUp) {
            var cumulativeDragY = 0f
            var triggered = false
            detectVerticalDragGestures(
                onDragStart = {
                    cumulativeDragY = 0f
                    triggered = false
                },
                onDragEnd = {
                    dragOffsetY = 0f
                    cumulativeDragY = 0f
                    triggered = false
                },
                onDragCancel = {
                    dragOffsetY = 0f
                    cumulativeDragY = 0f
                    triggered = false
                },
                onVerticalDrag = { change, dragAmount ->
                    cumulativeDragY += dragAmount
                    dragOffsetY = cumulativeDragY.coerceIn(-swipeThresholdPx * 0.45f, 0f)
                    if (!triggered && cumulativeDragY <= -swipeThresholdPx) {
                        triggered = true
                        dragOffsetY = 0f
                        change.consume()
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSwipeUp()
                    }
                },
            )
        }
    } else {
        Modifier
    }

    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = contentColor,
        modifier = swipeModifier
            .graphicsLayer {
                translationY = animatedDragY
            }
            .height(if (compactMode) 46.dp else 54.dp)
            .clip(CircleShape)
            .selectable(
                selected = isSelected,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics {
                contentDescription = if (extraAccessibilityLabel != null) {
                    "${tab.label}, $extraAccessibilityLabel"
                } else {
                    tab.label
                }
            },
    ) {
        Row(
            modifier = Modifier
                .padding(
                    horizontal = when {
                        compactMode && isSelected -> 18.dp
                        compactMode -> 15.dp
                        isSelected -> 16.dp
                        else -> 13.dp
                    },
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (isHighlighted) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier
                    .size(24.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    },
            )
            AnimatedVisibility(
                visible = isSelected && !compactMode,
                enter = fadeIn(tween(120)) + expandHorizontally(
                    animationSpec = tween(120, easing = FastOutSlowInEasing),
                    expandFrom = Alignment.Start,
                    clip = false,
                ),
                exit = fadeOut(tween(100)) + shrinkHorizontally(
                    animationSpec = tween(120, easing = FastOutSlowInEasing),
                    shrinkTowards = Alignment.Start,
                    clip = false,
                ),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
