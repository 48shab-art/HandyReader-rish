package com.wxn.reader.presentation.pdfReader

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ChromeReaderMode
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import coil3.compose.AsyncImage
import com.wxn.base.bean.TtsHighlightStyle
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.bookparser.parser.pdf.PdfTextCleaner
import com.wxn.reader.R
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.navigateToHome
import com.wxn.reader.presentation.bookReader.components.TtsPlayerContent
import com.wxn.reader.presentation.bookReader.components.drawers.PdfChaptersDrawer
import com.wxn.reader.presentation.bookReader.util.TtsPlayerPanelStatus
import com.wxn.reader.presentation.sharedComponents.BookCover
import com.wxn.reader.presentation.sharedComponents.ReaderTranslateBottomSheet
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.ui.theme.Slider
import com.wxn.reader.ui.theme.stringResource
import com.wxn.reader.util.FullScreenManager
import com.wxn.reader.util.KeepScreenOn
import com.wxn.reader.util.SetFullScreen
import com.wxn.reader.util.consumeClick
import com.wxn.reader.util.translation.TranslationDisplayMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PdfReaderScreen(
    viewModel: PdfReaderViewModel = hiltViewModel(),
) {
    val navController: NavHostController = LocalNavController.current
    KeepScreenOn(true)
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val book by viewModel.book.collectAsStateWithLifecycle()
    val pdfPages by viewModel.pdfPages.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val pageCount by viewModel.pageCount.collectAsStateWithLifecycle()
    val initialPage by viewModel.initialPage.collectAsStateWithLifecycle()
    val currentPage by viewModel.currentPage.collectAsStateWithLifecycle()
    val pageOffset by viewModel.pageOffset.collectAsStateWithLifecycle()
    val failedPages by viewModel.failedPages.collectAsStateWithLifecycle()

    val scrollMode by viewModel.scrollMode.collectAsStateWithLifecycle()
    val nightTint by viewModel.nightTint.collectAsStateWithLifecycle()
    val isReadingTextMode by viewModel.isReadingTextMode.collectAsStateWithLifecycle()
    val readingFontSizeSp by viewModel.readingTextFontSizeSp.collectAsStateWithLifecycle()
    val readingLineHeightMult by viewModel.readingTextLineHeightMult.collectAsStateWithLifecycle()
    val pdfChapters by viewModel.pdfChapters.collectAsStateWithLifecycle()
    val drawerChapters by viewModel.drawerBookChapters.collectAsStateWithLifecycle()
    val activeChapterIndex by viewModel.activeChapterIndex.collectAsStateWithLifecycle()
    val isExtractingChapter by viewModel.isExtractingChapter.collectAsStateWithLifecycle()
    val chapterExtractError by viewModel.chapterExtractError.collectAsStateWithLifecycle()
    val activeChapterContent by viewModel.activeChapterContent.collectAsStateWithLifecycle()

    val showTranslateSheet by viewModel.showTranslateSheet.collectAsStateWithLifecycle()
    val targetLang by viewModel.targetLang.collectAsStateWithLifecycle()
    val engine by viewModel.engine.collectAsStateWithLifecycle()
    val displayMode by viewModel.displayMode.collectAsStateWithLifecycle()
    val skipFootnotesInAudio by viewModel.skipFootnotesInAudio.collectAsStateWithLifecycle()
    val cachedTranslation by viewModel.cachedTranslation.collectAsStateWithLifecycle()
    val isTranslating by viewModel.isTranslating.collectAsStateWithLifecycle()
    val translateStatus by viewModel.translateStatus.collectAsStateWithLifecycle()
    val translateError by viewModel.translateError.collectAsStateWithLifecycle()

    val ttsPrefs by viewModel.ttsPrefs.collectAsStateWithLifecycle()
    val ttsPanelStatus by viewModel.ttsPanelStatus.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val ttsPlayStatus by viewModel.ttsPlayStatus.collectAsStateWithLifecycle()
    val ttsSpeed by viewModel.ttsSpeed.collectAsStateWithLifecycle()
    val ttsPlayTimes by viewModel.ttsPlayTimes.collectAsStateWithLifecycle()
    val ttsLanguage by viewModel.ttsLanguage.collectAsStateWithLifecycle()
    val geminiApiKey by viewModel.geminiApiKey.collectAsStateWithLifecycle()
    val geminiModelCapacity by viewModel.geminiModelCapacity.collectAsStateWithLifecycle()
    val regionalGeminiVoices by viewModel.regionalGeminiVoices.collectAsStateWithLifecycle()
    val playingPreviewVoiceId by viewModel.playingPreviewVoiceId.collectAsStateWithLifecycle()
    val loadingPreviewVoiceId by viewModel.loadingPreviewVoiceId.collectAsStateWithLifecycle()
    val previewError by viewModel.previewError.collectAsStateWithLifecycle()
    val availablePreviewKeys by viewModel.availablePreviewKeys.collectAsStateWithLifecycle()
    val localTtsModels by viewModel.localTtsModels.collectAsStateWithLifecycle()
    val ttsErrorBanner by viewModel.ttsErrorBanner.collectAsStateWithLifecycle()
    val batchDownloadState by viewModel.batchDownloadState.collectAsStateWithLifecycle()

    val scopedStatuses by remember(book?.id) {
        viewModel.observeScopedOfflineChapterStatuses()
    }.collectAsStateWithLifecycle(initialValue = emptyMap())
    val downloadedVoiceTags by remember(book?.id) {
        viewModel.observeDownloadedVoiceTags()
    }.collectAsStateWithLifecycle(initialValue = emptySet())

    var areToolbarsVisible by remember { mutableStateOf(false) }
    var isDrawerOpen by remember { mutableStateOf(false) }
    var showViewOptionsCard by remember { mutableStateOf(false) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    var coverAlpha by remember { mutableFloatStateOf(1f) }
    var readerAlpha by remember { mutableFloatStateOf(0f) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) viewModel.toggleListen()
    }

    fun triggerListenWithPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                viewModel.toggleListen()
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            viewModel.toggleListen()
        }
    }

    val isTtsCardVisible = ttsPanelStatus != TtsPlayerPanelStatus.PanelClose
    val showSystemBars = areToolbarsVisible || isDrawerOpen || showTranslateSheet || showViewOptionsCard || isTtsCardVisible

    LaunchedEffect(showSystemBars) {
        (context as? Activity)?.window?.let { window ->
            WindowCompat.setDecorFitsSystemWindows(window, false)
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
        }
    }

    // Back button behavior: dismiss overlays first, then return from Translated/Text mode
    // to Original PDF view before exiting to Library.
    BackHandler(enabled = showViewOptionsCard || isDrawerOpen || isReadingTextMode) {
        when {
            showViewOptionsCard -> showViewOptionsCard = false
            isDrawerOpen -> isDrawerOpen = false
            isReadingTextMode -> viewModel.exitReadingTextMode()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadInitialPages()
        delay(650)
        animate(1f, 0f, animationSpec = tween(durationMillis = 360)) { value, _ ->
            coverAlpha = value
        }
        animate(0f, 1f, animationSpec = tween(durationMillis = 360)) { value, _ ->
            readerAlpha = value
        }
    }

    DisposableEffect(Unit) {
        FullScreenManager.registerReadPage()
        onDispose {
            FullScreenManager.unregisterReadPage()
        }
    }

    DisposableEffect(currentPage) {
        onDispose {
            viewModel.saveReadingProgress(currentPage)
        }
    }

    val pageBackdropColor = when (nightTint) {
        PdfNightTint.DARK -> Color(0xFF121212)
        PdfNightTint.SEPIA -> Color(0xFFF4ECD8)
        PdfNightTint.NONE -> if (isReadingTextMode) MaterialTheme.colorScheme.background else Color.White
    }
    val readingTextColor = when (nightTint) {
        PdfNightTint.DARK -> Color(0xFFE6E1D8)
        PdfNightTint.SEPIA -> Color(0xFF3E3022)
        PdfNightTint.NONE -> MaterialTheme.colorScheme.onBackground
    }
    val readingMutedColor = readingTextColor.copy(alpha = 0.68f)

    val pdfImageColorFilter = remember(nightTint) {
        when (nightTint) {
            PdfNightTint.NONE -> null
            PdfNightTint.DARK -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -0.92f, 0f, 0f, 0f, 240f,
                        0f, -0.92f, 0f, 0f, 236f,
                        0f, 0f, -0.92f, 0f, 228f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            )
            PdfNightTint.SEPIA -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.96f, 0f, 0f, 0f, 0f,
                        0f, 0.92f, 0f, 0f, 0f,
                        0f, 0f, 0.80f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            )
        }
    }

    val displayTitle = remember(book?.title, book?.filePath) {
        PdfReaderViewModel.formatPdfDisplayTitle(book?.title, book?.filePath)
    }
    val activeSection = pdfChapters.getOrNull(activeChapterIndex)
    val pageSubtitle = "${currentPage + 1} / ${pageCount.coerceAtLeast(1)}" +
        (activeSection?.title?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty())

    val horizontalPagerState = rememberPagerState(initialPage = initialPage) { pageCount.coerceAtLeast(1) }
    val verticalListState = rememberLazyListState(initialFirstVisibleItemIndex = initialPage)

    // Sync jump requests from drawer, scrubber, or volume keys to the active original PDF list/pager
    LaunchedEffect(currentPage, scrollMode, isReadingTextMode) {
        if (!isReadingTextMode && pageCount > 0) {
            if (scrollMode == PdfScrollMode.HORIZONTAL) {
                if (horizontalPagerState.currentPage != currentPage) {
                    horizontalPagerState.scrollToPage(currentPage.coerceIn(0, pageCount - 1))
                }
            } else {
                val visible = verticalListState.firstVisibleItemIndex
                if (abs(visible - currentPage) >= 1 && !verticalListState.isScrollInProgress) {
                    verticalListState.scrollToItem(currentPage.coerceIn(0, pageCount - 1))
                }
            }
        }
    }

    LaunchedEffect(pageOffset) {
        if (pageOffset != 0 && pageCount > 0) {
            val target = (currentPage + pageOffset).coerceIn(0, pageCount - 1)
            viewModel.jumpToPage(target)
            viewModel.resetPageOffset()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackdropColor),
    ) {
        // Cover intro
        if (coverAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .alpha(coverAlpha),
                contentAlignment = Alignment.Center,
            ) {
                BookCover(
                    coverImage = book?.coverImage,
                    title = displayTitle,
                    author = book?.author ?: "",
                    isAudiobook = false,
                    modifier = Modifier
                        .fillMaxSize(0.7f)
                        .padding(16.dp),
                    shape = RoundedCornerShape(0.dp),
                    contentScale = ContentScale.Fit,
                )
            }
        }

        // Main Reader Content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(readerAlpha),
        ) {
            when {
                isLoading -> {
                    ExpressiveLoadingIndicator(modifier = Modifier.align(Alignment.Center))
                }

                errorMessage != null -> {
                    val isDeleting by viewModel.isDeleting.collectAsStateWithLifecycle()
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = errorMessage,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.error,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = errorMessage ?: stringResource(R.string.book_file_not_found),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = {
                                    coroutineScope.launch {
                                        viewModel.removeCurrentBook()
                                        navigateToHome(navController)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                ),
                                enabled = !isDeleting,
                            ) {
                                Text(stringResource(R.string.remove_from_library))
                            }
                            FilledTonalButton(onClick = { navigateToHome(navController) }) {
                                Text(stringResource(R.string.ignore))
                            }
                        }
                    }
                }

                isReadingTextMode -> {
                    val readingListState = rememberLazyListState()
                    val highlightStyle = ttsPrefs?.highlightStyle ?: TtsHighlightStyle.SOFT_TONAL_PILL
                    val autoScroll = ttsPrefs?.autoScrollWithNarration ?: true
                    val spokenParagraphIdx = if (ttsState.ttsPlayerStatus != TtsPlaybackStatus.IDLE &&
                        ttsState.currentChapterIndex == activeChapterIndex
                    ) {
                        ttsState.currentLocator?.startParagraphIndex
                    } else null

                    LaunchedEffect(spokenParagraphIdx, autoScroll) {
                        if (autoScroll && spokenParagraphIdx != null && spokenParagraphIdx >= 0) {
                            readingListState.animateScrollToItem((spokenParagraphIdx + 1).coerceAtLeast(0))
                        }
                    }

                    // Sync 1-based currentPage as the user scrolls through chapter paragraphs
                    LaunchedEffect(readingListState, activeChapterContent) {
                        val content = activeChapterContent ?: return@LaunchedEffect
                        snapshotFlow { readingListState.firstVisibleItemIndex }.collect { itemIdx ->
                            val paraIdx = (itemIdx - 1).coerceAtLeast(0)
                            content.paragraphPages.getOrNull(paraIdx)?.let { p ->
                                viewModel.updateCurrentPageFromReadingScroll(p)
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(pageBackdropColor)
                            .pointerInput(Unit) {
                                detectTapGestures {
                                    areToolbarsVisible = !areToolbarsVisible
                                }
                            },
                    ) {
                        when {
                            isExtractingChapter -> {
                                Column(
                                    modifier = Modifier.align(Alignment.Center),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    ExpressiveLoadingIndicator()
                                    Text(
                                        text = "Preparing chapter...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = readingMutedColor,
                                    )
                                }
                            }

                            chapterExtractError != null -> {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = chapterExtractError.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = readingMutedColor,
                                    )
                                    FilledTonalButton(onClick = { viewModel.exitReadingTextMode() }) {
                                        Icon(
                                            imageVector = Icons.Rounded.PictureAsPdf,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Original Page")
                                    }
                                }
                            }

                            else -> {
                                val extracted = activeChapterContent
                                val activeCache = cachedTranslation
                                val showTranslated = displayMode != TranslationDisplayMode.ORIGINAL &&
                                    activeCache != null &&
                                    activeCache.translatedParagraphs.isNotEmpty()
                                val itemsToShow = if (showTranslated) {
                                    activeCache!!.translatedParagraphs
                                } else {
                                    extracted?.paragraphs.orEmpty()
                                }
                                val topSafeInset = WindowInsets.statusBarsIgnoringVisibility
                                    .union(WindowInsets.displayCutout)
                                    .asPaddingValues()
                                    .calculateTopPadding()
                                val bottomSafeInset = WindowInsets.navigationBarsIgnoringVisibility
                                    .asPaddingValues()
                                    .calculateBottomPadding()

                                LazyColumn(
                                    state = readingListState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 20.dp,
                                        end = 20.dp,
                                        top = topSafeInset + 64.dp,
                                        bottom = bottomSafeInset + 156.dp,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    item(key = "chapter_header") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = activeSection?.title ?: "Chapter ${activeChapterIndex + 1}",
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = readingTextColor,
                                                )
                                                Text(
                                                    text = "${currentPage + 1} / ${pageCount.coerceAtLeast(1)}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = readingMutedColor,
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            // Quiet Original Page toggle to jump back to seals/illustrations anytime
                                            Surface(
                                                onClick = { viewModel.exitReadingTextMode() },
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PictureAsPdf,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                    Text(
                                                        text = "Original Page",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    itemsIndexed(
                                        items = itemsToShow,
                                        key = { idx, _ -> "p_${activeChapterIndex}_$idx" },
                                    ) { idx, para ->
                                        val isSkipped = para == PdfTextCleaner.SKIPPED_PLACEHOLDER
                                        val orig = if (showTranslated) {
                                            activeCache?.originalParagraphs?.getOrNull(idx).orEmpty()
                                        } else ""
                                        val isSpoken = spokenParagraphIdx == idx
                                        val isDimmed = spokenParagraphIdx != null &&
                                            !isSpoken &&
                                            highlightStyle == TtsHighlightStyle.FOCUS_DIMMING

                                        val paragraphBgColor = when {
                                            isSpoken && highlightStyle != TtsHighlightStyle.FOCUS_DIMMING ->
                                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                                            else -> Color.Transparent
                                        }
                                        val paragraphFgColor = when {
                                            isSpoken -> MaterialTheme.colorScheme.onSecondaryContainer
                                            PdfTextCleaner.isFootnoteBlock(para) -> readingMutedColor
                                            isDimmed -> readingTextColor.copy(alpha = 0.42f)
                                            else -> readingTextColor
                                        }

                                        if (isSkipped) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            ) {
                                                Text(
                                                    text = para,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontStyle = FontStyle.Italic,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                )
                                            }
                                        } else {
                                            val isLeftAccent = isSpoken && highlightStyle == TtsHighlightStyle.LEFT_ACCENT_BAR
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(paragraphBgColor)
                                                    .clickable {
                                                        if (ttsSessionActiveOrPlaying(ttsPlayStatus)) {
                                                            viewModel.seekToParagraph(idx)
                                                        } else {
                                                            areToolbarsVisible = !areToolbarsVisible
                                                        }
                                                    }
                                                    .padding(
                                                        horizontal = if (isSpoken) 10.dp else 2.dp,
                                                        vertical = if (isSpoken) 8.dp else 2.dp,
                                                    ),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                if (isLeftAccent) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(3.dp)
                                                            .height(24.dp)
                                                            .background(
                                                                MaterialTheme.colorScheme.primary,
                                                                CircleShape,
                                                            )
                                                    )
                                                }
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    if (displayMode == TranslationDisplayMode.BILINGUAL && showTranslated && orig.isNotBlank()) {
                                                        Text(
                                                            text = orig,
                                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                                fontSize = (readingFontSizeSp - 2f).sp,
                                                                lineHeight = ((readingFontSizeSp - 2f) * 1.45f).sp,
                                                            ),
                                                            color = readingMutedColor,
                                                        )
                                                    }
                                                    Text(
                                                        text = para,
                                                        style = if (PdfTextCleaner.isFootnoteBlock(para)) {
                                                            MaterialTheme.typography.bodySmall.copy(
                                                                fontSize = (readingFontSizeSp - 3f).sp,
                                                                lineHeight = ((readingFontSizeSp - 3f) * 1.4f).sp,
                                                            )
                                                        } else {
                                                            MaterialTheme.typography.bodyLarge.copy(
                                                                fontSize = readingFontSizeSp.sp,
                                                                lineHeight = (readingFontSizeSp * readingLineHeightMult).sp,
                                                                fontWeight = if (isSpoken && highlightStyle == TtsHighlightStyle.EXPRESSIVE_TYPE) {
                                                                    FontWeight.Medium
                                                                } else {
                                                                    FontWeight.Normal
                                                                },
                                                            )
                                                        },
                                                        color = paragraphFgColor,
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Previous / Next Chapter navigation footer
                                    if (pdfChapters.size > 1) {
                                        item(key = "chapter_footer") {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 12.dp),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                val prevCh = drawerChapters.getOrNull(activeChapterIndex - 1)
                                                val nextCh = drawerChapters.getOrNull(activeChapterIndex + 1)
                                                if (prevCh != null) {
                                                    FilledTonalButton(
                                                        onClick = { viewModel.selectChapter(prevCh) },
                                                        modifier = Modifier.weight(1f),
                                                    ) {
                                                        Text("Prev Chapter", maxLines = 1, softWrap = false)
                                                    }
                                                }
                                                if (nextCh != null) {
                                                    FilledTonalButton(
                                                        onClick = { viewModel.selectChapter(nextCh) },
                                                        modifier = Modifier.weight(1f),
                                                    ) {
                                                        Text("Next Chapter", maxLines = 1, softWrap = false)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Original PDF View: Vertical Continuous Scroll (default) + Horizontal Swipe + Dark/Sepia Tint
                else -> {
                    if (scrollMode == PdfScrollMode.VERTICAL) {
                        LaunchedEffect(verticalListState) {
                            snapshotFlow { verticalListState.firstVisibleItemIndex }.collect { page ->
                                viewModel.updateCurrentPageFromOriginalView(page)
                            }
                        }

                        LazyColumn(
                            state = verticalListState,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(pageBackdropColor)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            if (scale > 1.05f) {
                                                scale = 1f
                                                offsetX = 0f
                                                offsetY = 0f
                                            } else {
                                                scale = 2f
                                            }
                                        },
                                        onTap = {
                                            areToolbarsVisible = !areToolbarsVisible
                                        },
                                    )
                                }
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        do {
                                            val event = awaitPointerEvent()
                                            val pointerCount = event.changes.count { it.pressed }
                                            if (pointerCount >= 2 || scale > 1.02f) {
                                                val zoomChange = event.calculateZoom()
                                                val panChange = event.calculatePan()
                                                if (zoomChange != 1f || scale > 1.02f) {
                                                    val nextScale = (scale * zoomChange).coerceIn(1f, 3.5f)
                                                    if (nextScale <= 1.02f) {
                                                        scale = 1f
                                                        offsetX = 0f
                                                        offsetY = 0f
                                                    } else {
                                                        scale = nextScale
                                                        offsetX += panChange.x
                                                        offsetY += panChange.y
                                                    }
                                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                                }
                                            }
                                        } while (event.changes.any { it.pressed })
                                    }
                                },
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(count = pageCount, key = { it }) { page ->
                                LaunchedEffect(page) {
                                    viewModel.loadPage(page)
                                }
                                PdfOriginalPageCard(
                                    pageIndex = page,
                                    bitmap = pdfPages.getOrElse(page) { null },
                                    isFailed = page in failedPages,
                                    colorFilter = pdfImageColorFilter,
                                    scale = scale,
                                    offsetX = offsetX,
                                    offsetY = offsetY,
                                    fillMaxHeight = false,
                                    onRetry = { viewModel.loadPage(page) },
                                )
                            }
                        }
                    } else {
                        LaunchedEffect(horizontalPagerState) {
                            snapshotFlow { horizontalPagerState.currentPage }.collect { page ->
                                viewModel.updateCurrentPageFromOriginalView(page)
                            }
                        }

                        HorizontalPager(
                            state = horizontalPagerState,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(pageBackdropColor)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            if (scale > 1.05f) {
                                                scale = 1f
                                                offsetX = 0f
                                                offsetY = 0f
                                            } else {
                                                scale = 2f
                                            }
                                        },
                                        onTap = {
                                            areToolbarsVisible = !areToolbarsVisible
                                        },
                                    )
                                }
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        do {
                                            val event = awaitPointerEvent()
                                            val pointerCount = event.changes.count { it.pressed }
                                            if (pointerCount >= 2 || scale > 1.02f) {
                                                val zoomChange = event.calculateZoom()
                                                val panChange = event.calculatePan()
                                                if (zoomChange != 1f || scale > 1.02f) {
                                                    val nextScale = (scale * zoomChange).coerceIn(1f, 3.5f)
                                                    if (nextScale <= 1.02f) {
                                                        scale = 1f
                                                        offsetX = 0f
                                                        offsetY = 0f
                                                    } else {
                                                        scale = nextScale
                                                        offsetX += panChange.x
                                                        offsetY += panChange.y
                                                    }
                                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                                }
                                            }
                                        } while (event.changes.any { it.pressed })
                                    }
                                },
                        ) { page ->
                            LaunchedEffect(page) {
                                viewModel.loadPage(page)
                            }
                            PdfOriginalPageCard(
                                pageIndex = page,
                                bitmap = pdfPages.getOrElse(page) { null },
                                isFailed = page in failedPages,
                                colorFilter = pdfImageColorFilter,
                                scale = scale,
                                offsetX = offsetX,
                                offsetY = offsetY,
                                fillMaxHeight = true,
                                onRetry = { viewModel.loadPage(page) },
                            )
                        }
                    }
                }
            }
        }

        // Unified Top Bar with locked icon-only left/right slots and weight(1f) title
        AnimatedVisibility(
            modifier = Modifier.align(Alignment.TopCenter),
            visible = areToolbarsVisible,
            enter = slideInVertically(
                animationSpec = tween(260, easing = M3Motion.EmphasizedDecelerate),
                initialOffsetY = { -it },
            ) + fadeIn(tween(M3Motion.Duration.SHORT)),
            exit = slideOutVertically(
                animationSpec = tween(180, easing = M3Motion.EmphasizedAccelerate),
                targetOffsetY = { -it },
            ) + fadeOut(tween(M3Motion.Duration.SHORT)),
        ) {
            PdfUnifiedTopBar(
                title = displayTitle,
                subtitle = pageSubtitle,
                isReadingTextMode = isReadingTextMode,
                nightTint = nightTint,
                onBackClick = {
                    if (isReadingTextMode) {
                        viewModel.exitReadingTextMode()
                    } else {
                        navController.navigateUp()
                    }
                },
                onToggleOriginalOrText = {
                    if (isReadingTextMode) {
                        viewModel.exitReadingTextMode()
                    } else {
                        viewModel.enterReadingTextMode()
                    }
                },
                onCycleNightTint = {
                    val nextTint = when (nightTint) {
                        PdfNightTint.NONE -> PdfNightTint.DARK
                        PdfNightTint.DARK -> PdfNightTint.SEPIA
                        PdfNightTint.SEPIA -> PdfNightTint.NONE
                    }
                    viewModel.setNightTint(nextTint)
                },
            )
        }

        // Measure bottom bar clearance for floating overlays / TtsPlayer
        val density = LocalDensity.current
        var bottomBarHeightPx by remember { mutableIntStateOf(0) }
        val navBarBottomDp = WindowInsets.navigationBarsIgnoringVisibility
            .asPaddingValues()
            .calculateBottomPadding()
        val bottomBarHeightDp = with(density) { bottomBarHeightPx.toDp() }
        val floatingMenuBottomClearance = if (areToolbarsVisible && bottomBarHeightDp > 0.dp) {
            bottomBarHeightDp + 8.dp
        } else {
            navBarBottomDp + 16.dp
        }

        // Real HandyReader TtsPlayer (Play/Pause, wavy scrubber, buffering spinner, speed, settings, chapter downloads)
        TtsPlayerContent(
            bottomClearance = floatingMenuBottomClearance,
            ttsPlayStatus = ttsPlayStatus,
            speed = ttsSpeed,
            playTimes = ttsPlayTimes,
            language = ttsLanguage,
            ttsPrefs = ttsPrefs,
            ttsPanelStatus = ttsPanelStatus,
            ttsState = ttsState,
            geminiApiKey = geminiApiKey,
            regionalGeminiVoices = regionalGeminiVoices,
            playingPreviewVoiceId = playingPreviewVoiceId,
            loadingPreviewVoiceId = loadingPreviewVoiceId,
            previewError = previewError,
            availablePreviewKeys = availablePreviewKeys,
            geminiModelCapacity = geminiModelCapacity,
            localTtsModels = localTtsModels,
            ttsErrorBanner = ttsErrorBanner,
            activeChapterTitle = viewModel.currentChapterTitle(),
            activeScopedStatus = scopedStatuses[activeChapterIndex] ?: com.wxn.reader.util.tts.offline.ScopedChapterDownloadStatus(),
            downloadedVoiceTags = downloadedVoiceTags,
            supportedSystemLanguages = remember(ttsLanguage, ttsState.supportedLanguages) { viewModel.getSupportedLanguages() },
            onSetTtsPanelStatus = { viewModel.setTtsPanelStatus(it) },
            onDismissNotice = { viewModel.dismissTtsNotice() },
            onScrubFinished = { viewModel.seekTtsToProgress(it) },
            onPlay = { viewModel.resumeTtsPlaying() },
            onPause = { viewModel.pauseTtsPlaying() },
            onEnd = { viewModel.stopTts() },
            onSkipPrev = { viewModel.skipToPreviousUtterance() },
            onSkipNext = { viewModel.skipToNextUtterance() },
            onSpeedChange = { viewModel.setTtsSpeed(it) },
            onPlayTimeChange = { viewModel.setTtsPlayTime(it) },
            onLanguageChange = { viewModel.setTtsLanguage(it) },
            onToggleDualVoice = { viewModel.toggleDualVoice() },
            onSwitchToEdge = { viewModel.switchToEdgeFromGeminiLimit() },
            onSwitchToActiveVoice = { viewModel.switchToActiveVoiceFromSaved() },
            onDismissError = { viewModel.dismissTtsErrorBanner() },
            onDismissPreviewError = { viewModel.clearVoicePreviewError() },
            onToggleGeminiPreview = { voice ->
                viewModel.toggleGeminiVoicePreview(
                    voice = voice,
                    model = ttsPrefs?.geminiModel ?: com.wxn.bookread.data.model.preference.TtsPreferences.DEFAULT_GEMINI_MODEL,
                    stylePrompt = ttsPrefs?.geminiStylePrompt.orEmpty(),
                )
            },
            onToggleEdgePreview = { voice -> viewModel.toggleEdgeVoicePreview(voice) },
            onToggleOfflinePreview = { modelName, speakerId -> viewModel.toggleOfflineNeuralPreview(modelName, speakerId) },
            onSelectGeminiVoice = { viewModel.updateGeminiVoice(it) },
            onSelectEdgeVoice = { viewModel.updateEdgeVoice(it) },
            onSelectOfflineModel = { model ->
                viewModel.selectTtsModel(model) {
                    viewModel.setTtsPanelStatus(TtsPlayerPanelStatus.PanelShowSettings)
                }
            },
            onSelectOfflineSpeaker = { viewModel.selectSpeaker(it) },
            onEngineSelect = { viewModel.updateTTSEngineType(it) },
            onGeminiModelSelect = { viewModel.updateGeminiModel(it) },
            onPlayerButtonStyleChange = { viewModel.updatePlayerButtonStyle(it) },
            onHighlightStyleChange = { viewModel.updateTtsHighlightStyle(it) },
            onAutoScrollChange = { viewModel.setAutoScrollWithNarration(it) },
            onHighlightSyncOffsetChange = { viewModel.setHighlightSyncOffsetSec(it) },
            onDownloadChapter = { mode -> viewModel.downloadOfflineChapter(activeChapterIndex, mode) },
            onCancelChapterDownload = { viewModel.cancelOfflineChapterDownload(activeChapterIndex) },
            onDeleteChapter = { viewModel.deleteOfflineChapter(activeChapterIndex) },
        )

        // Real Chapters Drawer (TOC / 8-10 page sections + sequential Download All Chapters)
        PdfChaptersDrawer(
            book = book,
            chapters = drawerChapters,
            curChapterIndex = activeChapterIndex,
            hasGeminiKey = geminiApiKey.isNotBlank(),
            scopedStatuses = scopedStatuses,
            batchDownloadState = batchDownloadState,
            isOpen = isDrawerOpen,
            bottomClearance = floatingMenuBottomClearance,
            onClose = { isDrawerOpen = false },
            onChapterSelect = { chapter ->
                isDrawerOpen = false
                viewModel.selectChapter(chapter)
            },
            onDownloadChapter = { chIdx, mode -> viewModel.downloadOfflineChapter(chIdx, mode) },
            onDownloadAllChapters = { mode -> viewModel.downloadAllOfflineChapters(mode) },
            onCancelAllDownloads = { viewModel.cancelAllOfflineChapterDownloads() },
            onCancelChapterDownload = { chIdx -> viewModel.cancelOfflineChapterDownload(chIdx) },
            onDeleteChapter = { chIdx -> viewModel.deleteOfflineChapter(chIdx) },
            onRebuildChapter = { chIdx -> viewModel.rebuildOfflineChapter(chIdx) },
            onExportChapter = { chIdx, chName -> viewModel.exportOfflineChapterAudiobook(chIdx, chName) },
        )

        // View Options Card (Original PDF vs Reading View, Vertical vs Horizontal, Dark/Sepia Night Tint, Typography)
        if (showViewOptionsCard) {
            PdfViewOptionsCard(
                isReadingTextMode = isReadingTextMode,
                scrollMode = scrollMode,
                nightTint = nightTint,
                fontSizeSp = readingFontSizeSp,
                lineHeightMult = readingLineHeightMult,
                bottomClearance = floatingMenuBottomClearance,
                onSelectOriginalPdf = {
                    viewModel.exitReadingTextMode()
                },
                onSelectReadingText = {
                    viewModel.enterReadingTextMode()
                },
                onScrollModeSelected = { viewModel.setScrollMode(it) },
                onNightTintSelected = { viewModel.setNightTint(it) },
                onFontSizeChanged = { viewModel.setReadingTextFontSizeSp(it) },
                onLineHeightChanged = { viewModel.setReadingTextLineHeightMult(it) },
                onDismiss = { showViewOptionsCard = false },
            )
        }

        // Unified tap-to-hide Bottom Reader Bar: Chapters | Listen | Translate | Reader | View
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            PdfUnifiedBottomBar(
                showToolbar = areToolbarsVisible,
                pageCount = pageCount,
                currentPage = currentPage,
                isDrawerOpen = isDrawerOpen,
                isListenActive = ttsPlayStatus.isPlaying || isTtsCardVisible,
                isListenPending = ttsPlayStatus.isPending,
                isTranslateActive = displayMode != TranslationDisplayMode.ORIGINAL || showTranslateSheet,
                isReaderActive = isReadingTextMode,
                isViewOptionsOpen = showViewOptionsCard,
                onPageChange = { newPage0Based -> viewModel.jumpToPage(newPage0Based) },
                onToggleDrawer = {
                    val next = !isDrawerOpen
                    if (next) showViewOptionsCard = false
                    isDrawerOpen = next
                },
                onListenClick = { triggerListenWithPermission() },
                onTranslateClick = {
                    showViewOptionsCard = false
                    isDrawerOpen = false
                    viewModel.openTranslateSheet()
                },
                onReaderClick = {
                    if (!isReadingTextMode) {
                        viewModel.enterReadingTextMode()
                    } else {
                        showViewOptionsCard = !showViewOptionsCard
                    }
                    isDrawerOpen = false
                },
                onViewClick = {
                    val next = !showViewOptionsCard
                    if (next) isDrawerOpen = false
                    showViewOptionsCard = next
                },
                onHeightChanged = { bottomBarHeightPx = it },
            )
        }

        // Detached 28dp Floating Translate Card
        if (showTranslateSheet) {
            ReaderTranslateBottomSheet(
                targetLang = targetLang,
                engine = engine,
                displayMode = displayMode,
                hasGeminiKeys = viewModel.hasGeminiKeysForTranslation,
                skipFootnotesInAudio = skipFootnotesInAudio,
                isTranslating = isTranslating,
                isCached = cachedTranslation != null,
                statusMessage = translateStatus,
                errorMessage = translateError,
                showFootnoteToggle = true,
                bottomClearance = floatingMenuBottomClearance,
                onTargetLangSelected = { viewModel.setTargetLang(it) },
                onEngineSelected = { viewModel.setEngine(it) },
                onDisplayModeSelected = { mode ->
                    viewModel.setDisplayMode(mode)
                    if (mode != TranslationDisplayMode.ORIGINAL && !isReadingTextMode) {
                        viewModel.enterReadingTextMode()
                    }
                },
                onSkipFootnotesChanged = { viewModel.setSkipFootnotesInAudio(it) },
                onTranslateClick = { forceRefresh -> viewModel.triggerTranslate(forceRefresh) },
                onListenClick = {
                    viewModel.dismissTranslateSheet()
                    triggerListenWithPermission()
                },
                onDismiss = { viewModel.dismissTranslateSheet() },
            )
        }
    }

    SetFullScreen(context, showSystemBars = showSystemBars)
}

private fun ttsSessionActiveOrPlaying(status: TtsPlaybackStatus): Boolean {
    return status == TtsPlaybackStatus.PLAYING ||
        status == TtsPlaybackStatus.PAUSED ||
        status == TtsPlaybackStatus.PENDING_PLAYING
}

@Composable
private fun PdfOriginalPageCard(
    pageIndex: Int,
    bitmap: android.graphics.Bitmap?,
    isFailed: Boolean,
    colorFilter: ColorFilter?,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    fillMaxHeight: Boolean,
    onRetry: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (fillMaxHeight) Modifier.fillMaxSize()
                else Modifier.heightIn(min = 320.dp)
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            bitmap != null -> AsyncImage(
                model = bitmap,
                contentDescription = "PDF page ${pageIndex + 1}",
                colorFilter = colorFilter,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fillMaxHeight) Modifier.fillMaxSize() else Modifier)
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY,
                    ),
                contentScale = if (fillMaxHeight) ContentScale.Fit else ContentScale.FillWidth,
            )

            isFailed -> Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = stringResource(R.string.pdf_page_load_failed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FilledTonalButton(onClick = onRetry) {
                    Text(stringResource(R.string.retry))
                }
            }

            else -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp),
                contentAlignment = Alignment.Center,
            ) {
                ExpressiveLoadingIndicator()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PdfUnifiedTopBar(
    title: String,
    subtitle: String,
    isReadingTextMode: Boolean,
    nightTint: PdfNightTint,
    onBackClick: () -> Unit,
    onToggleOriginalOrText: () -> Unit,
    onCycleNightTint: () -> Unit,
) {
    val isLightTheme = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(
        alpha = if (isLightTheme) 0.55f else 0.35f
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.statusBarsIgnoringVisibility
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .consumeClick(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Fixed left icon-only slot
        Surface(
            onClick = onBackClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Center title & 1-based page subtitle with weight(1f) + ellipsis
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Fixed right icon-only slots (never clips at large Display Size / Font Scale)
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, borderColor),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Surface(
                    onClick = onToggleOriginalOrText,
                    shape = CircleShape,
                    color = if (isReadingTextMode) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Transparent
                    },
                    contentColor = if (isReadingTextMode) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isReadingTextMode) {
                                Icons.Rounded.PictureAsPdf
                            } else {
                                Icons.AutoMirrored.Outlined.ChromeReaderMode
                            },
                            contentDescription = if (isReadingTextMode) "Original Page" else "Reading Mode",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Surface(
                    onClick = onCycleNightTint,
                    shape = CircleShape,
                    color = if (nightTint != PdfNightTint.NONE) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Transparent
                    },
                    contentColor = if (nightTint != PdfNightTint.NONE) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Contrast,
                            contentDescription = "Night Tint",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PdfUnifiedBottomBar(
    showToolbar: Boolean,
    pageCount: Int,
    currentPage: Int,
    isDrawerOpen: Boolean,
    isListenActive: Boolean,
    isListenPending: Boolean,
    isTranslateActive: Boolean,
    isReaderActive: Boolean,
    isViewOptionsOpen: Boolean,
    onPageChange: (Int) -> Unit,
    onToggleDrawer: () -> Unit,
    onListenClick: () -> Unit,
    onTranslateClick: () -> Unit,
    onReaderClick: () -> Unit,
    onViewClick: () -> Unit,
    onHeightChanged: (Int) -> Unit,
) {
    val anyMenuOpen = isDrawerOpen || isViewOptionsOpen
    var sliderPage by remember(currentPage) { mutableFloatStateOf((currentPage + 1).toFloat()) }

    AnimatedVisibility(
        visible = showToolbar,
        enter = slideInVertically(
            animationSpec = tween(260, easing = M3Motion.EmphasizedDecelerate),
            initialOffsetY = { it },
        ) + fadeIn(tween(M3Motion.Duration.SHORT)),
        exit = slideOutVertically(
            animationSpec = tween(180, easing = M3Motion.EmphasizedAccelerate),
            targetOffsetY = { it },
        ) + fadeOut(tween(M3Motion.Duration.SHORT)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        val isLightTheme = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(
            alpha = if (isLightTheme) 0.55f else 0.35f
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onSizeChanged { onHeightChanged(it.height) }
                .windowInsetsPadding(
                    WindowInsets.navigationBarsIgnoringVisibility
                        .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                )
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .consumeClick(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility(
                visible = !anyMenuOpen,
                enter = fadeIn(tween(180)) + expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    expandFrom = Alignment.Bottom,
                ),
                exit = fadeOut(tween(140)) + shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    shrinkTowards = Alignment.Bottom,
                ),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            onClick = { if (currentPage > 0) onPageChange(currentPage - 1) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            tonalElevation = 0.dp,
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = stringResource(R.string.cd_previous_page),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 0.dp,
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val safeMax = pageCount.coerceAtLeast(1)
                                Text(
                                    text = "${sliderPage.toInt().coerceIn(1, safeMax)} / $safeMax",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                if (safeMax > 1) {
                                    Slider(
                                        value = sliderPage.coerceIn(1f, safeMax.toFloat()),
                                        onValueChange = { next -> sliderPage = next },
                                        onValueChangeFinished = {
                                            val target0 = (sliderPage.toInt() - 1).coerceIn(0, safeMax - 1)
                                            onPageChange(target0)
                                        },
                                        valueRange = 1f..safeMax.toFloat(),
                                        thumbSize = 22.dp,
                                        trackHeight = 8.dp,
                                        wavyActiveTrack = true,
                                        animateWave = showToolbar && !anyMenuOpen,
                                        colors = SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.primary,
                                            activeTrackColor = MaterialTheme.colorScheme.primary,
                                            inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 10.dp),
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }

                        Surface(
                            onClick = { if (currentPage < pageCount - 1) onPageChange(currentPage + 1) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            tonalElevation = 0.dp,
                            shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier.size(42.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = stringResource(R.string.cd_next_page),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            // Unified 5-button M3 floating pill: Chapters | Listen | Translate | Reader | View
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 0.dp,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(),
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                ) {
                    val slotWidth = maxWidth / 5
                    val fontScale = LocalDensity.current.fontScale
                    val compactIconOnly = slotWidth < 54.dp || fontScale >= 1.35f

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                )
                            ),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PdfPillActionButton(
                            icon = Icons.Rounded.Menu,
                            label = stringResource(R.string.chapters),
                            isActive = isDrawerOpen,
                            compactIconOnly = compactIconOnly,
                            onClick = onToggleDrawer,
                            modifier = Modifier.weight(1f),
                        )
                        PdfPillActionButton(
                            icon = if (isListenActive) Icons.Rounded.StopCircle else Icons.Rounded.Headphones,
                            label = stringResource(R.string.reader_action_listen),
                            isActive = isListenActive,
                            isPending = isListenPending,
                            compactIconOnly = compactIconOnly,
                            onClick = onListenClick,
                            modifier = Modifier.weight(1f),
                        )
                        PdfPillActionButton(
                            icon = Icons.Rounded.Translate,
                            label = "Translate",
                            isActive = isTranslateActive,
                            compactIconOnly = compactIconOnly,
                            onClick = onTranslateClick,
                            modifier = Modifier.weight(1f),
                        )
                        PdfPillActionButton(
                            icon = Icons.AutoMirrored.Outlined.ChromeReaderMode,
                            label = "Reader",
                            isActive = isReaderActive,
                            compactIconOnly = compactIconOnly,
                            onClick = onReaderClick,
                            modifier = Modifier.weight(1f),
                        )
                        PdfPillActionButton(
                            icon = Icons.Rounded.ViewAgenda,
                            label = "View",
                            isActive = isViewOptionsOpen,
                            compactIconOnly = compactIconOnly,
                            onClick = onViewClick,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPillActionButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPending: Boolean = false,
    compactIconOnly: Boolean = false,
) {
    val containerColor by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(durationMillis = 180),
        label = "pdfPillContainerColor",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 180),
        label = "pdfPillContentColor",
    )

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .height(50.dp)
            .semantics { this.contentDescription = label },
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = if (compactIconOnly) 2.dp else 4.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    )
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (isPending) {
                ExpressiveLoadingIndicator(
                    color = contentColor,
                    modifier = Modifier.size(22.dp),
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(21.dp),
                )
            }
            AnimatedVisibility(
                visible = !isActive && !compactIconOnly,
                enter = fadeIn(tween(150)) + expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                    expandFrom = Alignment.Top,
                ),
                exit = fadeOut(tween(100)) + shrinkVertically(
                    animationSpec = tween(120),
                    shrinkTowards = Alignment.Top,
                ),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = contentColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PdfViewOptionsCard(
    isReadingTextMode: Boolean,
    scrollMode: PdfScrollMode,
    nightTint: PdfNightTint,
    fontSizeSp: Float,
    lineHeightMult: Float,
    bottomClearance: Dp,
    onSelectOriginalPdf: () -> Unit,
    onSelectReadingText: () -> Unit,
    onScrollModeSelected: (PdfScrollMode) -> Unit,
    onNightTintSelected: (PdfNightTint) -> Unit,
    onFontSizeChanged: (Float) -> Unit,
    onLineHeightChanged: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler { onDismiss() }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.18f))
                .pointerInput(Unit) {
                    detectTapGestures { onDismiss() }
                },
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, bottom = bottomClearance),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 6.dp,
                shadowElevation = 14.dp,
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .pointerInput(Unit) { detectTapGestures { } },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "View Options",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Surface(
                            onClick = onDismiss,
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    // Original PDF vs Reading View
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            listOf(
                                false to "Original Page",
                                true to "Reading View",
                            ).forEach { (isText, label) ->
                                val selected = isReadingTextMode == isText
                                Surface(
                                    onClick = {
                                        if (isText) onSelectReadingText() else onSelectOriginalPdf()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        Color.Transparent
                                    },
                                    contentColor = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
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
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // PDF Scroll Direction (Original PDF)
                    if (!isReadingTextMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Scroll Direction",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    listOf(
                                        PdfScrollMode.VERTICAL to "Vertical (Default)",
                                        PdfScrollMode.HORIZONTAL to "Horizontal Swipe",
                                    ).forEach { (mode, label) ->
                                        val selected = scrollMode == mode
                                        Surface(
                                            onClick = { onScrollModeSelected(mode) },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                Color.Transparent
                                            },
                                            contentColor = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 9.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Reading Typography controls
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Text Size",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${fontSizeSp.toInt()} sp",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Slider(
                                value = fontSizeSp,
                                onValueChange = onFontSizeChanged,
                                valueRange = 14f..28f,
                                thumbSize = 18.dp,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Line Spacing",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = String.format("%.1fx", lineHeightMult),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Slider(
                                value = lineHeightMult,
                                onValueChange = onLineHeightChanged,
                                valueRange = 1.2f..2.1f,
                                thumbSize = 18.dp,
                            )
                        }
                    }

                    // Night Tint (Standard | Dark | Sepia)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Page Tint",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                PdfNightTint.NONE to "Standard",
                                PdfNightTint.DARK to "Dark",
                                PdfNightTint.SEPIA to "Sepia",
                            ).forEach { (tint, label) ->
                                val selected = nightTint == tint
                                Surface(
                                    onClick = { onNightTintSelected(tint) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    contentColor = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
