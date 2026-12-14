package com.wxn.reader.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class MorphHarmonics(
    val a2: Float,
    val a3: Float,
    val a4: Float,
    val a5: Float,
    val a7: Float,
)

private val ExpressiveMorphShapes = arrayOf(
    MorphHarmonics(a2 = 0.19f, a3 = 0f, a4 = 0.03f, a5 = 0f, a7 = 0f),     // Soft pill / oval
    MorphHarmonics(a2 = 0f, a3 = 0f, a4 = 0.21f, a5 = 0f, a7 = 0f),        // 4-lobe clover
    MorphHarmonics(a2 = 0f, a3 = 0f, a4 = 0f, a5 = 0.16f, a7 = 0f),        // 5-lobe blossom
    MorphHarmonics(a2 = 0f, a3 = 0f, a4 = 0f, a5 = 0f, a7 = 0.12f),        // 7-lobe scalloped burst
    MorphHarmonics(a2 = 0f, a3 = 0.16f, a4 = 0f, a5 = 0f, a7 = 0f),        // Rounded trefoil
)

/**
 * Material 3 Expressive contained morphing circular loader.
 * Replaces legacy Material 2/3 spinner rings with an organically morphing polygon inside
 * a tonal circular container, with zero per-frame allocations.
 */
@Composable
fun ExpressiveLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") strokeWidth: Dp = 3.dp,
    @Suppress("UNUSED_PARAMETER") trackColor: Color = Color.Unspecified,
    progress: (() -> Float)? = null,
) {
    val defaultPrimary = MaterialTheme.colorScheme.primary
    val defaultPrimaryContainer = MaterialTheme.colorScheme.primaryContainer
    val defaultOnPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer

    val resolvedContainerColor = when {
        containerColor != Color.Unspecified -> containerColor
        color == defaultPrimary -> defaultPrimaryContainer
        else -> color.copy(alpha = 0.16f)
    }
    val resolvedIndicatorColor = when {
        containerColor == Color.Unspecified && color == defaultPrimary -> defaultOnPrimaryContainer
        else -> color
    }

    var morphPhase by remember { mutableFloatStateOf(0f) }
    var rotationRad by remember { mutableFloatStateOf(0f) }

    val isIndeterminate = progress == null
    LaunchedEffect(isIndeterminate) {
        if (!isIndeterminate) return@LaunchedEffect
        var lastNanos = 0L
        val stepDurationSec = 0.65f
        val baseAngularSpeedRad = (1.85f).toFloat()
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    morphPhase = (morphPhase + dt / stepDurationSec) % ExpressiveMorphShapes.size
                    rotationRad = (rotationRad + dt * baseAngularSpeedRad) % (2f * PI.toFloat())
                }
                lastNanos = frameNanos
            }
        }
    }

    val shapePath = remember { Path() }

    Canvas(
        modifier = modifier.size(40.dp),
    ) {
        val minDim = size.minDimension
        if (minDim <= 0f) return@Canvas
        val cx = size.width / 2f
        val cy = size.height / 2f
        val containerRadius = minDim / 2f

        if (resolvedContainerColor.alpha > 0f) {
            drawCircle(
                color = resolvedContainerColor,
                radius = containerRadius,
                center = Offset(cx, cy),
            )
        }

        if (progress != null) {
            val clamped = progress().coerceIn(0f, 1f)
            val ringStroke = (minDim * 0.11f).coerceIn(2f, 5f)
            val arcRadius = containerRadius * 0.72f
            drawCircle(
                color = resolvedIndicatorColor.copy(alpha = 0.2f),
                radius = arcRadius,
                center = Offset(cx, cy),
                style = Stroke(width = ringStroke),
            )
            drawArc(
                color = resolvedIndicatorColor,
                startAngle = -90f,
                sweepAngle = 360f * clamped,
                useCenter = false,
                topLeft = Offset(cx - arcRadius, cy - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = ringStroke, cap = StrokeCap.Round),
            )
            // Subtle inner morphing core reacting to progress
            val coreHarmonics = MorphHarmonics(
                a2 = 0f,
                a3 = 0f,
                a4 = 0.18f * (1f - clamped * 0.65f),
                a5 = 0.12f * clamped,
                a7 = 0f,
            )
            buildMorphPath(
                path = shapePath,
                cx = cx,
                cy = cy,
                baseRadius = containerRadius * 0.34f,
                rotationRad = clamped * PI.toFloat(),
                harmonics = coreHarmonics,
            )
            drawPath(path = shapePath, color = resolvedIndicatorColor)
        } else {
            val idx0 = morphPhase.toInt() % ExpressiveMorphShapes.size
            val idx1 = (idx0 + 1) % ExpressiveMorphShapes.size
            val rawT = morphPhase - morphPhase.toInt()
            // Smooth emphasized ease-in-out curve for crisp morph transitions
            val t = easeInOutCubic(rawT)
            val s0 = ExpressiveMorphShapes[idx0]
            val s1 = ExpressiveMorphShapes[idx1]
            val interpolated = MorphHarmonics(
                a2 = lerp(s0.a2, s1.a2, t),
                a3 = lerp(s0.a3, s1.a3, t),
                a4 = lerp(s0.a4, s1.a4, t),
                a5 = lerp(s0.a5, s1.a5, t),
                a7 = lerp(s0.a7, s1.a7, t),
            )
            // Extra burst of rotation during each morph beat (authentic M3 Expressive feel)
            val extraSpin = (idx0 + t) * (PI.toFloat() * 0.35f)
            buildMorphPath(
                path = shapePath,
                cx = cx,
                cy = cy,
                baseRadius = containerRadius * 0.50f,
                rotationRad = rotationRad + extraSpin,
                harmonics = interpolated,
            )
            drawPath(path = shapePath, color = resolvedIndicatorColor)
        }
    }
}

private fun buildMorphPath(
    path: Path,
    cx: Float,
    cy: Float,
    baseRadius: Float,
    rotationRad: Float,
    harmonics: MorphHarmonics,
) {
    val samples = 64
    val step = (2.0 * PI / samples).toFloat()
    path.reset()
    for (i in 0 until samples) {
        val theta = i * step
        val rMod = 1f +
            harmonics.a2 * cos(2f * theta) +
            harmonics.a3 * cos(3f * theta) +
            harmonics.a4 * cos(4f * theta) +
            harmonics.a5 * cos(5f * theta) +
            harmonics.a7 * cos(7f * theta)
        val r = baseRadius * rMod
        val angle = theta + rotationRad
        val x = cx + r * cos(angle)
        val y = cy + r * sin(angle)
        if (i == 0) {
            path.moveTo(x, y)
        } else {
            path.lineTo(x, y)
        }
    }
    path.close()
}

private fun easeInOutCubic(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return if (x < 0.5f) {
        4f * x * x * x
    } else {
        val f = -2f * x + 2f
        1f - (f * f * f) / 2f
    }
}

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
