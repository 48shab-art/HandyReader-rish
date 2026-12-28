package com.wxn.reader.presentation.home.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wxn.reader.R

private data class FloatingNavTab(
    val index: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

/**
 * Material 3 Expressive detached floating pill navigation capsule (Pixel Music style).
 * Active tab expands to show icon + label with bouncy spring physics; swiping up on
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
                    Row(
                        modifier = Modifier
                            .padding(
                                horizontal = if (compactMode) 6.dp else 8.dp,
                                vertical = if (compactMode) 6.dp else 8.dp,
                            )
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                )
                            ),
                        horizontalArrangement = Arrangement.spacedBy(if (compactMode) 6.dp else 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        tabs.forEach { tab ->
                            Box(
                                modifier = if (tab.index == 1) {
                                    Modifier.onGloballyPositioned { coords ->
                                        onLibraryTabBoundsChanged(coords.boundsInRoot())
                                    }
                                } else {
                                    Modifier
                                },
                            ) {
                                FloatingPillTabItem(
                                    tab = tab,
                                    isSelected = selectedTabRow == tab.index,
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

    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            if (isLightTheme) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.primaryContainer
            }
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 200),
        label = "pillContainerColor",
    )

    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            if (isLightTheme) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            }
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 200),
        label = "pillContentColor",
    )

    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.08f else 1f,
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
        color = containerColor,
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
                )
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    )
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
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
                enter = fadeIn(tween(150)) + expandHorizontally(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    expandFrom = Alignment.Start,
                    clip = false,
                ),
                exit = fadeOut(tween(100)) + shrinkHorizontally(
                    animationSpec = tween(140),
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
