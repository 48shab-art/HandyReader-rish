package com.wxn.reader.presentation.bookReader.components.drawers

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.skydoves.colorpicker.compose.HsvColorPicker
import com.github.skydoves.colorpicker.compose.rememberColorPickerController
import com.wxn.base.bean.Book
import com.wxn.base.bean.BookChapter
import com.wxn.base.bean.Bookmark
import com.wxn.base.ext.toComposeColor
import com.wxn.base.ext.toStringColor
import com.wxn.reader.R
import com.wxn.reader.domain.model.BookAnnotation
import com.wxn.reader.domain.model.Note
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.Screens
import com.wxn.reader.presentation.bookReader.components.OfflineChapterQualityDialog
import com.wxn.reader.presentation.bookReader.components.formatOfflineBytesCompact
import com.wxn.reader.presentation.mainReader.MainReadViewModel
import com.wxn.reader.presentation.sharedComponents.FloatingMenuCard
import com.wxn.reader.presentation.sharedComponents.LocalFloatingMenuCanScroll
import com.wxn.reader.ui.theme.LocalAmoledBlack
import com.wxn.reader.util.tts.offline.OfflineChapterDownloadState
import com.wxn.reader.util.tts.offline.OfflineTtsMode
import com.wxn.reader.util.tts.offline.SavedChapterVoiceInfo
import com.wxn.reader.util.tts.offline.ScopedChapterDownloadStatus
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReaderDrawer(
    viewModel: MainReadViewModel,
    isOpen: Boolean,
    bottomClearance: Dp = 112.dp,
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
    val tabListState = rememberLazyListState()
    val navController = LocalNavController.current
    val currentBook by viewModel.book.collectAsStateWithLifecycle()

    LaunchedEffect(state.currentPage) {
        tabListState.animateScrollToItem(state.currentPage)
    }

    val pagerHeight = (LocalConfiguration.current.screenHeightDp * 0.44f).dp.coerceIn(240.dp, 380.dp)

    val isAmoled = LocalAmoledBlack.current || MaterialTheme.colorScheme.background == Color.Black
    val idleControlBg = if (isAmoled) Color(0xFF141418) else MaterialTheme.colorScheme.surfaceContainerHigh

    FloatingMenuCard(
        visible = isOpen,
        onDismiss = onClose,
        bottomClearance = bottomClearance,
        topClearance = 76.dp,
        maxHeightFraction = 0.64f,
        header = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tabTitles[state.currentPage],
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (currentBook != null) {
                        Surface(
                            onClick = {
                                val book = currentBook ?: return@Surface
                                onClose()
                                val encodedUri = Uri.encode(book.filePath)
                                navController.navigate(
                                    Screens.BookDetailsScreen.route + "/${book.id}/${encodedUri}"
                                )
                            },
                            shape = CircleShape,
                            color = idleControlBg,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            tonalElevation = if (isAmoled) 0.dp else 1.dp,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = stringResource(R.string.cd_book_info),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onClose,
                        shape = CircleShape,
                        color = idleControlBg,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        tonalElevation = if (isAmoled) 0.dp else 1.dp,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.dismiss),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                state = tabListState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                itemsIndexed(tabTitles) { index, title ->
                    val isSelected = state.currentPage == index
                    Surface(
                        onClick = {
                            scope.launch {
                                state.animateScrollToPage(index)
                            }
                        },
                        shape = CircleShape,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            idleControlBg
                        },
                        contentColor = if (isSelected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        tonalElevation = 0.dp,
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        },
    ) {
        HorizontalPager(
            state = state,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .height(pagerHeight),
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
    val canScrollContent = LocalFloatingMenuCanScroll.current
    // Annotation List
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        userScrollEnabled = canScrollContent,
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
    val canScrollContent = LocalFloatingMenuCanScroll.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        userScrollEnabled = canScrollContent,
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
    val canScrollContent = LocalFloatingMenuCanScroll.current
    LazyColumn(
        userScrollEnabled = canScrollContent,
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
    val currentBook by viewModel.book.collectAsStateWithLifecycle()
    val geminiApiKey by viewModel.geminiApiKey.collectAsStateWithLifecycle()
    val batchDownloadState by viewModel.batchDownloadState.collectAsStateWithLifecycle()
    val isDownloadsPaused by viewModel.isDownloadsPaused.collectAsStateWithLifecycle()
    val scopedStatuses by remember(currentBook?.id) {
        viewModel.observeScopedOfflineChapterStatuses()
    }.collectAsStateWithLifecycle(initialValue = emptyMap())
    val savedBadgesByChapter by remember(currentBook?.id) {
        viewModel.observeSavedLanguageEngineBadges()
    }.collectAsStateWithLifecycle(initialValue = emptyMap())

    ChaptersListContent(
        tableOfContents = tableOfContents,
        curChapterIndex = curChapterIndex,
        hasGeminiKey = geminiApiKey.isNotBlank(),
        scopedStatuses = scopedStatuses,
        savedBadgesByChapter = savedBadgesByChapter,
        isDrawerOpen = isDrawerOpen,
        batchDownloadState = batchDownloadState,
        isDownloadsPaused = isDownloadsPaused || batchDownloadState.isPaused,
        onChapterSelect = onChapterSelect,
        onDownloadChapter = { chapterIndex, mode ->
            viewModel.downloadOfflineChapter(chapterIndex, mode)
        },
        onDownloadChapterWithLang = { chapterIndex, mode, audioLang ->
            viewModel.downloadOfflineChapterWithLang(chapterIndex, mode, audioLang)
        },
        onDownloadAllChapters = { mode ->
            viewModel.downloadAllOfflineChapters(mode)
        },
        onPauseAllDownloads = {
            viewModel.pauseAllOfflineChapterDownloads()
        },
        onResumeAllDownloads = {
            viewModel.resumeAllOfflineChapterDownloads()
        },
        onCancelAllDownloads = {
            viewModel.cancelAllOfflineChapterDownloads()
        },
        onCancelChapterDownload = { chapterIndex ->
            viewModel.cancelOfflineChapterDownload(chapterIndex)
        },
        onDeleteChapter = { chapterIndex ->
            viewModel.deleteOfflineChapter(chapterIndex)
        },
        onRebuildChapter = { chapterIndex ->
            viewModel.rebuildOfflineChapter(chapterIndex)
        },
        onExportChapter = { chapterIndex, chapterName ->
            viewModel.exportOfflineChapterAudiobook(chapterIndex, chapterName)
        },
    )
}

@Composable
fun PdfChaptersDrawer(
    book: Book?,
    chapters: List<BookChapter>,
    curChapterIndex: Int,
    hasGeminiKey: Boolean,
    scopedStatuses: Map<Int, ScopedChapterDownloadStatus>,
    savedBadgesByChapter: Map<Int, List<String>> = emptyMap(),
    batchDownloadState: MainReadViewModel.BatchChapterDownloadState,
    isOpen: Boolean,
    bottomClearance: Dp = 112.dp,
    onClose: () -> Unit,
    onChapterSelect: (BookChapter) -> Unit,
    onDownloadChapter: (Int, OfflineTtsMode) -> Unit,
    onDownloadChapterWithLang: ((Int, OfflineTtsMode, String) -> Unit)? = null,
    onDownloadAllChapters: (OfflineTtsMode) -> Unit,
    onCancelAllDownloads: () -> Unit,
    onCancelChapterDownload: (Int) -> Unit,
    onDeleteChapter: (Int) -> Unit,
    onRebuildChapter: (Int) -> Unit,
    onExportChapter: (Int, String) -> Unit,
) {
    val navController = LocalNavController.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp

    val isAmoled = LocalAmoledBlack.current || MaterialTheme.colorScheme.background == Color.Black
    val idleControlBg = if (isAmoled) Color(0xFF141418) else MaterialTheme.colorScheme.surfaceContainerHigh

    FloatingMenuCard(
        visible = isOpen,
        onDismiss = onClose,
        bottomClearance = bottomClearance,
        topClearance = 76.dp,
        maxHeightFraction = 0.75f,
        header = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.chapters),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (book != null) {
                        Surface(
                            onClick = {
                                onClose()
                                val encodedUri = Uri.encode(book.filePath)
                                navController.navigate(
                                    Screens.BookDetailsScreen.route + "/${book.id}/${encodedUri}"
                                )
                            },
                            shape = CircleShape,
                            color = idleControlBg,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            tonalElevation = if (isAmoled) 0.dp else 1.dp,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = stringResource(R.string.cd_book_info),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onClose,
                        shape = CircleShape,
                        color = idleControlBg,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        tonalElevation = if (isAmoled) 0.dp else 1.dp,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.dismiss),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        },
    ) {
        val isExpanded = com.wxn.reader.presentation.sharedComponents.LocalFloatingMenuExpanded.current
        val maxListHeight = if (isExpanded) {
            (screenHeightDp * 0.54f).coerceIn(260.dp, 520.dp)
        } else {
            (screenHeightDp * 0.25f).coerceIn(170.dp, 240.dp)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 160.dp, max = maxListHeight),
        ) {
            ChaptersListContent(
                tableOfContents = chapters,
                curChapterIndex = curChapterIndex,
                hasGeminiKey = hasGeminiKey,
                scopedStatuses = scopedStatuses,
                savedBadgesByChapter = savedBadgesByChapter,
                isDrawerOpen = isOpen,
                batchDownloadState = batchDownloadState,
                onChapterSelect = onChapterSelect,
                onDownloadChapter = onDownloadChapter,
                onDownloadChapterWithLang = onDownloadChapterWithLang,
                onDownloadAllChapters = onDownloadAllChapters,
                onCancelAllDownloads = onCancelAllDownloads,
                onCancelChapterDownload = onCancelChapterDownload,
                onDeleteChapter = onDeleteChapter,
                onRebuildChapter = onRebuildChapter,
                onExportChapter = onExportChapter,
            )
        }
    }
}

@Composable
private fun ChaptersListContent(
    tableOfContents: List<BookChapter>,
    curChapterIndex: Int,
    hasGeminiKey: Boolean,
    scopedStatuses: Map<Int, ScopedChapterDownloadStatus>,
    savedBadgesByChapter: Map<Int, List<String>> = emptyMap(),
    isDrawerOpen: Boolean,
    batchDownloadState: MainReadViewModel.BatchChapterDownloadState,
    isDownloadsPaused: Boolean = false,
    onChapterSelect: (BookChapter) -> Unit,
    onDownloadChapter: (Int, OfflineTtsMode) -> Unit,
    onDownloadChapterWithLang: ((Int, OfflineTtsMode, String) -> Unit)? = null,
    onDownloadAllChapters: (OfflineTtsMode) -> Unit,
    onPauseAllDownloads: () -> Unit = {},
    onResumeAllDownloads: () -> Unit = {},
    onCancelAllDownloads: () -> Unit,
    onCancelChapterDownload: (Int) -> Unit,
    onDeleteChapter: (Int) -> Unit,
    onRebuildChapter: (Int) -> Unit,
    onExportChapter: (Int, String) -> Unit,
) {
    val listState = rememberLazyListState()

    var pendingDownloadChapter by remember { mutableStateOf<BookChapter?>(null) }
    var pendingDownloadAll by remember { mutableStateOf(false) }
    var pendingDeleteChapter by remember { mutableStateOf<Pair<BookChapter, Long>?>(null) }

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
            // Wait one frame so FloatingMenuCard finishes mounting & LazyColumn measures
            kotlinx.coroutines.delay(32L)
            val targetIndex = (activeListIndex - 1).coerceAtLeast(0)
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

    val remainingChaptersCount = remember(tableOfContents, scopedStatuses) {
        tableOfContents.count { ch ->
            scopedStatuses[ch.chapterIndex]?.activeState !is OfflineChapterDownloadState.Downloaded
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            onClick = {
                if (batchDownloadState.isDownloading) {
                    onPauseAllDownloads()
                } else if (isDownloadsPaused) {
                    onResumeAllDownloads()
                } else if (remainingChaptersCount > 0) {
                    pendingDownloadAll = true
                }
            },
            shape = RoundedCornerShape(14.dp),
            color = if (batchDownloadState.isDownloading || isDownloadsPaused) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            contentColor = if (batchDownloadState.isDownloading || isDownloadsPaused) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (batchDownloadState.isDownloading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(
                        text = "Downloading ${batchDownloadState.completedCount}/${batchDownloadState.totalCount}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onPauseAllDownloads,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text(text = "Pause", maxLines = 1)
                    }
                    TextButton(
                        onClick = onCancelAllDownloads,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text(text = "Cancel", maxLines = 1)
                    }
                } else if (isDownloadsPaused) {
                    val pausedLabel = if (batchDownloadState.totalCount > 0) {
                        "Paused ${batchDownloadState.completedCount}/${batchDownloadState.totalCount}"
                    } else {
                        "Downloads Paused"
                    }
                    Text(
                        text = pausedLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = onResumeAllDownloads,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text(text = "Resume", maxLines = 1)
                    }
                    TextButton(
                        onClick = onCancelAllDownloads,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text(text = "Cancel", maxLines = 1)
                    }
                } else if (remainingChaptersCount == 0) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "All Chapters Downloaded",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Download All Chapters ($remainingChaptersCount)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        val canScrollContent = LocalFloatingMenuCanScroll.current
        LazyColumn(
            state = listState,
            userScrollEnabled = canScrollContent,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            itemsIndexed(
                items = tableOfContents,
                key = { index, chapter -> "${chapter.chapterIndex}_$index" },
            ) { index, chapter ->
                val scopedStatus = scopedStatuses[chapter.chapterIndex] ?: ScopedChapterDownloadStatus()
                val downloadState = scopedStatus.activeState
                ChapterItem(
                    chapter = chapter,
                    isCurrentChapter = index == activeListIndex,
                    downloadState = downloadState,
                    otherSavedVoices = scopedStatus.otherSavedVoices,
                    savedLangEngineBadges = savedBadgesByChapter[chapter.chapterIndex].orEmpty(),
                    fallbackDisplayIndex = index,
                    onClick = { onChapterSelect(chapter) },
                    onDownloadAction = {
                        when (downloadState) {
                            is OfflineChapterDownloadState.Queued,
                            is OfflineChapterDownloadState.Downloading -> {
                                onCancelChapterDownload(chapter.chapterIndex)
                            }
                            is OfflineChapterDownloadState.Downloaded -> {
                                pendingDeleteChapter = chapter to downloadState.sizeBytes
                            }
                            else -> {
                                pendingDownloadChapter = chapter
                            }
                        }
                    },
                )
            }
        }
    }

    if (pendingDownloadAll) {
        OfflineChapterQualityDialog(
            chapterTitle = "All remaining chapters ($remainingChaptersCount)",
            hasGeminiKey = hasGeminiKey,
            enginePercentages = emptyMap(),
            onSelectMode = { mode ->
                onDownloadAllChapters(mode)
            },
            onDismiss = { pendingDownloadAll = false },
        )
    }

    pendingDownloadChapter?.let { targetChapter ->
        val percentages = scopedStatuses[targetChapter.chapterIndex]?.enginePercentages ?: emptyMap()
        OfflineChapterQualityDialog(
            chapterTitle = targetChapter.chapterName.ifBlank { "Chapter ${targetChapter.chapterIndex + 1}" },
            hasGeminiKey = hasGeminiKey,
            enginePercentages = percentages,
            savedLangEngineBadges = savedBadgesByChapter[targetChapter.chapterIndex].orEmpty(),
            onSelectMode = { mode ->
                onDownloadChapter(targetChapter.chapterIndex, mode)
            },
            onSelectModeWithLang = { mode, audioLang ->
                if (onDownloadChapterWithLang != null) {
                    onDownloadChapterWithLang(targetChapter.chapterIndex, mode, audioLang)
                } else {
                    onDownloadChapter(targetChapter.chapterIndex, mode)
                }
            },
            onDismiss = { pendingDownloadChapter = null },
        )
    }

    pendingDeleteChapter?.let { (targetChapter, sizeBytes) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteChapter = null },
            title = { Text(targetChapter.chapterName.ifBlank { "Chapter ${targetChapter.chapterIndex + 1}" }) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        stringResource(
                            R.string.tts_delete_offline_audio_desc,
                            formatOfflineBytesCompact(sizeBytes),
                        )
                    )
                    FilledTonalButton(
                        onClick = {
                            onExportChapter(
                                targetChapter.chapterIndex,
                                targetChapter.chapterName.ifBlank { "Chapter ${targetChapter.chapterIndex + 1}" },
                            )
                            pendingDeleteChapter = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.tts_export_audiobook))
                    }
                    FilledTonalButton(
                        onClick = {
                            onRebuildChapter(targetChapter.chapterIndex)
                            pendingDeleteChapter = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.tts_rebuild_chapter))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteChapter(targetChapter.chapterIndex)
                        pendingDeleteChapter = null
                    },
                ) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteChapter = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChapterItem(
    chapter: BookChapter,
    isCurrentChapter: Boolean,
    downloadState: OfflineChapterDownloadState = OfflineChapterDownloadState.NotDownloaded,
    otherSavedVoices: List<SavedChapterVoiceInfo> = emptyList(),
    savedLangEngineBadges: List<String> = emptyList(),
    fallbackDisplayIndex: Int = chapter.chapterIndex,
    onClick: () -> Unit,
    onDownloadAction: () -> Unit = {},
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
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
                .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isCurrentChapter) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = stringResource(R.string.cd_selected),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = chapter.chapterName.ifBlank { "Chapter ${fallbackDisplayIndex + 1}" },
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
                )
                if (downloadState is OfflineChapterDownloadState.Failed) {
                    Text(
                        text = stringResource(R.string.tts_download_failed_retry, downloadState.errorMessage),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (downloadState is OfflineChapterDownloadState.Queued) {
                    Text(
                        text = "Queued…",
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else if (downloadState is OfflineChapterDownloadState.Downloading) {
                    Text(
                        text = buildString {
                            append(
                                stringResource(
                                    R.string.tts_downloading_chapter_pct,
                                    (downloadState.progress * 100f).toInt().coerceIn(0, 100),
                                )
                            )
                            downloadState.etaSeconds?.let { eta ->
                                if (eta > 0L) {
                                    val mins = eta / 60L
                                    val secs = eta % 60L
                                    append(if (mins > 0L) " · ~${mins}m ${secs}s" else " · ~${secs}s")
                                }
                            }
                        },
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else if (downloadState is OfflineChapterDownloadState.Partial) {
                    Text(
                        text = "${(downloadState.progress * 100f).toInt().coerceIn(1, 99)}% cached",
                        maxLines = 1,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    )
                }
                if (savedLangEngineBadges.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        savedLangEngineBadges.forEach { badge ->
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
                if (otherSavedVoices.isNotEmpty()) {
                    val savedNames = otherSavedVoices.joinToString(", ") { it.displayName }
                    Text(
                        text = stringResource(R.string.tts_saved_other_voices, savedNames),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f),
                    )
                }
            }

            IconButton(
                onClick = onDownloadAction,
                modifier = Modifier.size(36.dp),
            ) {
                when (downloadState) {
                    is OfflineChapterDownloadState.Queued -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    is OfflineChapterDownloadState.Downloading -> {
                        if (downloadState.progress <= 0.01f) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.4.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        } else {
                            CircularProgressIndicator(
                                progress = { downloadState.progress.coerceIn(0.05f, 1f) },
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.4.dp,
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            )
                        }
                    }
                    is OfflineChapterDownloadState.Downloaded -> {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(R.string.tts_chapter_offline_ready),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    is OfflineChapterDownloadState.Failed -> {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.tts_download_chapter),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    is OfflineChapterDownloadState.Partial -> {
                        Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                progress = { downloadState.progress.coerceIn(0.05f, 0.99f) },
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 1.8.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = stringResource(R.string.tts_download_chapter),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                    is OfflineChapterDownloadState.NotDownloaded -> {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = stringResource(R.string.tts_download_chapter),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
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

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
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

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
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
    Surface(
        onClick = { onClickAnnotation.invoke(annotation) },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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