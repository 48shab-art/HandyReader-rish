package com.wxn.reader.ui.theme

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive loading indicator backed by native Material 3 1.5.0
 * [ContainedLoadingIndicator] / [LoadingIndicator].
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

    if (progress != null) {
        val resolvedTrackColor = if (trackColor != Color.Unspecified) {
            trackColor
        } else {
            resolvedIndicatorColor.copy(alpha = 0.2f)
        }
        CircularProgressIndicator(
            progress = { progress().coerceIn(0f, 1f) },
            modifier = modifier.size(40.dp),
            color = resolvedIndicatorColor,
            strokeWidth = strokeWidth,
            trackColor = resolvedTrackColor,
        )
    } else if (resolvedContainerColor.alpha <= 0f) {
        LoadingIndicator(
            modifier = modifier.size(40.dp),
            color = resolvedIndicatorColor,
        )
    } else {
        ContainedLoadingIndicator(
            modifier = modifier.size(40.dp),
            containerColor = resolvedContainerColor,
            indicatorColor = resolvedIndicatorColor,
        )
    }
}
