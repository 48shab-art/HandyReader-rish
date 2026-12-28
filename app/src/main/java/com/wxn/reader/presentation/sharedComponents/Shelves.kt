package com.wxn.reader.presentation.sharedComponents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wxn.reader.R
import com.wxn.reader.data.model.AppPreferences
import com.wxn.reader.domain.model.Shelf

enum class LibraryQuickFilter(val label: String) {
    ALL("All"),
    EPUB("EPUB"),
    PDF("PDF"),
    MD("MD"),
    DOWNLOADED("Downloaded"),
}

@Composable
fun Shelves(
    @Suppress("UNUSED_PARAMETER") appPreferences: AppPreferences,
    shelves: List<Shelf>,
    selectedTab: Int,
    activeQuickFilter: LibraryQuickFilter = LibraryQuickFilter.ALL,
    onQuickFilterSelected: (LibraryQuickFilter) -> Unit = {},
    onTabSelected: (Int) -> Unit,
    onShowAddShelfDialog: () -> Unit,
) {
    val listState = rememberLazyListState()
    val quickFilterCount = LibraryQuickFilter.entries.size

    LaunchedEffect(selectedTab, shelves.size) {
        if (selectedTab > 0) {
            val targetIndex = (quickFilterCount + selectedTab - 1).coerceIn(0, quickFilterCount + shelves.size)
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
        LibraryQuickFilter.entries.forEach { filter ->
            item(key = "quick_filter_${filter.name}") {
                val isSelected = selectedTab == 0 && activeQuickFilter == filter
                ShelfPillChip(
                    label = filter.label,
                    isSelected = isSelected,
                    onClick = { onQuickFilterSelected(filter) },
                )
            }
        }

        itemsIndexed(
            items = shelves,
            key = { _, shelf -> shelf.id },
        ) { index, shelf ->
            val tabIndex = index + 1
            ShelfPillChip(
                label = shelf.name,
                isSelected = selectedTab == tabIndex,
                onClick = { onTabSelected(tabIndex) },
            )
        }

        item(key = "add_shelf_button") {
            Surface(
                onClick = onShowAddShelfDialog,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.size(36.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.add_shelf),
                        modifier = Modifier.size(18.dp),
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
