package com.wxn.reader.presentation.bookReader.components.drawers

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.skydoves.colorpicker.compose.HsvColorPicker
import com.github.skydoves.colorpicker.compose.rememberColorPickerController
import com.wxn.base.bean.BookChapter
import com.wxn.base.bean.Bookmark
import com.wxn.base.ext.toComposeColor
import com.wxn.base.ext.toStringColor
import com.wxn.reader.R
import com.wxn.reader.domain.model.BookAnnotation
import com.wxn.reader.domain.model.Note
import com.wxn.reader.presentation.mainReader.MainReadViewModel
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.util.SafeScrollableTabRow
import com.wxn.reader.util.consumeClick
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReaderDrawer(
    viewModel: MainReadViewModel,
    isOpen: Boolean,
    onClose: () -> Unit,
    onNoteClick: (Note) -> Unit,
    onUpdateNote: (Note) -> Unit,
    onRemoveNote: (Note) -> Unit,
    onChapterSelect: (BookChapter) -> Unit,

    onBookmarkClick: (Bookmark) -> Unit,
    onRemoveBookmark: (Bookmark) -> Unit,

    onRemoveAnnotation: (BookAnnotation) -> Unit,
    onUpdateAnnotation: (BookAnnotation) -> Unit,
    onClickAnnotation: (BookAnnotation) -> Unit,
) {
    val tabTitles = listOf(
        stringResource(R.string.chapters),
        stringResource(R.string.notes),
        stringResource(R.string.bookmarks),
        stringResource(R.string.highlights),
        stringResource(R.string.underlines)
    )
    val state = rememberPagerState(0) { 5 }
    val scope = rememberCoroutineScope()

    BackHandler(enabled = isOpen) {
        onClose()
    }

    AnimatedVisibility(
        visible = isOpen,
        enter = fadeIn(tween(durationMillis = 220)),
        exit = fadeOut(tween(durationMillis = 180)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
        ) {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(0.88f)
                    .widthIn(max = 380.dp)
                    .animateEnterExit(
                        enter = slideInHorizontally(
                            animationSpec = tween(
                                durationMillis = M3Motion.Duration.MEDIUM,
                                easing = M3Motion.EmphasizedDecelerate,
                            ),
                            initialOffsetX = { -it },
                        ),
                        exit = slideOutHorizontally(
                            animationSpec = tween(durationMillis = 200),
                            targetOffsetX = { -it },
                        ),
                    )
                    .consumeClick(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tabTitles[state.currentPage],
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            onClick = onClose,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.dismiss),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    SafeScrollableTabRow(
                        selectedTabIndex = state.currentPage,
                        totalTabCount = tabTitles.size,
                        edgePadding = 16.dp,
                        containerColor = Color.Transparent,
                        divider = {},
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        tabTitles.forEachIndexed { index, title ->
                            val isSelected = state.currentPage == index
                            Tab(
                                selected = isSelected,
                                onClick = {
                                    scope.launch {
                                        state.animateScrollToPage(index)
                                    }
                                },
                                text = {
                                    Text(
                                        text = title,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                },
                            )
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )

                    HorizontalPager(
                        state = state,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    ) { index ->
                        when (index) {
                            0 -> {
                                ChaptersPager(
                                    viewModel = viewModel,
                                    isDrawerOpen = isOpen,
                                    onChapterSelect = onChapterSelect,
                                )
                            }

                            1 -> {
                                NotesPager(viewModel, onNoteClick, onUpdateNote, onRemoveNote)
                            }

                            2 -> {
                                BookmarksPager(viewModel, onBookmarkClick, onRemoveBookmark)
                            }

                            3 -> {
                                HighlightsPager(
                                    viewModel,
                                    0,
                                    onRemoveAnnotation,
                                    onUpdateAnnotation,
                                    onClickAnnotation
                                )
                            }

                            4 -> {
                                HighlightsPager(
                                    viewModel,
                                    1,
                                    onRemoveAnnotation,
                                    onUpdateAnnotation,
                                    onClickAnnotation
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HighlightsPager(
    viewModel: MainReadViewModel,
    type: Int,
    onRemoveAnnotation: (BookAnnotation) -> Unit,
    onUpdateAnnotation: (BookAnnotation) -> Unit,
    onClickAnnotation: (BookAnnotation) -> Unit,
) {
    val filteredAnnotations by when (type) {
        0 ->  viewModel.highlights.collectAsStateWithLifecycle()
        1 ->  viewModel.underlines.collectAsStateWithLifecycle()
        else ->  viewModel.highlights.collectAsStateWithLifecycle()
    }
    viewModel.annotations.collectAsStateWithLifecycle()
    // Annotation List
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.Start
    ) {
        items(filteredAnnotations.size) { index ->
            AnnotationItem(
                annotation = filteredAnnotations[index],
                onRemoveAnnotation = onRemoveAnnotation,
                onUpdateAnnotation = onUpdateAnnotation,
                onClickAnnotation = onClickAnnotation,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun BookmarksPager(
    viewModel: MainReadViewModel,
    onBookmarkClick: (Bookmark) -> Unit,
    onRemoveBookmark: (Bookmark) -> Unit
) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.Start
    ) {
        items(bookmarks) { bookmark ->
            BookmarkItem(
                bookmark = bookmark,
                onClick = { onBookmarkClick(bookmark) },
                onRemoveBookmark = { onRemoveBookmark(bookmark) },
            )
            Spacer(modifier = Modifier.height(12.dp))

        }
    }
}

@Composable
fun NotesPager(
    viewModel: MainReadViewModel,
    onNoteClick: (Note) -> Unit,
    onUpdateNote: (Note) -> Unit,
    onRemoveNote: (Note) -> Unit,
) {
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    LazyColumn(
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.Start,
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        items(notes) { note ->
            NoteItem(
                note = note,
                onClick = { onNoteClick(note) },
                onUpdateNote = { updatedNote -> onUpdateNote(updatedNote) },
                onRemoveNote = { onRemoveNote(note) },
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun ChaptersPager(
    viewModel: MainReadViewModel,
    isDrawerOpen: Boolean,
    onChapterSelect: (BookChapter) -> Unit,
) {
    val tableOfContents by viewModel.showOutChapters.collectAsStateWithLifecycle()
    val curChapterIndex by viewModel.curChapterIndex.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    val activeListIndex = remember(tableOfContents, curChapterIndex) {
        val exact = tableOfContents.indexOfFirst { it.chapterIndex == curChapterIndex }
        if (exact >= 0) {
            exact
        } else {
            tableOfContents.indexOfLast { it.chapterIndex <= curChapterIndex }
        }
    }

    var initialScrollDone by remember(isDrawerOpen) { mutableStateOf(false) }
    LaunchedEffect(isDrawerOpen, activeListIndex, tableOfContents.size) {
        if (isDrawerOpen && activeListIndex >= 0 && tableOfContents.isNotEmpty()) {
            val targetIndex = (activeListIndex - 2).coerceAtLeast(0)
            if (!initialScrollDone) {
                listState.scrollToItem(targetIndex)
                initialScrollDone = true
            } else {
                listState.animateScrollToItem(targetIndex)
            }
        }
    }

    if (tableOfContents.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.loading_chapters),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(
            items = tableOfContents,
            key = { index, chapter -> "${chapter.chapterIndex}_$index" },
        ) { index, chapter ->
            ChapterItem(
                chapter = chapter,
                isCurrentChapter = index == activeListIndex,
                onClick = { onChapterSelect(chapter) },
            )
        }
    }
}

@Composable
fun ChapterItem(
    chapter: BookChapter,
    isCurrentChapter: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = if (isCurrentChapter) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            Color.Transparent
        },
        contentColor = if (isCurrentChapter) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isCurrentChapter) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = stringResource(R.string.cd_selected),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = chapter.chapterName ?: stringResource(R.string.untitled_chapter),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = if (isCurrentChapter) {
                    MaterialTheme.typography.bodyLarge
                } else {
                    MaterialTheme.typography.bodyMedium
                },
                fontWeight = if (isCurrentChapter) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isCurrentChapter) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}


@Composable
fun NoteItem(
    note: Note,
    onClick: () -> Unit,
    onUpdateNote: (Note) -> Unit,
    onRemoveNote: (Note) -> Unit,
) {
    var isPaletteVisible by remember { mutableStateOf(false) }
    var selectedColor by remember { mutableStateOf(note.color.toComposeColor()) }
    val controller = rememberColorPickerController()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(8.dp),
                clip = true
            )
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            note.color.toComposeColor()
                        )
                        .clickable(onClick = {
                            isPaletteVisible = !isPaletteVisible
                        })
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = note.note,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f) // Allocate remaining space to text
                )
                IconButton(
                    onClick = { onRemoveNote(note) },
                    modifier = Modifier.size(24.dp) // Adjust size if needed
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove Note")
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = note.selectedText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            AnimatedVisibility(
                visible = isPaletteVisible,
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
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
                                .clip(RoundedCornerShape(8.dp))
                                .background(selectedColor)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                val updatedNote = note.copy(color = selectedColor.toStringColor())
                                onUpdateNote(updatedNote)
                                isPaletteVisible = false
                            }
                        ) {
                            Text(stringResource(R.string.select))
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun BookmarkItem(
    bookmark: Bookmark,
    onClick: () -> Unit,
    onRemoveBookmark: (Bookmark) -> Unit,
) {
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }
    val formattedDate =
        remember(bookmark.dateAndTime) { dateFormat.format(Date(bookmark.dateAndTime)) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(8.dp),
                clip = true
            )
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = bookmark.locatorInfo?.text.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f) // Allocate remaining space to text
                )
                IconButton(
                    onClick = { onRemoveBookmark(bookmark) },
                    modifier = Modifier.size(24.dp) // Adjust size if needed
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove Note")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = com.wxn.reader.ui.theme.stringResource(
                    R.string.progression_format,
                    String.format(
                        Locale.getDefault(),
                        "%.1f%%",
                        (bookmark.locatorInfo?.progression ?: 0.0) * 100
                    )
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = com.wxn.reader.ui.theme.stringResource(R.string.date_format, formattedDate),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


@Composable
fun AnnotationItem(
    annotation: BookAnnotation,
    onRemoveAnnotation: (BookAnnotation) -> Unit,
    onUpdateAnnotation: (BookAnnotation) -> Unit,
    onClickAnnotation: (BookAnnotation) -> Unit,
) {
    var isPaletteVisible by remember { mutableStateOf(false) }
    var selectedColor by remember { mutableStateOf(annotation.color.toComposeColor()) }
    val controller = rememberColorPickerController()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(8.dp),
                clip = true
            )
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = {
                onClickAnnotation.invoke(annotation)
            })
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(annotation.color.toComposeColor())
                .clickable(onClick = {
                    isPaletteVisible = !isPaletteVisible
                })
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = annotation.locatorInfo?.text.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        IconButton(onClick = { onRemoveAnnotation(annotation) }) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Remove Annotation")
        }
    }

    AnimatedVisibility(
        visible = isPaletteVisible,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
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
                        .clip(RoundedCornerShape(8.dp))
                        .background(selectedColor)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        val updatedAnnotation =
                            annotation.copy(color = selectedColor.toStringColor())
                        onUpdateAnnotation(updatedAnnotation)
                        isPaletteVisible = false
                    }
                ) {
                    Text(stringResource(R.string.select))
                }
            }
        }
    }
}