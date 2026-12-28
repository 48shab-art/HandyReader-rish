package com.wxn.reader.presentation.sharedComponents

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wxn.reader.R
import com.wxn.reader.data.model.AppPreferences
import com.wxn.reader.domain.model.Shelf

@Composable
fun Shelves(
    @Suppress("UNUSED_PARAMETER") appPreferences: AppPreferences,
    shelves: List<Shelf>,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onShowAddShelfDialog: () -> Unit,
) {
    val listState = rememberLazyListState()
    val isLightTheme = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (isLightTheme) 0.50f else 0.30f
    )

    LaunchedEffect(selectedTab, shelves.size) {
        val targetIndex = selectedTab.coerceIn(0, shelves.size)
        listState.animateScrollToItem(targetIndex)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LazyRow(
            state = listState,
            modifier = Modifier.weight(1f, fill = false),
            contentPadding = PaddingValues(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item(key = "all_books") {
                ShelfPillChip(
                    label = stringResource(R.string.all_books),
                    isSelected = selectedTab == 0,
                    borderColor = borderColor,
                    onClick = { onTabSelected(0) },
                )
            }
            itemsIndexed(
                items = shelves,
                key = { _, shelf -> shelf.id },
            ) { index, shelf ->
                val tabIndex = index + 1
                ShelfPillChip(
                    label = shelf.name,
                    isSelected = selectedTab == tabIndex,
                    borderColor = borderColor,
                    onClick = { onTabSelected(tabIndex) },
                )
            }
        }

        Surface(
            onClick = onShowAddShelfDialog,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            tonalElevation = 2.dp,
            shadowElevation = 3.dp,
            border = BorderStroke(1.dp, borderColor),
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

@Composable
private fun ShelfPillChip(
    label: String,
    isSelected: Boolean,
    borderColor: androidx.compose.ui.graphics.Color,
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
        tonalElevation = if (isSelected) 3.dp else 1.dp,
        shadowElevation = if (isSelected) 4.dp else 2.dp,
        border = if (isSelected) null else BorderStroke(1.dp, borderColor),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}
