package com.wxn.reader.presentation.sharedComponents

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wxn.reader.R
import com.wxn.reader.data.model.AppPreferences
import com.wxn.reader.domain.model.Shelf
import com.wxn.reader.presentation.home.LibraryFilterState
import com.wxn.reader.presentation.home.SmartAutoShelf

@Composable
fun Shelves(
    @Suppress("UNUSED_PARAMETER") appPreferences: AppPreferences,
    shelves: List<Shelf>,
    selectedTab: Int,
    autoShelves: List<SmartAutoShelf> = emptyList(),
    selectedAutoShelfId: String? = null,
    filterState: LibraryFilterState = LibraryFilterState(),
    onAllSelected: () -> Unit = {},
    onTabSelected: (Int) -> Unit,
    onAutoShelfSelected: (SmartAutoShelf) -> Unit = {},
    onDismissAutoShelf: (SmartAutoShelf) -> Unit = {},
    onSaveAutoShelfAsShelf: (SmartAutoShelf) -> Unit = {},
    onRemoveFormatFilter: (String) -> Unit = {},
    onRemoveOriginFilter: (String) -> Unit = {},
    onRemoveOfflineAudioFilter: () -> Unit = {},
    onShowAddShelfDialog: () -> Unit,
) {
    val hasActiveFilters = !filterState.isEmpty
    val hasAnyOtherChip = shelves.isNotEmpty() || autoShelves.isNotEmpty() || hasActiveFilters
    // Hide the empty chip row cleanly for new users with zero shelves, zero auto-chips & no filters
    if (!hasAnyOtherChip) return

    val listState = rememberLazyListState()

    LaunchedEffect(selectedTab, shelves.size) {
        if (selectedTab > 0) {
            val offset = filterState.activeCount + 1
            val targetIndex = (offset + selectedTab - 1).coerceIn(0, offset + shelves.size)
            listState.animateScrollToItem(targetIndex)
        }
    }

    LazyRow(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 6.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Active filter removable tonal pills at the front of the row
        items(filterState.formats.toList(), key = { "filter_fmt_$it" }) { fmt ->
            RemovableFilterPill(
                label = fmt,
                onRemove = { onRemoveFormatFilter(fmt) },
            )
        }
        items(filterState.origins.toList(), key = { "filter_origin_$it" }) { origin ->
            RemovableFilterPill(
                label = origin,
                onRemove = { onRemoveOriginFilter(origin) },
            )
        }
        if (filterState.offlineAudioOnly) {
            item(key = "filter_offline_audio") {
                RemovableFilterPill(
                    label = "Offline Audio",
                    onRemove = onRemoveOfflineAudioFilter,
                )
            }
        }

        // Show "All" ONLY when at least one other chip is visible
        item(key = "shelf_all") {
            ShelfPillChip(
                label = "All",
                isSelected = selectedTab == 0 && selectedAutoShelfId == null,
                onClick = onAllSelected,
            )
        }

        // User custom shelves first
        itemsIndexed(
            items = shelves,
            key = { _, shelf -> "user_shelf_${shelf.id}" },
        ) { index, shelf ->
            val tabIndex = index + 1
            ShelfPillChip(
                label = shelf.name,
                isSelected = selectedTab == tabIndex && selectedAutoShelfId == null,
                onClick = { onTabSelected(tabIndex) },
            )
        }

        // At most 2 Smart Auto-Chips (✦) with long-press Dismiss / Save as Shelf menu
        items(
            items = autoShelves.take(2),
            key = { it.id },
        ) { autoShelf ->
            SmartAutoShelfChip(
                shelf = autoShelf,
                isSelected = selectedAutoShelfId == autoShelf.id,
                onClick = { onAutoShelfSelected(autoShelf) },
                onDismiss = { onDismissAutoShelf(autoShelf) },
                onSaveAsShelf = { onSaveAutoShelfAsShelf(autoShelf) },
            )
        }

        // Lightweight "+ Shelf" pill at the end of the row
        item(key = "add_shelf_button") {
            Surface(
                onClick = onShowAddShelfDialog,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.heightIn(min = 36.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.lib_add_shelf_pill),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun ShelfPillChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (isSelected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.heightIn(min = 36.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SmartAutoShelfChip(
    shelf: SmartAutoShelf,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    onSaveAsShelf: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    Box {
        Surface(
            shape = CircleShape,
            color = if (isSelected) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (isSelected) {
                MaterialTheme.colorScheme.onTertiaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .heightIn(min = 36.dp)
                .clip(CircleShape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { showMenu = true },
                ),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = shelf.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            shape = RoundedCornerShape(16.dp),
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.lib_smart_save_shelf)) },
                onClick = {
                    showMenu = false
                    onSaveAsShelf()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.lib_smart_dismiss)) },
                onClick = {
                    showMenu = false
                    onDismiss()
                },
            )
        }
    }
}

@Composable
private fun RemovableFilterPill(
    label: String,
    onRemove: () -> Unit,
) {
    Surface(
        onClick = onRemove,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.heightIn(min = 36.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove $label filter",
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
