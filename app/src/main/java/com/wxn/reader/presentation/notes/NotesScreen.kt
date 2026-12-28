package com.wxn.reader.presentation.notes

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.skydoves.colorpicker.compose.HsvColorPicker
import com.github.skydoves.colorpicker.compose.rememberColorPickerController
import com.wxn.base.bean.Book
import com.wxn.base.ext.toComposeColor
import com.wxn.base.ext.toStringColor
import com.wxn.reader.R
import com.wxn.reader.data.model.AppPreferences
import com.wxn.reader.domain.model.Note
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.Screens
import com.wxn.reader.presentation.bookReader.components.dialogs.NoteContent
import com.wxn.reader.presentation.sharedComponents.AppTopAppBar
import com.wxn.reader.ui.theme.LocalAmoledBlack
import com.wxn.reader.util.SafeScrollableTabRow

private fun legacyNoteSegmentedShape(index: Int, count: Int): RoundedCornerShape = when {
    count <= 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(4.dp)
}

@Composable
private fun LegacyNotesEmptyCard(
    cardColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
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
                            imageVector = Icons.AutoMirrored.Outlined.StickyNote2,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.no_notes_found),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.start_adding_notes_to_your_books),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/****
 * 已经被替换掉了，这个后续会删除掉
 */
@Deprecated("Deprecated and replace with @NotesScreenV2")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    viewModel: NotesViewModel = hiltViewModel()
) {
    val navController = LocalNavController.current
    val appPreferences by viewModel.appPreferences.collectAsStateWithLifecycle()

    val booksWithNotes by viewModel.booksWithNotes.collectAsStateWithLifecycle(initialValue = emptyList())

    val sortedBooksWithNotes = remember(booksWithNotes) {
        booksWithNotes.sortedBy { it.book.title }
    }
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var isSearchActive by remember { mutableStateOf(false) }

    val searchFocusRequester = remember { FocusRequester() }
    val isAmoled = LocalAmoledBlack.current
    val cardColor = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerLow

    LaunchedEffect(sortedBooksWithNotes.size) {
        if (sortedBooksWithNotes.isEmpty() || selectedTabIndex >= sortedBooksWithNotes.size) {
            selectedTabIndex = 0
        }
    }

    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            searchFocusRequester.requestFocus()
        } else {
            searchQuery = ""
        }
    }

    var showNoteDialog by remember { mutableStateOf(false) }

    var selectedNote by remember {
        mutableStateOf(
            Note(
                note = "",
                selectedText = "",
                color = Color.Yellow.toStringColor(),
                bookId = 0,
                locator = "",
            )
        )
    }

    appPreferences?.let { prefs ->
        Scaffold(
            topBar = {
                AppTopAppBar(
                    title = { Text(stringResource(R.string.notes)) },
                    navigationIcon = {
                        Surface(
                            onClick = { navController.popBackStack() },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shadowElevation = 0.dp,
                            border = null,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_navigate_back),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                isSearchActive = !isSearchActive
                            }
                        ) {
                            Icon(
                                if (isSearchActive) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = "Search Note"
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                androidx.compose.animation.AnimatedVisibility(visible = isSearchActive) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .focusRequester(searchFocusRequester),
                        placeholder = { Text(stringResource(R.string.search_notes)) },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        }
                    )
                }

                if (sortedBooksWithNotes.isEmpty()) {
                    LegacyNotesEmptyCard(cardColor = cardColor)
                } else {
                    val safeTabIndex =
                        selectedTabIndex.coerceIn(0, sortedBooksWithNotes.lastIndex)

                    SafeScrollableTabRow(
                        selectedTabIndex = safeTabIndex,
                        totalTabCount = sortedBooksWithNotes.size,
                        edgePadding = 16.dp
                    ) {
                        sortedBooksWithNotes.forEachIndexed { index, bookWithNotes ->
                            Tab(
                                selected = safeTabIndex == index,
                                onClick = { selectedTabIndex = index },
                                text = {
                                    Text(
                                        text = bookWithNotes.book.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }

                    BookNotesContent(
                        appPreferences = prefs,
                        bookWithNotes = sortedBooksWithNotes[safeTabIndex],
                        searchQuery = searchQuery,
                        onNoteClick = { note ->
                            showNoteDialog = true
                            selectedNote = note
                        },
                        onUpdateNote = { updatedNote -> viewModel.updateNote(updatedNote) },
                        onRemoveNote = { note -> viewModel.deleteNote(note) },
                        showPremiumModal = {
                            navController.navigate(Screens.PremiumScreen.route)
                        }
                    )
                }
            }

            if (showNoteDialog) {
                NoteContent(
                    note = selectedNote,
                    onDismiss = { showNoteDialog = false },
                    onEdit = { editedNote ->
                        viewModel.updateNote(editedNote)
                        showNoteDialog = false
                    },
                    onDelete = { note ->
                        viewModel.deleteNote(note)
                        showNoteDialog = false
                    },
                )
            }
        }
    }
}

@Composable
fun BookNotesContent(
    appPreferences: AppPreferences,
    bookWithNotes: BookWithNotes,
    searchQuery: String,
    onNoteClick: (Note) -> Unit,
    onUpdateNote: (Note) -> Unit,
    onRemoveNote: (Note) -> Unit,
    showPremiumModal: () -> Unit
) {
    val isAmoled = LocalAmoledBlack.current
    val cardColor = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerLow
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val filteredNotes = remember(searchQuery, bookWithNotes) {
        bookWithNotes.notes.filter { note ->
            note.note.contains(searchQuery, ignoreCase = true) ||
                note.selectedText.contains(searchQuery, ignoreCase = true)
        }
    }

    if (filteredNotes.isEmpty() && searchQuery.isNotBlank()) {
        LegacyNotesEmptyCard(cardColor = cardColor)
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 12.dp,
                end = 16.dp,
                bottom = navBottom + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            itemsIndexed(filteredNotes, key = { _, it -> it.id }) { index, note ->
                NoteItem(
                    appPreferences = appPreferences,
                    note = note,
                    shape = legacyNoteSegmentedShape(index, filteredNotes.size),
                    onClick = { onNoteClick(note) },
                    onUpdateNote = { updatedNote -> onUpdateNote(updatedNote) },
                    onRemoveNote = { onRemoveNote(note) },
                    showPremiumModal = { showPremiumModal() }
                )
            }
        }
    }
}

@Composable
fun NoteItem(
    appPreferences: AppPreferences,
    note: Note,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    onClick: () -> Unit,
    onUpdateNote: (Note) -> Unit,
    onRemoveNote: () -> Unit,
    showPremiumModal: () -> Unit,
) {
    val isAmoled = LocalAmoledBlack.current
    val cardColor = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerLow
    var showRemoveNoteDialog by remember { mutableStateOf(false) }
    var isPaletteVisible by remember { mutableStateOf(false) }
    var selectedColor by remember(note.color) {
        mutableStateOf(note.color.toComposeColor())
    }
    val controller = rememberColorPickerController()

    Surface(
        shape = shape,
        color = cardColor,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(note.color.toComposeColor())
                        .clickable(onClick = {
                            if (appPreferences.isPremium) {
                                isPaletteVisible = !isPaletteVisible
                            } else {
                                showPremiumModal()
                            }
                        })
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = note.note,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { showRemoveNoteDialog = true },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Remove Note",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (note.selectedText.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = note.selectedText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = isPaletteVisible,
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.wrapContentSize()
                    ) {
                        HsvColorPicker(
                            modifier = Modifier
                                .fillMaxWidth(0.8f)
                                .height(350.dp)
                                .padding(10.dp),
                            controller = controller,
                            initialColor = selectedColor,
                            onColorChanged = { colorEnvelope ->
                                selectedColor = colorEnvelope.color
                            }
                        )

                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(selectedColor)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                val updatedNote =
                                    note.copy(color = selectedColor.toStringColor())
                                onUpdateNote(updatedNote)
                                isPaletteVisible = false
                            },
                            shape = CircleShape,
                        ) {
                            Text(stringResource(R.string.select))
                        }
                    }
                }
            }
        }
    }

    if (showRemoveNoteDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveNoteDialog = false },
            title = { Text(stringResource(R.string.remove_note)) },
            text = { Text(stringResource(R.string.dialog_content_remove_note)) },
            dismissButton = {
                Button(
                    onClick = { showRemoveNoteDialog = false }
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    onClick = {
                        onRemoveNote()
                        showRemoveNoteDialog = false
                    }
                ) {
                    Text(stringResource(R.string.remove))
                }
            },
        )
    }
}

data class BookWithNotes(
    val book: Book,
    val notes: List<Note>
)
