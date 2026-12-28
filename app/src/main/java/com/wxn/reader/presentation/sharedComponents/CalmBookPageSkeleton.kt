package com.wxn.reader.presentation.sharedComponents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator

/**
 * Calm active-theme page surface shown when a genuinely huge cold book takes longer than 900ms.
 * Displays ONLY a quiet centered ExpressiveLoadingIndicator with zero grey placeholder bars.
 */
@Composable
fun CalmBookPageSkeleton(
    backgroundColor: Color,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor),
        contentAlignment = Alignment.Center,
    ) {
        ExpressiveLoadingIndicator(
            modifier = Modifier.size(36.dp),
            strokeWidth = 3.dp,
            color = contentColor.copy(alpha = 0.62f),
            trackColor = contentColor.copy(alpha = 0.14f),
        )
    }
}
