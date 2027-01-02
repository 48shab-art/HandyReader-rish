package com.wxn.reader.presentation.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.wxn.base.bean.Book
import com.wxn.base.util.Logger
import com.wxn.reader.R
import com.wxn.reader.data.model.Layout
import com.wxn.reader.navigation.BookTransitionState
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.buildReaderRoute
import com.wxn.reader.presentation.bookDetails.components.EditMetadataModal
import com.wxn.reader.presentation.home.components.GridLayout
import com.wxn.reader.presentation.home.components.ListLayout
import com.wxn.reader.presentation.sharedComponents.Shelves
import com.wxn.reader.presentation.sharedComponents.dialogs.AddShelfDialog
import kotlin.math.roundToInt


@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeShelfsPanel(
    innerPadding: PaddingValues,
    pagerState: PagerState,
    viewModel: HomeViewModel,
    extraBottomPadding: Dp = 0.dp,
    gridState: LazyGridState = rememberLazyGridState(),
    listState: LazyListState = rememberLazyListState(),
    collapseProgress: Float = 0f,
) {
    var selectedTab by viewModel.selectedTab
    val shelves by viewModel.shelves.collectAsStateWithLifecycle()
    val selectionMode by viewModel.selectionMode.collectAsStateWithLifecycle()
    val autoShelves by viewModel.smartAutoShelves.collectAsStateWithLifecycle()
    val selectedAutoShelfId by viewModel.selectedAutoShelfId.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()

    val selectedBooks by viewModel.selectedBooks.collectAsStateWithLifecycle()
    val appPreferences by viewModel.appPreferences.collectAsStateWithLifecycle()

    var showMetadataModal by viewModel.showMetadataModal

    var showAddShelfDialog by remember { mutableStateOf(false) }
    var newShelfName by remember { mutableStateOf("") }

    if (appPreferences != null) {
        val layoutDirection = LocalLayoutDirection.current
        val density = LocalDensity.current
        val navBarBottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
        val statusBarTop = WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout)
            .asPaddingValues().calculateTopPadding()
        val headerTop = innerPadding.calculateTopPadding().coerceAtLeast(statusBarTop + 64.dp)
        val bottomInsetPadding = innerPadding.calculateBottomPadding()
            .coerceAtLeast(110.dp + navBarBottom) + extraBottomPadding
        val largeHeadingHeightDp = 48.dp
        val effectiveCollapse = if (selectionMode) 1f else collapseProgress.coerceIn(0f, 1f)
        val scrollFadeAlpha = if (selectionMode) {
            if (collapseProgress > 0.02f) ((collapseProgress - 0.02f) / 0.40f).coerceIn(0f, 1f) else 0f
        } else {
            ((collapseProgress - 0.04f) / 0.46f).coerceIn(0f, 1f)
        }
        var headerRowHeightPx by remember { mutableIntStateOf(0) }
        var shelvesHeightPx by remember { mutableIntStateOf(0) }
        val headerRowHeightDp = if (headerRowHeightPx > 0) {
            with(density) { headerRowHeightPx.toDp() }.coerceAtLeast(headerTop)
        } else {
            headerTop
        }
        val hasVisibleShelfChips = shelves.isNotEmpty() || autoShelves.isNotEmpty() || !filterState.isEmpty
        val shelvesHeightDp = if (!hasVisibleShelfChips) {
            0.dp
        } else if (shelvesHeightPx > 0) {
            with(density) { shelvesHeightPx.toDp() }
        } else {
            50.dp
        }
        val restHeaderHeight = if (selectionMode) {
            headerTop
        } else {
            headerRowHeightDp + shelvesHeightDp + (if (hasVisibleShelfChips) 2.dp else 0.dp)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                )
        ) {
            val isAddingBook by viewModel.isAddingBooks.collectAsState()
            androidx.compose.runtime.CompositionLocalProvider(
                com.wxn.reader.navigation.LocalCoverSlotPriority provides com.wxn.reader.navigation.CoverSlotPriority.SHELF,
            ) {
                HorizontalPager(
                    userScrollEnabled = !isAddingBook,
                    state = pagerState,
                    modifier = Modifier.fillMaxSize()
                ) { index ->
                    Logger.d("HomeScreen:index=$index")
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (index) {
                            else -> {
                                HomeMainPanel(
                                    viewModel = viewModel,
                                    topPadding = restHeaderHeight,
                                    bottomPadding = bottomInsetPadding,
                                    gridState = gridState,
                                    listState = listState,
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = headerTop)
                            .onSizeChanged { headerRowHeightPx = it.height }
                            .padding(
                                start = 20.dp,
                                end = 20.dp,
                                top = statusBarTop + 6.dp,
                                bottom = 10.dp,
                            ),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (!selectionMode) {
                            Text(
                                text = stringResource(R.string.library),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 32.sp,
                                    lineHeight = 38.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp,
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                modifier = Modifier
                                    .defaultMinSize(minHeight = largeHeadingHeightDp)
                                    .graphicsLayer {
                                        // Fade out completely before CustomTopAppBar's compact title starts fading in (0.35f).
                                        alpha = (1f - effectiveCollapse * 2.5f).coerceIn(0f, 1f)
                                        translationY = -effectiveCollapse * 8.dp.toPx()
                                    },
                            )
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = !selectionMode && hasVisibleShelfChips,
                        enter = fadeIn(tween(180)) + expandVertically(tween(200)),
                        exit = fadeOut(tween(140)) + shrinkVertically(tween(160)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { shelvesHeightPx = it.height },
                    ) {
                        Shelves(
                            appPreferences = appPreferences!!,
                            shelves = shelves,
                            selectedTab = selectedTab,
                            autoShelves = autoShelves,
                            selectedAutoShelfId = selectedAutoShelfId,
                            filterState = filterState,
                            onAllSelected = {
                                viewModel.selectAllTab()
                            },
                            onTabSelected = { index ->
                                selectedTab = index
                            },
                            onAutoShelfSelected = { autoShelf ->
                                viewModel.selectAutoShelf(autoShelf)
                            },
                            onDismissAutoShelf = { autoShelf ->
                                viewModel.dismissAutoShelf(autoShelf)
                            },
                            onSaveAutoShelfAsShelf = { autoShelf ->
                                viewModel.saveAutoShelfAsShelf(autoShelf)
                            },
                            onRemoveFormatFilter = { fmt ->
                                viewModel.toggleFormatFilter(fmt)
                            },
                            onRemoveOriginFilter = { origin ->
                                viewModel.toggleOriginFilter(origin)
                            },
                            onRemoveOfflineAudioFilter = {
                                viewModel.toggleOfflineAudioFilter()
                            },
                            onShowAddShelfDialog = {
                                viewModel.clearBookSelection()
                                showAddShelfDialog = true
                            }
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .graphicsLayer { alpha = scrollFadeAlpha }
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.background,
                                    Color.Transparent,
                                )
                            )
                        ),
                )
            }
        }

        var fullBookForEdit by remember { mutableStateOf<Book?>(null) }
        LaunchedEffect(showMetadataModal, selectedBooks) {
            val books = selectedBooks
            if (showMetadataModal && books.isNotEmpty()) {
                fullBookForEdit = viewModel.getFullBookById(books[0].id)
            } else {
                fullBookForEdit = null
            }
        }
        if (showMetadataModal && fullBookForEdit != null) {
            EditMetadataModal(
                book = fullBookForEdit,
                onDismiss = {
                    showMetadataModal = false
                    viewModel.clearBookSelection()
                }
            )
        }
    }

    if (showAddShelfDialog) {
        AddShelfDialog(
            newShelfName = newShelfName,
            onShelfNameChange = { newShelfName = it },
            shelves = listOf("All Books") + shelves.map { it.name },
            onAddShelf = {
                viewModel.addShelf(newShelfName)
            },
            onDismiss = {
                showAddShelfDialog = false
            }
        )
    }
}

@Composable
fun HomeMainPanel(
    viewModel: HomeViewModel,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    gridState: LazyGridState = rememberLazyGridState(),
    listState: LazyListState = rememberLazyListState(),
) {
    val appPreferences by viewModel.appPreferences.collectAsStateWithLifecycle()
    val selectionMode by viewModel.selectionMode.collectAsStateWithLifecycle()
    val isAddingBooks by viewModel.isAddingBooks.collectAsStateWithLifecycle()

    // Read WITHOUT clearing here — cleared ONLY when user actively taps a bottom navigation tab.
    val returningFromBook = remember { BookTransitionState.isReturningFromBook }
    var visible by remember { mutableStateOf(returningFromBook) }

    LaunchedEffect(Unit) {
        visible = true
    }

    val slideInAnimationSpec = tween<IntOffset>(durationMillis = 300)
    val tweenInAnimationSpec = tween<Float>(durationMillis = 300)

    var isBookOpen by remember { mutableStateOf(false) }
    LaunchedEffect(isBookOpen) {
        if (isBookOpen) {
            kotlinx.coroutines.delay(500L)
            isBookOpen = false
        }
    }
    val navController: NavHostController = LocalNavController.current

    fun openBook(openedBook: Book) {
        if (!isBookOpen) {
            if (!viewModel.openBookWithAccessCheck(openedBook)) {
                return
            }
            val navigateToBook = {
                isBookOpen = true
                BookTransitionState.isReturningFromBook = true
                viewModel.recordBookOpenedImmediate(openedBook, "Library")
                val route = buildReaderRoute(
                    openedBook.id,
                    openedBook.fileType,
                    openedBook.filePath,
                    openedBook.coverImage,
                    title = openedBook.title,
                    author = openedBook.author
                )
                Logger.d("OpenBook::isBookOpen=$isBookOpen,book.fileType=${openedBook.fileType},id=${openedBook.id},route=$route")
                if (route.isNotEmpty()) {
                    navController.navigate(route = route)
                }
            }
            navigateToBook()
        }
    }

    if (appPreferences != null) {
        val isGrid = appPreferences!!.homeLayout == Layout.Grid || appPreferences!!.homeLayout == Layout.CoverOnly
        if (returningFromBook) {
            if (isGrid) {
                GridLayout(
                    clearSearch = { viewModel.updateSearchQuery("") },
                    selectionMode = selectionMode,
                    toggleSelection = { viewModel.toggleBookSelection(it) },
                    viewModel = viewModel,
                    isLoading = isAddingBooks,
                    appPreferences = appPreferences!!,
                    openBook = ::openBook,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                    gridState = gridState,
                )
            } else {
                ListLayout(
                    clearSearch = { viewModel.updateSearchQuery("") },
                    selectionMode = selectionMode,
                    toggleSelection = { viewModel.toggleBookSelection(it) },
                    viewModel = viewModel,
                    isLoading = isAddingBooks,
                    appPreferences = appPreferences!!,
                    openBook = ::openBook,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                    listState = listState,
                )
            }
        } else if (isGrid) {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tweenInAnimationSpec) + slideInVertically(
                    animationSpec = slideInAnimationSpec,
                    initialOffsetY = { it })
            ) {
                GridLayout(
                    clearSearch = { viewModel.updateSearchQuery("") },
                    selectionMode = selectionMode,
                    toggleSelection = { viewModel.toggleBookSelection(it) },
                    viewModel = viewModel,
                    isLoading = isAddingBooks,
                    appPreferences = appPreferences!!,
                    openBook = ::openBook,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                    gridState = gridState,
                )
            }
        } else {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tweenInAnimationSpec) + slideInVertically(
                    animationSpec = slideInAnimationSpec,
                    initialOffsetY = { it })
            ) {
                ListLayout(
                    clearSearch = { viewModel.updateSearchQuery("") },
                    selectionMode = selectionMode,
                    toggleSelection = { viewModel.toggleBookSelection(it) },
                    viewModel = viewModel,
                    isLoading = isAddingBooks,
                    appPreferences = appPreferences!!,
                    openBook = ::openBook,
                    topPadding = topPadding,
                    bottomPadding = bottomPadding,
                    listState = listState,
                )
            }
        }
    }
}