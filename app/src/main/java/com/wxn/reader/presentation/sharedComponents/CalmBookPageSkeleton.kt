package com.wxn.reader.presentation.sharedComponents

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Calm, theme-matched book-page skeleton shown ONLY when a genuine slow cold book
 * is still loading past 420ms. Zero spinners, zero popup boxes, zero flashy shimmer.
 */
@Composable
fun CalmBookPageSkeleton(
    backgroundColor: Color,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    val barColor = contentColor.copy(alpha = 0.08f)
    val barShape = RoundedCornerShape(4.dp)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
            .statusBarsPadding()
            .padding(horizontal = 28.dp, vertical = 32.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Subtle chapter/heading bar
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.56f)
                    .height(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(barColor),
            )
            Spacer(modifier = Modifier.height(10.dp))

            val paragraphPattern = listOf(
                0.96f, 0.92f, 0.98f, 0.89f, 0.64f,
                0f,
                0.95f, 0.99f, 0.91f, 0.94f, 0.87f, 0.52f,
                0f,
                0.97f, 0.90f, 0.93f, 0.78f,
                0f,
                0.94f, 0.98f, 0.86f, 0.44f,
            )
            paragraphPattern.forEach { widthFraction ->
                if (widthFraction <= 0f) {
                    Spacer(modifier = Modifier.height(8.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(widthFraction)
                            .height(12.dp)
                            .clip(barShape)
                            .background(barColor),
                    )
                }
            }
        }
    }
}
