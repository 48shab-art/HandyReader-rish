package com.wxn.reader.presentation.statistics.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wxn.reader.R
import com.wxn.reader.domain.model.ReadingActive
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun ReadingGraph(
    readingActivities: List<ReadingActive>,
    modifier: Modifier = Modifier,
) {
    val dayFormat = remember { SimpleDateFormat("EEE", Locale.getDefault()) }
    val fullDateFormat = remember { SimpleDateFormat("EEE, d MMM", Locale.getDefault()) }

    var selectedDayIndex by remember { mutableIntStateOf(6) }

    val daysOfWeek = remember(readingActivities) {
        val startCalendar = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -6)
        }
        (0..6).map { dayOffset ->
            val dayCalendar = (startCalendar.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val readingTimeForDay = readingActivities
                .filter {
                    val activityCalendar = Calendar.getInstance().apply {
                        timeInMillis = it.date
                    }
                    activityCalendar.get(Calendar.YEAR) == dayCalendar.get(Calendar.YEAR) &&
                        activityCalendar.get(Calendar.DAY_OF_YEAR) == dayCalendar.get(Calendar.DAY_OF_YEAR) &&
                        it.readingTime >= 60_000L
                }
                .sumOf { it.readingTime }
            Pair(dayCalendar, readingTimeForDay)
        }
    }

    val safeSelectedIndex = selectedDayIndex.coerceIn(0, daysOfWeek.lastIndex)
    val maxReadingTime = daysOfWeek.maxOfOrNull { it.second } ?: 0L
    val selectedEntry = daysOfWeek[safeSelectedIndex]
    val trackHeight = 104.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = fullDateFormat.format(selectedEntry.first.time),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 0.dp,
            ) {
                Text(
                    text = formatReadingTimeShort(
                        selectedEntry.second,
                        stringResource(R.string.reading_time_short),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            daysOfWeek.forEachIndexed { index, (dayCalendar, readingTime) ->
                val rawFactor = if (maxReadingTime > 0L) {
                    (readingTime.toFloat() / maxReadingTime.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val targetHeight = when {
                    readingTime <= 0L -> 0.dp
                    else -> (rawFactor * trackHeight.value).dp.coerceAtLeast(14.dp)
                }
                val animatedFillHeight by animateDpAsState(
                    targetValue = targetHeight,
                    label = "readingGraphBarHeight",
                )
                val dayName = dayFormat.format(dayCalendar.time)
                val isSelected = index == safeSelectedIndex
                val interactionSource = remember { MutableInteractionSource() }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                        ) { selectedDayIndex = index },
                ) {
                    Box(
                        modifier = Modifier
                            .height(trackHeight)
                            .width(18.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (animatedFillHeight > 0.dp) {
                            Spacer(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(animatedFillHeight)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
                                        },
                                    ),
                            )
                        }
                    }
                    Text(
                        text = dayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}