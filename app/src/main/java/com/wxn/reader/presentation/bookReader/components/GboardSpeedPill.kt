package com.wxn.reader.presentation.bookReader.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.wxn.reader.ui.theme.M3Motion
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.round

val TTS_SPEED_PRESETS = listOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

fun formatSpeedCompact(speed: Float): String {
    val rounded = (round(speed * 100f) / 100f)
    return when {
        abs(rounded - rounded.toInt()) < 0.01f -> "${rounded.toInt()}.0"
        abs(rounded * 10f - round(rounded * 10f)) < 0.05f -> "%.1f".format(rounded)
        else -> "%.2f".format(rounded)
    }
}

private fun nearestPresetIndex(speed: Float): Int {
    var bestIdx = 1
    var bestDiff = Float.MAX_VALUE
    TTS_SPEED_PRESETS.forEachIndexed { idx, preset ->
        val d = abs(preset - speed)
        if (d < bestDiff) {
            bestDiff = d
            bestIdx = idx
        }
    }
    return bestIdx
}

@Composable
fun GboardSpeedPill(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
    showIcon: Boolean = true,
    shape: Shape = CircleShape,
    fillTile: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val gapAbovePx = with(density) { 10.dp.roundToPx() }
    val screenEdgeMarginPx = with(density) { 12.dp.roundToPx() }

    var showStrip by remember { mutableStateOf(false) }
    var hoveredIdx by remember { mutableIntStateOf(nearestPresetIndex(speed)) }
    var pillPosInRoot by remember { mutableStateOf(Offset.Zero) }
    var stripBoundsInRoot by remember { mutableStateOf(Rect.Zero) }

    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed || showStrip) 0.94f else 1f,
        animationSpec = M3Motion.spatialFast(),
        label = "speedPillPressScale",
    )

    val resolvedBg = when {
        showStrip -> MaterialTheme.colorScheme.primaryContainer
        containerColor != Color.Unspecified -> containerColor
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val resolvedFg = when {
        showStrip -> MaterialTheme.colorScheme.onPrimaryContainer
        contentColor != Color.Unspecified -> contentColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val popupPositionProvider = remember(gapAbovePx, screenEdgeMarginPx) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val desiredX = anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
                val maxX = (windowSize.width - popupContentSize.width - screenEdgeMarginPx).coerceAtLeast(screenEdgeMarginPx)
                val x = desiredX.coerceIn(screenEdgeMarginPx, maxX)
                val y = (anchorBounds.top - popupContentSize.height - gapAbovePx).coerceAtLeast(screenEdgeMarginPx)
                return IntOffset(x, y)
            }
        }
    }

    Box(modifier = modifier) {
        Surface(
            shape = shape,
            color = resolvedBg,
            contentColor = resolvedFg,
            modifier = (if (fillTile) Modifier.fillMaxSize() else Modifier)
                .scale(pressScale)
                .onGloballyPositioned { coords ->
                    pillPosInRoot = coords.positionInRoot()
                }
                .pointerInput(speed, interactionSource) {
                    val longPressTimeout = viewConfiguration.longPressTimeoutMillis
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val downPos = down.position
                        val press = PressInteraction.Press(downPos)
                        interactionSource.tryEmit(press)
                        var releasedOrCanceled = false
                        var liftedEarly = false
                        var movedTooFar = false

                        try {
                            val timedOut = withTimeoutOrNull(longPressTimeout) {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                        ?: break
                                    if (change.changedToUpIgnoreConsumed()) {
                                        change.consume()
                                        liftedEarly = true
                                        break
                                    }
                                    if ((change.position - downPos).getDistance() > slop * 1.5f) {
                                        movedTooFar = true
                                        break
                                    }
                                }
                            }

                            if (liftedEarly) {
                                val currentIdx = TTS_SPEED_PRESETS.indexOfFirst { abs(it - speed) < 0.06f }
                                val nextSpeed = if (currentIdx >= 0) {
                                    TTS_SPEED_PRESETS[(currentIdx + 1) % TTS_SPEED_PRESETS.size]
                                } else {
                                    1.0f
                                }
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSpeedChange(nextSpeed)
                                interactionSource.tryEmit(PressInteraction.Release(press))
                                releasedOrCanceled = true
                                return@awaitEachGesture
                            }

                            if (timedOut == null && !movedTooFar) {
                                hoveredIdx = nearestPresetIndex(speed)
                                showStrip = true
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Main)
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: event.changes.firstOrNull()
                                            ?: break
                                        change.consume()
                                        if (change.changedToUpIgnoreConsumed()) {
                                            val chosen = TTS_SPEED_PRESETS[hoveredIdx]
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSpeedChange(chosen)
                                            interactionSource.tryEmit(PressInteraction.Release(press))
                                            releasedOrCanceled = true
                                            break
                                        }
                                        val pointerXInRoot = pillPosInRoot.x + change.position.x
                                        if (stripBoundsInRoot.width > 1f) {
                                            val fraction = ((pointerXInRoot - stripBoundsInRoot.left) / stripBoundsInRoot.width)
                                                .coerceIn(0f, 0.999f)
                                            val nextIdx = (fraction * TTS_SPEED_PRESETS.size)
                                                .toInt()
                                                .coerceIn(0, TTS_SPEED_PRESETS.lastIndex)
                                            if (nextIdx != hoveredIdx) {
                                                hoveredIdx = nextIdx
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        }
                                    }
                                } finally {
                                    showStrip = false
                                }
                            }
                        } finally {
                            if (!releasedOrCanceled) {
                                interactionSource.tryEmit(PressInteraction.Cancel(press))
                            }
                        }
                    }
                },
        ) {
            Row(
                modifier = (if (fillTile) Modifier.fillMaxSize() else Modifier)
                    .clip(shape)
                    .indication(interactionSource, ripple())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
            ) {
                if (showIcon) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = "${formatSpeedCompact(speed)}x",
                        modifier = Modifier.size(16.dp),
                    )
                }
                Text(
                    text = "${formatSpeedCompact(speed)}x",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        if (showStrip) {
            Popup(
                popupPositionProvider = popupPositionProvider,
                properties = PopupProperties(
                    focusable = false,
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                    clippingEnabled = false,
                ),
            ) {
                val bloomProgress = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    bloomProgress.animateTo(1f, animationSpec = M3Motion.spatialFast())
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    tonalElevation = 8.dp,
                    shadowElevation = 12.dp,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                    ),
                    modifier = Modifier
                        .graphicsLayer {
                            val p = bloomProgress.value
                            transformOrigin = TransformOrigin(0.5f, 1f)
                            val s = 0.88f + 0.12f * p
                            scaleX = s
                            scaleY = s
                            alpha = p.coerceIn(0f, 1f)
                        }
                        .onGloballyPositioned { coords ->
                            stripBoundsInRoot = coords.boundsInRoot()
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TTS_SPEED_PRESETS.forEachIndexed { idx, preset ->
                            val isSelected = idx == hoveredIdx
                            val bg by animateColorAsState(
                                targetValue = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Transparent
                                },
                                animationSpec = tween(100),
                                label = "speedStripBg",
                            )
                            val fg by animateColorAsState(
                                targetValue = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                animationSpec = tween(100),
                                label = "speedStripFg",
                            )
                            Surface(
                                shape = CircleShape,
                                color = bg,
                                contentColor = fg,
                            ) {
                                Text(
                                    text = "${formatSpeedCompact(preset)}x",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
