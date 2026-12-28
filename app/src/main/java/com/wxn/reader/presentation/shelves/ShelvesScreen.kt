package com.wxn.reader.presentation.shelves

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.wxn.reader.R
import com.wxn.reader.domain.model.Shelf
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.PurchaseHelperController
import com.wxn.reader.navigation.Screens
import com.wxn.reader.presentation.sharedComponents.ExpressiveSubPageScaffold
import com.wxn.reader.presentation.sharedComponents.dialogs.AddShelfDialog
import com.wxn.reader.presentation.sharedComponents.dialogs.DeleteShelfDialog
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.LocalAmoledBlack
import com.wxn.reader.util.PurchaseHelper
import kotlinx.coroutines.launch

private fun shelfSegmentedShape(index: Int, count: Int): RoundedCornerShape = when {
    count <= 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(4.dp)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShelvesScreen(
    viewModel: ShelvesViewModel = hiltViewModel()
) {
    val purchaseHelper: PurchaseHelper = PurchaseHelperController.current
    val context = LocalContext.current
    val navController: NavHostController = LocalNavController.current

    val shelvesState by viewModel.shelvesState.collectAsStateWithLifecycle()
    var selectedShelf by remember { mutableStateOf<Shelf?>(null) }
    var showAddShelfDialog by remember { mutableStateOf(false) }
    var showEditShelfDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var newShelfName by remember { mutableStateOf("") }
    val appPreferences by viewModel.appPreferences.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val isAmoled = LocalAmoledBlack.current
    val cardColor = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerLow

    if (appPreferences != null) {
        val listState = rememberLazyListState()
        val isScrolled by remember {
            derivedStateOf {
                listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
            }
        }
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val hasShelves = shelvesState.let { it is ShelvesState.Success && it.shelves.isNotEmpty() }

        val onCreateShelfClick: () -> Unit = {
            if (hasShelves && !appPreferences!!.isPremium) {
                navController.navigate(Screens.PremiumScreen.route)
            } else {
                showAddShelfDialog = true
            }
        }

        ExpressiveSubPageScaffold(
            title = stringResource(R.string.shelves),
            onBack = {
                scope.launch {
                    navController.popBackStack()
                }
            },
            isScrolled = isScrolled,
            floatingActionButton = {
                if (hasShelves) {
                    ExtendedFloatingActionButton(
                        onClick = onCreateShelfClick,
                        shape = RoundedCornerShape(18.dp),
                        elevation = FloatingActionButtonDefaults.elevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 0.dp,
                            focusedElevation = 0.dp,
                            hoveredElevation = 0.dp,
                        ),
                        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                        text = { Text(text = stringResource(R.string.add_shelf)) },
                    )
                }
            }
        ) { topContentPadding ->
            when (val state = shelvesState) {
                is ShelvesState.Success -> {
                    if (state.shelves.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(
                                    start = 24.dp,
                                    top = topContentPadding + 16.dp,
                                    end = 24.dp,
                                    bottom = navBottom + 32.dp,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = cardColor,
                                shadowElevation = 0.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        shadowElevation = 0.dp,
                                        modifier = Modifier.size(56.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.CollectionsBookmark,
                                                contentDescription = null,
                                                modifier = Modifier.size(28.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = "No shelves yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                    )
                                    Text(
                                        text = stringResource(R.string.you_don_t_have_any_shelves_yet_create_a_shelf_to_add_books),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Button(
                                        onClick = onCreateShelfClick,
                                        shape = CircleShape,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(text = "Create Shelf")
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                top = topContentPadding + 8.dp,
                                end = 16.dp,
                                bottom = navBottom + 96.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            itemsIndexed(
                                items = state.shelves,
                                key = { _, shelf -> shelf.id },
                            ) { index, shelf ->
                                Surface(
                                    shape = shelfSegmentedShape(index, state.shelves.size),
                                    color = cardColor,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                showEditShelfDialog = true
                                                selectedShelf = shelf
                                            }
                                            .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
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
                                                    imageVector = Icons.Outlined.CollectionsBookmark,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = shelf.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { viewModel.moveShelf(index, index - 1) },
                                                enabled = index > 0,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                                    contentDescription = "Move Up",
                                                )
                                            }
                                            IconButton(
                                                onClick = { viewModel.moveShelf(index, index + 1) },
                                                enabled = index < state.shelves.size - 1,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                                    contentDescription = "Move Down",
                                                )
                                            }
                                            IconButton(onClick = {
                                                selectedShelf = shelf
                                                showDeleteDialog = true
                                            }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = stringResource(R.string.cd_delete_shelf),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                is ShelvesState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ExpressiveLoadingIndicator()
                    }
                }

                is ShelvesState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = 24.dp,
                                top = topContentPadding + 16.dp,
                                end = 24.dp,
                                bottom = navBottom + 32.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = cardColor,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.size(56.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.ErrorOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.error_with_message, state.message),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }

            if (showAddShelfDialog) {
                AddShelfDialog(
                    newShelfName = newShelfName,
                    onShelfNameChange = { newShelfName = it },
                    shelves = ((shelvesState as? ShelvesState.Success)?.shelves?.map { it.name }
                        ?: emptyList()) + listOf(stringResource(R.string.all_books)),
                    onAddShelf = { viewModel.addShelf(it) },
                    onDismiss = { showAddShelfDialog = false },
                )
            }

            if (showEditShelfDialog && selectedShelf != null) {
                var editedShelfName by remember { mutableStateOf(selectedShelf!!.name) }

                AlertDialog(
                    onDismissRequest = {
                        showEditShelfDialog = false
                        selectedShelf = null
                    },
                    title = { Text(stringResource(R.string.edit_shelf)) },
                    text = {
                        OutlinedTextField(
                            value = editedShelfName,
                            onValueChange = { editedShelfName = it },
                            label = { Text(stringResource(R.string.shelf_name)) }
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            when {
                                editedShelfName.isBlank() -> {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.shelf_name_is_required),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }

                                (shelvesState as? ShelvesState.Success)?.shelves?.any {
                                    it.name.equals(
                                        editedShelfName,
                                        ignoreCase = true
                                    ) && it.id != selectedShelf!!.id
                                } == true -> {
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.shelf_name_already_exists),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }

                                else -> {
                                    val updatedShelf = selectedShelf!!.copy(name = editedShelfName)
                                    viewModel.updateShelf(updatedShelf)
                                    selectedShelf = null
                                    showEditShelfDialog = false
                                }
                            }
                        }) {
                            Text(stringResource(R.string.save))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showEditShelfDialog = false }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }

            if (showDeleteDialog && selectedShelf != null) {
                DeleteShelfDialog(
                    selectedShelf = selectedShelf,
                    onDismiss = {
                        showDeleteDialog = false
                        selectedShelf = null
                    },
                    onConfirmDelete = { viewModel.deleteShelf(it) }
                )
            }
        }
    }
}
