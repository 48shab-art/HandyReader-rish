package com.wxn.reader.presentation.home.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wxn.reader.R
import com.wxn.reader.data.dto.FileType
import com.wxn.reader.data.dto.ReadingStatus
import com.wxn.reader.data.model.AppPreferences
import com.wxn.reader.data.model.Layout
import com.wxn.reader.data.model.SortOption
import com.wxn.reader.data.model.SortOrder
import com.wxn.reader.presentation.bookReader.components.modals.SettingsSwitch
import com.wxn.reader.presentation.home.HomeViewModel
import com.wxn.reader.presentation.sharedComponents.FloatingMenuCard
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.ui.theme.Slider
import java.util.Locale
import kotlin.math.roundToInt

enum class LibraryOptionsTab {
    SORT,
    FILTER,
    LAYOUT,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryOptionsModal(
    visible: Boolean,
    openRequestId: Int,
    appPreferences: AppPreferences,
    viewModel: HomeViewModel,
    initialTab: LibraryOptionsTab = LibraryOptionsTab.SORT,
    bottomClearance: Dp = 104.dp,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableStateOf(initialTab) }

    LaunchedEffect(visible, openRequestId) {
        if (visible) {
            selectedTab = initialTab
        }
    }

    FloatingMenuCard(
        visible = visible,
        onDismiss = onDismiss,
        bottomClearance = bottomClearance,
        topClearance = 16.dp,
        compactHeightFraction = 0.40f,
        maxHeightFraction = 0.68f,
        showScrim = false,
        header = {
            val tabEntries = listOf(
                LibraryOptionsTab.SORT to stringResource(R.string.sort),
                LibraryOptionsTab.FILTER to stringResource(R.string.filter),
                LibraryOptionsTab.LAYOUT to stringResource(R.string.layout_tab),
            )
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                tabEntries.forEachIndexed { index, (tab, label) ->
                    SegmentedButton(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = tabEntries.size,
                        ),
                    ) {
                        Text(
                            text = label,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        },
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(tween(M3Motion.Duration.SHORT)) togetherWith
                        fadeOut(tween(M3Motion.Duration.SHORT))
                },
                label = "libraryOptionsTabContent",
            ) { tab ->
                when (tab) {
                    LibraryOptionsTab.SORT -> UnifiedSortContent(appPreferences, viewModel)
                    LibraryOptionsTab.FILTER -> UnifiedFilterContent(appPreferences, viewModel)
                    LibraryOptionsTab.LAYOUT -> UnifiedLayoutContent(appPreferences, viewModel)
                }
            }
        }
    }
}

@Composable
private fun UnifiedSortContent(
    appPreferences: AppPreferences,
    viewModel: HomeViewModel,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val sortOrders = listOf(
            SortOrder.ASCENDING to Icons.Rounded.ArrowUpward,
            SortOrder.DESCENDING to Icons.Rounded.ArrowDownward,
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            sortOrders.forEachIndexed { index, (sortOrder, icon) ->
                val label = sortOrder.name
                    .lowercase(Locale.getDefault())
                    .replaceFirstChar { it.uppercase(Locale.getDefault()) }
                SegmentedButton(
                    selected = appPreferences.sortOrder == sortOrder,
                    onClick = {
                        val newPrefs = appPreferences.copy(sortOrder = sortOrder)
                        viewModel.updateAppPreferences(newPrefs)
                        viewModel.sortBooks(appPreferences.sortBy, sortOrder, newPrefs)
                    },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = sortOrders.size,
                    ),
                    icon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                ) {
                    Text(text = label, maxLines = 1, softWrap = false)
                }
            }
        }

        val sortOptions = listOf(
            SortOption.LAST_ADDED to stringResource(R.string.last_added),
            SortOption.LAST_OPENED to stringResource(R.string.last_opened),
            SortOption.TITLE to stringResource(R.string.title),
            SortOption.AUTHOR to stringResource(R.string.author),
            SortOption.RATING to stringResource(R.string.rating),
            SortOption.PROGRESSION to stringResource(R.string.progression),
        )

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                sortOptions.forEachIndexed { index, (option, label) ->
                    val isSelected = appPreferences.sortBy == option
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val newPrefs = appPreferences.copy(sortBy = option)
                                viewModel.updateAppPreferences(newPrefs)
                                viewModel.sortBooks(option, appPreferences.sortOrder, newPrefs)
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (index < sortOptions.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnifiedFilterContent(
    appPreferences: AppPreferences,
    viewModel: HomeViewModel,
) {
    val hasActiveFilters = appPreferences.readingStatus.isNotEmpty() || appPreferences.fileTypes.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (hasActiveFilters) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                TextButton(
                    onClick = {
                        viewModel.updateAppPreferences(
                            appPreferences.copy(
                                readingStatus = emptySet(),
                                fileTypes = emptySet(),
                            )
                        )
                    },
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.reset),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.reading_status),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    ReadingStatus.NOT_STARTED to stringResource(R.string.not_started),
                    ReadingStatus.IN_PROGRESS to stringResource(R.string.in_progress),
                    ReadingStatus.FINISHED to stringResource(R.string.finished),
                ).forEach { (readingStatus, label) ->
                    val isSelected = readingStatus in appPreferences.readingStatus
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.filterBooks(readingStatus) },
                        label = { Text(text = label) },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.file_type),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    FileType.EPUB to "EPUB",
                    FileType.PDF to "PDF",
                    FileType.AUDIOBOOK to stringResource(R.string.audio_books),
                ).forEach { (fileType, label) ->
                    val isSelected = fileType in appPreferences.fileTypes
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.filterBooks(fileType) },
                        label = { Text(text = label) },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun UnifiedLayoutContent(
    appPreferences: AppPreferences,
    viewModel: HomeViewModel,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.layout, appPreferences.homeLayout),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = { viewModel.resetLayoutPreferences() },
                colors = ButtonDefaults.textButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.reset),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }

        val layouts = listOf(
            Layout.Grid to stringResource(R.string.grid_layout),
            Layout.List to stringResource(R.string.list_layout),
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            layouts.forEachIndexed { index, (layout, label) ->
                val isSelected = appPreferences.homeLayout == layout ||
                    (appPreferences.homeLayout == Layout.CoverOnly && layout == Layout.Grid)
                SegmentedButton(
                    selected = isSelected,
                    onClick = {
                        viewModel.updateAppPreferences(appPreferences.copy(homeLayout = layout))
                    },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = layouts.size,
                    ),
                    icon = {
                        Icon(
                            imageVector = if (layout == Layout.Grid) {
                                Icons.Rounded.GridView
                            } else {
                                Icons.Outlined.ViewAgenda
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                ) {
                    Text(text = label, maxLines = 1, softWrap = false)
                }
            }
        }

        AnimatedVisibility(
            visible = appPreferences.homeLayout == Layout.Grid || appPreferences.homeLayout == Layout.CoverOnly,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.grid_count, appPreferences.gridCount),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Slider(
                        value = appPreferences.gridCount.toFloat(),
                        onValueChange = { newValue ->
                            val updatedValue = newValue.roundToInt().coerceIn(2, 5)
                            viewModel.updateAppPreferences(
                                appPreferences.copy(gridCount = updatedValue)
                            )
                        },
                        valueRange = 2f..5f,
                        steps = 2,
                        thumbSize = 22.dp,
                        trackHeight = 8.dp,
                    )
                    SettingsSwitch(
                        title = stringResource(R.string.cover_only),
                        checked = appPreferences.homeLayout == Layout.CoverOnly,
                        onCheckedChange = { newValue ->
                            viewModel.updateAppPreferences(
                                appPreferences.copy(
                                    homeLayout = if (newValue) Layout.CoverOnly else Layout.Grid
                                )
                            )
                        },
                    )
                }
            }
        }

        AnimatedVisibility(visible = appPreferences.homeLayout == Layout.List) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    SettingsSwitch(
                        title = stringResource(R.string.show_reading_status),
                        checked = appPreferences.showReadingStatus,
                        onCheckedChange = {
                            viewModel.updateAppPreferences(
                                appPreferences.copy(showReadingStatus = it)
                            )
                        },
                    )
                    SettingsSwitch(
                        title = stringResource(R.string.show_reading_dates),
                        checked = appPreferences.showReadingDates,
                        onCheckedChange = {
                            viewModel.updateAppPreferences(
                                appPreferences.copy(showReadingDates = it)
                            )
                        },
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                SettingsSwitch(
                    title = stringResource(R.string.show_ratings),
                    checked = appPreferences.showRating,
                    onCheckedChange = {
                        viewModel.updateAppPreferences(appPreferences.copy(showRating = it))
                    },
                )
                SettingsSwitch(
                    title = stringResource(R.string.show_file_label),
                    checked = appPreferences.showFileTypeLabel,
                    onCheckedChange = {
                        viewModel.updateAppPreferences(appPreferences.copy(showFileTypeLabel = it))
                    },
                )
                SettingsSwitch(
                    title = stringResource(R.string.show_entries),
                    checked = appPreferences.showEntries,
                    onCheckedChange = {
                        viewModel.updateAppPreferences(appPreferences.copy(showEntries = it))
                    },
                )
            }
        }
    }
}
