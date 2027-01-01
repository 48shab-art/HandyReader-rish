package com.wxn.reader.presentation.home.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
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

private fun rectDiffersOver1Px(a: Rect, b: Rect): Boolean =
    abs(a.left - b.left) > 1f ||
        abs(a.top - b.top) > 1f ||
        abs(a.right - b.right) > 1f ||
        abs(a.bottom - b.bottom) > 1f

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
    val latestOnPillBoundsChanged by rememberUpdatedState(onPillBoundsChanged)
    val latestOnLibraryTabBoundsChanged by rememberUpdatedState(onLibraryTabBoundsChanged)
    val latestOnBarHeightChanged by rememberUpdatedState(onBarHeightChanged)

    // Plain non-state arrays cached in the single-pass Layout for finger-drag hit-testing.
    val cachedTabLefts = remember(tabs.size) { FloatArray(tabs.size) }
    val cachedTabWidths = remember(tabs.size) { FloatArray(tabs.size) }
    val measuredLefts = remember(tabs.size) { FloatArray(tabs.size) }
    val measuredWidths = remember(tabs.size) { FloatArray(tabs.size) }
    val boundsTracker = remember {
        object {
            var latestPillBounds: Rect = Rect.Zero
            var notifiedPillBounds: Rect = Rect.Zero
            var latestLibraryBounds: Rect = Rect.Zero
            var notifiedLibraryBounds: Rect = Rect.Zero
            var notifiedBarHeight: Int = -1
        }
    }

    val pillLeftPx = remember { Animatable(0f) }
    val pillWidthPx = remember { Animatable(0f) }
    val slideProgress = remember { Animatable(1f) }
    var animTargetTab by remember { mutableIntStateOf(selectedTabRow.coerceIn(0, tabs.lastIndex)) }
    var fromTabIndex by remember { mutableIntStateOf(selectedTabRow.coerceIn(0, tabs.lastIndex)) }
    var dragOriginLeft by remember { mutableFloatStateOf(0f) }
    var dragOriginWidth by remember { mutableFloatStateOf(0f) }
    var useDragOrigin by remember { mutableStateOf(false) }
    var isDraggingPill by remember { mutableStateOf(false) }
    var dragHoveredTab by remember { mutableIntStateOf(-1) }
    val tabExpandSnapshots = remember(tabs.size) {
        FloatArray(tabs.size) { idx ->
            if (!compactMode && idx == selectedTabRow.coerceIn(0, tabs.lastIndex)) 1f else 0f
        }
    }
    val tabCurrentExpands = remember(tabs.size) {
        FloatArray(tabs.size) { idx ->
            if (!compactMode && idx == selectedTabRow.coerceIn(0, tabs.lastIndex)) 1f else 0f
        }
    }
    val pillTracker = remember {
        object {
            var curLeft: Float = 0f
            var curWidth: Float = 0f
        }
    }

    val isTransitionSettled by remember {
        derivedStateOf {
            !isDraggingPill &&
                !useDragOrigin &&
                animTargetTab == fromTabIndex &&
                slideProgress.value >= 0.999f
        }
    }

    val pillColor = if (isLightTheme) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val tabSpacingPx = with(LocalDensity.current) { (if (compactMode) 6.dp else 4.dp).roundToPx() }

    LaunchedEffect(selectedTabRow) {
        val safeTarget = selectedTabRow.coerceIn(0, tabs.lastIndex)
        if (!isDraggingPill && safeTarget != animTargetTab) {
            for (i in tabs.indices) {
                tabExpandSnapshots[i] = tabCurrentExpands[i]
            }
            if (useDragOrigin) {
                // Drag end already captured dragOriginLeft / dragOriginWidth
                fromTabIndex = animTargetTab.coerceIn(0, tabs.lastIndex)
            } else if (slideProgress.isRunning || slideProgress.value < 0.999f || animTargetTab != fromTabIndex) {
                // Mid-flight tap interruption: glide smoothly from the pill's current rendered rect
                if (pillTracker.curWidth > 1f) {
                    dragOriginLeft = pillTracker.curLeft
                    dragOriginWidth = pillTracker.curWidth
                    useDragOrigin = true
                }
                fromTabIndex = animTargetTab.coerceIn(0, tabs.lastIndex)
            } else {
                fromTabIndex = animTargetTab.coerceIn(0, tabs.lastIndex)
            }

            if (cachedTabWidths[fromTabIndex] > 1f || useDragOrigin) {
                slideProgress.snapTo(0f)
                animTargetTab = safeTarget
                slideProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = 420f,
                    ),
                )
            } else {
                animTargetTab = safeTarget
                slideProgress.snapTo(1f)
            }
            useDragOrigin = false
            fromTabIndex = safeTarget
            for (i in tabs.indices) {
                tabExpandSnapshots[i] = if (!compactMode && i == safeTarget) 1f else 0f
            }
        } else if (!isDraggingPill && safeTarget == animTargetTab && !useDragOrigin) {
            fromTabIndex = safeTarget
        }
    }

    LaunchedEffect(isTransitionSettled) {
        if (isTransitionSettled) {
            val pb = boundsTracker.latestPillBounds
            if (pb != Rect.Zero && rectDiffersOver1Px(boundsTracker.notifiedPillBounds, pb)) {
                boundsTracker.notifiedPillBounds = pb
                latestOnPillBoundsChanged(pb)
            }
            val lb = boundsTracker.latestLibraryBounds
            if (lb != Rect.Zero && rectDiffersOver1Px(boundsTracker.notifiedLibraryBounds, lb)) {
                boundsTracker.notifiedLibraryBounds = lb
                latestOnLibraryTabBoundsChanged(lb)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged {
                if (abs(boundsTracker.notifiedBarHeight - it.height) > 1) {
                    boundsTracker.notifiedBarHeight = it.height
                    latestOnBarHeightChanged(it.height)
                }
            }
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
                        if (!coords.isAttached) return@onGloballyPositioned
                        val rect = coords.boundsInRoot()
                        boundsTracker.latestPillBounds = rect
                        if (isTransitionSettled && rectDiffersOver1Px(boundsTracker.notifiedPillBounds, rect)) {
                            boundsTracker.notifiedPillBounds = rect
                            latestOnPillBoundsChanged(rect)
                        }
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
                                        val w = cachedTabWidths[i]
                                        if (w <= 1f) continue
                                        val c = cachedTabLefts[i] + w / 2f
                                        val d = abs(x - c)
                                        if (d < bestDist) {
                                            bestDist = d
                                            best = i
                                        }
                                    }
                                    return best
                                }
                                fun updatePillForFinger(x: Float) {
                                    val c0 = cachedTabLefts[0] + cachedTabWidths[0] / 2f
                                    val cLast = cachedTabLefts[tabs.lastIndex] + cachedTabWidths[tabs.lastIndex] / 2f
                                    if (cachedTabWidths[0] <= 1f || cachedTabWidths[tabs.lastIndex] <= 1f || cLast <= c0) return
                                    val clamped = x.coerceIn(c0, cLast)
                                    var leftIdx = 0
                                    for (i in 0 until tabs.lastIndex) {
                                        val ci = cachedTabLefts[i] + cachedTabWidths[i] / 2f
                                        val cNext = cachedTabLefts[i + 1] + cachedTabWidths[i + 1] / 2f
                                        if (clamped >= ci && clamped <= cNext) {
                                            leftIdx = i
                                            break
                                        }
                                    }
                                    val rightIdx = (leftIdx + 1).coerceAtMost(tabs.lastIndex)
                                    val startC = cachedTabLefts[leftIdx] + cachedTabWidths[leftIdx] / 2f
                                    val endC = cachedTabLefts[rightIdx] + cachedTabWidths[rightIdx] / 2f
                                    val frac = if (endC > startC) ((clamped - startC) / (endC - startC)).coerceIn(0f, 1f) else 0f
                                    val targetLeft = cachedTabLefts[leftIdx] + (cachedTabLefts[rightIdx] - cachedTabLefts[leftIdx]) * frac
                                    val targetWidth = cachedTabWidths[leftIdx] + (cachedTabWidths[rightIdx] - cachedTabWidths[leftIdx]) * frac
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
                                        scope.launch {
                                            slideProgress.stop()
                                            slideProgress.snapTo(0f)
                                        }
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
                                        for (i in tabs.indices) {
                                            tabExpandSnapshots[i] = tabCurrentExpands[i]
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
                                                animTargetTab = target
                                                slideProgress.animateTo(
                                                    targetValue = 1f,
                                                    animationSpec = spring(
                                                        dampingRatio = 0.82f,
                                                        stiffness = 420f,
                                                    ),
                                                )
                                                useDragOrigin = false
                                                fromTabIndex = target
                                                for (i in tabs.indices) {
                                                    tabExpandSnapshots[i] = if (!compactMode && i == target) 1f else 0f
                                                }
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        val fallback = latestSelectedTab.coerceIn(0, tabs.lastIndex)
                                        for (i in tabs.indices) {
                                            tabExpandSnapshots[i] = tabCurrentExpands[i]
                                        }
                                        dragOriginLeft = pillLeftPx.value
                                        dragOriginWidth = pillWidthPx.value
                                        useDragOrigin = true
                                        isDraggingPill = false
                                        dragHoveredTab = -1
                                        scope.launch {
                                            slideProgress.snapTo(0f)
                                            animTargetTab = fallback
                                            slideProgress.animateTo(
                                                targetValue = 1f,
                                                animationSpec = spring(
                                                    dampingRatio = 0.82f,
                                                    stiffness = 420f,
                                                ),
                                            )
                                            useDragOrigin = false
                                            fromTabIndex = fallback
                                            for (i in tabs.indices) {
                                                tabExpandSnapshots[i] = if (!compactMode && i == fallback) 1f else 0f
                                            }
                                        }
                                    },
                                )
                            },
                    ) {
                        Layout(
                            content = {
                                val safeAnimTarget = animTargetTab.coerceIn(0, tabs.lastIndex)
                                val isAnimating = !isDraggingPill && (useDragOrigin || safeAnimTarget != fromTabIndex || slideProgress.value < 0.999f)
                                val clampedP = slideProgress.value.coerceIn(0f, 1f)
                                tabs.forEach { tab ->
                                    val isHighlighted = if (isDraggingPill && dragHoveredTab >= 0) {
                                        dragHoveredTab == tab.index
                                    } else {
                                        selectedTabRow == tab.index
                                    }
                                    val expandFraction = when {
                                        compactMode -> 0f
                                        isDraggingPill -> if (selectedTabRow == tab.index) 1f else 0f
                                        isAnimating -> {
                                            val startExpand = tabExpandSnapshots[tab.index]
                                            val endExpand = if (tab.index == safeAnimTarget) 1f else 0f
                                            lerp(startExpand, endExpand, clampedP).coerceIn(0f, 1f)
                                        }
                                        else -> if (safeAnimTarget == tab.index) 1f else 0f
                                    }
                                    tabCurrentExpands[tab.index] = expandFraction
                                    val itemModifier = if (tab.index == 1) {
                                        Modifier.onGloballyPositioned { coords ->
                                            if (!coords.isAttached) return@onGloballyPositioned
                                            val rect = coords.boundsInRoot()
                                            boundsTracker.latestLibraryBounds = rect
                                            if (isTransitionSettled && rectDiffersOver1Px(boundsTracker.notifiedLibraryBounds, rect)) {
                                                boundsTracker.notifiedLibraryBounds = rect
                                                latestOnLibraryTabBoundsChanged(rect)
                                            }
                                        }
                                    } else {
                                        Modifier
                                    }
                                    FloatingPillTabItem(
                                        tab = tab,
                                        isSelected = selectedTabRow == tab.index,
                                        isHighlighted = isHighlighted,
                                        expandFraction = expandFraction,
                                        isLightTheme = isLightTheme,
                                        compactMode = compactMode,
                                        extraAccessibilityLabel = if (tab.index == 1) libraryOptionsCd else null,
                                        onClick = { onTabSelected(tab.index) },
                                        onSwipeUp = if (tab.index == 1) onLibrarySwipeUp else null,
                                        modifier = itemModifier,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(pillColor),
                                )
                            },
                        ) { measurables, constraints ->
                            val tabCount = tabs.size
                            val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
                            val tabPlaceables = ArrayList<Placeable>(tabCount)
                            var curX = 0
                            var maxTabHeight = 0
                            for (i in 0 until tabCount) {
                                val placeable = measurables[i].measure(childConstraints)
                                tabPlaceables.add(placeable)
                                val left = curX.toFloat()
                                val width = placeable.width.toFloat()
                                measuredLefts[i] = left
                                measuredWidths[i] = width
                                cachedTabLefts[i] = left
                                cachedTabWidths[i] = width
                                if (placeable.height > maxTabHeight) maxTabHeight = placeable.height
                                curX += placeable.width
                                if (i < tabCount - 1) curX += tabSpacingPx
                            }
                            val totalWidth = curX.coerceIn(constraints.minWidth, constraints.maxWidth)
                            val totalHeight = maxTabHeight.coerceIn(constraints.minHeight, constraints.maxHeight)

                            val safeFrom = fromTabIndex.coerceIn(0, tabCount - 1)
                            val safeTo = animTargetTab.coerceIn(0, tabCount - 1)
                            val rawP = slideProgress.value
                            val clampedP = rawP.coerceIn(0f, 1f)
                            val curWidth = when {
                                isDraggingPill -> pillWidthPx.value
                                useDragOrigin -> lerp(dragOriginWidth, measuredWidths[safeTo], clampedP)
                                else -> lerp(measuredWidths[safeFrom], measuredWidths[safeTo], clampedP)
                            }.coerceIn(0f, totalWidth.toFloat())
                            val rawLeft = when {
                                isDraggingPill -> pillLeftPx.value
                                useDragOrigin -> lerp(dragOriginLeft, measuredLefts[safeTo], rawP)
                                else -> lerp(measuredLefts[safeFrom], measuredLefts[safeTo], rawP)
                            }
                            val curLeft = rawLeft.coerceIn(0f, (totalWidth.toFloat() - curWidth).coerceAtLeast(0f))
                            pillTracker.curLeft = curLeft
                            pillTracker.curWidth = curWidth

                            val pillPlaceable = measurables[tabCount].measure(
                                Constraints.fixed(
                                    width = curWidth.roundToInt().coerceAtLeast(0),
                                    height = totalHeight.coerceAtLeast(0),
                                )
                            )

                            layout(totalWidth, totalHeight) {
                                pillPlaceable.place(curLeft.roundToInt(), 0)
                                var placeX = 0
                                for (i in 0 until tabCount) {
                                    val tp = tabPlaceables[i]
                                    val y = ((totalHeight - tp.height) / 2f).roundToInt()
                                    tp.place(placeX, y)
                                    placeX += tp.width + tabSpacingPx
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
    expandFraction: Float,
    isLightTheme: Boolean,
    compactMode: Boolean = false,
    extraAccessibilityLabel: String?,
    onClick: () -> Unit,
    onSwipeUp: (() -> Unit)?,
    modifier: Modifier = Modifier,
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

    val safeExpand = if (compactMode) 0f else expandFraction.coerceIn(0f, 1f)
    val horizontalPad = if (compactMode) {
        lerp(15f, 18f, if (isSelected) 1f else 0f).dp
    } else {
        lerp(13f, 16f, safeExpand).dp
    }

    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = contentColor,
        modifier = modifier
            .then(swipeModifier)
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
            modifier = Modifier.padding(horizontal = horizontalPad),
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
            if (!compactMode) {
                Layout(
                    modifier = Modifier.graphicsLayer { clip = true },
                    content = {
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
                    },
                ) { measurables, constraints ->
                    val labelPlaceable = measurables[0].measure(constraints.copy(minWidth = 0))
                    val visibleWidth = (labelPlaceable.width * safeExpand)
                        .roundToInt()
                        .coerceIn(0, labelPlaceable.width)
                    layout(visibleWidth, labelPlaceable.height) {
                        if (visibleWidth > 0) {
                            labelPlaceable.placeWithLayer(0, 0) {
                                alpha = safeExpand
                            }
                        }
                    }
                }
            }
        }
    }
}
