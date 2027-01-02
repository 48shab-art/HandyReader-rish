package com.wxn.reader.presentation.home

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.rememberAsyncImagePainter
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.base.util.ToastUtil
import com.wxn.reader.R
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.PurchaseHelperController
import com.wxn.reader.navigation.Screens
import com.wxn.reader.navigation.buildReaderRoute
import com.wxn.reader.navigation.navigateToScreen
import com.wxn.reader.presentation.home.components.CustomSearchBar
import com.wxn.reader.presentation.home.components.DeleteConfirmDialog
import com.wxn.reader.presentation.home.components.FloatingPillNavigationBar
import com.wxn.reader.presentation.home.components.LibraryOptionsModal
import com.wxn.reader.presentation.home.components.LibraryOptionsTab
import com.wxn.reader.presentation.home.components.LibrarySwipeHintPill
import com.wxn.reader.presentation.home.components.SelectionFabMenu
import com.wxn.reader.presentation.home.components.ShelfPickerDialog
import com.wxn.reader.presentation.home.components.CustomTopAppBar
import com.wxn.reader.presentation.home.components.HeaderCircleIconButton
import com.wxn.reader.presentation.home.components.SeamlessSplitHeaderRow
import com.wxn.reader.presentation.home.components.ImportOverlay
import com.wxn.reader.presentation.home.components.LibraryFabSpeedDialMenu
import com.wxn.reader.presentation.home.components.LibraryInlineAddFab
import com.wxn.reader.presentation.home.components.MiniNowPlayingBar
import com.wxn.reader.presentation.home.overview.HomeOverviewPanel
import com.wxn.reader.presentation.home.states.ImportProgressState
import com.wxn.reader.ui.theme.M3Motion
import kotlinx.coroutines.delay
import com.wxn.reader.util.PurchaseHelper
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    isActiveRoute: Boolean = true,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val purchaseHelper: PurchaseHelper = PurchaseHelperController.current
    val navController = LocalNavController.current

    val appPreferences by viewModel.appPreferences.collectAsStateWithLifecycle(minActiveState = androidx.lifecycle.Lifecycle.State.CREATED)
    val shelves by viewModel.shelves.collectAsStateWithLifecycle(minActiveState = androidx.lifecycle.Lifecycle.State.CREATED)
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val booksInShelf by viewModel.booksInShelfSet.collectAsStateWithLifecycle(minActiveState = androidx.lifecycle.Lifecycle.State.CREATED)
    val books by viewModel.books.collectAsStateWithLifecycle(minActiveState = androidx.lifecycle.Lifecycle.State.CREATED)

    val importProgress by viewModel.importProgressState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarEvent by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    // D8：ON_RESUME 接入前台检测（仅重置 reviewInFlight/committedThisShow）
    // K4/K5：触发2 已改为 onCleared→SharedFlow，ON_RESUME 不再评估条件2
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        viewModel.onAppForeground()
    }
    val showReviewPrompt by viewModel.showReviewPrompt.collectAsStateWithLifecycle()

    LaunchedEffect(snackbarEvent) {
        snackbarEvent?.let { event ->
            snackbarHostState.showSnackbar(
                message = event.message,
                duration = event.duration
            )
            viewModel.clearSnackbarMessage()
        }
    }
    val showFabGuide by viewModel.showFabGuide.collectAsStateWithLifecycle()
    val showLibrarySwipeHint by viewModel.showLibrarySwipeHint.collectAsStateWithLifecycle()
    val showLibraryOptionsModal by viewModel.showLibraryOptionsModal
    val libraryOptionsInitialTab by viewModel.libraryOptionsInitialTab
    val libraryOptionsOpenRequestId by viewModel.libraryOptionsOpenRequestId

    val reselectBookId by viewModel.reselectBookId.collectAsStateWithLifecycle()
    val reselectBookFileType by viewModel.reselectBookFileType.collectAsStateWithLifecycle()
    val reselectInProgress by viewModel.reselectInProgress.collectAsStateWithLifecycle()
    // ★ P1-1:orphan 文件不匹配弹窗
    val orphanMismatch by viewModel.orphanMismatch.collectAsStateWithLifecycle()
    // ★ 文件不可访问弹窗
    val fileMissingBookId by viewModel.fileMissingBookId.collectAsStateWithLifecycle()
    val fileMissingDeleteInProgress by viewModel.fileMissingDeleteInProgress.collectAsStateWithLifecycle()
    // ★ 文件重定位(Relocate)状态
    val relocateInProgress by viewModel.relocateInProgress.collectAsStateWithLifecycle()
    val relocateMismatch by viewModel.relocateMismatch.collectAsStateWithLifecycle()

    val reselectLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null && reselectBookId != null) {
            // 不立即 clearReselectBookId;由 reimportBookWithNewUri 完成后(success/fail)驱动
            viewModel.reimportBookWithNewUri(reselectBookId!!, uri)
        } else {
            // 用户在 picker 里没选文件直接返回 → 清状态
            viewModel.clearReselectBookId()
        }
    }

    // ★ 文件重定位 launcher:用户为改名/移动后的书重新指定文件
    val relocateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null && fileMissingBookId != null) {
            viewModel.relocateBook(fileMissingBookId!!, uri)
        }
        // uri == null:用户在 picker 里直接返回 → 保持 fileMissing 弹窗,不做任何操作
    }

    if (reselectBookId != null) {
        // 用 books 列表的 source 判定是否 orphan(无需新增 StateFlow)
        val reselectedBook = remember(reselectBookId) {
            books.find { it.id == reselectBookId }
        }
        val isOrphan = reselectedBook?.source == HomeViewModel.SOURCE_SYNC_ORPHAN
        val bookTitle = reselectedBook?.title ?: ""

        AlertDialog(
            onDismissRequest = {
                if (!reselectInProgress) viewModel.clearReselectBookId()
            },
            title = {
                Text(
                    stringResource(
                        if (isOrphan) R.string.orphan_book_title
                        else R.string.book_file_not_found
                    )
                )
            },
            text = {
                if (reselectInProgress) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExpressiveLoadingIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.orphan_importing))
                    }
                } else {
                    Text(
                        stringResource(
                            if (isOrphan) R.string.orphan_book_message
                            else R.string.book_file_not_accessible_message,
                            bookTitle
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
//                        val mimeTypes = when (reselectBookFileType) {
//                            "pdf" -> arrayOf("application/pdf")
//                            "epub" -> arrayOf("application/epub+zip")
//                            "mobi" -> arrayOf("application/x-mobipocket-ebook")
//                            "azw3" -> arrayOf("application/vnd.amazon.mobi8-ebook")
//                            "fb2" -> arrayOf("application/x-fictionbook+xml")
//                            else -> arrayOf("*/*")
//                        }
                        val mimeTypes =  arrayOf("*/*")
                        reselectLauncher.launch(mimeTypes)
                    },
                    enabled = !reselectInProgress
                ) {
                    Text(stringResource(R.string.reselect_file))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.clearReselectBookId() },
                    enabled = !reselectInProgress
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // ★ 文件不可访问弹窗（scan/import/opds/external_import 来源，文件被外部删除/移动）
    // 三按钮布局(参考 ReviewPromptDialog 模式):
    //   confirmButton = 重新定位(primary)
    //   dismissButton = Column { 忽略 ; 从书库移除(error) }
    if (fileMissingBookId != null && relocateMismatch == null) {
        val missingBook = remember(fileMissingBookId) {
            books.find { it.id == fileMissingBookId }
        }
        val bookTitle = missingBook?.title ?: ""
        // 按钮禁用条件:正在删除 或 正在重定位
        val anyActionInProgress = fileMissingDeleteInProgress || relocateInProgress

        AlertDialog(
            onDismissRequest = {
                if (!anyActionInProgress) viewModel.clearFileMissingState()
            },
            icon = {
                Icon(
                    Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text(stringResource(R.string.file_not_accessible)) },
            text = {
                when {
                    fileMissingDeleteInProgress -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExpressiveLoadingIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(stringResource(R.string.deleting))
                        }
                    }
                    relocateInProgress -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ExpressiveLoadingIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(stringResource(R.string.relocate_in_progress))
                        }
                    }
                    else -> {
                        Text(stringResource(R.string.file_deleted_externally_message, bookTitle))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        relocateLauncher.launch(arrayOf("*/*"))
                    },
                    enabled = !anyActionInProgress
                ) {
                    Text(stringResource(R.string.relocate_file))
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = { viewModel.clearFileMissingState() },
                        enabled = !anyActionInProgress
                    ) {
                        Text(stringResource(R.string.ignore))
                    }
                    TextButton(
                        onClick = { viewModel.removeFileMissingBook(fileMissingBookId!!) },
                        enabled = !anyActionInProgress,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(stringResource(R.string.remove_from_library))
                    }
                }
            }
        )
    }

    // ★ 重定位文件不匹配弹窗(contentHash 或 fileType 不一致时弹出)
    relocateMismatch?.let { mismatch ->
        AlertDialog(
            onDismissRequest = {
                // 关闭不匹配弹窗 → 回到文件不可访问弹窗(fileMissingBookId 仍非空)
                viewModel.dismissRelocateMismatch()
            },
            title = { Text(stringResource(R.string.orphan_file_mismatch_title)) },
            text = {
                Text(stringResource(R.string.relocate_hash_mismatch_message, mismatch.bookTitle))
            },
            confirmButton = {
                TextButton(onClick = {
                    // 重新选择:关闭 mismatch 弹窗,重新拉起 picker
                    viewModel.dismissRelocateMismatch()
                    val missingBook = books.find { it.id == mismatch.bookId }
                    relocateLauncher.launch(arrayOf("*/*"))
                }) {
                    Text(stringResource(R.string.reselect_file))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissRelocateMismatch() }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // ★ P1-1:orphan 文件不匹配弹窗(contentHash 或 fileType 不一致时弹出)
    orphanMismatch?.let { mismatch ->
        AlertDialog(
            onDismissRequest = {
                // 关闭不匹配弹窗 → 回到 reselect 弹窗(用户可重新选择文件)
                viewModel.dismissOrphanMismatch()
            },
            title = {
                Text(stringResource(R.string.orphan_file_mismatch_title))
            },
            text = {
                Text(stringResource(R.string.orphan_file_mismatch_message, mismatch.orphanTitle))
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmImportAsNewBook() }) {
                    Text(stringResource(R.string.orphan_import_as_new))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissOrphanMismatch() }) {
                    Text(stringResource(R.string.reselect_file))
                }
            }
        )
    }

    val selectedTabRow by viewModel.selectedTabRow.collectAsStateWithLifecycle()
    var visitedTabs by remember { mutableStateOf(emptySet<Int>()) }
    val effectiveVisitedTabs = remember(visitedTabs, selectedTabRow) {
        if (selectedTabRow in 0..2 && selectedTabRow !in visitedTabs) {
            visitedTabs + selectedTabRow
        } else {
            visitedTabs
        }
    }
    LaunchedEffect(selectedTabRow) {
        if (selectedTabRow in 0..2 && selectedTabRow !in visitedTabs) {
            visitedTabs = visitedTabs + selectedTabRow
        }
    }
    var selectedTab by viewModel.selectedTab

//    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val context = LocalContext.current

    val allShelves = remember(shelves) { listOf(
        context.getString(R.string.all_books)) + shelves.map { it.name } }
    val pagerState = rememberPagerState { allShelves.size }

    var searchMode by remember { mutableStateOf(false) }
    val selectedBooks by viewModel.selectedBooks.collectAsStateWithLifecycle()
    val selectionMode by viewModel.selectionMode.collectAsStateWithLifecycle()

    var showMetadataModal by viewModel.showMetadataModal

    var showSelectDirectoryDialog by remember { mutableStateOf(false) }
    var showCreateNewFileDialog by remember { mutableStateOf(false) }
    var fabExpanded by remember { mutableStateOf(false) }
    var selectionFabExpanded by remember { mutableStateOf(false) }
    var showShelfPickerDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirmDialog by rememberSaveable { mutableStateOf(false) }

    val shouldShowGuide = isActiveRoute && showFabGuide == true && !fabExpanded
    var guideFading by remember { mutableStateOf(false) }

    val guideAlpha by animateFloatAsState(
        targetValue = if (shouldShowGuide && !guideFading) 1f else 0f,
        animationSpec = tween(400, easing = FastOutSlowInEasing),
        finishedListener = {
            if (guideFading) {
                viewModel.markFabGuideShown()
            }
        },
        label = "guideAlpha"
    )

    if (showFabGuide != true) {
        guideFading = false
    }

    val guideActive = shouldShowGuide && !guideFading
    val defaultTab = if ((appPreferences?.lastBookId ?: -1L) > 0L) 0 else 1

    // Lowest priority among HomeScreen back handlers: return to default tab before exiting.
    BackHandler(enabled = isActiveRoute && selectedTabRow >= 0 && selectedTabRow != defaultTab) {
        viewModel.updateCurrentTabRow(defaultTab)
    }

    BackHandler(enabled = isActiveRoute && selectedTabRow == 1 && selectionMode) {
        viewModel.clearBookSelection()
    }

    BackHandler(enabled = isActiveRoute && selectedTabRow == 1 && searchMode) {
        searchMode = false
        viewModel.updateSearchQuery("")
    }

    BackHandler(enabled = isActiveRoute && importProgress !is ImportProgressState.Idle) {
        when (importProgress) {
            is ImportProgressState.Completed,
            is ImportProgressState.Error,
            is ImportProgressState.InProgress -> viewModel.dismissImportDialog()
            is ImportProgressState.Idle -> { }
        }
    }

    BackHandler(enabled = isActiveRoute && fabExpanded) {
        fabExpanded = false
    }

    BackHandler(enabled = isActiveRoute && showLibraryOptionsModal) {
        viewModel.dismissLibraryOptions()
    }

    LaunchedEffect(selectionMode, searchMode, selectedTabRow, selectedTab) {
        fabExpanded = false
        selectionFabExpanded = selectionMode
    }

    LaunchedEffect(selectedTabRow, isActiveRoute) {
        if (!isActiveRoute) return@LaunchedEffect
        if (selectedTabRow >= 0) {
            val t0 = android.os.SystemClock.elapsedRealtime()
            androidx.compose.runtime.withFrameNanos { }
            com.wxn.reader.data.source.local.PerfColorTelemetry.recordTabSettled(
                tabIndex = selectedTabRow,
                frameMs = android.os.SystemClock.elapsedRealtime() - t0,
            )
        }
        if (selectedTabRow != 1 && searchMode) {
            searchMode = false
            viewModel.updateSearchQuery("")
        }
    }

    LaunchedEffect(isActiveRoute, com.wxn.reader.navigation.BookTransitionState.isCloseInFlight) {
        val currentNavRoute = navController.currentDestination?.route.orEmpty()
        val isReaderRouteActive = currentNavRoute.startsWith(Screens.MainReaderScreen.route) ||
            currentNavRoute.startsWith(Screens.PdfReaderScreen.route)
        if (isActiveRoute &&
            !com.wxn.reader.navigation.BookTransitionState.isCloseInFlight &&
            !com.wxn.reader.navigation.BookTransitionState.isReturningFromBook &&
            !isReaderRouteActive
        ) {
            com.wxn.reader.navigation.BookTransitionState.bookOverlayProgress = 0f
        }
    }

    val lastOpenBookRoute by viewModel.openLastBookRoute.collectAsStateWithLifecycle()

    val getDirectoryPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
            uri?.let {
//                context.contentResolver.takePersistableUriPermission(
//                    it,
//                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
//                )
//                viewModel.addScanDirectory(it.toString())
                viewModel.addScanDirectory(it)
            }
        }

    val importFileLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
            if (uris.isNotEmpty()) {
                viewModel.importMultipleFiles(uris)
            }
        }
    var showSmartFilterSheet by remember { mutableStateOf(false) }
    BackHandler(enabled = isActiveRoute && showSmartFilterSheet) {
        showSmartFilterSheet = false
    }

    LaunchedEffect(selectedTab, isActiveRoute) {
        if (!isActiveRoute) return@LaunchedEffect
        pagerState.animateScrollToPage(selectedTab)
        viewModel.clearBookSelection()
        if (selectedTab == 0) {
            viewModel.updateCurrentShelf(null)
        } else {
            val shelf = shelves.getOrNull(selectedTab - 1)
            viewModel.updateCurrentShelf(shelf, selectedTab)
            shelf?.let { viewModel.getBooksForShelf(it.id) }
        }
    }

    LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress, isActiveRoute) {
        if (isActiveRoute && !pagerState.isScrollInProgress) {
            selectedTab = pagerState.currentPage
        }
    }


    if (appPreferences != null) {
        var rootSize by remember { mutableStateOf(IntSize.Zero) }
        var rootTopLeftInRoot by remember { mutableStateOf(Offset.Zero) }
        var pillBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
        var libraryTabBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
        var bottomBarHeightPx by remember { mutableIntStateOf(0) }
        var miniBarHeightPx by remember { mutableIntStateOf(0) }
        var outerExpandProgress by remember { mutableFloatStateOf(0f) }
        val density = LocalDensity.current
        val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
        val ttsPreferences by viewModel.ttsPreferences.collectAsStateWithLifecycle()
        val hasGeminiKeys by viewModel.hasGeminiKeys.collectAsStateWithLifecycle()
        val endOfChapterSleepArmed by viewModel.endOfChapterSleepArmed.collectAsStateWithLifecycle()
        val isMiniBarVisible = !selectionMode &&
            selectedTabRow in 0..2 &&
            ttsState.ttsPlayerStatus != TtsPlaybackStatus.IDLE &&
            ttsState.bookTitle.isNotBlank()
        LaunchedEffect(isMiniBarVisible) {
            if (!isMiniBarVisible) outerExpandProgress = 0f
        }
        val bottomBarHeightDp = with(density) { bottomBarHeightPx.toDp() }
        val miniBarHeightDp = if (isMiniBarVisible && miniBarHeightPx > 0) {
            with(density) { miniBarHeightPx.toDp() } + 8.dp
        } else if (isMiniBarVisible) {
            74.dp
        } else {
            0.dp
        }
        val floatingBottomClearance = if (bottomBarHeightDp > 0.dp) {
            bottomBarHeightDp + 4.dp
        } else {
            104.dp
        }
        val overlayAboveMiniBarClearance = floatingBottomClearance + miniBarHeightDp

        val expressiveExtras by remember(context) {
            com.wxn.reader.data.model.ExpressiveThemePrefsStore.observe(context)
        }.collectAsStateWithLifecycle()

        val homeListState = rememberLazyListState()
        val libraryGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
        val libraryListState = rememberLazyListState()
        val mineListState = rememberLazyListState()
        LaunchedEffect(isActiveRoute, selectedTabRow, homeListState, libraryGridState, libraryListState, mineListState, pagerState) {
            if (!isActiveRoute || selectedTabRow !in 0..2) return@LaunchedEffect
            androidx.compose.runtime.snapshotFlow {
                when (selectedTabRow) {
                    0 -> homeListState.isScrollInProgress
                    1 -> libraryGridState.isScrollInProgress || libraryListState.isScrollInProgress || pagerState.isScrollInProgress
                    else -> mineListState.isScrollInProgress
                }
            }.collect { scrolling ->
                val cur = com.wxn.reader.data.source.local.PerfColorTelemetry.activeSurface
                if (!scrolling && (cur == "Tab_Switch" || cur == "Anim_Open" || cur == "Anim_Close")) return@collect
                com.wxn.reader.data.source.local.PerfColorTelemetry.setActiveSurface(
                    when (selectedTabRow) {
                        0 -> if (scrolling) "Home_Scroll" else "Home_Idle"
                        1 -> if (scrolling) "Library_Scroll" else "Library_Idle"
                        else -> if (scrolling) "Mine_Scroll" else "Mine_Idle"
                    }
                )
            }
        }
        val homeCollapseRangePx = with(density) { 52.dp.toPx() }
        val homeCompactTitleAlpha by remember(homeListState, homeCollapseRangePx) {
            derivedStateOf {
                val p = if (homeListState.firstVisibleItemIndex > 0) {
                    1f
                } else {
                    (homeListState.firstVisibleItemScrollOffset / homeCollapseRangePx).coerceIn(0f, 1f)
                }
                ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
            }
        }
        val mineCompactTitleAlpha by remember(mineListState, homeCollapseRangePx) {
            derivedStateOf {
                val p = if (mineListState.firstVisibleItemIndex > 0) {
                    1f
                } else {
                    (mineListState.firstVisibleItemScrollOffset / homeCollapseRangePx).coerceIn(0f, 1f)
                }
                ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
            }
        }
        val isLibraryGrid = appPreferences!!.homeLayout == com.wxn.reader.data.model.Layout.Grid ||
            appPreferences!!.homeLayout == com.wxn.reader.data.model.Layout.CoverOnly
        val libraryCollapseProgress by remember(isLibraryGrid, libraryGridState, libraryListState, homeCollapseRangePx) {
            derivedStateOf {
                if (isLibraryGrid) {
                    if (libraryGridState.firstVisibleItemIndex > 0) 1f
                    else (libraryGridState.firstVisibleItemScrollOffset / homeCollapseRangePx).coerceIn(0f, 1f)
                } else {
                    if (libraryListState.firstVisibleItemIndex > 0) 1f
                    else (libraryListState.firstVisibleItemScrollOffset / homeCollapseRangePx).coerceIn(0f, 1f)
                }
            }
        }
        val libraryCompactTitleAlpha by remember {
            derivedStateOf { ((libraryCollapseProgress - 0.35f) / 0.65f).coerceIn(0f, 1f) }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    rootTopLeftInRoot = coords.positionInRoot()
                }
                .onSizeChanged { size ->
                    rootSize = size
                },
        ) {
            if (selectedTabRow !in 0..2) {
                PageBackground(viewModel)
            }

            Scaffold(
                topBar = {
                    if (selectedTabRow == 0) {
                        SeamlessSplitHeaderRow {
                            Text(
                                text = stringResource(R.string.home),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.graphicsLayer {
                                    alpha = homeCompactTitleAlpha
                                    translationY = (1f - homeCompactTitleAlpha) * 6.dp.toPx()
                                },
                            )
                            HeaderCircleIconButton(
                                icon = Icons.Outlined.QueryStats,
                                contentDescription = stringResource(R.string.statistics),
                                onClick = {
                                    navController.navigate(Screens.StatisticsScreen.route)
                                },
                            )
                        }
                    } else if (selectedTabRow == 1 || selectedTabRow == 2) {
                        AnimatedVisibility(
                            visible = selectedTabRow == 1 && searchMode,
                            enter = slideInHorizontally(initialOffsetX = { it }),
                            exit = slideOutHorizontally(targetOffsetX = { it })
                        ) {
                            SeamlessSplitHeaderRow {
                                CustomSearchBar(
                                    query = searchQuery,
                                    onQueryChange = { viewModel.updateSearchQuery(it) },
                                    onClose = {
                                        searchMode = false
                                        viewModel.updateSearchQuery("")
                                    }
                                )
                            }
                        }
                        AnimatedVisibility(
                            visible = !(selectedTabRow == 1 && searchMode),
                            enter = slideInHorizontally(initialOffsetX = { -it }),
                            exit = slideOutHorizontally(targetOffsetX = { -it })
                        ) {
                            CustomTopAppBar(
                                viewModel = viewModel,
                                selectedTab = selectedTab,
                                selectedBooks = selectedBooks,
                                selectionMode = selectionMode,
                                selectAll = {
                                    viewModel.selectAllBooks(books)
                                },
                                appPreferences = appPreferences!!,
                                onOpenLayoutOptions = {
                                    viewModel.openLibraryOptions(LibraryOptionsTab.LAYOUT)
                                },
                                onOpenFilterOptions = {
                                    showSmartFilterSheet = true
                                },
                                totalBooks = books.size,
                                currentShelfBookCount = booksInShelf.size,
                                toggleSearchMode = {
                                    searchMode = true
                                },
                                compactTitleAlpha = when (selectedTabRow) {
                                    1 -> libraryCompactTitleAlpha
                                    2 -> mineCompactTitleAlpha
                                    else -> 1f
                                },
                            )
                        }
                    }
                },
                bottomBar = {
                    AnimatedVisibility(
                        visible = !selectionMode && selectedTabRow >= 0,
                        enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
                        exit = fadeOut() + slideOutVertically(targetOffsetY = { it }),
                    ) {
                        val navSep = ((outerExpandProgress - 0.08f) / 0.20f).coerceIn(0f, 1f)
                        FloatingPillNavigationBar(
                            selectedTabRow = selectedTabRow,
                            compactMode = expressiveExtras.navBarStyle == com.wxn.reader.data.model.NavBarStylePref.COMPACT,
                            modifier = Modifier.graphicsLayer {
                                val bookNavHide = ((com.wxn.reader.navigation.BookTransitionState.bookOverlayProgress - 0.04f) / 0.24f)
                                    .coerceIn(0f, 1f)
                                val combinedHide = maxOf(navSep, bookNavHide)
                                translationY = maxOf(navSep * 20.dp.toPx(), bookNavHide * 56.dp.toPx())
                                val s = 1f - combinedHide * 0.05f
                                scaleX = s
                                scaleY = s
                                alpha = 1f - combinedHide
                            },
                            onTabSelected = { tabIndex ->
                                com.wxn.reader.navigation.BookTransitionState.isReturningFromBook = false
                                com.wxn.reader.data.source.local.PerfColorTelemetry.recordTabTap(selectedTabRow, tabIndex)
                                viewModel.updateCurrentTabRow(tabIndex)
                            },
                            onLibrarySwipeUp = {
                                viewModel.markLibrarySwipeHintShown()
                                if (selectedTabRow != 1) {
                                    viewModel.updateCurrentTabRow(1)
                                }
                                viewModel.openLibraryOptions(LibraryOptionsTab.SORT)
                            },
                            onPillBoundsChanged = { bounds ->
                                pillBoundsInRoot = bounds
                            },
                            onLibraryTabBoundsChanged = { bounds ->
                                libraryTabBoundsInRoot = bounds
                            },
                            onBarHeightChanged = { bottomBarHeightPx = it },
                            trailingContent = {
                                AnimatedVisibility(
                                    visible = selectedTabRow == 1 && !selectionMode,
                                    enter = fadeIn(tween(200)) +
                                        scaleIn(tween(200), initialScale = 0.8f) +
                                        expandHorizontally(expandFrom = Alignment.Start, clip = false),
                                    exit = fadeOut(tween(150)) +
                                        scaleOut(tween(150), targetScale = 0.8f) +
                                        shrinkHorizontally(shrinkTowards = Alignment.Start, clip = false),
                                ) {
                                    LibraryInlineAddFab(
                                        isExpanded = fabExpanded,
                                        onToggleExpand = { fabExpanded = !fabExpanded },
                                        showHighlight = guideActive,
                                    )
                                }
                            },
                        )
                    }
                },
                floatingActionButton = {
                    if (selectedTabRow == 1 && selectionMode) {
                        val isSnackbarVisible by remember {
                            derivedStateOf { snackbarHostState.currentSnackbarData != null }
                        }
                        val fabOffset by animateDpAsState(
                            //60dp的snackbar的高度 + 8dp + 8dp 的间隔
                            targetValue = if (isSnackbarVisible) 76.dp else 0.dp,
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                            label = "fabSnackbarOffset"
                        )

                        Box(modifier = Modifier.offset {
                            IntOffset(0, with(density) { -fabOffset.roundToPx() })
                        }) {
                            SelectionFabMenu(
                                isExpanded = selectionFabExpanded,
                                onExpandChange = { selectionFabExpanded = it },
                                allFavorited = selectedBooks.isNotEmpty() &&
                                    selectedBooks.all { it.isFavorite },
                                canEdit = selectedBooks.size == 1,
                                onEditBook = {
                                    selectionFabExpanded = false
                                    showMetadataModal = true
                                },
                                onToggleFavorite = {
                                    selectionFabExpanded = false
                                    viewModel.toggleFavorite(selectedBooks)
                                    viewModel.clearBookSelection()
                                },
                                onMoveToShelf = {
                                    selectionFabExpanded = false
                                    showShelfPickerDialog = true
                                },
                                onDelete = {
                                    selectionFabExpanded = false
                                    showDeleteConfirmDialog = true
                                },
                                onClose = {
                                    selectionFabExpanded = false
                                    viewModel.clearBookSelection()
                                }
                            )
                        }
                    }
                },
                snackbarHost = { },
                containerColor = Color.Transparent,
                contentColor = Color.Transparent,
                contentWindowInsets = WindowInsets.statusBarsIgnoringVisibility
                    .union(WindowInsets.navigationBarsIgnoringVisibility)
                    .union(WindowInsets.displayCutout),
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize()) {
                    if (selectedTabRow < 0) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            ExpressiveLoadingIndicator()
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            val tabTrack = remember {
                                intArrayOf(selectedTabRow, selectedTabRow, if (isActiveRoute) 1 else 0)
                            }
                            if (!isActiveRoute || tabTrack[2] == 0) {
                                tabTrack[0] = selectedTabRow
                                tabTrack[1] = selectedTabRow
                                tabTrack[2] = if (isActiveRoute) 1 else 0
                            } else if (selectedTabRow != tabTrack[1]) {
                                tabTrack[0] = tabTrack[1]
                                tabTrack[1] = selectedTabRow
                            }
                            val previousTabRow = tabTrack[0]
                            val transitionDirection = if (selectedTabRow >= previousTabRow) 1f else -1f

                            if (0 in effectiveVisitedTabs) {
                                PersistentTabLayer(
                                    tabIndex = 0,
                                    selectedTabRow = selectedTabRow,
                                    previousTabRow = previousTabRow,
                                    transitionDirection = transitionDirection,
                                    isActiveRoute = isActiveRoute,
                                ) {
                                    var isBookOpen by rememberSaveable { mutableStateOf(false) }
                                    LaunchedEffect(isBookOpen) {
                                        if (isBookOpen) {
                                            delay(500)
                                            isBookOpen = false
                                        }
                                    }
                                    val openReaderForBook: (com.wxn.base.bean.Book, Boolean) -> Unit = { book, autoListen ->
                                        if (!isBookOpen) {
                                            isBookOpen = true
                                            val liveRect = com.wxn.reader.navigation.BookTransitionState.resolveTargetRect(book.id)
                                            com.wxn.reader.navigation.BookTransitionState.prepareOpen(
                                                bookId = book.id,
                                                coverPath = book.coverImage,
                                                title = book.title,
                                                fileType = book.fileType,
                                                filePath = book.filePath,
                                                sourceRect = liveRect,
                                            )
                                            viewModel.openBookWithAccessCheckAsync(book) {
                                                val ft = com.wxn.reader.data.dto.FileType.stringToFileType(book.fileType)
                                                if (autoListen && ft != com.wxn.reader.data.dto.FileType.PDF && ft != com.wxn.reader.data.dto.FileType.AUDIOBOOK) {
                                                    com.wxn.reader.presentation.mainReader.MainReadViewModel.requestAutoListen(book.id)
                                                } else {
                                                    com.wxn.reader.presentation.mainReader.MainReadViewModel.clearAutoListen()
                                                }
                                                viewModel.recordBookOpenedImmediate(book, "Home")
                                                val route = buildReaderRoute(
                                                    book.id,
                                                    book.fileType,
                                                    book.filePath,
                                                    book.coverImage,
                                                    title = book.title,
                                                    author = book.author,
                                                )
                                                navController.navigate(route)
                                            }
                                        }
                                    }
                                    HomeOverviewPanel(
                                        contentPadding = innerPadding,
                                        onOpenBook = { book -> openReaderForBook(book, false) },
                                        onListenBook = { book ->
                                            val isAudioActiveForThisBook =
                                                ttsState.bookId == book.id &&
                                                    ttsState.ttsPlayerStatus != TtsPlaybackStatus.IDLE
                                            if (isAudioActiveForThisBook) {
                                                viewModel.toggleTtsPlayPause()
                                            } else {
                                                openReaderForBook(book, true)
                                            }
                                        },
                                        onImportClick = {
                                            viewModel.updateCurrentTabRow(1)
                                        },
                                        onNavigateToStatistics = {
                                            navController.navigate(Screens.StatisticsScreen.route)
                                        },
                                        activeAudioBookId = if (ttsState.ttsPlayerStatus != TtsPlaybackStatus.IDLE) ttsState.bookId else -1L,
                                        isAudioPlaying = ttsState.ttsPlayerStatus.isPlaying,
                                        listState = homeListState,
                                        extraBottomPadding = miniBarHeightDp,
                                        showRecentlyRead = expressiveExtras.showHomeRecentlyRead,
                                        showReadingHabits = expressiveExtras.showHomeReadingHabits,
                                        showGreeting = expressiveExtras.showHomeGreeting,
                                    )
                                }
                            }
                            if (1 in effectiveVisitedTabs) {
                                PersistentTabLayer(
                                    tabIndex = 1,
                                    selectedTabRow = selectedTabRow,
                                    previousTabRow = previousTabRow,
                                    transitionDirection = transitionDirection,
                                    isActiveRoute = isActiveRoute,
                                ) {
                                    HomeShelfsPanel(
                                        innerPadding = innerPadding,
                                        pagerState = pagerState,
                                        viewModel = viewModel,
                                        extraBottomPadding = miniBarHeightDp,
                                        gridState = libraryGridState,
                                        listState = libraryListState,
                                        collapseProgress = libraryCollapseProgress,
                                    )
                                }
                            }
                            if (2 in effectiveVisitedTabs) {
                                // Persistent mounting keeps Mine's Hilt ViewModels alive after first visit
                                // without paying cold-startup cost before Mine is opened.
                                PersistentTabLayer(
                                    tabIndex = 2,
                                    selectedTabRow = selectedTabRow,
                                    previousTabRow = previousTabRow,
                                    transitionDirection = transitionDirection,
                                    isActiveRoute = isActiveRoute,
                                ) {
                                    HomeMinePanel(
                                        innerPadding = innerPadding,
                                        viewModel = viewModel,
                                        extraBottomPadding = miniBarHeightDp,
                                        listState = mineListState,
                                    )
                                }
                            }
                        }
                    }
                    val scrimAlpha by animateFloatAsState(
                        targetValue = if (isActiveRoute && (fabExpanded || showLibraryOptionsModal)) 0.16f else 0f,
                        animationSpec = tween(durationMillis = 300),
                        label = "scrimAlpha"
                    )
                    if (scrimAlpha > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.scrim.copy(alpha = scrimAlpha))
                                .pointerInput(Unit) {
                                    detectTapGestures {
                                        if (!selectionMode) {
                                            fabExpanded = false
                                        }
                                        if (showLibraryOptionsModal) {
                                            viewModel.dismissLibraryOptions()
                                        }
                                    }
                                }
                        )
                    }
                }
            }

            //单本书籍导入时，snackbar显示加载状态
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = overlayAboveMiniBarClearance) // 悬浮胶囊高度 + 间距
            ) { data ->
                Snackbar(
                    action = {
                        TextButton(onClick = { data.dismiss() }) {
                            Text(stringResource(R.string.dismiss))
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Text(data.visuals.message, maxLines = 2)
                }
            }

            // One-time subtle swipe-up hint pill anchored directly above the Library tab
            val isSwipeHintVisible = showLibrarySwipeHint == true &&
                !selectionMode &&
                !fabExpanded &&
                !showLibraryOptionsModal &&
                !isMiniBarVisible &&
                selectedTabRow >= 0 &&
                pillBoundsInRoot != Rect.Zero &&
                libraryTabBoundsInRoot != Rect.Zero &&
                rootSize != IntSize.Zero

            if (pillBoundsInRoot != Rect.Zero && libraryTabBoundsInRoot != Rect.Zero && rootSize != IntSize.Zero) {
                val hintDensity = LocalDensity.current
                val hintGapPx = with(hintDensity) { 10.dp.toPx() }
                val rootBottomInRoot = rootTopLeftInRoot.y + rootSize.height
                val rootCenterXInRoot = rootTopLeftInRoot.x + rootSize.width / 2f
                val hintBottomOffsetPx = (rootBottomInRoot - pillBoundsInRoot.top + hintGapPx)
                    .roundToInt()
                    .coerceAtLeast(0)
                val maxHorizShift = (rootSize.width / 6f).roundToInt()
                val hintHorizontalOffsetPx = (libraryTabBoundsInRoot.center.x - rootCenterXInRoot)
                    .roundToInt()
                    .coerceIn(-maxHorizShift, maxHorizShift)

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset { IntOffset(hintHorizontalOffsetPx, -hintBottomOffsetPx) },
                ) {
                    AnimatedVisibility(
                        visible = isSwipeHintVisible,
                        enter = fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                            slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it / 3 },
                        exit = fadeOut(tween(180)) +
                            slideOutVertically(tween(180)) { it / 3 },
                    ) {
                        LibrarySwipeHintPill(
                            onDismiss = { viewModel.markLibrarySwipeHintShown() },
                        )
                    }
                }
            }

            if (selectedTabRow == 1 && !selectionMode) {
                val isSnackbarVisible by remember {
                    derivedStateOf { snackbarHostState.currentSnackbarData != null }
                }
                val fabOffset by animateDpAsState(
                    targetValue = if (isSnackbarVisible) 76.dp else 0.dp,
                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                    label = "fabSpeedDialSnackbarOffset"
                )

                LibraryFabSpeedDialMenu(
                    isExpanded = fabExpanded,
                    onDismiss = { fabExpanded = false },
                    onCreateNewFileClick = { showCreateNewFileDialog = true },
                    onImportFileClick = {
                        try {
                            importFileLauncher.launch(
                                arrayOf(
                                    "application/epub+zip",
                                    "application/pdf",
                                    "application/x-mobipocket-ebook",
                                    "application/vnd.amazon.mobi8-ebook",
                                    "text/markdown",
                                    "text/x-markdown",
                                    "text/plain",
                                    "text/html",
                                    "application/xhtml+xml",
                                    "audio/mpeg",
                                    "audio/mp4",
                                    "audio/aac",
                                    "*/*"
                                )
                            )
                        } catch (_: ActivityNotFoundException) {
                            ToastUtil.show(R.string.no_file_manager_found)
                        }
                    },
                    onAddScanDirClick = { showSelectDirectoryDialog = true },
                    onOpdsClick = {
                        navController.navigateToScreen(
                            Screens.OpdsCatalogListScreen.route
                        )
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = overlayAboveMiniBarClearance + fabOffset),
                )

                if (shouldShowGuide || guideFading) {
                    FabGuideTooltip(
                        alpha = guideAlpha,
                        interactive = guideActive,
                        bottomOffset = overlayAboveMiniBarClearance,
                        onDismiss = { guideFading = true },
                    )
                }
            }

            LibraryOptionsModal(
                visible = showLibraryOptionsModal,
                openRequestId = libraryOptionsOpenRequestId,
                appPreferences = appPreferences!!,
                viewModel = viewModel,
                initialTab = libraryOptionsInitialTab,
                bottomClearance = floatingBottomClearance,
                onDismiss = {
                    viewModel.dismissLibraryOptions()
                },
            )

            val smartFilterState by viewModel.filterState.collectAsStateWithLifecycle()
            val smartFilterOptions by viewModel.filterOptions.collectAsStateWithLifecycle()
            var showAddShelfFromFilter by remember { mutableStateOf(false) }
            var newShelfNameFromFilter by remember { mutableStateOf("") }

            if (showAddShelfFromFilter) {
                com.wxn.reader.presentation.sharedComponents.dialogs.AddShelfDialog(
                    newShelfName = newShelfNameFromFilter,
                    onShelfNameChange = { newShelfNameFromFilter = it },
                    shelves = shelves.map { it.name },
                    onAddShelf = { trimmedName ->
                        val trimmed = trimmedName.trim()
                        if (trimmed.isNotEmpty()) {
                            viewModel.addShelf(trimmed)
                        }
                        showAddShelfFromFilter = false
                        newShelfNameFromFilter = ""
                    },
                    onDismiss = {
                        showAddShelfFromFilter = false
                        newShelfNameFromFilter = ""
                    },
                )
            }

            com.wxn.reader.presentation.sharedComponents.FloatingMenuCard(
                visible = showSmartFilterSheet,
                onDismiss = { showSmartFilterSheet = false },
                bottomClearance = floatingBottomClearance,
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                compactHeightFraction = 0.45f,
                maxHeightFraction = 0.72f,
                header = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.lib_filter_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (!smartFilterState.isEmpty) {
                            androidx.compose.material3.TextButton(
                                onClick = { viewModel.clearLibraryFilters() },
                            ) {
                                Text(text = stringResource(R.string.lib_filter_clear))
                            }
                        }
                    }
                },
            ) {
                val showFormatSection = smartFilterOptions.availableFormats.size > 1
                val showOriginSection = smartFilterOptions.availableOrigins.size >= 2
                val showAudioSection = smartFilterOptions.hasOfflineAudioBooks
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (showFormatSection) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.lib_filter_format),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                            )
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                smartFilterOptions.availableFormats.forEach { fmt ->
                                    val selected = fmt in smartFilterState.formats
                                    androidx.compose.material3.FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.toggleFormatFilter(fmt) },
                                        label = { Text(fmt) },
                                    )
                                }
                            }
                        }
                    }
                    if (showOriginSection) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.lib_filter_origin),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                            )
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                smartFilterOptions.availableOrigins.forEach { origin ->
                                    val selected = origin in smartFilterState.origins
                                    androidx.compose.material3.FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.toggleOriginFilter(origin) },
                                        label = { Text(origin) },
                                    )
                                }
                            }
                        }
                    }
                    if (showAudioSection) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.lib_filter_audio),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                            )
                            androidx.compose.material3.FilterChip(
                                selected = smartFilterState.offlineAudioOnly,
                                onClick = { viewModel.toggleOfflineAudioFilter() },
                                label = { Text(stringResource(R.string.lib_filter_offline_audio)) },
                            )
                        }
                    }
                    if (!showFormatSection && !showOriginSection && !showAudioSection) {
                        Text(
                            text = "Add a few more books to filter by format, source, or offline audio.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = {
                                showSmartFilterSheet = false
                                showAddShelfFromFilter = true
                            },
                            shape = CircleShape,
                        ) {
                            Text(text = stringResource(R.string.lib_add_shelf_pill))
                        }
                        Button(
                            onClick = { showSmartFilterSheet = false },
                            shape = CircleShape,
                        ) {
                            Text(text = "Done")
                        }
                    }
                }
            }

            // Docked Now Playing Mini-Bar pill & Pill-to-Sheet morphing container (Home, Library & Mine)
            val uiLabState by com.wxn.reader.data.source.local.UiLabPreferences.state.collectAsStateWithLifecycle()
            val expressiveExtras by com.wxn.reader.data.model.ExpressiveThemePrefsStore.observe(LocalContext.current).collectAsStateWithLifecycle()
            val coverSeedEnabled = if (com.wxn.reader.BuildConfig.ENABLE_UI_LAB && uiLabState.unlocked) {
                uiLabState.coverSeedMode != com.wxn.reader.data.source.local.CoverSeedModePref.OFF
            } else {
                expressiveExtras.coverArtSeedEnabled
            }
            AnimatedVisibility(
                visible = isMiniBarVisible,
                enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 2 },
                exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 2 },
                modifier = Modifier.fillMaxSize(),
            ) {
                MiniNowPlayingBar(
                    ttsState = ttsState,
                    bottomClearance = floatingBottomClearance,
                    onPillHeightChanged = { miniBarHeightPx = it },
                    onTogglePlayPause = { viewModel.toggleTtsPlayPause() },
                    onClose = { viewModel.stopTtsFromMiniBar() },
                    onSkipPrev = { viewModel.skipPrevTts() },
                    onSkipNext = { viewModel.skipNextTts() },
                    onSpeedChange = { viewModel.setTtsSpeed(it) },
                    onScrubFinished = { viewModel.seekTtsToProgress(it) },
                    onSeekToSentence = { viewModel.seekTtsToSentence(it) },
                    onRememberSheetMode = { viewModel.updateNowPlayingLastSheetMode(it) },
                    playerButtonStyle = ttsPreferences.playerButtonStyle,
                    miniBarControlStyle = ttsPreferences.miniBarControlStyle,
                    hasGeminiKeys = hasGeminiKeys,
                    endOfChapterSleepArmed = endOfChapterSleepArmed,
                    coverSeedEnabled = coverSeedEnabled,
                    onSelectEngine = { viewModel.setOuterPlayerEngine(it) },
                    onSelectGeminiModel = { viewModel.setOuterPlayerGeminiModel(it) },
                    onSelectGeminiVoice = { viewModel.setOuterPlayerGeminiVoice(it) },
                    onSelectEdgeVoice = { viewModel.setOuterPlayerEdgeVoice(it) },
                    onSelectSleepMinutes = { viewModel.setOuterPlayerSleepMinutes(it) },
                    onSelectSleepEndOfChapter = { viewModel.setOuterPlayerSleepEndOfChapter() },
                    onExpandProgressChanged = { outerExpandProgress = it },
                    onReadAlong = {
                        viewModel.openReadAlongBook { route ->
                            navController.navigate(route)
                        }
                    },
                )
            }

            //目录导入书籍时，全屏遮罩显示加载进度
            ImportOverlay(
                importState = importProgress,
                onDismiss = { viewModel.dismissImportDialog() }
            )

            if (showShelfPickerDialog) {
                ShelfPickerDialog(
                    selectedBooks = selectedBooks,
                    shelves = shelves,
                    viewModel = viewModel,
                    onCancel = {
                        showShelfPickerDialog = false
                    },
                    onConfirm = {
                        showShelfPickerDialog = false
                        viewModel.clearBookSelection()
                    },
                    onNavigateToShelves = {
                        showShelfPickerDialog = false
                        navController.navigateToScreen(Screens.ShelvesScreen.route)
                    },
                )
            }

            if (showDeleteConfirmDialog) {
                DeleteConfirmDialog(
                    onCancel = {
                        showDeleteConfirmDialog = false
                    },
                    onDismiss = {
                        showDeleteConfirmDialog = false
                        viewModel.clearBookSelection()
                    },
                    onConfirm = {
                        viewModel.removeBooks(selectedBooks)
                        showDeleteConfirmDialog = false
                        viewModel.clearBookSelection()
                    },
                )
            }

            // 好评引导弹窗：D4 仅在首页/书库 tab 显示（防止读完书跳详情页时弹窗错位）
            if (showReviewPrompt && selectedTabRow in 0..1) {
                val context = androidx.compose.ui.platform.LocalContext.current
                com.wxn.reader.presentation.home.components.ReviewPromptDialog(
                    onRate = {
                        viewModel.onRateClick(context as androidx.activity.ComponentActivity)
                    },
                    onFeedback = {
                        viewModel.onFeedbackClick()
                        navController.navigate(Screens.FeedbackScreen.route)
                    },
                    onLater = { viewModel.onLaterClick() },
                    onDismiss = { viewModel.onDismissClick() },
                )
            }
        }
    } else {
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
    }

    if (showSelectDirectoryDialog) {
        AlertDialog(
            onDismissRequest = { showSelectDirectoryDialog = false },
            title = { Text(stringResource(R.string.select_directory)) },
            text = { Text(stringResource(R.string.choose_a_directory_to_add_to_the_scan_list)) },
            confirmButton = {
                Button(onClick = {
                    showSelectDirectoryDialog = false
                    try {
                        getDirectoryPermissionLauncher.launch(null)
                    } catch (_: ActivityNotFoundException) {
                        ToastUtil.show(R.string.no_file_manager_found)
                    }
                }) {
                    Text(stringResource(R.string.select))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSelectDirectoryDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showCreateNewFileDialog) {
        var newFileName by remember { mutableStateOf("") }
        var selectedExtension by remember { mutableStateOf("md") }
        var isCreatingNewFile by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = {
                if (!isCreatingNewFile) showCreateNewFileDialog = false
            },
            title = { Text("New File") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                ) {
                    androidx.compose.material3.OutlinedTextField(
                        value = newFileName,
                        onValueChange = { newFileName = it },
                        label = { Text("File name") },
                        placeholder = { Text("Untitled Note") },
                        singleLine = true,
                        enabled = !isCreatingNewFile,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("md" to ".md", "txt" to ".txt").forEach { (ext, label) ->
                            val selected = selectedExtension == ext
                            Surface(
                                onClick = { if (!isCreatingNewFile) selectedExtension = ext },
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                border = androidx.compose.foundation.BorderStroke(
                                    width = 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    },
                                ),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isCreatingNewFile,
                    onClick = {
                        isCreatingNewFile = true
                        viewModel.createNewBookFile(
                            rawTitle = newFileName,
                            extension = selectedExtension,
                            onRouteReady = { route ->
                                isCreatingNewFile = false
                                showCreateNewFileDialog = false
                                navController.navigate(route)
                            },
                            onError = {
                                isCreatingNewFile = false
                            },
                        )
                    },
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isCreatingNewFile,
                    onClick = { showCreateNewFileDialog = false },
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    LaunchedEffect(lastOpenBookRoute) {
        if (lastOpenBookRoute.isNotEmpty()) {
            navController.navigate(lastOpenBookRoute)
            viewModel.resetLastBookOpenRoute()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearBookSelection()
        }
    }
}

@Composable
private fun FabGuideTooltip(
    alpha: Float,
    interactive: Boolean,
    bottomOffset: androidx.compose.ui.unit.Dp = 112.dp,
    onDismiss: () -> Unit,
) {
    Popup(
        alignment = Alignment.BottomEnd,
        offset = IntOffset(0, with(LocalDensity.current) { -bottomOffset.roundToPx() }),
        properties = PopupProperties(
            focusable = interactive,
            dismissOnBackPress = interactive,
            dismissOnClickOutside = interactive,
        ),
        onDismissRequest = { if (interactive) onDismiss() }
    ) {
        Surface(
            modifier = Modifier
                .width(260.dp)
                .wrapContentHeight()
                .padding(end = 16.dp)
                .graphicsLayer { this.alpha = alpha },
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            shadowElevation = if (alpha > 0.01f) 8.dp else 0.dp,
            tonalElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.fab_guide_tap_to_add_books),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.fab_guide_add_books_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable fun PageBackground(viewModel: HomeViewModel) {
    val themePreferences by viewModel.themePreferences.collectAsStateWithLifecycle()

    if (!themePreferences?.homeBackgroundImage.isNullOrEmpty()) { //自定义背景
        Image(
            painter = rememberAsyncImagePainter(themePreferences?.homeBackgroundImage),
            contentDescription = "Book cover",
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.7f),
            contentScale = ContentScale.Crop
        )
        val bgColor = MaterialTheme.colorScheme.background
        val gradientBrush = remember(bgColor) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    bgColor.copy(alpha = 0.5f),
                    bgColor
                ),
                startY = 0f,
                endY = 2000f
            )
        }
        // Gradient overlay
        Box(                    //默认背景
            modifier = Modifier.fillMaxSize()
                .background(brush = gradientBrush)
        )
    } else {
        //默认纯色背景
        Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
    }
}

@Composable
private fun PersistentTabLayer(
    tabIndex: Int,
    selectedTabRow: Int,
    previousTabRow: Int,
    transitionDirection: Float,
    isActiveRoute: Boolean,
    content: @Composable () -> Unit,
) {
    val isActive = selectedTabRow == tabIndex
    val isActualSwitch = isActiveRoute &&
        previousTabRow in 0..2 &&
        selectedTabRow in 0..2 &&
        previousTabRow != selectedTabRow
    val isOutgoing = isActualSwitch && tabIndex == previousTabRow
    val slideProgress = remember {
        Animatable(if (isActive && !isActualSwitch) 1f else 0f)
    }
    var isOutgoingVisible by remember { mutableStateOf(false) }

    LaunchedEffect(selectedTabRow, isActiveRoute) {
        when {
            !isActiveRoute -> {
                isOutgoingVisible = false
                slideProgress.snapTo(if (isActive) 1f else 0f)
            }
            isActive && isActualSwitch -> {
                isOutgoingVisible = false
                slideProgress.snapTo(0f)
                slideProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.90f, stiffness = 460f),
                )
            }
            isActive -> {
                isOutgoingVisible = false
                slideProgress.snapTo(1f)
            }
            isOutgoing -> {
                isOutgoingVisible = true
                if (slideProgress.value < 0.01f) {
                    slideProgress.snapTo(1f)
                }
                try {
                    slideProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 220, easing = M3Motion.EmphasizedDecelerate),
                    )
                } finally {
                    isOutgoingVisible = false
                }
            }
            else -> {
                isOutgoingVisible = false
                slideProgress.snapTo(0f)
            }
        }
    }

    val shouldRender = isActive || isOutgoingVisible
    val bgColor = MaterialTheme.colorScheme.background

    Box(
        modifier = Modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                if (shouldRender) {
                    layout(placeable.width, placeable.height) {
                        placeable.place(0, 0)
                    }
                } else {
                    layout(0, 0) {}
                }
            }
            .zIndex(
                when {
                    isActive -> 2f
                    isOutgoingVisible -> 1f
                    else -> 0f
                }
            )
            .graphicsLayer {
                if (!shouldRender) {
                    alpha = 0f
                    translationX = 0f
                    return@graphicsLayer
                }
                val p = slideProgress.value.coerceIn(0f, 1f)
                alpha = 1f
                translationX = if (isActive) {
                    (1f - p) * transitionDirection * 32f * density
                } else {
                    -(1f - p) * transitionDirection * 16f * density
                }
            }
            .then(
                if (shouldRender) {
                    Modifier.background(bgColor)
                } else {
                    Modifier
                }
            )
            .then(
                if (!isActive) {
                    Modifier
                        .clearAndSetSemantics {}
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                                }
                            }
                        }
                } else {
                    Modifier
                }
            ),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            com.wxn.reader.navigation.LocalIsCoverTabActive provides isActive,
        ) {
            content()
        }
    }
}