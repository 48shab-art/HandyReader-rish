package com.wxn.reader.presentation.home.components

import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.ImageSearch
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.wxn.reader.R
import com.wxn.reader.data.model.AppPreferences
import com.wxn.base.bean.Book
import com.wxn.reader.data.model.Layout
import com.wxn.reader.data.model.SortOption
import com.wxn.reader.data.model.SortOrder
import com.wxn.reader.domain.model.Shelf
import com.wxn.reader.presentation.home.HomeViewModel
import com.wxn.reader.presentation.sharedComponents.dialogs.DeleteShelfDialog
import com.wxn.reader.util.ImageUtils
import com.wxn.reader.util.PermissionHandler
import java.io.File

@Composable
fun TopHeaderScrollFade(
    fadeHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val bgColor = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(fadeHeight)
            .background(
                brush = Brush.verticalGradient(
                    0.00f to bgColor,
                    0.28f to bgColor.copy(alpha = 0.94f),
                    0.55f to bgColor.copy(alpha = 0.72f),
                    0.80f to bgColor.copy(alpha = 0.30f),
                    1.00f to Color.Transparent,
                )
            )
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeamlessSplitHeaderRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.statusBarsIgnoringVisibility
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .defaultMinSize(minHeight = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        content()
    }
}

@Composable
fun HeaderCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = null,
        modifier = modifier.size(42.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomTopAppBar(
    viewModel: HomeViewModel,
    selectedTab: Int,
    selectedBooks: List<Book>,
    selectionMode: Boolean,
    selectAll: () -> Unit,
    appPreferences: AppPreferences,
    onOpenLayoutOptions: () -> Unit,
    onOpenFilterOptions: () -> Unit,
    totalBooks: Int,
    currentShelfBookCount: Int,
    toggleSearchMode: () -> Unit,
    compactTitleAlpha: Float = 1f,
) {
    val shelves by viewModel.shelves.collectAsStateWithLifecycle()
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var shelfToRemove by remember { mutableStateOf<Shelf?>(null) }
    val selectedTabRow by viewModel.selectedTabRow.collectAsState()
    val effectiveTitleAlpha = if ((selectedTabRow == 1 && !selectionMode) || selectedTabRow == 2) compactTitleAlpha else 1f

    SeamlessSplitHeaderRow {
        // Left side: selection close + count OR screen title + optional count chip
        if (selectionMode && selectedTabRow == 1) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                HeaderCircleIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = stringResource(R.string.cd_exit_selection_mode),
                    onClick = { viewModel.clearBookSelection() },
                )
                Text(
                    text = stringResource(R.string.selected, selectedBooks.size.toString()),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        alpha = effectiveTitleAlpha
                        translationY = (1f - effectiveTitleAlpha) * 6.dp.toPx()
                    },
            ) {
                Text(
                    text = when (selectedTabRow) {
                        1 -> stringResource(R.string.library)
                        2 -> stringResource(R.string.mine)
                        else -> stringResource(R.string.app_name)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                AnimatedVisibility(visible = appPreferences.showEntries && selectedTabRow == 1) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ) {
                        Text(
                            text = when (selectedTab) {
                                0 -> "$totalBooks"
                                else -> "$currentShelfBookCount"
                            },
                            maxLines = 1,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
            }
        }

        // Right side: Library compact capsule pill (Search | Sort dropdown | Filter | Layout) / Select-All circle
        if (selectedTabRow == 1) {
            if (selectionMode) {
                HeaderCircleIconButton(
                    icon = Icons.Filled.SelectAll,
                    contentDescription = stringResource(R.string.cd_select_all),
                    onClick = selectAll,
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        CapsuleHeaderIconButton(
                            icon = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.cd_search_books),
                            onClick = toggleSearchMode,
                        )
                        Box(contentAlignment = Alignment.Center) {
                            CapsuleHeaderIconButton(
                                icon = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = stringResource(R.string.sort),
                                onClick = { sortMenuExpanded = true },
                            )
                            LibrarySortDropdownMenu(
                                expanded = sortMenuExpanded,
                                appPreferences = appPreferences,
                                onDismiss = { sortMenuExpanded = false },
                                onSelectOrder = { order ->
                                    val newPrefs = appPreferences.copy(sortOrder = order)
                                    viewModel.updateAppPreferences(newPrefs)
                                    viewModel.sortBooks(appPreferences.sortBy, order, newPrefs)
                                },
                                onSelectOption = { option ->
                                    val newPrefs = appPreferences.copy(sortBy = option)
                                    viewModel.updateAppPreferences(newPrefs)
                                    viewModel.sortBooks(option, appPreferences.sortOrder, newPrefs)
                                    sortMenuExpanded = false
                                },
                            )
                        }
                        val smartFilterState by viewModel.filterState.collectAsStateWithLifecycle()
                        val hasActiveFilters = appPreferences.readingStatus.isNotEmpty() ||
                            appPreferences.fileTypes.isNotEmpty() ||
                            !smartFilterState.isEmpty
                        Box(contentAlignment = Alignment.Center) {
                            BadgedBox(
                                badge = {
                                    if (hasActiveFilters) {
                                        Badge()
                                    }
                                },
                            ) {
                                CapsuleHeaderIconButton(
                                    icon = Icons.Filled.FilterList,
                                    contentDescription = stringResource(R.string.cd_sort_filter_books),
                                    onClick = onOpenFilterOptions,
                                )
                            }
                        }
                        CapsuleHeaderIconButton(
                            icon = if (appPreferences.homeLayout == Layout.Grid || appPreferences.homeLayout == Layout.CoverOnly) {
                                Icons.Outlined.GridView
                            } else {
                                Icons.Outlined.ViewAgenda
                            },
                            contentDescription = stringResource(R.string.cd_change_layout),
                            onClick = onOpenLayoutOptions,
                        )
                    }
                }
            }
        }
    }

    // Show confirmation dialog
    if (showConfirmDialog && shelfToRemove != null) {
        DeleteShelfDialog(
            selectedShelf = shelfToRemove,
            onDismiss = {
                showConfirmDialog = false
                shelfToRemove = null
            },
            onConfirmDelete = {
                viewModel.removeShelf(it)
                showConfirmDialog = false
                shelfToRemove = null
            }
        )
    }
}

@Composable
private fun LibrarySortDropdownMenu(
    expanded: Boolean,
    appPreferences: AppPreferences,
    onDismiss: () -> Unit,
    onSelectOrder: (SortOrder) -> Unit,
    onSelectOption: (SortOption) -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        shadowElevation = 6.dp,
        offset = DpOffset(x = 0.dp, y = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                SortOrder.ASCENDING to ("Asc" to Icons.Rounded.ArrowUpward),
                SortOrder.DESCENDING to ("Desc" to Icons.Rounded.ArrowDownward),
            ).forEach { (order, meta) ->
                val (label, icon) = meta
                val isSelected = appPreferences.sortOrder == order
                Surface(
                    onClick = { onSelectOrder(order) },
                    shape = CircleShape,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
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
        }

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        )

        val sortOptions = listOf(
            SortOption.TITLE to stringResource(R.string.title),
            SortOption.LAST_OPENED to "Recent",
            SortOption.LAST_ADDED to "Date Added",
            SortOption.PROGRESSION to "Progress",
            SortOption.AUTHOR to stringResource(R.string.author),
            SortOption.RATING to stringResource(R.string.rating),
        )

        sortOptions.forEach { (option, label) ->
            val isSelected = appPreferences.sortBy == option
            DropdownMenuItem(
                text = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                    )
                },
                trailingIcon = if (isSelected) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    null
                },
                onClick = { onSelectOption(option) },
                modifier = Modifier
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .background(
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                    ),
            )
        }
    }
}

@Composable
private fun CapsuleHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .size(38.dp)
            .semantics { this.contentDescription = contentDescription },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun ImageSourceDialog(
    context: Context,
    onDismiss: () -> Unit,
    onSelectBookCover: (String) -> Unit,
    onSelectImagePicker: () -> Unit
) {
    val savedCovers = remember { ImageUtils.listSavedBookCovers(context) }
    var showGrid by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.change_home_background)) },
        text = {
            Column {
                when {
                    showGrid && savedCovers.isNotEmpty() -> SavedCoversGrid(savedCovers, onSelectBookCover, onDismiss)
                    else -> {
                        Column {
                            if (savedCovers.isNotEmpty()) {
                                Button(
                                    onClick = { showGrid = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(stringResource(R.string.saved_book_covers))
                                }
                                Spacer(Modifier.height(16.dp))
                            }

                            Button(
                                onClick = {
                                    onSelectImagePicker()
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.select_from_gallery))
                            }
                        }
                    }
                }
            }
               },
        confirmButton = {},
        dismissButton = {
            Button(
                onClick = {
                    if (showGrid) {
                        showGrid = false
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text(if (showGrid) stringResource(R.string.back) else stringResource(R.string.cancel))
            }
 }
    )
}

@Composable
private fun SavedCoversGrid(
    savedCovers: List<File>,
    onSelectBookCover: (String) -> Unit,
    onDismiss: () -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        content = {
            items(savedCovers.sortedByDescending { it.lastModified() }) { file ->
                ImageCard(
                    file = file,
                    onClick = {
                        onSelectBookCover(file.absolutePath)
                        onDismiss()
                    }
                )
            }
        }
    )
}

@Composable
fun ImageCard(file: File, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .padding(4.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        AsyncImage(
            model = file,
            contentDescription = stringResource(R.string.cd_book_cover),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
fun ImagePicker(onImageSelected: (String) -> Unit) {
    val context = LocalContext.current
    var showDialog by remember { mutableStateOf(false) }


    // 1. 注册一个用于选择单个图片/视频的启动器
    val pickMedia = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()) { uri ->
        // 回调：用户选择后的处理
        uri?.let {
            onImageSelected(ImageUtils.saveHomeBackgroundImage(context, it).orEmpty())
        }
    }

    // GetContent launcher
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            onImageSelected(ImageUtils.saveHomeBackgroundImage(context, it).orEmpty())
        }
    }

    // Permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.any { it.value }) {
            imagePicker.launch("image/*")
        }
    }

    DropdownMenuItem(
        onClick = { showDialog = true },
        text = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(stringResource(R.string.change_home_background))
                Icon(
                    imageVector = Icons.Default.ImageSearch,
                    contentDescription = stringResource(R.string.cd_select_image),
                )
            }
        }
    )

    if (showDialog) {
        ImageSourceDialog(
            context = context,
            onDismiss = { showDialog = false },
            onSelectBookCover = onImageSelected,
            onSelectImagePicker = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                } else {
                    if (PermissionHandler.hasPermissions(context)) {
                        imagePicker.launch("image/*")
                    } else {
                        PermissionHandler.requestPermissions(permissionLauncher)
                    }
                }
            }
        )
    }
}





@Composable
fun CustomSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(50.dp)
            ),
        placeholder = { Text(stringResource(R.string.search_books)) },
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = stringResource(R.string.cd_search))
        },
        trailingIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_close_search))
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        ),
        shape = RoundedCornerShape(50.dp),
        textStyle = MaterialTheme.typography.bodyLarge



    )
}