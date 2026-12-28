package com.wxn.reader.presentation.home.overview.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wxn.reader.R
import com.wxn.reader.domain.model.ReadingActive
import com.wxn.reader.presentation.statistics.components.ReadingHeatmap
import com.wxn.reader.ui.theme.LocalAmoledBlack
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun HeatmapCard(
    readingActivities: List<ReadingActive>,
    windowStartMillis: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showInfoDialog by remember { mutableStateOf(false) }
    val isAmoled = LocalAmoledBlack.current

    val summaryText = remember(readingActivities) {
        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now(zoneId)
        val minutesByDay = HashMap<LocalDate, Long>()
        for (activity in readingActivities) {
            val day = Instant.ofEpochMilli(activity.date).atZone(zoneId).toLocalDate()
            val mins = (activity.readingTime / 60_000L).coerceAtLeast(0L)
            if (mins > 0L) {
                minutesByDay[day] = (minutesByDay[day] ?: 0L) + mins
            }
        }
        val todayMinutes = minutesByDay[today] ?: 0L
        var streakDays = 0
        var cursor = if (todayMinutes > 0L) today else today.minusDays(1)
        while ((minutesByDay[cursor] ?: 0L) > 0L) {
            streakDays++
            cursor = cursor.minusDays(1)
        }
        if (streakDays > 1) {
            "${streakDays}d streak · ${todayMinutes}m today"
        } else {
            "${todayMinutes}m today"
        }
    }

    Card(
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = null,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.reading_habits),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = { showInfoDialog = true },
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = stringResource(R.string.reading_habits_info_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            ReadingHeatmap(
                readingActivities = readingActivities,
                windowStartMillis = windowStartMillis,
            )
        }
    }

    if (showInfoDialog) {
        HeatmapInfoDialog(onDismissRequest = { showInfoDialog = false })
    }
}
