package com.wxn.reader.ui.theme

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive scalloped wavy ring loader backed by native Material 3 1.5.0
 * [CircularWavyProgressIndicator] for both indeterminate and determinate states.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = Color.Unspecified,
    strokeWidth: Dp = 3.dp,
    trackColor: Color = Color.Unspecified,
    progress: (() -> Float)? = null,
) {
    val density = LocalDensity.current
    val strokePx = with(density) { strokeWidth.toPx() }
    val ringStroke = remember(strokePx) {
        Stroke(width = strokePx, cap = StrokeCap.Round)
    }
    val resolvedTrackColor = if (trackColor != Color.Unspecified) {
        trackColor
    } else {
        color.copy(alpha = 0.30f)
    }

    if (progress != null) {
        CircularWavyProgressIndicator(
            progress = { progress().coerceIn(0f, 1f) },
            modifier = modifier.size(40.dp),
            color = color,
            trackColor = resolvedTrackColor,
            stroke = ringStroke,
            trackStroke = ringStroke,
        )
    } else {
        CircularWavyProgressIndicator(
            modifier = modifier.size(40.dp),
            color = color,
            trackColor = resolvedTrackColor,
            stroke = ringStroke,
            trackStroke = ringStroke,
        )
    }
}
