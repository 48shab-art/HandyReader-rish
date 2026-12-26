package com.wxn.reader.presentation.bookReader.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import com.wxn.reader.ui.theme.Slider
import com.wxn.reader.util.tts.TtsNavigator
import kotlin.math.abs
import kotlin.math.round

val TTS_SPEED_PRESETS = listOf(0.8f, 1.0f, 1.25f, 1.5f, 2.0f)

fun formatSpeedCompact(speed: Float): String {
    val rounded = (round(speed * 100f) / 100f)
    return when {
        abs(rounded - rounded.toInt()) < 0.01f -> "${rounded.toInt()}.0"
        abs(rounded * 10f - round(rounded * 10f)) < 0.05f -> "%.1f".format(rounded)
        else -> "%.2f".format(rounded)
    }
}

@Composable
fun GboardSpeedPill(
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
    showIcon: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val gapAbovePx = with(density) { 10.dp.roundToPx() }
    val screenEdgeMarginPx = with(density) { 12.dp.roundToPx() }

    var showStrip by remember { mutableStateOf(false) }
    var speedPreview by remember(speed, showStrip) {
        mutableFloatStateOf(speed.coerceIn(TtsNavigator.TTS_MIN_SPEED, TtsNavigator.TTS_MAX_SPEED))
    }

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
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showStrip = !showStrip
            },
            shape = CircleShape,
            color = resolvedBg,
            contentColor = resolvedFg,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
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
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        if (showStrip) {
            Popup(
                popupPositionProvider = popupPositionProvider,
                onDismissRequest = { showStrip = false },
                properties = PopupProperties(
                    focusable = true,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true,
                    clippingEnabled = false,
                ),
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 8.dp,
                    shadowElevation = 12.dp,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f),
                    ),
                    modifier = Modifier.widthIn(min = 256.dp, max = 320.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Speed",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "${formatSpeedCompact(speedPreview)}x",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Slider(
                            value = speedPreview,
                            onValueChange = { speedPreview = it },
                            onValueChangeFinished = {
                                val committed = (round(speedPreview * 100f) / 100f)
                                    .coerceIn(TtsNavigator.TTS_MIN_SPEED, TtsNavigator.TTS_MAX_SPEED)
                                speedPreview = committed
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSpeedChange(committed)
                            },
                            valueRange = TtsNavigator.TTS_MIN_SPEED..TtsNavigator.TTS_MAX_SPEED,
                            thumbSize = 20.dp,
                            trackHeight = 8.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TTS_SPEED_PRESETS.forEach { preset ->
                                val isSelected = abs(speedPreview - preset) < 0.04f
                                val bg by animateColorAsState(
                                    targetValue = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                    },
                                    animationSpec = tween(120),
                                    label = "speedSnapBg",
                                )
                                val fg by animateColorAsState(
                                    targetValue = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    animationSpec = tween(120),
                                    label = "speedSnapFg",
                                )
                                Surface(
                                    onClick = {
                                        speedPreview = preset
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSpeedChange(preset)
                                    },
                                    shape = RoundedCornerShape(if (isSelected) 12.dp else 18.dp),
                                    color = bg,
                                    contentColor = fg,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 6.dp),
                                    ) {
                                        Text(
                                            text = "${formatSpeedCompact(preset)}x",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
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
}
