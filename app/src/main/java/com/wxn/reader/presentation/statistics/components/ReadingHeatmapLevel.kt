package com.wxn.reader.presentation.statistics.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.Color

/**
 * Reading depth levels rendered by the heatmap.
 *
 * Acts as the single source of truth for both the heatmap cell colors
 * ([getColorForReadingTime]) and the legend swatches in [HeatmapInfoDialog],
 * so the two can never drift out of sync. Thresholds mirror the original
 * `when` branches in [ReadingHeatmap].
 */
@Stable
enum class ReadingHeatmapLevel(
    /** Lower bound (inclusive), in minutes. */
    val minMinutes: Long,
    /** Upper bound (exclusive), in minutes. `null` means open-ended (>= minMinutes). */
    val maxMinutesExclusive: Long?,
    /** Alpha applied to the base color. */
    val alpha: Float,
) {
    NONE(0, 1, 0.85f),
    LIGHT(1, 15, 0.28f),
    MODERATE(15, 30, 0.52f),
    ACTIVE(30, 60, 0.76f),
    INTENSE(60, 120, 0.90f),
    DEEP(120, null, 1.0f);

    companion object {
        /** Returns the level for the given reading time. Behaviour mirrors the original `when`. */
        fun forReadingTime(readingTimeMinutes: Long): ReadingHeatmapLevel = when {
            readingTimeMinutes <= 0L -> NONE
            readingTimeMinutes < 15 -> LIGHT
            readingTimeMinutes < 30 -> MODERATE
            readingTimeMinutes < 60 -> ACTIVE
            readingTimeMinutes < 120 -> INTENSE
            else -> DEEP
        }
    }
}

/**
 * Resolves the level color against the current theme. Kept `@Composable` so that
 * both heatmap cells and legend swatches track the same theme color source,
 * staying consistent across dynamic, preset, light, dark, and AMOLED themes.
 */
@Composable
fun ReadingHeatmapLevel.color(): Color {
    val isAmoled = com.wxn.reader.ui.theme.LocalAmoledBlack.current
    return if (this == ReadingHeatmapLevel.NONE) {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(
            alpha = if (isAmoled) 0.55f else 0.85f
        )
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = alpha)
    }
}
