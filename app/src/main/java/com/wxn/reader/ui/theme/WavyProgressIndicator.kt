package com.wxn.reader.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.sin

/**
 * Material 3 Expressive thick wavy linear progress indicator with a smooth,
 * zero-allocation sinusoidal active track and a clean pill-capped inactive track.
 */
@Composable
fun WavyLinearProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    strokeWidth: Dp = 4.5.dp,
    waveAmplitude: Dp = 2.2.dp,
    wavelength: Dp = 22.dp,
    inactiveTrackHeight: Dp = 8.dp,
    trackGap: Dp = 6.dp,
) {
    val clampedTarget = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "wavyProgress",
    )

    val density = LocalDensity.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val strokeWidthPx = with(density) { strokeWidth.toPx() }
    val waveAmplitudePx = with(density) { waveAmplitude.toPx() }
    val wavelengthPx = with(density) { wavelength.toPx() }
    val inactiveHeightPx = with(density) { inactiveTrackHeight.toPx() }
    val trackGapPx = with(density) { trackGap.toPx() }

    val wavePath = remember { Path() }
    val waveStroke = remember(strokeWidthPx) {
        Stroke(
            width = strokeWidthPx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
    }

    val minContainerHeight = maxOf(inactiveTrackHeight, strokeWidth + waveAmplitude * 2 + 1.dp)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(minContainerHeight),
    ) {
        drawWavyProgressBarTracks(
            progress = animatedProgress,
            activeColor = color,
            trackColor = trackColor,
            isRtl = isRtl,
            strokeWidthPx = strokeWidthPx,
            inactiveTrackHeightPx = inactiveHeightPx,
            waveAmplitudePx = waveAmplitudePx,
            wavelengthPx = wavelengthPx,
            trackGapPx = trackGapPx,
            wavePath = wavePath,
            waveStroke = waveStroke,
        )
    }
}

internal fun DrawScope.drawWavyProgressBarTracks(
    progress: Float,
    activeColor: Color,
    trackColor: Color,
    isRtl: Boolean,
    strokeWidthPx: Float,
    inactiveTrackHeightPx: Float,
    waveAmplitudePx: Float,
    wavelengthPx: Float,
    trackGapPx: Float,
    wavePath: Path,
    waveStroke: Stroke,
) {
    val width = size.width
    if (width <= 0f) return
    val centerY = size.height / 2f
    val halfStroke = strokeWidthPx / 2f
    val clamped = progress.coerceIn(0f, 1f)

    if (clamped <= 0.004f) {
        drawPillSegment(
            left = 0f,
            right = width,
            centerY = centerY,
            heightPx = inactiveTrackHeightPx,
            color = trackColor,
        )
        return
    }

    if (!isRtl) {
        val activeStart = halfStroke
        val activeEnd = (width * clamped).coerceIn(activeStart, (width - halfStroke).coerceAtLeast(activeStart))
        if (clamped < 0.992f) {
            val inactiveStart = activeEnd + halfStroke + trackGapPx
            if (width - inactiveStart > 2f) {
                drawPillSegment(
                    left = inactiveStart,
                    right = width,
                    centerY = centerY,
                    heightPx = inactiveTrackHeightPx,
                    color = trackColor,
                )
            }
        }
        drawWavySegmentLtr(
            startX = activeStart,
            endX = activeEnd,
            centerY = centerY,
            waveAmplitudePx = waveAmplitudePx,
            wavelengthPx = wavelengthPx,
            activeColor = activeColor,
            halfStroke = halfStroke,
            wavePath = wavePath,
            waveStroke = waveStroke,
        )
    } else {
        val activeRight = (width - halfStroke).coerceAtLeast(0f)
        val activeLeft = (width * (1f - clamped)).coerceIn(halfStroke.coerceAtMost(activeRight), activeRight)
        if (clamped < 0.992f) {
            val inactiveEnd = activeLeft - halfStroke - trackGapPx
            if (inactiveEnd > 2f) {
                drawPillSegment(
                    left = 0f,
                    right = inactiveEnd,
                    centerY = centerY,
                    heightPx = inactiveTrackHeightPx,
                    color = trackColor,
                )
            }
        }
        drawWavySegmentRtl(
            startRightX = activeRight,
            endLeftX = activeLeft,
            centerY = centerY,
            waveAmplitudePx = waveAmplitudePx,
            wavelengthPx = wavelengthPx,
            activeColor = activeColor,
            halfStroke = halfStroke,
            wavePath = wavePath,
            waveStroke = waveStroke,
        )
    }
}

internal fun DrawScope.drawWavySliderTracks(
    thumbCenterX: Float,
    activeColor: Color,
    trackColor: Color,
    isRtl: Boolean,
    strokeWidthPx: Float,
    inactiveTrackHeightPx: Float,
    waveAmplitudePx: Float,
    wavelengthPx: Float,
    thumbGapPx: Float,
    wavePath: Path,
    waveStroke: Stroke,
    phaseShiftRad: Float = 0f,
    bufferedRanges: List<ClosedFloatingPointRange<Float>> = emptyList(),
    bufferedTrackColor: Color = Color.Unspecified,
) {
    val width = size.width
    if (width <= 0f) return
    val centerY = size.height / 2f
    val halfStroke = strokeWidthPx / 2f

    val gapStart = (thumbCenterX - thumbGapPx).coerceIn(0f, width)
    val gapEnd = (thumbCenterX + thumbGapPx).coerceIn(0f, width)

    fun drawSplitPill(left: Float, right: Float, color: Color) {
        if (right <= left) return
        if (right <= gapStart || left >= gapEnd) {
            if (right - left > 1.5f) {
                drawPillSegment(
                    left = left,
                    right = right,
                    centerY = centerY,
                    heightPx = inactiveTrackHeightPx,
                    color = color,
                )
            }
        } else {
            if (gapStart - left > 1.5f) {
                drawPillSegment(
                    left = left,
                    right = gapStart,
                    centerY = centerY,
                    heightPx = inactiveTrackHeightPx,
                    color = color,
                )
            }
            if (right - gapEnd > 1.5f) {
                drawPillSegment(
                    left = gapEnd,
                    right = right,
                    centerY = centerY,
                    heightPx = inactiveTrackHeightPx,
                    color = color,
                )
            }
        }
    }

    // Layer 1: neutral unfilled track (only outside the active track and thumb cutout gap)
    if (!isRtl) {
        drawSplitPill(gapEnd, width, trackColor)
    } else {
        drawSplitPill(0f, gapStart, trackColor)
    }

    // Layer 2 (YouTube-style): brighter neutral grey cached/downloaded spans with thumb cutout gap
    if (bufferedRanges.isNotEmpty() && bufferedTrackColor != Color.Unspecified) {
        for (range in bufferedRanges) {
            val s = range.start.coerceIn(0f, 1f)
            val e = range.endInclusive.coerceIn(s, 1f)
            if (e - s <= 0.002f) continue
            val segLeft = if (isRtl) width * (1f - e) else width * s
            val segRight = if (isRtl) width * (1f - s) else width * e
            drawSplitPill(segLeft, segRight, bufferedTrackColor)
        }
    }

    // Stop dot at the end of the track (M3 Expressive slider anchor)
    val stopDotX = if (isRtl) halfStroke else (width - halfStroke).coerceAtLeast(halfStroke)
    if ((!isRtl && stopDotX > gapEnd) || (isRtl && stopDotX < gapStart)) {
        drawCircle(
            color = activeColor.copy(alpha = 0.55f),
            radius = (inactiveTrackHeightPx * 0.36f).coerceIn(2f, 4f),
            center = Offset(stopDotX, centerY),
        )
    }

    // Layer 3: active played wavy track
    if (!isRtl) {
        val activeStart = halfStroke
        val activeEnd = thumbCenterX - thumbGapPx
        if (activeEnd > activeStart) {
            drawWavySegmentLtr(
                startX = activeStart,
                endX = activeEnd,
                centerY = centerY,
                waveAmplitudePx = waveAmplitudePx,
                wavelengthPx = wavelengthPx,
                activeColor = activeColor,
                halfStroke = halfStroke,
                wavePath = wavePath,
                waveStroke = waveStroke,
                phaseShiftRad = phaseShiftRad,
            )
        }
    } else {
        val activeRight = (width - halfStroke).coerceAtLeast(0f)
        val activeLeft = thumbCenterX + thumbGapPx
        if (activeLeft < activeRight) {
            drawWavySegmentRtl(
                startRightX = activeRight,
                endLeftX = activeLeft,
                centerY = centerY,
                waveAmplitudePx = waveAmplitudePx,
                wavelengthPx = wavelengthPx,
                activeColor = activeColor,
                halfStroke = halfStroke,
                wavePath = wavePath,
                waveStroke = waveStroke,
                phaseShiftRad = phaseShiftRad,
            )
        }
    }
}

private fun DrawScope.drawPillSegment(
    left: Float,
    right: Float,
    centerY: Float,
    heightPx: Float,
    color: Color,
) {
    val w = (right - left).coerceAtLeast(0f)
    if (w <= 0f) return
    val radius = CornerRadius(heightPx / 2f)
    drawRoundRect(
        color = color,
        topLeft = Offset(left, centerY - heightPx / 2f),
        size = Size(w, heightPx),
        cornerRadius = radius,
    )
}

private fun DrawScope.drawWavySegmentLtr(
    startX: Float,
    endX: Float,
    centerY: Float,
    waveAmplitudePx: Float,
    wavelengthPx: Float,
    activeColor: Color,
    halfStroke: Float,
    wavePath: Path,
    waveStroke: Stroke,
    phaseShiftRad: Float = 0f,
) {
    if (endX - startX <= 2f) {
        drawCircle(
            color = activeColor,
            radius = halfStroke,
            center = Offset(startX, centerY),
        )
        return
    }
    val stepPx = (wavelengthPx / 12f).coerceIn(3f, 6f)
    val twoPiOverLambda = (2.0 * Math.PI / wavelengthPx).toFloat()
    wavePath.reset()
    val startY = centerY + sin((-phaseShiftRad).toDouble()).toFloat() * waveAmplitudePx
    wavePath.moveTo(startX, startY)
    var x = startX + stepPx
    while (x < endX) {
        val phase = (x - startX) * twoPiOverLambda - phaseShiftRad
        val y = centerY + sin(phase.toDouble()).toFloat() * waveAmplitudePx
        wavePath.lineTo(x, y)
        x += stepPx
    }
    val endPhase = (endX - startX) * twoPiOverLambda - phaseShiftRad
    val endY = centerY + sin(endPhase.toDouble()).toFloat() * waveAmplitudePx
    wavePath.lineTo(endX, endY)
    drawPath(path = wavePath, color = activeColor, style = waveStroke)
}

private fun DrawScope.drawWavySegmentRtl(
    startRightX: Float,
    endLeftX: Float,
    centerY: Float,
    waveAmplitudePx: Float,
    wavelengthPx: Float,
    activeColor: Color,
    halfStroke: Float,
    wavePath: Path,
    waveStroke: Stroke,
    phaseShiftRad: Float = 0f,
) {
    if (startRightX - endLeftX <= 2f) {
        drawCircle(
            color = activeColor,
            radius = halfStroke,
            center = Offset(startRightX, centerY),
        )
        return
    }
    val stepPx = (wavelengthPx / 12f).coerceIn(3f, 6f)
    val twoPiOverLambda = (2.0 * Math.PI / wavelengthPx).toFloat()
    wavePath.reset()
    val startY = centerY + sin((-phaseShiftRad).toDouble()).toFloat() * waveAmplitudePx
    wavePath.moveTo(startRightX, startY)
    var x = startRightX - stepPx
    while (x > endLeftX) {
        val phase = (startRightX - x) * twoPiOverLambda - phaseShiftRad
        val y = centerY + sin(phase.toDouble()).toFloat() * waveAmplitudePx
        wavePath.lineTo(x, y)
        x -= stepPx
    }
    val endPhase = (startRightX - endLeftX) * twoPiOverLambda - phaseShiftRad
    val endY = centerY + sin(endPhase.toDouble()).toFloat() * waveAmplitudePx
    wavePath.lineTo(endLeftX, endY)
    drawPath(path = wavePath, color = activeColor, style = waveStroke)
}
