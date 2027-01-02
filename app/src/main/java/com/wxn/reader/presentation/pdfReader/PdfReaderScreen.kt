package com.wxn.reader.presentation.pdfReader

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ChromeReaderMode
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.TextFormat
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.wxn.base.bean.TtsHighlightStyle
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.bookparser.parser.pdf.PdfTextCleaner
import com.wxn.reader.BuildConfig
import com.wxn.reader.R
import com.wxn.reader.navigation.BookTransitionContainer
import com.wxn.reader.navigation.BookTransitionState
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.navigateToHome
import com.wxn.reader.navigation.rememberBookTransitionController
import com.wxn.reader.presentation.bookReader.components.TtsPlayerContent
import com.wxn.reader.presentation.bookReader.components.drawers.PdfChaptersDrawer
import com.wxn.reader.presentation.bookReader.util.TtsPlayerPanelStatus
import com.wxn.reader.presentation.sharedComponents.BookCover
import com.wxn.reader.presentation.sharedComponents.ReaderTranslateBottomSheet
import com.wxn.reader.ui.theme.ColorSchemeOption
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.LocalIsDarkTheme
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.ui.theme.Slider
import com.wxn.reader.ui.theme.stringResource
import com.wxn.reader.util.ErrorReportManager
import com.wxn.reader.util.FullScreenManager
import com.wxn.reader.util.KeepScreenOn
import com.wxn.reader.util.SetFullScreen
import com.wxn.reader.util.consumeClick
import com.wxn.reader.util.translation.TranslationDisplayMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PdfReaderScreen(
    viewModel: PdfReaderViewModel = hiltViewModel(),
) {
    val navController: NavHostController = LocalNavController.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val appDarkTheme = LocalIsDarkTheme.current

    val book by viewModel.book.collectAsStateWithLifecycle()
    val pdfPages by viewModel.pdfPages.collectAsStateWithLifecycle()
    val previewPages by viewModel.previewPages.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val pageCount by viewModel.pageCount.collectAsStateWithLifecycle()
    val initialPage by viewModel.initialPage.collectAsStateWithLifecycle()
    val currentPage by viewModel.currentPage.collectAsStateWithLifecycle()
    val pageOffset by viewModel.pageOffset.collectAsStateWithLifecycle()
    val failedPages by viewModel.failedPages.collectAsStateWithLifecycle()

    val readerPreferences by viewModel.readerPreferences.collectAsStateWithLifecycle()
    val themePreferences by viewModel.themePreferences.collectAsStateWithLifecycle()
    val scrollMode by viewModel.scrollMode.collectAsStateWithLifecycle()
    val pageTint by viewModel.pageTint.collectAsStateWithLifecycle()
    val isReadingTextMode by viewModel.isReadingTextMode.collectAsStateWithLifecycle()
    val readingFontSizeSp by viewModel.readingTextFontSizeSp.collectAsStateWithLifecycle()
    val readingLineHeightMult by viewModel.readingTextLineHeightMult.collectAsStateWithLifecycle()
    val readingHeadingScale by viewModel.readingHeadingScale.collectAsStateWithLifecycle()
    val isTtsPlayerMinimized by viewModel.isTtsPlayerMinimized.collectAsStateWithLifecycle()
    val autoMinimizeFixedPages by viewModel.autoMinimizeFixedPages.collectAsStateWithLifecycle()
    val isBookmarked by viewModel.isBookmarked.collectAsStateWithLifecycle()
    val pdfChapters by viewModel.pdfChapters.collectAsStateWithLifecycle()
    val drawerChapters by viewModel.drawerBookChapters.collectAsStateWithLifecycle()
    val activeChapterIndex by viewModel.activeChapterIndex.collectAsStateWithLifecycle()
    val isExtractingChapter by viewModel.isExtractingChapter.collectAsStateWithLifecycle()
    val chapterExtractError by viewModel.chapterExtractError.collectAsStateWithLifecycle()
    val activeChapterContent by viewModel.activeChapterContent.collectAsStateWithLifecycle()

    KeepScreenOn(readerPreferences.keepScreenOn)

    val showTranslateSheet by viewModel.showTranslateSheet.collectAsStateWithLifecycle()
    val targetLang by viewModel.targetLang.collectAsStateWithLifecycle()
    val engine by viewModel.engine.collectAsStateWithLifecycle()
    val displayMode by viewModel.displayMode.collectAsStateWithLifecycle()
    val hindiStyle by viewModel.hindiStyle.collectAsStateWithLifecycle()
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
    val savedBadgesByChapter by remember(book?.id) {
        viewModel.observeSavedLanguageEngineBadges()
    }.collectAsStateWithLifecycle(initialValue = emptyMap())
    val downloadedVoiceTags by remember(book?.id) {
        viewModel.observeDownloadedVoiceTags()
    }.collectAsStateWithLifecycle(initialValue = emptySet())

    var areToolbarsVisible by remember { mutableStateOf(false) }
    var isDrawerOpen by remember { mutableStateOf(false) }
    var showReaderSettingsCard by remember { mutableStateOf(false) }
    var showStyleCard by remember { mutableStateOf(false) }
    var hasRenderedInitialPage by remember(book?.id) {
        mutableStateOf(pdfPages.any { it != null } || previewPages.any { it != null })
    }

    LaunchedEffect(pdfPages, previewPages) {
        if (!hasRenderedInitialPage && (pdfPages.any { it != null } || previewPages.any { it != null })) {
            hasRenderedInitialPage = true
            if (BuildConfig.DEBUG) {
                android.util.Log.d(
                    "StartupPerf",
                    "PDF Page 1 rendered in ${SystemClock.elapsedRealtime() - viewModel.openedAtElapsedMs}ms",
                )
            }
        }
    }

    var pdfContentLaidOut by remember(book?.id) { mutableStateOf(false) }
    val isPdfVisibleForPerf = !isLoading && pdfContentLaidOut && (hasRenderedInitialPage || isReadingTextMode)
    LaunchedEffect(book?.id, isPdfVisibleForPerf) {
        val activeBook = book
        if (activeBook != null && isPdfVisibleForPerf) {
            androidx.compose.runtime.withFrameNanos { }
            androidx.compose.runtime.withFrameNanos { }
            com.wxn.reader.data.source.local.PerfColorTelemetry.markBookFirstVisiblePaint(
                bookId = activeBook.id,
                title = activeBook.title,
                fileType = "PDF",
                warmHit = viewModel.wasInitialPageWarmHit,
                chapterIndex = currentPage + 1,
                chapterName = "p${currentPage + 1}",
                chaptersCount = pageCount,
            )
        }
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    val pdfHintPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("app_ui_hints", android.content.Context.MODE_PRIVATE)
    }
    var showPdfSoftNotifPrompt by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.toggleListen()
    }

    fun triggerListenWithPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                viewModel.toggleListen()
            } else if (!pdfHintPrefs.getBoolean("soft_notif_prompt_shown", false)) {
                showPdfSoftNotifPrompt = true
            } else {
                // Already asked once — allow in-app listening cleanly without nagging Android's raw prompt
                viewModel.toggleListen()
            }
        } else {
            viewModel.toggleListen()
        }
    }

    if (showPdfSoftNotifPrompt && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AlertDialog(
            onDismissRequest = {
                pdfHintPrefs.edit().putBoolean("soft_notif_prompt_shown", true).apply()
                showPdfSoftNotifPrompt = false
                viewModel.toggleListen()
            },
            title = {
                Text(
                    text = stringResource(R.string.notification_permission_explanation_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.notification_permission_explanation_message),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pdfHintPrefs.edit().putBoolean("soft_notif_prompt_shown", true).apply()
                        showPdfSoftNotifPrompt = false
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    },
                ) {
                    Text(text = stringResource(R.string.notification_permission_continue))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pdfHintPrefs.edit().putBoolean("soft_notif_prompt_shown", true).apply()
                        showPdfSoftNotifPrompt = false
                        viewModel.toggleListen()
                    },
                ) {
                    Text(text = stringResource(R.string.notif_soft_not_now))
                }
            },
        )
    }

    val isTtsCardVisible = ttsPanelStatus != TtsPlayerPanelStatus.PanelClose
    val isLightPageTint = pageTint.isLight
    val showSystemBars = areToolbarsVisible ||
        isDrawerOpen ||
        showTranslateSheet ||
        showReaderSettingsCard ||
        showStyleCard

    val colorSchemeOption = themePreferences?.colorScheme ?: ColorSchemeOption.DYNAMIC
    val pdfColorScheme = remember(pageTint, colorSchemeOption, context) {
        buildPdfSyncedColorScheme(
            pageTint = pageTint,
            baseOption = colorSchemeOption,
            context = context,
        )
    }

    SideEffect {
        (context as? Activity)?.window?.let { window ->
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = isLightPageTint
            controller.isAppearanceLightNavigationBars = isLightPageTint
        }
    }

    var hasInitialStatusBarSettled by remember { mutableStateOf(false) }
    LaunchedEffect(showSystemBars, isLightPageTint) {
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
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.isAppearanceLightStatusBars = isLightPageTint
            controller.isAppearanceLightNavigationBars = isLightPageTint
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (showSystemBars) {
                hasInitialStatusBarSettled = true
                controller.show(WindowInsetsCompat.Type.statusBars())
            } else {
                if (!hasInitialStatusBarSettled) {
                    delay(300L)
                }
                hasInitialStatusBarSettled = true
                controller.hide(WindowInsetsCompat.Type.statusBars())
            }
        }
    }

    // Scoped Predictive Back: overlays (Chapters, Settings, Style, Translate) each handle their own
    // PredictiveBackHandler; Reading View tracks edge-swipe back smoothly into Original PDF,
    // and Original PDF leaves Android/NavHost Predictive Back unblocked.
    val readingBackProgress = remember { Animatable(0f) }
    val anyPdfOverlayOpen = isDrawerOpen || showReaderSettingsCard || showStyleCard || showTranslateSheet
    PredictiveBackHandler(enabled = isReadingTextMode && !anyPdfOverlayOpen) { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                readingBackProgress.snapTo(backEvent.progress.coerceIn(0f, 1f))
            }
            readingBackProgress.snapTo(0f)
            viewModel.exitReadingTextMode()
        } catch (_: CancellationException) {
            readingBackProgress.animateTo(0f)
        }
    }

    val latestLoadingForPerf by androidx.compose.runtime.rememberUpdatedState(isLoading)
    DisposableEffect(Unit) {
        com.wxn.reader.presentation.bookReader.BookOpenPreWarmer.isReaderActive = true
        FullScreenManager.registerReadPage()
        onDispose {
            com.wxn.reader.presentation.bookReader.BookOpenPreWarmer.isReaderActive = false
            com.wxn.reader.data.source.local.PerfColorTelemetry.markReaderClosed(latestLoadingForPerf)
            FullScreenManager.unregisterReadPage()
            (context as? Activity)?.window?.let { window ->
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.isAppearanceLightStatusBars = !appDarkTheme
                controller.isAppearanceLightNavigationBars = !appDarkTheme
                controller.show(WindowInsetsCompat.Type.statusBars())
            }
        }
    }

    DisposableEffect(currentPage) {
        onDispose {
            viewModel.saveReadingProgress(currentPage)
        }
    }

    val pageBackdropColor = pdfColorScheme.background
    val readingTextColor = pdfColorScheme.onBackground
    val readingMutedColor = readingTextColor.copy(alpha = 0.68f)

    val pdfImageColorFilter = remember(pageTint) {
        when (pageTint) {
            PdfPageTint.PAPER_WHITE -> null
            PdfPageTint.WARM_CREAM -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        0.957f, 0f, 0f, 0f, 0f,
                        0f, 0.925f, 0f, 0f, 0f,
                        0f, 0f, 0.847f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            )
            PdfPageTint.WARM_DARK -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -0.84f, 0f, 0f, 0f, 224f,
                        0f, -0.82f, 0f, 0f, 212f,
                        0f, 0f, -0.78f, 0f, 192f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            )
            PdfPageTint.NIGHT_DARK -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -0.86f, 0f, 0f, 0f, 237f,
                        0f, -0.86f, 0f, 0f, 237f,
                        0f, 0f, -0.86f, 0f, 237f,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            )
            PdfPageTint.AMOLED_BLACK -> ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        -0.90f, 0f, 0f, 0f, 230f,
                        0f, -0.90f, 0f, 0f, 230f,
                        0f, 0f, -0.90f, 0f, 230f,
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
    LaunchedEffect(verticalListState, horizontalPagerState) {
        snapshotFlow { verticalListState.isScrollInProgress || horizontalPagerState.isScrollInProgress }
            .collect { scrolling ->
                val cur = com.wxn.reader.data.source.local.PerfColorTelemetry.activeSurface
                if (scrolling || (cur != "Anim_Open" && cur != "Anim_Close")) {
                    com.wxn.reader.data.source.local.PerfColorTelemetry.setActiveSurface(if (scrolling) "Pdf_Scroll" else "Pdf_Idle")
                }
            }
    }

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

    LaunchedEffect(pageOffset, isReadingTextMode) {
        if (!isReadingTextMode && pageOffset != 0 && pageCount > 0) {
            val target = (currentPage + pageOffset).coerceIn(0, pageCount - 1)
            viewModel.jumpToPage(target)
            viewModel.resetPageOffset()
        }
    }

    val transitionController = rememberBookTransitionController()
    val cardOpeningBackdrop = pageBackdropColor

    CompositionLocalProvider(LocalIsDarkTheme provides !isLightPageTint) {
        MaterialTheme(colorScheme = pdfColorScheme) {
            BookTransitionContainer(
                bookId = book?.id ?: BookTransitionState.activeBookId,
                format = "PDF",
                opaqueCardBackground = cardOpeningBackdrop,
                predictiveBackEnabled = !isReadingTextMode && !anyPdfOverlayOpen && !isTtsCardVisible,
                controller = transitionController,
                coverPath = book?.coverImage,
                title = displayTitle,
                onCloseComplete = {
                    if (!navController.popBackStack()) {
                        navigateToHome(navController)
                    }
                },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(cardOpeningBackdrop),
                ) {
                // Main Reader Content
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coords ->
                            if (!pdfContentLaidOut && coords.isAttached && coords.size.width > 0 && coords.size.height > 0) {
                                pdfContentLaidOut = true
                            }
                        },
                ) {
                    val showSingleCenteredLoader = isLoading || (
                        !isReadingTextMode &&
                            errorMessage == null &&
                            pageCount > 0 &&
                            !hasRenderedInitialPage &&
                            initialPage !in failedPages
                        )

                    when {
                        isLoading -> {
                            // Single centered loader rendered below
                        }

                        errorMessage != null -> {
                            val isDeleting by viewModel.isDeleting.collectAsStateWithLifecycle()
                            val friendlyError = remember(errorMessage) {
                                ErrorReportManager.mapError(rawMessage = errorMessage).userMessage
                            }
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
                                    contentDescription = friendlyError,
                                    modifier = Modifier.size(64.dp),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = friendlyError,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                FilledTonalButton(
                                    onClick = {
                                        ErrorReportManager.copyAndShareWhatsAppReport(
                                            context = context,
                                            contextHint = errorMessage,
                                            activeBookFormat = "PDF",
                                            activeModel = "pdf-renderer",
                                        )
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BugReport,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy / WhatsApp Report")
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Button(
                                        onClick = {
                                            coroutineScope.launch {
                                                viewModel.removeCurrentBook()
                                                BookTransitionState.isReturningFromBook = true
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
                                    FilledTonalButton(onClick = {
                                        BookTransitionState.isReturningFromBook = true
                                        navigateToHome(navController)
                                    }) {
                                        Text(stringResource(R.string.ignore))
                                    }
                                }
                            }
                        }

                        isReadingTextMode -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val p = readingBackProgress.value
                                        scaleX = 1f - (p * 0.08f)
                                        scaleY = 1f - (p * 0.08f)
                                        alpha = (1f - p * 0.25f).coerceIn(0f, 1f)
                                    },
                            ) {
                                PdfReadingTextView(
                                    scrollMode = scrollMode,
                                    activeChapterIndex = activeChapterIndex,
                                    activeSectionTitle = activeSection?.title,
                                    currentPage = currentPage,
                                    pageCount = pageCount,
                                    pageOffset = pageOffset,
                                    isExtractingChapter = isExtractingChapter,
                                    chapterExtractError = chapterExtractError,
                                    activeChapterContent = activeChapterContent,
                                    cachedTranslation = cachedTranslation,
                                    displayMode = displayMode,
                                    readingFontSizeSp = readingFontSizeSp,
                                    readingLineHeightMult = readingLineHeightMult,
                                    readingHeadingScale = readingHeadingScale,
                                    pageBackdropColor = pageBackdropColor,
                                    readingTextColor = readingTextColor,
                                    readingMutedColor = readingMutedColor,
                                    ttsPrefs = ttsPrefs,
                                    ttsState = ttsState,
                                    ttsPlayStatus = ttsPlayStatus,
                                    isTtsPlayerMinimized = isTtsPlayerMinimized,
                                    drawerChapters = drawerChapters,
                                    pdfChaptersCount = pdfChapters.size,
                                    onToggleToolbars = { areToolbarsVisible = !areToolbarsVisible },
                                    onSeekToParagraph = { idx -> viewModel.seekToParagraph(idx) },
                                    onUpdateCurrentPage = { p -> viewModel.updateCurrentPageFromReadingScroll(p) },
                                    onSelectChapter = { ch -> viewModel.selectChapter(ch) },
                                    onExitReadingMode = { viewModel.exitReadingTextMode() },
                                    onResetPageOffset = { viewModel.resetPageOffset() },
                                )
                            }
                        }

                        // Original PDF View: Vertical Scroll | Horizontal Page
                        else -> {
                            val topSafeInset = WindowInsets.statusBarsIgnoringVisibility
                                .union(WindowInsets.displayCutout)
                                .asPaddingValues()
                                .calculateTopPadding()
                            val bottomSafeInset = WindowInsets.navigationBarsIgnoringVisibility
                                .asPaddingValues()
                                .calculateBottomPadding()
                            val spokenParaForLift = if (isTtsCardVisible && !isTtsPlayerMinimized) {
                                ttsState.currentLocator?.startParagraphIndex
                            } else null
                            val isBottomThirdActive = remember(
                                isTtsCardVisible,
                                isTtsPlayerMinimized,
                                spokenParaForLift,
                                currentPage,
                                activeChapterContent,
                            ) {
                                val content = activeChapterContent
                                if (!isTtsCardVisible || isTtsPlayerMinimized || spokenParaForLift == null || content == null) {
                                    false
                                } else {
                                    val pageParas = content.paragraphPages.withIndex()
                                        .filter { it.value == currentPage }
                                        .map { it.index }
                                    val pos = pageParas.indexOf(spokenParaForLift)
                                    pos >= 0 && pageParas.size >= 3 && pos >= (pageParas.size * 2) / 3
                                }
                            }
                            val liftOffsetPx by animateFloatAsState(
                                targetValue = if (isBottomThirdActive) {
                                    with(LocalDensity.current) { -156.dp.toPx() }
                                } else {
                                    0f
                                },
                                animationSpec = tween(260),
                                label = "pdfBottomThirdLift",
                            )

                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(cardOpeningBackdrop),
                            ) {
                                val viewportWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                                val viewportHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                                val viewportWidthDp = maxWidth
                                val verticalAvailableHeightDp = (
                                    maxHeight - topSafeInset - 8.dp - bottomSafeInset - 16.dp
                                ).coerceAtLeast(320.dp)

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
                                            .background(cardOpeningBackdrop)
                                            .pointerInput(viewportWidthPx, viewportHeightPx) {
                                                detectTapGestures(
                                                    onDoubleTap = { tapOffset ->
                                                        if (scale > 1.05f) {
                                                            scale = 1f
                                                            offsetX = 0f
                                                            offsetY = 0f
                                                        } else {
                                                            val targetScale = 2f
                                                            val maxPanX = (viewportWidthPx * (targetScale - 1f)) / 2f
                                                            val focalDeltaX = tapOffset.x - (viewportWidthPx / 2f)
                                                            scale = targetScale
                                                            offsetX = (-focalDeltaX * (targetScale - 1f)).coerceIn(-maxPanX, maxPanX)
                                                            offsetY = 0f
                                                            val focalDeltaY = tapOffset.y - (viewportHeightPx / 2f)
                                                            if (focalDeltaY != 0f) {
                                                                coroutineScope.launch {
                                                                    verticalListState.scrollBy(focalDeltaY * 0.5f)
                                                                }
                                                            }
                                                        }
                                                    },
                                                    onTap = {
                                                        areToolbarsVisible = !areToolbarsVisible
                                                    },
                                                )
                                            }
                                            .pointerInput(viewportWidthPx) {
                                                awaitEachGesture {
                                                    awaitFirstDown(requireUnconsumed = false)
                                                    do {
                                                        val event = awaitPointerEvent()
                                                        val pointerCount = event.changes.count { it.pressed }
                                                        if (pointerCount >= 2 || scale > 1.02f) {
                                                            val zoomChange = event.calculateZoom()
                                                            val panChange = event.calculatePan()
                                                            val centroid = event.calculateCentroid(useCurrent = true)
                                                            if (zoomChange != 1f || scale > 1.02f) {
                                                                val oldScale = scale
                                                                val nextScale = (oldScale * zoomChange).coerceIn(1f, 3.5f)
                                                                if (nextScale <= 1.02f) {
                                                                    scale = 1f
                                                                    offsetX = 0f
                                                                    offsetY = 0f
                                                                } else {
                                                                    val maxPanX = (viewportWidthPx * (nextScale - 1f)) / 2f
                                                                    val centerX = viewportWidthPx / 2f
                                                                    val anchoredOffsetX = if (centroid.isSpecified && zoomChange != 1f) {
                                                                        val focalX = centroid.x - centerX
                                                                        focalX - (nextScale / oldScale) * (focalX - offsetX) + panChange.x
                                                                    } else {
                                                                        offsetX + panChange.x
                                                                    }
                                                                    scale = nextScale
                                                                    offsetX = anchoredOffsetX.coerceIn(-maxPanX, maxPanX)
                                                                    offsetY = 0f
                                                                    if (panChange.y != 0f) {
                                                                        coroutineScope.launch {
                                                                            verticalListState.scrollBy(-panChange.y)
                                                                        }
                                                                    }
                                                                }
                                                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                                                            }
                                                        }
                                                    } while (event.changes.any { it.pressed })
                                                }
                                            },
                                        contentPadding = PaddingValues(
                                            top = topSafeInset + 8.dp,
                                            bottom = bottomSafeInset + 16.dp,
                                        ),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        items(count = pageCount, key = { it }) { page ->
                                            LaunchedEffect(page) {
                                                viewModel.loadPage(page)
                                            }
                                            if (pageCount == 1) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = verticalAvailableHeightDp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    PdfOriginalPageCard(
                                                        pageIndex = page,
                                                        bitmap = pdfPages.getOrElse(page) { null },
                                                        previewBitmap = previewPages.getOrElse(page) { null },
                                                        isFailed = page in failedPages,
                                                        colorFilter = pdfImageColorFilter,
                                                        scale = scale,
                                                        offsetX = offsetX,
                                                        offsetY = if (page == currentPage) liftOffsetPx else 0f,
                                                        fillMaxHeight = false,
                                                        viewportWidthDp = viewportWidthDp,
                                                        onRetry = { viewModel.loadPage(page) },
                                                    )
                                                }
                                            } else {
                                                PdfOriginalPageCard(
                                                    pageIndex = page,
                                                    bitmap = pdfPages.getOrElse(page) { null },
                                                    previewBitmap = previewPages.getOrElse(page) { null },
                                                    isFailed = page in failedPages,
                                                    colorFilter = pdfImageColorFilter,
                                                    scale = scale,
                                                    offsetX = offsetX,
                                                    offsetY = if (page == currentPage) liftOffsetPx else 0f,
                                                    fillMaxHeight = false,
                                                    viewportWidthDp = viewportWidthDp,
                                                    onRetry = { viewModel.loadPage(page) },
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    LaunchedEffect(horizontalPagerState) {
                                        snapshotFlow { horizontalPagerState.currentPage }.collect { page ->
                                            scale = 1f
                                            offsetX = 0f
                                            offsetY = 0f
                                            viewModel.updateCurrentPageFromOriginalView(page)
                                        }
                                    }

                                    HorizontalPager(
                                        state = horizontalPagerState,
                                        userScrollEnabled = scale <= 1.02f,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(cardOpeningBackdrop)
                                            .pointerInput(viewportWidthPx, viewportHeightPx) {
                                                detectTapGestures(
                                                    onDoubleTap = {
                                                        if (scale > 1.05f) {
                                                            scale = 1f
                                                            offsetX = 0f
                                                            offsetY = 0f
                                                        } else {
                                                            scale = 2f
                                                            val maxPanX = (viewportWidthPx * (scale - 1f)) / 2f
                                                            val maxPanY = (viewportHeightPx * (scale - 1f)) / 2f
                                                            offsetX = offsetX.coerceIn(-maxPanX, maxPanX)
                                                            offsetY = offsetY.coerceIn(-maxPanY, maxPanY)
                                                        }
                                                    },
                                                    onTap = {
                                                        areToolbarsVisible = !areToolbarsVisible
                                                    },
                                                )
                                            }
                                            .pointerInput(viewportWidthPx, viewportHeightPx) {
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
                                                                    val maxPanX = (viewportWidthPx * (nextScale - 1f)) / 2f
                                                                    val maxPanY = (viewportHeightPx * (nextScale - 1f)) / 2f
                                                                    scale = nextScale
                                                                    offsetX = (offsetX + panChange.x).coerceIn(-maxPanX, maxPanX)
                                                                    offsetY = (offsetY + panChange.y).coerceIn(-maxPanY, maxPanY)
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
                                            previewBitmap = previewPages.getOrElse(page) { null },
                                            isFailed = page in failedPages,
                                            colorFilter = pdfImageColorFilter,
                                            scale = scale,
                                            offsetX = offsetX,
                                            offsetY = offsetY + (if (page == currentPage) liftOffsetPx else 0f),
                                            fillMaxHeight = true,
                                            viewportWidthDp = viewportWidthDp,
                                            onRetry = { viewModel.loadPage(page) },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    var showSlowPdfSkeleton by remember { mutableStateOf(false) }
                    LaunchedEffect(showSingleCenteredLoader) {
                        if (showSingleCenteredLoader) {
                            delay(900L)
                            showSlowPdfSkeleton = true
                        } else {
                            showSlowPdfSkeleton = false
                        }
                    }
                    AnimatedVisibility(
                        visible = showSingleCenteredLoader && showSlowPdfSkeleton,
                        enter = fadeIn(animationSpec = tween(240)),
                        exit = fadeOut(animationSpec = tween(160)),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        com.wxn.reader.presentation.sharedComponents.CalmBookPageSkeleton(
                            backgroundColor = pageBackdropColor,
                            contentColor = readingTextColor,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                // Theme-matched top readability gradient tied strictly to toolbar visibility
                val topScrimAlpha by animateFloatAsState(
                    targetValue = if (areToolbarsVisible) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = if (areToolbarsVisible) 240 else 160,
                        easing = if (areToolbarsVisible) M3Motion.EmphasizedDecelerate else M3Motion.EmphasizedAccelerate,
                    ),
                    label = "pdfTopReadabilityAlpha",
                )
                if (topScrimAlpha > 0.001f) {
                    PdfTopReadabilityGradient(
                        pageBackgroundColor = pageBackdropColor,
                        scrimAlpha = topScrimAlpha,
                        compactStatusOnly = !areToolbarsVisible,
                    )
                }

                // Unified Top Bar: Back | Title + Subtitle | (Original PDF <-> Reading View) + Bookmark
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
                        isBookmarked = isBookmarked,
                        onBackClick = {
                            if (isReadingTextMode) {
                                viewModel.exitReadingTextMode()
                            } else {
                                transitionController.requestClose("BACK_BUTTON")
                            }
                        },
                        onToggleOriginalOrText = {
                            if (isReadingTextMode) {
                                viewModel.exitReadingTextMode()
                            } else {
                                viewModel.enterReadingTextMode()
                            }
                        },
                        onToggleBookmark = { viewModel.toggleBookmark() },
                    )
                }

                // Measure bottom bar clearance for floating overlays / TtsPlayer
                val density = LocalDensity.current
                var bottomBarHeightPx by remember { mutableIntStateOf(0) }
                val navBarBottomDp = WindowInsets.navigationBarsIgnoringVisibility
                    .asPaddingValues()
                    .calculateBottomPadding()
                val bottomBarHeightDp = with(density) { bottomBarHeightPx.toDp() }
                val showBottomBar = areToolbarsVisible && !isTtsCardVisible
                val floatingMenuBottomClearance = if (showBottomBar && bottomBarHeightDp > 0.dp) {
                    bottomBarHeightDp + 8.dp
                } else {
                    navBarBottomDp + 12.dp
                }
                val ttsBottomClearance = navBarBottomDp + 12.dp

                // Real HandyReader TtsPlayer (Play/Pause, wavy scrubber, buffered track, corner mini-pill, pure page fade)
                TtsPlayerContent(
                    bottomClearance = ttsBottomClearance,
                    pageBackgroundColor = pageBackdropColor,
                    isMinimized = isTtsPlayerMinimized,
                    onToggleMinimize = { viewModel.setTtsPlayerMinimized(it) },
                    autoMinimizeFixedPages = autoMinimizeFixedPages,
                    onAutoMinimizeFixedPagesChanged = { viewModel.setAutoMinimizeFixedPages(it) },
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

                // Prevent book text from bleeding visually behind or below detached floating sheets
                AnimatedVisibility(
                    visible = anyPdfOverlayOpen,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(160)),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(floatingMenuBottomClearance + 110.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            pageBackdropColor.copy(alpha = 0.86f),
                                            pageBackdropColor.copy(alpha = 0.96f),
                                        )
                                    )
                                ),
                        )
                    }
                }

                // Real Chapters Drawer (TOC / 10-page fallback sections + sequential Download All Chapters + Saved Badges)
                PdfChaptersDrawer(
                    book = book,
                    chapters = drawerChapters,
                    curChapterIndex = activeChapterIndex,
                    hasGeminiKey = geminiApiKey.isNotBlank(),
                    scopedStatuses = scopedStatuses,
                    savedBadgesByChapter = savedBadgesByChapter,
                    batchDownloadState = batchDownloadState,
                    isOpen = isDrawerOpen,
                    bottomClearance = floatingMenuBottomClearance,
                    onClose = { isDrawerOpen = false },
                    onChapterSelect = { chapter ->
                        isDrawerOpen = false
                        viewModel.selectChapter(chapter)
                    },
                    onDownloadChapter = { chIdx, mode -> viewModel.downloadOfflineChapter(chIdx, mode) },
                    onDownloadChapterWithLang = { chIdx, mode, lang ->
                        viewModel.downloadOfflineChapterWithLang(chIdx, mode, lang)
                    },
                    onDownloadAllChapters = { mode -> viewModel.downloadAllOfflineChapters(mode) },
                    onCancelAllDownloads = { viewModel.cancelAllOfflineChapterDownloads() },
                    onCancelChapterDownload = { chIdx -> viewModel.cancelOfflineChapterDownload(chIdx) },
                    onDeleteChapter = { chIdx -> viewModel.deleteOfflineChapter(chIdx) },
                    onRebuildChapter = { chIdx -> viewModel.rebuildOfflineChapter(chIdx) },
                    onExportChapter = { chIdx, chName -> viewModel.exportOfflineChapterAudiobook(chIdx, chName) },
                )

                // Single-tap Reader Settings Card (Scroll Mode: Vertical Scroll | Horizontal Page, Keep Screen On, Volume Keys)
                if (showReaderSettingsCard) {
                    PdfReaderSettingsCard(
                        scrollMode = scrollMode,
                        keepScreenOn = readerPreferences.keepScreenOn,
                        volumeKeyPageTurning = readerPreferences.volumeKeyPageTurning,
                        bottomClearance = floatingMenuBottomClearance,
                        onScrollModeSelected = { viewModel.setScrollMode(it) },
                        onKeepScreenOnChanged = { viewModel.updateKeepScreenOn(it) },
                        onVolumeKeysChanged = { viewModel.updateVolumeKeyPageTurning(it) },
                        onDismiss = { showReaderSettingsCard = false },
                    )
                }

                // Single-tap Style (Appearance) Card (Text Size, Heading Size, Line Spacing, 5 Synced Page Tints)
                if (showStyleCard) {
                    PdfStyleCard(
                        pageTint = pageTint,
                        fontSizeSp = readingFontSizeSp,
                        lineHeightMult = readingLineHeightMult,
                        headingScale = readingHeadingScale,
                        bottomClearance = floatingMenuBottomClearance,
                        onPageTintSelected = { viewModel.setPageTint(it) },
                        onFontSizeChanged = { viewModel.setReadingTextFontSizeSp(it) },
                        onLineHeightChanged = { viewModel.setReadingTextLineHeightMult(it) },
                        onHeadingScaleChanged = { viewModel.setReadingHeadingScale(it) },
                        onDismiss = { showStyleCard = false },
                    )
                }

                // Unified tap-to-hide Bottom Reader Bar: Chapters | Listen | Translate | Reader | Style
                // Hidden completely whenever Listen player is visible (isTtsCardVisible), restored on close/minimize.
                Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                    PdfUnifiedBottomBar(
                        showToolbar = showBottomBar,
                        pageCount = pageCount,
                        currentPage = currentPage,
                        isDrawerOpen = isDrawerOpen,
                        isListenActive = isTtsCardVisible,
                        isListenPending = ttsPlayStatus.isPending,
                        isTranslateActive = showTranslateSheet,
                        isReaderSettingsOpen = showReaderSettingsCard,
                        isStyleOpen = showStyleCard,
                        onPageChange = { newPage0Based -> viewModel.jumpToPage(newPage0Based) },
                        onToggleDrawer = {
                            val next = !isDrawerOpen
                            if (next) {
                                showReaderSettingsCard = false
                                showStyleCard = false
                                viewModel.dismissTranslateSheet()
                                viewModel.syncActiveChapterToCurrentPage()
                            }
                            isDrawerOpen = next
                        },
                        onListenClick = {
                            isDrawerOpen = false
                            showReaderSettingsCard = false
                            showStyleCard = false
                            viewModel.dismissTranslateSheet()
                            triggerListenWithPermission()
                        },
                        onTranslateClick = {
                            isDrawerOpen = false
                            showReaderSettingsCard = false
                            showStyleCard = false
                            viewModel.openTranslateSheet()
                        },
                        onReaderClick = {
                            val next = !showReaderSettingsCard
                            if (next) {
                                isDrawerOpen = false
                                showStyleCard = false
                                viewModel.dismissTranslateSheet()
                            }
                            showReaderSettingsCard = next
                        },
                        onStyleClick = {
                            val next = !showStyleCard
                            if (next) {
                                isDrawerOpen = false
                                showReaderSettingsCard = false
                                viewModel.dismissTranslateSheet()
                            }
                            showStyleCard = next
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
                        hindiStyle = hindiStyle,
                        isTranslating = isTranslating,
                        isCached = cachedTranslation != null,
                        statusMessage = translateStatus,
                        errorMessage = translateError,
                        showFootnoteToggle = true,
                        bottomClearance = floatingMenuBottomClearance,
                        bookFormat = "PDF",
                        onTargetLangSelected = { viewModel.setTargetLang(it) },
                        onEngineSelected = { viewModel.setEngine(it) },
                        onDisplayModeSelected = { mode ->
                            viewModel.setDisplayMode(mode)
                            if (mode != TranslationDisplayMode.ORIGINAL && !isReadingTextMode) {
                                viewModel.enterReadingTextMode()
                            }
                        },
                        onHindiStyleSelected = { viewModel.setHindiStyle(it) },
                        onSkipFootnotesChanged = { viewModel.setSkipFootnotesInAudio(it) },
                        onTranslateClick = { forceRefresh -> viewModel.triggerTranslate(forceRefresh) },
                        onTranslateOfflineClick = { viewModel.translateOfflineInstead() },
                        onListenClick = {
                            if (displayMode == TranslationDisplayMode.ORIGINAL) {
                                viewModel.setDisplayMode(TranslationDisplayMode.TRANSLATED)
                            }
                            viewModel.dismissTranslateSheet()
                            triggerListenWithPermission()
                        },
                        onDismiss = { viewModel.dismissTranslateSheet() },
                    )
                }
                }
            }

            SetFullScreen(
                context = context,
                showSystemBars = showSystemBars,
                isLightBars = isLightPageTint,
            )
        }
    }
}

private fun buildPdfSyncedColorScheme(
    pageTint: PdfPageTint,
    baseOption: ColorSchemeOption,
    context: android.content.Context,
): ColorScheme {
    val isDark = !pageTint.isLight
    val base = baseOption.resolve(isDark = isDark, context = context)
    return when (pageTint) {
        PdfPageTint.PAPER_WHITE -> base.copy(
            background = Color.White,
            onBackground = Color(0xFF1C1B1F),
            surface = Color.White,
            onSurface = Color(0xFF1C1B1F),
            surfaceVariant = Color(0xFFE9EBEF),
            onSurfaceVariant = Color(0xFF49454F),
            surfaceDim = Color(0xFFECEEF2),
            surfaceBright = Color.White,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFF6F7FA),
            surfaceContainer = Color(0xFFF0F1F5),
            surfaceContainerHigh = Color(0xFFE8EAEE),
            surfaceContainerHighest = Color(0xFFE0E2E8),
            outlineVariant = Color(0xFFD2D4DC),
        )
        PdfPageTint.WARM_CREAM -> base.copy(
            background = Color(0xFFF4ECD8),
            onBackground = Color(0xFF3E3022),
            surface = Color(0xFFF4ECD8),
            onSurface = Color(0xFF3E3022),
            surfaceVariant = Color(0xFFE5D8BC),
            onSurfaceVariant = Color(0xFF5C4B37),
            surfaceDim = Color(0xFFE8DEC4),
            surfaceBright = Color(0xFFFAF4E4),
            surfaceContainerLowest = Color(0xFFFAF4E6),
            surfaceContainerLow = Color(0xFFF0E4CA),
            surfaceContainer = Color(0xFFE9DBC0),
            surfaceContainerHigh = Color(0xFFE2D3B4),
            surfaceContainerHighest = Color(0xFFDACAA8),
            secondaryContainer = Color(0xFFE2CEAB),
            onSecondaryContainer = Color(0xFF3E2723),
            outlineVariant = Color(0xFFCBBBA0),
        )
        PdfPageTint.WARM_DARK -> base.copy(
            background = Color(0xFF1F1A14),
            onBackground = Color(0xFFEDE0CE),
            surface = Color(0xFF1F1A14),
            onSurface = Color(0xFFEDE0CE),
            surfaceVariant = Color(0xFF342C23),
            onSurfaceVariant = Color(0xFFCBBCA8),
            surfaceDim = Color(0xFF18140F),
            surfaceBright = Color(0xFF3A3127),
            surfaceContainerLowest = Color(0xFF15110D),
            surfaceContainerLow = Color(0xFF262019),
            surfaceContainer = Color(0xFF2D261E),
            surfaceContainerHigh = Color(0xFF372E25),
            surfaceContainerHighest = Color(0xFF42372D),
            outlineVariant = Color(0xFF504337),
        )
        PdfPageTint.NIGHT_DARK -> base.copy(
            background = Color(0xFF121212),
            onBackground = Color(0xFFE6E1D8),
            surface = Color(0xFF121212),
            onSurface = Color(0xFFE6E1D8),
            surfaceVariant = Color(0xFF2B2B2F),
            onSurfaceVariant = Color(0xFFC4BFB6),
            surfaceDim = Color(0xFF0E0E10),
            surfaceBright = Color(0xFF2C2C30),
            surfaceContainerLowest = Color(0xFF0C0C0E),
            surfaceContainerLow = Color(0xFF1B1B1E),
            surfaceContainer = Color(0xFF222226),
            surfaceContainerHigh = Color(0xFF2B2B30),
            surfaceContainerHighest = Color(0xFF34343A),
            outlineVariant = Color(0xFF42424A),
        )
        PdfPageTint.AMOLED_BLACK -> base.copy(
            background = Color.Black,
            onBackground = Color(0xFFE2E2E6),
            surface = Color.Black,
            onSurface = Color(0xFFE2E2E6),
            surfaceVariant = Color(0xFF1C1C20),
            onSurfaceVariant = Color(0xFFB4B4BC),
            surfaceDim = Color.Black,
            surfaceBright = Color(0xFF1E1E22),
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF111114),
            surfaceContainer = Color(0xFF17171B),
            surfaceContainerHigh = Color(0xFF202025),
            surfaceContainerHighest = Color(0xFF2A2A30),
            outlineVariant = Color(0xFF383840),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PdfTopReadabilityGradient(
    pageBackgroundColor: Color,
    scrimAlpha: Float,
    compactStatusOnly: Boolean,
) {
    val topSafeInset = WindowInsets.statusBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .asPaddingValues()
        .calculateTopPadding()
    val topFadeHeight = if (compactStatusOnly) {
        (topSafeInset + 22.dp).coerceAtLeast(48.dp)
    } else {
        (topSafeInset + 96.dp).coerceAtLeast(124.dp)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(topFadeHeight)
                .background(
                    brush = Brush.verticalGradient(
                        0.0f to pageBackgroundColor.copy(alpha = 0.98f * scrimAlpha),
                        0.62f to pageBackgroundColor.copy(alpha = 0.94f * scrimAlpha),
                        0.84f to pageBackgroundColor.copy(alpha = 0.44f * scrimAlpha),
                        1.0f to Color.Transparent,
                    )
                )
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PdfReadingTextView(
    scrollMode: PdfScrollMode,
    activeChapterIndex: Int,
    activeSectionTitle: String?,
    currentPage: Int,
    pageCount: Int,
    pageOffset: Int,
    isExtractingChapter: Boolean,
    chapterExtractError: String?,
    activeChapterContent: CachedPdfChapterContent?,
    cachedTranslation: com.wxn.reader.util.translation.CachedTranslation?,
    displayMode: TranslationDisplayMode,
    readingFontSizeSp: Float,
    readingLineHeightMult: Float,
    readingHeadingScale: Float = 1.25f,
    pageBackdropColor: Color,
    readingTextColor: Color,
    readingMutedColor: Color,
    ttsPrefs: com.wxn.bookread.data.model.preference.TtsPreferences?,
    ttsState: com.wxn.reader.service.TtsState,
    ttsPlayStatus: TtsPlaybackStatus,
    isTtsPlayerMinimized: Boolean = false,
    drawerChapters: List<com.wxn.base.bean.BookChapter>,
    pdfChaptersCount: Int,
    onToggleToolbars: () -> Unit,
    onSeekToParagraph: (Int) -> Unit,
    onUpdateCurrentPage: (Int) -> Unit,
    onSelectChapter: (com.wxn.base.bean.BookChapter) -> Unit,
    onExitReadingMode: () -> Unit,
    onResetPageOffset: () -> Unit,
) {
    val highlightStyle = ttsPrefs?.highlightStyle ?: TtsHighlightStyle.SOFT_TONAL_PILL
    val autoScroll = ttsPrefs?.autoScrollWithNarration ?: true
    val spokenParagraphIdx = if (ttsState.ttsPlayerStatus != TtsPlaybackStatus.IDLE &&
        ttsState.currentChapterIndex == activeChapterIndex
    ) {
        ttsState.currentLocator?.startParagraphIndex
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackdropColor)
            .pointerInput(Unit) {
                detectTapGestures { onToggleToolbars() }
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
                        text = chapterExtractError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = readingMutedColor,
                    )
                    FilledTonalButton(onClick = onExitReadingMode) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Original PDF")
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

                if (scrollMode == PdfScrollMode.VERTICAL) {
                    val readingListState = rememberLazyListState()
                    val coroutineScope = rememberCoroutineScope()
                    val isPlayingNow = ttsSessionActiveOrPlaying(ttsPlayStatus)
                    var autoFollowPaused by remember(activeChapterIndex) { mutableStateOf(false) }
                    var isProgrammaticScroll by remember { mutableStateOf(false) }
                    var offscreenDir by remember { mutableIntStateOf(0) }

                    LaunchedEffect(readingListState) {
                        snapshotFlow { readingListState.isScrollInProgress }
                            .collect { busy ->
                                if (busy && !isProgrammaticScroll && isPlayingNow) {
                                    autoFollowPaused = true
                                }
                            }
                    }

                    LaunchedEffect(isPlayingNow, autoScroll) {
                        if (!isPlayingNow) {
                            autoFollowPaused = false
                            offscreenDir = 0
                        } else if (autoScroll) {
                            autoFollowPaused = false
                        }
                    }

                    LaunchedEffect(spokenParagraphIdx, autoScroll, autoFollowPaused, readingListState.firstVisibleItemIndex) {
                        if (!isPlayingNow || spokenParagraphIdx == null || spokenParagraphIdx < 0) {
                            offscreenDir = 0
                            return@LaunchedEffect
                        }
                        val targetItem = (spokenParagraphIdx + 1).coerceAtLeast(0)
                        val vis = readingListState.layoutInfo.visibleItemsInfo
                        if (autoFollowPaused || !autoScroll) {
                            offscreenDir = when {
                                vis.any { it.index == targetItem } -> 0
                                vis.isNotEmpty() && targetItem < vis.first().index -> -1
                                vis.isNotEmpty() -> 1
                                else -> 0
                            }
                        } else {
                            offscreenDir = 0
                            isProgrammaticScroll = true
                            try {
                                readingListState.animateScrollToItem(targetItem)
                            } finally {
                                isProgrammaticScroll = false
                            }
                        }
                    }

                    val dynamicBottomPad by animateDpAsState(
                        targetValue = when {
                            ttsPlayStatus == TtsPlaybackStatus.IDLE -> 32.dp
                            isTtsPlayerMinimized -> 96.dp
                            else -> 252.dp
                        },
                        animationSpec = tween(220),
                        label = "pdfReadingBottomPad",
                    )

                    LaunchedEffect(readingListState, activeChapterContent) {
                        val content = activeChapterContent ?: return@LaunchedEffect
                        snapshotFlow { readingListState.firstVisibleItemIndex }.collect { itemIdx ->
                            val paraIdx = (itemIdx - 1).coerceAtLeast(0)
                            content.paragraphPages.getOrNull(paraIdx)?.let(onUpdateCurrentPage)
                        }
                    }

                    LaunchedEffect(pageOffset) {
                        if (pageOffset != 0) {
                            val totalItems = itemsToShow.size + 1
                            val targetIdx = (readingListState.firstVisibleItemIndex + pageOffset * 2)
                                .coerceIn(0, totalItems.coerceAtLeast(1) - 1)
                            coroutineScope.launch {
                                readingListState.animateScrollToItem(targetIdx)
                            }
                            onResetPageOffset()
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = readingListState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = topSafeInset + 64.dp,
                                bottom = bottomSafeInset + dynamicBottomPad,
                            ),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            item(key = "chapter_header") {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 4.dp),
                                ) {
                                    Text(
                                        text = activeSectionTitle ?: "Chapter ${activeChapterIndex + 1}",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontSize = (20f * readingHeadingScale).sp,
                                            lineHeight = (26f * readingHeadingScale).sp,
                                        ),
                                        fontWeight = FontWeight.Bold,
                                        color = readingTextColor,
                                    )
                                    Text(
                                        text = "${currentPage + 1} / ${pageCount.coerceAtLeast(1)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = readingMutedColor,
                                    )
                                }
                            }

                            itemsIndexed(
                                items = itemsToShow,
                                key = { idx, _ -> "p_${activeChapterIndex}_$idx" },
                            ) { idx, para ->
                                val orig = if (showTranslated) {
                                    activeCache?.originalParagraphs?.getOrNull(idx).orEmpty()
                                } else ""
                                PdfReadingParagraphItem(
                                    para = para,
                                    orig = orig,
                                    displayMode = displayMode,
                                    showTranslated = showTranslated,
                                    isSpoken = spokenParagraphIdx == idx,
                                    isDimmed = spokenParagraphIdx != null &&
                                        spokenParagraphIdx != idx &&
                                        highlightStyle == TtsHighlightStyle.FOCUS_DIMMING,
                                    highlightStyle = highlightStyle,
                                    readingFontSizeSp = readingFontSizeSp,
                                    readingLineHeightMult = readingLineHeightMult,
                                    readingHeadingScale = readingHeadingScale,
                                    readingTextColor = readingTextColor,
                                    readingMutedColor = readingMutedColor,
                                    onClick = {
                                        if (ttsSessionActiveOrPlaying(ttsPlayStatus)) {
                                            onSeekToParagraph(idx)
                                        } else {
                                            onToggleToolbars()
                                        }
                                    },
                                )
                            }

                            if (pdfChaptersCount > 1) {
                                item(key = "chapter_footer") {
                                    PdfChapterNavigationFooter(
                                        activeChapterIndex = activeChapterIndex,
                                        drawerChapters = drawerChapters,
                                        onSelectChapter = onSelectChapter,
                                    )
                                }
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = isPlayingNow && autoFollowPaused && offscreenDir != 0 && spokenParagraphIdx != null,
                            enter = fadeIn(tween(180)),
                            exit = fadeOut(tween(140)),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .displayCutoutPadding()
                                .padding(
                                    end = 16.dp,
                                    bottom = bottomSafeInset + if (isTtsPlayerMinimized) 74.dp else 18.dp,
                                ),
                        ) {
                            Surface(
                                onClick = {
                                    autoFollowPaused = false
                                    offscreenDir = 0
                                    val targetItem = ((spokenParagraphIdx ?: 0) + 1).coerceAtLeast(0)
                                    coroutineScope.launch {
                                        isProgrammaticScroll = true
                                        try {
                                            readingListState.animateScrollToItem(targetItem)
                                        } finally {
                                            isProgrammaticScroll = false
                                        }
                                    }
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                tonalElevation = 4.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = if (offscreenDir < 0) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = if (offscreenDir < 0) "Playing above" else "Playing below",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val density = LocalDensity.current
                        val textMeasurer = rememberTextMeasurer()
                        val pageTopPad = topSafeInset + 64.dp
                        val pageBottomPad = bottomSafeInset + 96.dp
                        val horizontalPaddingPx = with(density) { 40.dp.roundToPx() }
                        val contentWidthPx = (constraints.maxWidth - horizontalPaddingPx).coerceAtLeast(120)
                        val availableHeightPx = with(density) {
                            (maxHeight - pageTopPad - pageBottomPad).coerceAtLeast(200.dp).toPx()
                        }
                        val paraSpacingPx = with(density) { 14.dp.toPx() }
                        val headerHeightPx = with(density) { 74.dp.toPx() }
                        val bodyStyle = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = readingFontSizeSp.sp,
                            lineHeight = (readingFontSizeSp * readingLineHeightMult).sp,
                        )
                        val footnoteStyle = MaterialTheme.typography.bodySmall.copy(
                            fontSize = (readingFontSizeSp - 3f).sp,
                            lineHeight = ((readingFontSizeSp - 3f) * 1.4f).sp,
                        )
                        val bilingualStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = (readingFontSizeSp - 2f).sp,
                            lineHeight = ((readingFontSizeSp - 2f) * 1.45f).sp,
                        )

                        val pages = remember(
                            itemsToShow,
                            activeCache,
                            displayMode,
                            showTranslated,
                            readingFontSizeSp,
                            readingLineHeightMult,
                            contentWidthPx,
                            availableHeightPx,
                        ) {
                            if (itemsToShow.isEmpty()) {
                                listOf(emptyList())
                            } else {
                                val result = mutableListOf<List<Int>>()
                                var currentBucket = mutableListOf<Int>()
                                var usedHeight = headerHeightPx
                                val itemConstraints = Constraints(maxWidth = contentWidthPx)

                                itemsToShow.forEachIndexed { idx, rawPara ->
                                    val isSkipped = PdfTextCleaner.isSkippedPlaceholder(rawPara)
                                    val para = if (isSkipped) rawPara else PdfTextCleaner.cleanDisplayParagraph(rawPara)
                                    val itemHeight = if (isSkipped) {
                                        with(density) { 36.dp.toPx() }
                                    } else {
                                        val mainStyle = if (PdfTextCleaner.isFootnoteBlock(para)) footnoteStyle else bodyStyle
                                        var h = textMeasurer.measure(
                                            text = para,
                                            style = mainStyle,
                                            constraints = itemConstraints,
                                        ).size.height.toFloat()
                                        if (displayMode == TranslationDisplayMode.BILINGUAL && showTranslated) {
                                            val orig = activeCache?.originalParagraphs?.getOrNull(idx).orEmpty()
                                            if (orig.isNotBlank()) {
                                                h += textMeasurer.measure(
                                                    text = orig,
                                                    style = bilingualStyle,
                                                    constraints = itemConstraints,
                                                ).size.height.toFloat() + with(density) { 6.dp.toPx() }
                                            }
                                        }
                                        h + with(density) { 12.dp.toPx() }
                                    }

                                    if (currentBucket.isNotEmpty() && usedHeight + itemHeight > availableHeightPx) {
                                        result.add(currentBucket)
                                        currentBucket = mutableListOf()
                                        usedHeight = 0f
                                    }
                                    currentBucket.add(idx)
                                    usedHeight += itemHeight + paraSpacingPx
                                }
                                if (currentBucket.isNotEmpty()) {
                                    result.add(currentBucket)
                                }
                                result
                            }
                        }

                        val readingPagerState = rememberPagerState(initialPage = 0) { pages.size.coerceAtLeast(1) }
                        var lastPagerReportedPdfPage by remember(activeChapterIndex) { mutableIntStateOf(-1) }

                        LaunchedEffect(spokenParagraphIdx, autoScroll, pages) {
                            if (autoScroll && spokenParagraphIdx != null && spokenParagraphIdx >= 0) {
                                val targetPagerPage = pages.indexOfFirst { spokenParagraphIdx in it }
                                if (targetPagerPage >= 0 && targetPagerPage != readingPagerState.currentPage) {
                                    readingPagerState.animateScrollToPage(targetPagerPage)
                                }
                            }
                        }

                        LaunchedEffect(readingPagerState, pages, extracted) {
                            snapshotFlow { readingPagerState.currentPage }.collect { pagerPage ->
                                val firstPara = pages.getOrNull(pagerPage)?.firstOrNull() ?: 0
                                val pdfPage = extracted?.paragraphPages?.getOrNull(firstPara)
                                if (pdfPage != null) {
                                    lastPagerReportedPdfPage = pdfPage
                                    onUpdateCurrentPage(pdfPage)
                                }
                            }
                        }

                        LaunchedEffect(currentPage, pages, extracted) {
                            if (currentPage != lastPagerReportedPdfPage && !readingPagerState.isScrollInProgress && extracted != null) {
                                val targetPara = extracted.paragraphPages.indexOfFirst { it >= currentPage }
                                if (targetPara >= 0) {
                                    val targetPagerPage = pages.indexOfFirst { targetPara in it }
                                    if (targetPagerPage >= 0 && targetPagerPage != readingPagerState.currentPage) {
                                        readingPagerState.scrollToPage(targetPagerPage)
                                    }
                                }
                            }
                        }

                        LaunchedEffect(pageOffset, pages.size, activeChapterIndex) {
                            if (pageOffset != 0) {
                                val nextPagerPage = readingPagerState.currentPage + pageOffset
                                when {
                                    nextPagerPage in 0 until pages.size -> {
                                        readingPagerState.animateScrollToPage(nextPagerPage)
                                    }
                                    pageOffset > 0 -> {
                                        drawerChapters.getOrNull(activeChapterIndex + 1)?.let(onSelectChapter)
                                    }
                                    pageOffset < 0 -> {
                                        drawerChapters.getOrNull(activeChapterIndex - 1)?.let(onSelectChapter)
                                    }
                                }
                                onResetPageOffset()
                            }
                        }

                        HorizontalPager(
                            state = readingPagerState,
                            modifier = Modifier.fillMaxSize(),
                        ) { pagerPage ->
                            val pageIndices = pages.getOrNull(pagerPage).orEmpty()
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(
                                        start = 20.dp,
                                        end = 20.dp,
                                        top = pageTopPad,
                                        bottom = pageBottomPad,
                                    ),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                if (pagerPage == 0) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 4.dp),
                                    ) {
                                        Text(
                                            text = activeSectionTitle ?: "Chapter ${activeChapterIndex + 1}",
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontSize = (20f * readingHeadingScale).sp,
                                                lineHeight = (26f * readingHeadingScale).sp,
                                            ),
                                            fontWeight = FontWeight.Bold,
                                            color = readingTextColor,
                                        )
                                        Text(
                                            text = "${currentPage + 1} / ${pageCount.coerceAtLeast(1)} · Page ${pagerPage + 1} of ${pages.size}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = readingMutedColor,
                                        )
                                    }
                                }

                                pageIndices.forEach { idx ->
                                    val para = itemsToShow.getOrNull(idx) ?: return@forEach
                                    val orig = if (showTranslated) {
                                        activeCache?.originalParagraphs?.getOrNull(idx).orEmpty()
                                    } else ""
                                    PdfReadingParagraphItem(
                                        para = para,
                                        orig = orig,
                                        displayMode = displayMode,
                                        showTranslated = showTranslated,
                                        isSpoken = spokenParagraphIdx == idx,
                                        isDimmed = spokenParagraphIdx != null &&
                                            spokenParagraphIdx != idx &&
                                            highlightStyle == TtsHighlightStyle.FOCUS_DIMMING,
                                        highlightStyle = highlightStyle,
                                        readingFontSizeSp = readingFontSizeSp,
                                        readingLineHeightMult = readingLineHeightMult,
                                        readingHeadingScale = readingHeadingScale,
                                        readingTextColor = readingTextColor,
                                        readingMutedColor = readingMutedColor,
                                        onClick = {
                                            if (ttsSessionActiveOrPlaying(ttsPlayStatus)) {
                                                onSeekToParagraph(idx)
                                            } else {
                                                onToggleToolbars()
                                            }
                                        },
                                    )
                                }

                                if (pagerPage == pages.lastIndex && pdfChaptersCount > 1) {
                                    PdfChapterNavigationFooter(
                                        activeChapterIndex = activeChapterIndex,
                                        drawerChapters = drawerChapters,
                                        onSelectChapter = onSelectChapter,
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

@Composable
private fun PdfReadingParagraphItem(
    para: String,
    orig: String,
    displayMode: TranslationDisplayMode,
    showTranslated: Boolean,
    isSpoken: Boolean,
    isDimmed: Boolean,
    highlightStyle: TtsHighlightStyle,
    readingFontSizeSp: Float,
    readingLineHeightMult: Float,
    readingHeadingScale: Float = 1.25f,
    readingTextColor: Color,
    readingMutedColor: Color,
    onClick: () -> Unit,
) {
    val isSkipped = PdfTextCleaner.isSkippedPlaceholder(para)
    val displayPara = remember(para, isSkipped) {
        if (isSkipped) "Graphic or table omitted in text view" else PdfTextCleaner.cleanDisplayParagraph(para)
    }
    val isHeadingLike = !isSkipped && displayPara.length in 3..64 && !displayPara.endsWith(".") && !PdfTextCleaner.isFootnoteBlock(displayPara)
    val paragraphBgColor = when {
        isSpoken && highlightStyle == TtsHighlightStyle.SOFT_TONAL_PILL ->
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        isSpoken && highlightStyle == TtsHighlightStyle.LEFT_ACCENT_BAR ->
            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
        else -> Color.Transparent
    }
    val paragraphFgColor = when {
        isSpoken && highlightStyle == TtsHighlightStyle.EXPRESSIVE_TYPE -> MaterialTheme.colorScheme.primary
        isSpoken && highlightStyle == TtsHighlightStyle.SOFT_TONAL_PILL -> MaterialTheme.colorScheme.onSecondaryContainer
        PdfTextCleaner.isFootnoteBlock(displayPara) -> readingMutedColor
        isDimmed -> readingTextColor.copy(alpha = 0.42f)
        else -> readingTextColor
    }

    if (isSkipped) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                text = displayPara,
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
                .height(IntrinsicSize.Min)
                .clip(RoundedCornerShape(12.dp))
                .background(paragraphBgColor)
                .clickable(onClick = onClick)
                .padding(
                    horizontal = if (isSpoken && highlightStyle != TtsHighlightStyle.EXPRESSIVE_TYPE) 10.dp else 2.dp,
                    vertical = if (isSpoken && highlightStyle != TtsHighlightStyle.EXPRESSIVE_TYPE) 8.dp else 2.dp,
                ),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isLeftAccent) {
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .fillMaxHeight()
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
                    val cleanOrig = PdfTextCleaner.cleanDisplayParagraph(orig)
                    if (cleanOrig.isNotBlank()) {
                        Text(
                            text = cleanOrig,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = (readingFontSizeSp - 2f).sp,
                                lineHeight = ((readingFontSizeSp - 2f) * 1.45f).sp,
                            ),
                            color = readingMutedColor,
                        )
                    }
                }
                val effFontSp = if (isHeadingLike) readingFontSizeSp * readingHeadingScale.coerceIn(1f, 2f) * 0.92f else readingFontSizeSp
                Text(
                    text = displayPara,
                    style = if (PdfTextCleaner.isFootnoteBlock(displayPara)) {
                        MaterialTheme.typography.bodySmall.copy(
                            fontSize = (readingFontSizeSp - 3f).sp,
                            lineHeight = ((readingFontSizeSp - 3f) * 1.4f).sp,
                        )
                    } else {
                        MaterialTheme.typography.bodyLarge.copy(
                            fontSize = effFontSp.sp,
                            lineHeight = (effFontSp * readingLineHeightMult).sp,
                            fontWeight = when {
                                isSpoken && highlightStyle == TtsHighlightStyle.EXPRESSIVE_TYPE -> FontWeight.SemiBold
                                isHeadingLike -> FontWeight.Bold
                                else -> FontWeight.Normal
                            },
                        )
                    },
                    color = paragraphFgColor,
                )
            }
        }
    }
}

@Composable
private fun PdfChapterNavigationFooter(
    activeChapterIndex: Int,
    drawerChapters: List<com.wxn.base.bean.BookChapter>,
    onSelectChapter: (com.wxn.base.bean.BookChapter) -> Unit,
) {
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
                onClick = { onSelectChapter(prevCh) },
                modifier = Modifier.weight(1f),
            ) {
                Text("Prev Chapter", maxLines = 1, softWrap = false)
            }
        }
        if (nextCh != null) {
            FilledTonalButton(
                onClick = { onSelectChapter(nextCh) },
                modifier = Modifier.weight(1f),
            ) {
                Text("Next Chapter", maxLines = 1, softWrap = false)
            }
        }
    }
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
    previewBitmap: android.graphics.Bitmap? = null,
    isFailed: Boolean,
    colorFilter: ColorFilter?,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    fillMaxHeight: Boolean,
    viewportWidthDp: Dp,
    onRetry: () -> Unit,
) {
    val activeBitmap = bitmap ?: previewBitmap
    var lockedAspect by remember(pageIndex) { mutableStateOf<Float?>(null) }
    if (lockedAspect == null && activeBitmap != null && activeBitmap.width > 0 && activeBitmap.height > 0) {
        lockedAspect = (activeBitmap.width.toFloat() / activeBitmap.height.toFloat()).coerceIn(0.35f, 3.0f)
    }
    val naturalAspect = lockedAspect ?: (1f / 1.414f)
    val verticalBaseHeightDp = (viewportWidthDp / naturalAspect).coerceAtLeast(320.dp)
    val resolvedContentScale = if (fillMaxHeight) ContentScale.Fit else ContentScale.FillWidth
    val pageLayerModifier = Modifier
        .then(
            if (fillMaxHeight) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .width(viewportWidthDp)
                    .height(verticalBaseHeightDp)
            }
        )
        .graphicsLayer(
            scaleX = scale,
            scaleY = scale,
            translationX = offsetX,
            translationY = offsetY,
        )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (fillMaxHeight) {
                    Modifier
                        .fillMaxSize()
                        .clipToBounds()
                } else {
                    Modifier
                        .height(verticalBaseHeightDp * scale)
                        .clipToBounds()
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            activeBitmap != null -> Box(
                modifier = pageLayerModifier,
                contentAlignment = Alignment.Center,
            ) {
                if (previewBitmap != null) {
                    val previewImageBitmap = remember(previewBitmap) { previewBitmap.asImageBitmap() }
                    Image(
                        bitmap = previewImageBitmap,
                        contentDescription = if (bitmap == null) "PDF page ${pageIndex + 1}" else null,
                        colorFilter = colorFilter,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = resolvedContentScale,
                    )
                }
                if (bitmap != null) {
                    val sharpImageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
                    Image(
                        bitmap = sharpImageBitmap,
                        contentDescription = "PDF page ${pageIndex + 1}",
                        colorFilter = colorFilter,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = resolvedContentScale,
                    )
                }
            }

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

            // Quiet static placeholder box while scrolling (single centered loader handles initial document load)
            else -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (fillMaxHeight) Modifier.fillMaxSize()
                        else Modifier.height(460.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.55f)),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PdfUnifiedTopBar(
    title: String,
    subtitle: String,
    isReadingTextMode: Boolean,
    isBookmarked: Boolean,
    onBackClick: () -> Unit,
    onToggleOriginalOrText: () -> Unit,
    onToggleBookmark: () -> Unit,
) {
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
        // Fixed left icon-only slot (borderless tonal surface)
        Surface(
            onClick = onBackClick,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 2.dp,
            shadowElevation = 6.dp,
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

        // Fixed right pill: ONE quick mode toggle (Original PDF <-> Reading View) + Bookmark
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 2.dp,
            shadowElevation = 6.dp,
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
                            contentDescription = if (isReadingTextMode) "Original PDF" else "Reading View",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                Surface(
                    onClick = onToggleBookmark,
                    shape = CircleShape,
                    color = if (isBookmarked) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        Color.Transparent
                    },
                    contentColor = if (isBookmarked) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(38.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isBookmarked) {
                                Icons.Rounded.BookmarkAdded
                            } else {
                                Icons.Outlined.BookmarkAdd
                            },
                            contentDescription = stringResource(R.string.cd_toggle_bookmark),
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
    isReaderSettingsOpen: Boolean,
    isStyleOpen: Boolean,
    onPageChange: (Int) -> Unit,
    onToggleDrawer: () -> Unit,
    onListenClick: () -> Unit,
    onTranslateClick: () -> Unit,
    onReaderClick: () -> Unit,
    onStyleClick: () -> Unit,
    onHeightChanged: (Int) -> Unit,
) {
    val anyMenuOpen = isDrawerOpen || isTranslateActive || isReaderSettingsOpen || isStyleOpen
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
                            tonalElevation = 2.dp,
                            shadowElevation = 6.dp,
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
                            tonalElevation = 2.dp,
                            shadowElevation = 6.dp,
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
                            tonalElevation = 2.dp,
                            shadowElevation = 6.dp,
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

            // Unified 5-button M3 borderless tonal pill: Chapters | Listen | Translate | Reader | Style
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 2.dp,
                shadowElevation = 10.dp,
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
                            isActive = isReaderSettingsOpen,
                            compactIconOnly = compactIconOnly,
                            onClick = onReaderClick,
                            modifier = Modifier.weight(1f),
                        )
                        PdfPillActionButton(
                            icon = Icons.Rounded.TextFormat,
                            label = "Style",
                            isActive = isStyleOpen,
                            compactIconOnly = compactIconOnly,
                            onClick = onStyleClick,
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
private fun PdfReaderSettingsCard(
    scrollMode: PdfScrollMode,
    keepScreenOn: Boolean,
    volumeKeyPageTurning: Boolean,
    bottomClearance: Dp,
    onScrollModeSelected: (PdfScrollMode) -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    onVolumeKeysChanged: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val backProgressAnim = remember { Animatable(0f) }
    PredictiveBackHandler { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                backProgressAnim.snapTo(backEvent.progress.coerceIn(0f, 1f))
            }
            backProgressAnim.snapTo(0f)
            onDismiss()
        } catch (_: CancellationException) {
            backProgressAnim.animateTo(0f)
        }
    }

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
                    .graphicsLayer {
                        val p = backProgressAnim.value
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        scaleX = 1f - (p * 0.08f)
                        scaleY = 1f - (p * 0.08f)
                        translationY = p * 72f
                        alpha = (1f - p * 0.35f).coerceIn(0f, 1f)
                    }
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
                            text = stringResource(R.string.reader_settings),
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

                    // Scroll Mode: Vertical Scroll | Horizontal Page (works in both Original PDF and Reading View)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.scroll_mode),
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
                                    PdfScrollMode.VERTICAL to "Vertical Scroll",
                                    PdfScrollMode.HORIZONTAL to "Horizontal Page",
                                ).forEach { (mode, label) ->
                                    val selected = scrollMode == mode
                                    val modeCorner by animateDpAsState(
                                        targetValue = if (selected) 12.dp else 20.dp,
                                        animationSpec = M3Motion.spatialFast(),
                                        label = "pdfScrollModeMorph",
                                    )
                                    Surface(
                                        onClick = { onScrollModeSelected(mode) },
                                        shape = RoundedCornerShape(modeCorner),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            Color.Transparent
                                        },
                                        contentColor = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(vertical = 10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                            }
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
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.keep_screen_on),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                                Switch(
                                    checked = keepScreenOn,
                                    onCheckedChange = onKeepScreenOnChanged,
                                    thumbContent = {
                                        Icon(
                                            imageVector = if (keepScreenOn) Icons.Rounded.Check else Icons.Rounded.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.volume_key_page_turning),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                                Switch(
                                    checked = volumeKeyPageTurning,
                                    onCheckedChange = onVolumeKeysChanged,
                                    thumbContent = {
                                        Icon(
                                            imageVector = if (volumeKeyPageTurning) Icons.Rounded.Check else Icons.Rounded.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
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
private fun PdfStyleCard(
    pageTint: PdfPageTint,
    fontSizeSp: Float,
    lineHeightMult: Float,
    headingScale: Float,
    bottomClearance: Dp,
    onPageTintSelected: (PdfPageTint) -> Unit,
    onFontSizeChanged: (Float) -> Unit,
    onLineHeightChanged: (Float) -> Unit,
    onHeadingScaleChanged: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val backProgressAnim = remember { Animatable(0f) }
    PredictiveBackHandler { progressFlow ->
        try {
            progressFlow.collect { backEvent ->
                backProgressAnim.snapTo(backEvent.progress.coerceIn(0f, 1f))
            }
            backProgressAnim.snapTo(0f)
            onDismiss()
        } catch (_: CancellationException) {
            backProgressAnim.animateTo(0f)
        }
    }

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
                    .graphicsLayer {
                        val p = backProgressAnim.value
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        scaleX = 1f - (p * 0.08f)
                        scaleY = 1f - (p * 0.08f)
                        translationY = p * 72f
                        alpha = (1f - p * 0.35f).coerceIn(0f, 1f)
                    }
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
                            text = "Appearance",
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

                    // Typography controls (Text Size & Line Spacing)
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(R.string.heading_size),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${(headingScale * 100f).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Slider(
                            value = headingScale * 100f,
                            onValueChange = { onHeadingScaleChanged((it / 100f).coerceIn(1.0f, 2.0f)) },
                            valueRange = 100f..200f,
                            thumbSize = 18.dp,
                        )
                    }

                    // Synced Page Tint: Paper White | Warm Cream | Night Dark | Warm Dark | AMOLED Black
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Page Tint",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val tintItems = listOf(
                            PdfPageTint.PAPER_WHITE to Color.White,
                            PdfPageTint.WARM_CREAM to Color(0xFFF4ECD8),
                            PdfPageTint.NIGHT_DARK to Color(0xFF18181B),
                            PdfPageTint.WARM_DARK to Color(0xFF1F1A14),
                            PdfPageTint.AMOLED_BLACK to Color.Black,
                        )
                        val tintRows = tintItems.chunked(2)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            tintRows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowItems.forEach { (tint, swatchColor) ->
                                        val selected = pageTint == tint
                                        val tintCorner by animateDpAsState(
                                            targetValue = if (selected) 12.dp else 20.dp,
                                            animationSpec = M3Motion.spatialFast(),
                                            label = "pdfTintMorph",
                                        )
                                        Surface(
                                            onClick = { onPageTintSelected(tint) },
                                            shape = RoundedCornerShape(tintCorner),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            contentColor = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clip(RoundedCornerShape(if (selected) 5.dp else 8.dp))
                                                        .background(swatchColor),
                                                )
                                                Text(
                                                    text = tint.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                if (selected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(15.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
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
