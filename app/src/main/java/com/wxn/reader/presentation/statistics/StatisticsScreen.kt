package com.wxn.reader.presentation.statistics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.wxn.reader.R
import com.wxn.reader.data.model.AppPreferences
import com.wxn.reader.domain.model.Statistics
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.Screens
import com.wxn.reader.presentation.sharedComponents.ExpressiveSubPageScaffold
import com.wxn.reader.presentation.statistics.components.ReadingGraph
import com.wxn.reader.presentation.statistics.components.ReadingHeatmap
import com.wxn.reader.presentation.statistics.components.StatColumn
import com.wxn.reader.presentation.statistics.components.parseReadingTime
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.LocalAmoledBlack
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel = hiltViewModel()
) {
    val statistics by viewModel.statistics.collectAsStateWithLifecycle()
    val appPreferences by viewModel.appPreferences.collectAsStateWithLifecycle()

    when (appPreferences) {
        null -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                ExpressiveLoadingIndicator()
            }
        }

        is AppPreferences -> {
            StatisticsContent(appPreferences!!, statistics, viewModel.heatmapWindowStart)
        }
    }
}

private fun statSegmentedShape(index: Int, count: Int): RoundedCornerShape = when {
    count <= 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(4.dp)
}

private fun formatCompactDuration(timeInMillis: Long): String {
    val (hours, minutes, _) = parseReadingTime(timeInMillis)
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        else -> "${minutes}m"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsContent(
    appPreferences: AppPreferences,
    statistics: Statistics,
    windowStartMillis: Long,
) {
    val navController: NavHostController = LocalNavController.current
    val scope = rememberCoroutineScope()
    val resources = LocalContext.current.resources
    val scrollState = rememberScrollState()
    val isScrolled by remember { derivedStateOf { scrollState.value > 8 } }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isAmoled = LocalAmoledBlack.current
    val cardColor = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerLow

    val cleanedAuthors = remember(statistics.favoriteAuthors) {
        statistics.favoriteAuthors
            .map { author -> author.name.trim().replace(Regex("\\s+"), " ") to author.books.size }
            .filter { it.first.isNotBlank() }
            .groupBy { it.first.lowercase(Locale.getDefault()) }
            .values
            .map { entries ->
                val displayName = entries.maxByOrNull { it.second }?.first.orEmpty()
                displayName to entries.sumOf { it.second }
            }
            .sortedByDescending { it.second }
            .take(5)
    }

    val totalAnnotations = statistics.totalNotes + statistics.totalHighlights + statistics.totalUnderlines
    val longestStreakText = resources.getQuantityString(
        R.plurals.days_count,
        statistics.longestReadingStreak,
        statistics.longestReadingStreak,
    )
    val currentStreakText = resources.getQuantityString(
        R.plurals.days_count,
        statistics.currentReadingStreak,
        statistics.currentReadingStreak,
    )

    Box(modifier = Modifier.fillMaxSize()) {
        ExpressiveSubPageScaffold(
            title = stringResource(R.string.statistics),
            onBack = {
                scope.launch {
                    navController.popBackStack()
                }
            },
            isScrolled = isScrolled,
        ) { topContentPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (appPreferences.isPremium) Modifier.verticalScroll(scrollState) else Modifier
                    )
                    .padding(
                        start = 16.dp,
                        top = topContentPadding + 8.dp,
                        end = 16.dp,
                        bottom = navBottom + 32.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 2×2 Compact Bento KPI Tiles
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BentoKpiTile(
                            label = "${stringResource(R.string.stat_total)} ${stringResource(R.string.books)}",
                            value = statistics.totalBooks.toString(),
                            icon = Icons.Outlined.LibraryBooks,
                            cardColor = cardColor,
                            modifier = Modifier.weight(1f),
                        )
                        BentoKpiTile(
                            label = stringResource(R.string.finished),
                            value = statistics.booksRead.toString(),
                            icon = Icons.Outlined.CheckCircleOutline,
                            cardColor = cardColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        BentoKpiTile(
                            label = stringResource(R.string.total_reading_time),
                            value = formatCompactDuration(statistics.totalReadingTime),
                            icon = Icons.Outlined.Schedule,
                            cardColor = cardColor,
                            modifier = Modifier.weight(1f),
                        )
                        BentoKpiTile(
                            label = stringResource(R.string.longest_streak),
                            value = longestStreakText,
                            icon = Icons.Outlined.LocalFireDepartment,
                            cardColor = cardColor,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Reading Graph + Time Breakdown Segmented Stack
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(text = stringResource(R.string.reading_times))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            shape = statSegmentedShape(0, 2),
                            color = cardColor,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.reading_graph),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                ReadingGraph(readingActivities = statistics.readingActivities)
                            }
                        }
                        Surface(
                            shape = statSegmentedShape(1, 2),
                            color = cardColor,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatColumn(
                                    title = stringResource(R.string.stat_total),
                                    value = formatCompactDuration(statistics.totalReadingTime),
                                    modifier = Modifier.weight(1f),
                                )
                                StatColumn(
                                    title = stringResource(R.string.average_reading_time_per_book),
                                    value = formatCompactDuration(statistics.averageReadingTimePerBook),
                                    modifier = Modifier.weight(1f),
                                )
                                StatColumn(
                                    title = stringResource(R.string.daily_reading_time),
                                    value = formatCompactDuration(statistics.averageDailyReadingTime),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Reading Habits Heatmap (preserving ReadingHeatMap.kt theme colors untouched)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(text = stringResource(R.string.reading_habits))
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = cardColor,
                        shadowElevation = 0.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TonalMetricPill(
                                    label = stringResource(R.string.current_streak),
                                    value = currentStreakText,
                                    modifier = Modifier.weight(1f),
                                )
                                TonalMetricPill(
                                    label = stringResource(R.string.longest_streak),
                                    value = longestStreakText,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            ReadingHeatmap(
                                readingActivities = statistics.readingActivities,
                                windowStartMillis = windowStartMillis,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // Library & Progress Segmented Stack
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(text = stringResource(R.string.books))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            shape = statSegmentedShape(0, 2),
                            color = cardColor,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatColumn(
                                    title = stringResource(R.string.stat_read),
                                    value = statistics.booksRead.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                                StatColumn(
                                    title = stringResource(R.string.in_progress),
                                    value = statistics.booksInProgress.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                                StatColumn(
                                    title = stringResource(R.string.to_read),
                                    value = statistics.booksToRead.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Surface(
                            shape = statSegmentedShape(1, 2),
                            color = cardColor,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatColumn(
                                    title = stringResource(R.string.this_year),
                                    value = statistics.booksReadThisYear.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                                StatColumn(
                                    title = stringResource(R.string.this_month),
                                    value = statistics.booksReadThisMonth.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Ratings & Annotations Segmented Stack
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(text = "${stringResource(R.string.ratings)} & ${stringResource(R.string.annotations)}")
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            shape = statSegmentedShape(0, 2),
                            color = cardColor,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.StarOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                StatColumn(
                                    title = stringResource(R.string.rated_books),
                                    value = statistics.ratedBooks.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                                StatColumn(
                                    title = stringResource(R.string.average_rating),
                                    value = String.format(
                                        Locale.getDefault(),
                                        "%.1f",
                                        statistics.averageRating,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Surface(
                            shape = statSegmentedShape(1, 2),
                            color = cardColor,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 16.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatColumn(
                                    title = stringResource(R.string.stat_total),
                                    value = totalAnnotations.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                                StatColumn(
                                    title = stringResource(R.string.notes),
                                    value = statistics.totalNotes.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                                StatColumn(
                                    title = stringResource(R.string.highlights),
                                    value = statistics.totalHighlights.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                                StatColumn(
                                    title = stringResource(R.string.underlines),
                                    value = statistics.totalUnderlines.toString(),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Favorite Authors Segmented Stack (deduplicated & trimmed)
                if (cleanedAuthors.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionLabel(text = stringResource(R.string.favorite_authors))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            cleanedAuthors.forEachIndexed { index, (authorName, bookCount) ->
                                Surface(
                                    shape = statSegmentedShape(index, cleanedAuthors.size),
                                    color = cardColor,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            shadowElevation = 0.dp,
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = (index + 1).toString(),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                        Text(
                                            text = authorName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            shadowElevation = 0.dp,
                                        ) {
                                            Text(
                                                text = "$bookCount ${stringResource(R.string.books)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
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

        if (!appPreferences.isPremium) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 1f)
                            )
                        )
                    )
                    .zIndex(10f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.unlock_premium),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            navController.navigate(Screens.PremiumScreen.route)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(text = stringResource(R.string.unlock_premium))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp),
    )
}

@Composable
private fun BentoKpiTile(
    label: String,
    value: String,
    icon: ImageVector,
    cardColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cardColor,
        shadowElevation = 0.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                shadowElevation = 0.dp,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TonalMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 0.dp,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}