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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.Dp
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
import com.wxn.reader.presentation.home.components.HeaderCircleIconButton
import com.wxn.reader.presentation.sharedComponents.BookCover
import com.wxn.reader.presentation.sharedComponents.ExpressiveSubPageScaffold
import com.wxn.reader.ui.theme.LocalAmoledBlack

private fun noteSegmentedShape(index: Int, count: Int): RoundedCornerShape = when {
    count <= 1 -> RoundedCornerShape(24.dp)
    index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    else -> RoundedCornerShape(4.dp)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreenV2(
    viewModel: NotesViewModelV2 = hiltViewModel()
) {
    val navController = LocalNavController.current
    val appPreferences by viewModel.appPreferences.collectAsStateWithLifecycle()
    val booksWithNotes by viewModel.booksWithNotes.collectAsStateWithLifecycle()
    val bookMap by viewModel.bookMap.collectAsStateWithLifecycle()
    val filteredNotes by viewModel.filteredNotes.collectAsStateWithLifecycle()
    val selectedBookId by viewModel.selectedBookId.collectAsStateWithLifecycle()
    val totalNoteCount by viewModel.totalNoteCount.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var isSearchActive by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val isScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 8
        }
    }
    val isAmoled = LocalAmoledBlack.current
    val cardColor = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerLow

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
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        ExpressiveSubPageScaffold(
            title = stringResource(R.string.notes),
            onBack = { navController.popBackStack() },
            isScrolled = isScrolled,
            actions = {
                HeaderCircleIconButton(
                    icon = if (isSearchActive) Icons.Default.Close else Icons.Default.Search,
                    contentDescription = "Search Note",
                    onClick = { isSearchActive = !isSearchActive },
                )
            },
        ) { topContentPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topContentPadding)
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
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .focusRequester(searchFocusRequester),
                        placeholder = { Text(stringResource(R.string.search_notes)) },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Search")
                        }
                    )
                }

                if (booksWithNotes.isEmpty()) {
                    EmptyNotesView(
                        cardColor = cardColor,
                        bottomPadding = navBottom + 32.dp,
                    )
                } else {
                    BookFilterDropdown(
                        booksWithNotes = booksWithNotes,
                        selectedBookId = selectedBookId,
                        totalNoteCount = totalNoteCount,
                        cardColor = cardColor,
                        onBookSelected = { viewModel.selectBook(it) }
                    )

                    FilteredNotesContent(
                        appPreferences = prefs,
                        notes = filteredNotes,
                        searchQuery = searchQuery,
                        bookMap = bookMap,
                        showBookTitle = selectedBookId == null,
                        listState = listState,
                        cardColor = cardColor,
                        bottomPadding = navBottom + 32.dp,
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
private fun EmptyNotesView(
    cardColor: Color,
    bottomPadding: Dp,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = bottomPadding),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookFilterDropdown(
    booksWithNotes: List<BookWithNotes>,
    selectedBookId: Long?,
    totalNoteCount: Int,
    cardColor: Color,
    onBookSelected: (Long?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    val selectedBook = booksWithNotes.find { it.book.id == selectedBookId }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cardColor,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selectedBook != null) {
                        BookCoverThumbnail(
                            coverImage = selectedBook.book.coverImage,
                            title = selectedBook.book.title,
                            author = selectedBook.book.author,
                            size = 32
                        )
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            shadowElevation = 0.dp,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = if (selectedBook != null) {
                            selectedBook.book.title
                        } else {
                            stringResource(R.string.total_note_count, totalNoteCount)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    if (selectedBook != null) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            shadowElevation = 0.dp,
                        ) {
                            Text(
                                text = stringResource(R.string.note_count, selectedBook.notes.size),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                    }

                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                }
            }

            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.heightIn(max = 320.dp)
            ) {
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp, 40.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.all_notes),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = stringResource(R.string.note_count, totalNoteCount),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    onClick = {
                        onBookSelected(null)
                        expanded = false
                    },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                )

                booksWithNotes.forEach { bookWithNotes ->
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                BookCoverThumbnail(
                                    coverImage = bookWithNotes.book.coverImage,
                                    title = bookWithNotes.book.title,
                                    author = bookWithNotes.book.author,
                                    size = 32
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = bookWithNotes.book.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.note_count, bookWithNotes.notes.size),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        onClick = {
                            onBookSelected(bookWithNotes.book.id)
                            expanded = false
                        },
                        contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                    )
                }
            }
        }
    }
}

@Composable
private fun BookCoverThumbnail(
    coverImage: String?,
    title: String,
    author: String,
    size: Int
) {
    BookCover(
        coverImage = coverImage,
        title = title,
        author = author,
        isAudiobook = false,
        modifier = Modifier.size(size.dp, (size / 0.75f).dp),
        shape = RoundedCornerShape(6.dp),
        showText = false,
    )
}

@Composable
private fun FilteredNotesContent(
    appPreferences: AppPreferences,
    notes: List<Note>,
    searchQuery: String,
    bookMap: Map<Long, Book>,
    showBookTitle: Boolean,
    listState: LazyListState,
    cardColor: Color,
    bottomPadding: Dp,
    onNoteClick: (Note) -> Unit,
    onUpdateNote: (Note) -> Unit,
    onRemoveNote: (Note) -> Unit,
    showPremiumModal: () -> Unit
) {
    val filteredNotes = remember(searchQuery, notes) {
        if (searchQuery.isBlank()) notes
        else notes.filter { note ->
            note.note.contains(searchQuery, ignoreCase = true) ||
                note.selectedText.contains(searchQuery, ignoreCase = true)
        }
    }

    if (filteredNotes.isEmpty()) {
        EmptyNotesView(
            cardColor = cardColor,
            bottomPadding = bottomPadding,
        )
    } else {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = 16.dp,
                top = 4.dp,
                end = 16.dp,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(filteredNotes, key = { _, it -> it.id }) { index, note ->
                val bookTitle = if (showBookTitle) {
                    bookMap[note.bookId]?.title
                } else {
                    null
                }
                NoteItemV2(
                    appPreferences = appPreferences,
                    note = note,
                    bookTitle = bookTitle,
                    shape = noteSegmentedShape(index, filteredNotes.size),
                    cardColor = cardColor,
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
private fun NoteItemV2(
    appPreferences: AppPreferences,
    note: Note,
    bookTitle: String?,
    shape: RoundedCornerShape,
    cardColor: Color,
    onClick: () -> Unit,
    onUpdateNote: (Note) -> Unit,
    onRemoveNote: () -> Unit,
    showPremiumModal: () -> Unit,
) {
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
            if (bookTitle != null) {
                Text(
                    text = bookTitle,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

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

            androidx.compose.animation.AnimatedVisibility(visible = isPaletteVisible) {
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
