package com.wxn.reader.presentation.mainReader

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.core.content.ContextCompat
import androidx.palette.graphics.Palette
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.reader.data.model.ExpressiveThemePrefsStore
import kotlinx.coroutines.withContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import com.wxn.base.ext.toAndroidColor
import com.wxn.base.ext.toCompatibleArgb
import com.wxn.base.ext.toComposeColor
import com.wxn.base.util.Logger
import com.wxn.base.util.ToastUtil
import com.wxn.base.util.launchIO
import com.wxn.bookread.ui.AutoReadTouchListener
import com.wxn.bookread.ui.PageView
import com.wxn.bookread.ui.RenderResources
import com.wxn.bookread.ui.TextPageFactory
import com.wxn.reader.R
import com.wxn.reader.data.dto.FileType
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.Screens
import com.wxn.reader.presentation.bookReader.BookReaderUiState
import com.wxn.reader.presentation.bookReader.components.BatteryOptimizationDialog
import com.wxn.reader.presentation.bookReader.components.NavigationLoadingOverlay
import com.wxn.reader.presentation.bookReader.components.ReaderGuideOverlay
import com.wxn.reader.presentation.bookReader.components.ReaderGuideOverlay2
import com.wxn.reader.presentation.bookReader.components.ReaderInfoBarHost
import com.wxn.reader.presentation.bookReader.components.SearchFAB
import com.wxn.reader.presentation.bookReader.components.SearchResultsBottomSheet
import com.wxn.reader.presentation.bookReader.components.TextToolbar
import com.wxn.reader.presentation.bookReader.components.TimerExpiredLayer
import com.wxn.reader.presentation.bookReader.components.TtsPlayer
import com.wxn.reader.presentation.bookReader.components.TranslatePanel
import com.wxn.reader.presentation.bookReader.components.DictionaryPanel
import com.wxn.reader.presentation.bookReader.components.DictionaryPickerSheet
import com.wxn.reader.presentation.bookReader.components.TranslatePickerSheet
import com.wxn.reader.presentation.bookReader.components.dialogs.NoteContent
import com.wxn.reader.presentation.bookReader.components.dialogs.NoteDialog
import com.wxn.reader.presentation.bookReader.components.drawers.ReaderDrawer
import com.wxn.reader.presentation.bookReader.components.modals.ReaderSettings
import com.wxn.reader.presentation.bookReader.components.modals.ReaderUISettings
import com.wxn.reader.presentation.bookReader.components.modals.readbglist.ReadBgListPage
import com.wxn.reader.presentation.bookReader.components.toolbars.BottomToolbar
import com.wxn.reader.presentation.bookReader.components.toolbars.TopToolbar
import com.wxn.reader.presentation.shareQuoteCard.ShareQuoteCardDialog
import com.wxn.reader.ui.theme.M3Motion
import com.wxn.reader.util.TopPopupPositionProvider
import com.wxn.reader.util.translation.TranslationDisplayMode
import kotlinx.coroutines.launch


@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReaderView(
    viewModel: MainReadViewModel,
) {
    val navController = LocalNavController.current
    val book by viewModel.book.collectAsStateWithLifecycle()
    val areToolbarsVisible by viewModel.showMenu.collectAsStateWithLifecycle()
    val appPreferences by viewModel.appPreferences.collectAsStateWithLifecycle()
    val showReaderGuide by viewModel.showReaderGuide.collectAsStateWithLifecycle()
    val showTimerExpired by viewModel.showTimerExpired.collectAsStateWithLifecycle()
    val showClickAreaReaderGuide by viewModel.showClickAreaMode.collectAsStateWithLifecycle()
    val leftHandMode by viewModel.leftHandMode.collectAsStateWithLifecycle()
    val readerPreferences by viewModel.readerPreferences.collectAsStateWithLifecycle()

    val isDrawerOpen by viewModel.isDrawerOpen.collectAsStateWithLifecycle()

    val showTextToolbar by viewModel.showTextToolbar.collectAsStateWithLifecycle()
    val textToolbarRect by viewModel.textToolbarRect.collectAsStateWithLifecycle()

    val showColorSelectionPanel by viewModel.showColorSelectionPanel.collectAsStateWithLifecycle()

    val showReaderUISettings by viewModel.showReaderUISettings.collectAsStateWithLifecycle()
    val showReaderSettings by viewModel.showReaderSettings.collectAsStateWithLifecycle()
    val showNoteDialog by viewModel.showNoteDialog.collectAsStateWithLifecycle()
    val noteDialogSelectedText by viewModel.noteDialogSelectedText.collectAsStateWithLifecycle()
    val showReadBgList by viewModel.showReadBgList.collectAsStateWithLifecycle()

    val selectedNote by viewModel.selectedNote.collectAsStateWithLifecycle()

    val selectedAnnotation by viewModel.selectedAnnotation.collectAsStateWithLifecycle()

    val clickedLinkContent by viewModel.clickedLinkContent.collectAsStateWithLifecycle()

    val isBookmarked by viewModel.isBookmarked.collectAsStateWithLifecycle()

    val ttsPlayStatus by viewModel.ttsPlayStatus.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val ttsSpeed by viewModel.ttsSpeed.collectAsStateWithLifecycle()
    val ttsPitch by viewModel.ttsPitch.collectAsStateWithLifecycle()
    val ttsLanguage by viewModel.ttsLanguage.collectAsStateWithLifecycle()
    val ttsPlayTimes by viewModel.ttsPlayTimes.collectAsStateWithLifecycle()
    val ttsPlayerDockStage by viewModel.ttsPlayerDockStage.collectAsStateWithLifecycle()
    val isTtsPlayerMinimized = ttsPlayerDockStage != TtsPlayerDockStage.FULL
    val autoMinimizeFixedPages by viewModel.autoMinimizeFixedPages.collectAsStateWithLifecycle()

    LaunchedEffect(book?.coverImage) {
        val coverPath = book?.coverImage?.takeIf { it.isNotBlank() }
        if (coverPath != null) {
            val dominant = withContext(Dispatchers.IO) {
                runCatching {
                    val file = java.io.File(coverPath)
                    if (!file.exists()) return@runCatching null
                    val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return@runCatching null
                    val palette = Palette.from(bmp).generate()
                    bmp.recycle()
                    palette.getVibrantColor(palette.getDominantColor(0)).takeIf { it != 0 }
                }.getOrNull()
            }
            ExpressiveThemePrefsStore.updateCoverArtSeedArgb(dominant)
        } else {
            ExpressiveThemePrefsStore.updateCoverArtSeedArgb(null)
        }
    }

    val showBatteryDialog by viewModel.showBatteryOptimizationDialog.collectAsStateWithLifecycle()

    val outHref by viewModel.outHref.collectAsStateWithLifecycle()
    val showOutHrefDialog by viewModel.showOutHrefDialog.collectAsStateWithLifecycle()

    val showTranslatePanel by viewModel.showTranslatePanel.collectAsStateWithLifecycle()
    val translateSelectedText by viewModel.translateSelectedText.collectAsStateWithLifecycle()
    val translateTargetLang by viewModel.targetLang.collectAsStateWithLifecycle()
    val translatedTextContent by viewModel.translatedText.collectAsStateWithLifecycle()
    val supportedLanguages by viewModel.supportedLanguages.collectAsStateWithLifecycle()
    val translateStatus by viewModel.translateStatus.collectAsStateWithLifecycle()

    val showDictionaryPanel by viewModel.showDictionaryPanel.collectAsStateWithLifecycle()
    val dictionaryStatus by viewModel.dictionaryStatus.collectAsStateWithLifecycle()

    val showTranslatePicker by viewModel.showTranslatePicker.collectAsStateWithLifecycle()
    val translatorItems by viewModel.translatorItems.collectAsStateWithLifecycle()
    val translatorPrefs by viewModel.translatorPrefs.collectAsStateWithLifecycle()

    val showDictionaryPicker by viewModel.showDictionaryPicker.collectAsStateWithLifecycle()
    val dictionaryItems by viewModel.dictionaryItems.collectAsStateWithLifecycle()
    val dictionaryPrefs by viewModel.dictionaryPrefs.collectAsStateWithLifecycle()

    val searchSheetState by viewModel.searchSheetState.collectAsStateWithLifecycle()
    val searchProgress by viewModel.searchProgress.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val returnLocatorState by viewModel.returnLocator.collectAsStateWithLifecycle()
    val returnChapterName by viewModel.returnChapterName.collectAsStateWithLifecycle()
    val showSearchFabGuide by viewModel.showSearchFabGuide.collectAsStateWithLifecycle()
    val navigationLoading by viewModel.navigationLoading.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showQuoteDialog by rememberSaveable { mutableStateOf(false) }

    // 权限状态管理
    var showPermissionDeniedDialog = remember { mutableStateOf(false) }
    var waitingForPermission = remember { mutableStateOf(false) }
    var showPermissionExplanationDialog = remember { mutableStateOf(false) }

    // 权限请求 launcher
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            // 权限授予，启动 TTS
            viewModel.toggleTts()
        } else {
            // 权限被拒绝，显示提示对话框
            showPermissionDeniedDialog.value = true
        }
    }

    // 注意：WRITE_EXTERNAL_STORAGE 权限申请已移至 ShareQuoteCardDialog 内部，
    // 仅在用户点"保存到相册"且 API<29 时按需申请。分享本身不需要任何存储权限。

    // 监听应用生命周期，处理从设置返回的情况
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                // 分享 chooser 关闭后重置 phase，避免按钮永久 disabled（S2）
                viewModel.resetPhaseIfSharing()
                // Re-check notification & battery-optimization permissions on resume so first-time Listener dialogs auto-dismiss once granted
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val notifGranted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (notifGranted) {
                        showPermissionExplanationDialog.value = false
                        showPermissionDeniedDialog.value = false
                    }
                    if (waitingForPermission.value) {
                        if (notifGranted) {
                            viewModel.toggleTts()
                        }
                        waitingForPermission.value = false
                    }
                } else if (waitingForPermission.value) {
                    waitingForPermission.value = false
                }
                viewModel.recheckBatteryOptimizationOnResume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // 检查是否需要显示阅读引导页
    LaunchedEffect(Unit) {
        viewModel.checkAndShowReaderGuide()
    }

    val curChapterIndexForPerf by viewModel.curChapterIndex.collectAsStateWithLifecycle()
    val curChapterNameForPerf by viewModel.curChapterName.collectAsStateWithLifecycle()
    val isPaginatedReadyForPerf = readerPreferences.scroll != 6 &&
        uiState is BookReaderUiState.LOAD_SUCCESS &&
        viewModel.pageController.curTextChapter != null
    LaunchedEffect(book?.id, isPaginatedReadyForPerf) {
        val activeBook = book
        if (activeBook != null && isPaginatedReadyForPerf) {
            androidx.compose.runtime.withFrameNanos { }
            val chIdx = viewModel.pageController.durChapterIndex.coerceAtLeast(curChapterIndexForPerf)
            com.wxn.reader.data.source.local.PerfColorTelemetry.markBookFirstVisiblePaint(
                bookId = activeBook.id,
                title = activeBook.title,
                fileType = activeBook.fileType,
                warmHit = viewModel.wasLastOpenWarmHit,
                chapterIndex = chIdx,
                chapterName = curChapterNameForPerf.ifBlank { viewModel.getChapterName(chIdx) },
                chaptersCount = viewModel.pageController.chapterSize,
            )
        }
    }

    fun navigateToHref(href: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(href))
            val chooser = Intent.createChooser(intent, context.getString(R.string.search_with)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: SecurityException) {
            ToastUtil.show(R.string.action_launch_failed)
        }
    }

    if (appPreferences != null) {
        val ttsThemePrimaryArgb = MaterialTheme.colorScheme.primary.toArgb()
        val ttsThemeSecondaryContainerArgb = MaterialTheme.colorScheme.secondaryContainer.toArgb()
        androidx.compose.runtime.SideEffect {
            RenderResources.updateTtsThemeColors(ttsThemePrimaryArgb, ttsThemeSecondaryContainerArgb)
        }
        val rawPageBgColor = remember(readerPreferences.backgroundColor) {
            readerPreferences.backgroundColor.toComposeColor()
        }
        val readerPageBgColor = if (rawPageBgColor == Color.Unspecified || rawPageBgColor.alpha == 0f) {
            MaterialTheme.colorScheme.surface
        } else {
            rawPageBgColor.copy(alpha = 1f)
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(readerPageBgColor)
        ) {
            if (readerPreferences.scroll != 6) {
                // 自动阅读揭页分割线颜色：组合层取出，factory/update 直接引用（MaterialTheme.colorScheme 不可在非组合 lambda 内读取）
                val autoPageDividerColor = MaterialTheme.colorScheme.primary.toArgb()
                AndroidView(
                    factory = { context ->
                        PageView(context).apply {
                            layoutParams = FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            )
                            viewModel.pageController.pageFactory =
                                TextPageFactory(this, viewModel.pageController)
                            this.dataProvider = viewModel.pageController
                            viewModel.pageController.callBack = this
                            viewModel.pageController.clickListener = viewModel
                            viewModel.pageController.navigationLoadingListener = object : PageViewController.OnNavigationLoadingListener {
                                override fun onNavigationLoadingStart(targetChapterIndex: Int, immediate: Boolean) {
                                    viewModel.viewModelScope.launch(Dispatchers.Main.immediate) {
                                        viewModel.handleNavigationLoadingStart(targetChapterIndex, immediate)
                                    }
                                }

                                override fun onNavigationLoadingComplete(chapterIndex: Int) {
                                    viewModel.viewModelScope.launch(Dispatchers.Main.immediate) {
                                        viewModel.handleNavigationLoadingComplete(chapterIndex)
                                    }
                                }

                                override fun onNavigationLoadingError(chapterIndex: Int) {
                                    viewModel.viewModelScope.launch(Dispatchers.Main.immediate) {
                                        viewModel.handleNavigationLoadingError(chapterIndex)
                                    }
                                }
                            }
                            setSelectTextCallback(viewModel.pageController)

                            // 自动阅读：手势冻结钩子 + 主题强调色分割线（方案 §5/§7.5）
                            autoReadTouchListener = AutoReadTouchListener { down ->
                                viewModel.onAutoReadTouch(down)
                            }
                            setAutoPageDividerColor(autoPageDividerColor)

                            // 修复：从连续垂直滚动(scroll==6)切换到其他翻页模式时，新创建的 PageView
                            // 需要主动触发内容显示。factory 依赖 onSizeChanged 异步触发 loadContent，
                            // 但时序竞态可能导致内容未及时显示（ContentTextView.drawPage 中 pageFactory 为 null 时不绘制）。
                            // 此时 curTextChapter 仍然存在（onDispose 未清空），upContent 可立即显示内容。
                            // 注意：curTextChapter 可能是 scroll 模式下创建的（offsetY 不同），
                            // 紧接着的 loadContent 会用正确的 isVScrollMode 重新分页并覆盖。
                            if (viewModel.pageController.isInitFinish
                                && viewModel.pageController.curTextChapter != null) {
                                upContent()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    update = { view ->
                        Logger.d("ReaderView::update by AndroidView")

                        // 自动阅读分割线颜色刷新（主题切换时重组 → update 重跑，审查 S4）
                        view.setAutoPageDividerColor(autoPageDividerColor)

                        // 只在 book 对象改变时更新，避免每次重组都触发 loadContent
                        val currentBook = view.dataProvider?.book
                        if (currentBook != book) {
                            Logger.d("ReaderView::book changed, updating view")
                            view.dataProvider?.book = book
                            view.upStyle()
                            view.upTipStyle()
                            view.upBg()
                            view.upStatusBar()
                        }
                    }
                )
            } else {
                ContinuousScrollReaderView(viewModel)
            }

            // 阅读信息条（翻页/滚动两模式统一覆盖层；无 pointer 消费，点击穿透到阅读画布）
            ReaderInfoBarHost(viewModel = viewModel)

            val chapterTranslationState by viewModel.chapterTranslationState.collectAsStateWithLifecycle()
            if (readerPreferences.scroll != 6 &&
                chapterTranslationState.displayMode != TranslationDisplayMode.ORIGINAL &&
                chapterTranslationState.cachedTranslation?.translatedParagraphs?.isNotEmpty() == true
            ) {
                ChapterTranslatedOverlay(
                    viewModel = viewModel,
                    bgColor = readerPageBgColor,
                )
            }

            val curChapterName by viewModel.curChapterName.collectAsStateWithLifecycle()

            NavigationLoadingOverlay(visible = navigationLoading.isLoading)

            val scrimAlpha by animateFloatAsState(
                targetValue = if (areToolbarsVisible) 1f else 0f,
                animationSpec = tween(
                    durationMillis = if (areToolbarsVisible) 240 else 160,
                    easing = if (areToolbarsVisible) M3Motion.EmphasizedDecelerate else M3Motion.EmphasizedAccelerate,
                ),
                label = "readerOverlayEdgeFadeAlpha",
            )
            if (scrimAlpha > 0.001f) {
                ReaderOverlayEdgeFades(
                    pageBackgroundColor = readerPageBgColor,
                    scrimAlpha = scrimAlpha,
                )
            }

            val canQuickEdit = remember(book?.fileType, book?.filePath) {
                book?.let { b ->
                    val ft = FileType.stringToFileType(b.fileType)
                    if (ft == FileType.MD || ft == FileType.TXT) {
                        true
                    } else {
                        val ext = b.filePath.substringAfterLast('.', "").substringBefore('?').lowercase()
                        ext == "md" || ext == "txt"
                    }
                } ?: false
            }

            val readerTextColor = remember(readerPreferences.textColor) {
                readerPreferences.textColor.toComposeColor()
            }

            AnimatedVisibility(
                visible = areToolbarsVisible,
                enter = slideInVertically(
                    animationSpec = tween(
                        durationMillis = 260,
                        easing = M3Motion.EmphasizedDecelerate,
                    ),
                    initialOffsetY = { -it },
                ) + fadeIn(
                    animationSpec = tween(durationMillis = M3Motion.Duration.SHORT),
                ),
                exit = slideOutVertically(
                    animationSpec = tween(
                        durationMillis = 180,
                        easing = M3Motion.EmphasizedAccelerate,
                    ),
                    targetOffsetY = { -it },
                ) + fadeOut(
                    animationSpec = tween(durationMillis = M3Motion.Duration.SHORT),
                ),
            ) {
                TopToolbar(
                    isBookmarked = isBookmarked,
                    navController = navController,
                    book = book,
                    bookTitle = book?.title,
                    currentChapter = curChapterName,
                    readerTextColor = readerTextColor,
                    canEdit = canQuickEdit,
                    isTranslateActive = chapterTranslationState.displayMode != TranslationDisplayMode.ORIGINAL ||
                        chapterTranslationState.isSheetVisible,
                    onTranslateClick = { viewModel.openChapterTranslateSheet() },
                    bookmark = {
                        if (isBookmarked) {
                            viewModel.deleteBookmark()
                        } else {
                            viewModel.addBookmark()
                        }
                    },
                )
            }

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

            val epubOverlapCaption = remember(
                readerPreferences.scroll,
                ttsPlayStatus,
                isTtsPlayerMinimized,
                ttsState.currentLocator,
                ttsState.currentSentenceIndex,
            ) {
                if (readerPreferences.scroll == 6 ||
                    ttsPlayStatus == TtsPlaybackStatus.IDLE ||
                    isTtsPlayerMinimized
                ) {
                    null
                } else {
                    val page = viewModel.pageController.currentPage()
                    val loc = ttsState.currentLocator
                    val spokenText = ttsState.speakingSentences
                        .getOrNull(ttsState.currentSentenceIndex)
                        ?.sentence
                        ?.trim()
                    if (page != null && loc != null && !spokenText.isNullOrBlank()) {
                        val overlapsFade = page.textLines.any { line ->
                            line.paragraphIndex == loc.startParagraphIndex &&
                                line.lineBottom > page.height * 0.65f
                        }
                        if (overlapsFade) spokenText else null
                    } else null
                }
            }

            TtsPlayer(
                viewModel = viewModel,
                areToolbarsVisible = areToolbarsVisible,
                bottomClearance = floatingMenuBottomClearance,
                pageBackgroundColor = readerPageBgColor,
                ttsPlayStatus = ttsPlayStatus,
                speed = ttsSpeed,
                pitch = ttsPitch,
                playTimes = ttsPlayTimes,
                language = ttsLanguage,
                isMinimized = isTtsPlayerMinimized,
                onToggleMinimize = { viewModel.setTtsPlayerMinimized(it) },
                dockStage = ttsPlayerDockStage,
                onDockStageChange = { viewModel.setTtsPlayerDockStage(it) },
                autoMinimizeFixedPages = autoMinimizeFixedPages,
                onAutoMinimizeFixedPagesChanged = { viewModel.setAutoMinimizeFixedPages(it) },
                epubOverlapCaption = epubOverlapCaption,
                onPlay = {
                    viewModel.resumeTtsPlaying()
                },
                onPause = {
                    viewModel.pauseTtsPlaying()
                },
                onEnd = {
                    viewModel.stopTts()
                },
                onSpeedChange = { viewModel.setTtsSpeed(it) },
                onPitchChange = { viewModel.setTtsPitch(it) },
                onLanguageChange = { viewModel.setTtsLanguage(it) },
                onSpeakerChange = { viewModel.setTtsSpeakerIndex(it) },
                onPlayTimeChange = { viewModel.setTtsPlayTime(it) },
                onSkipToNextUtterance = { viewModel.skipToNextUtterance() },
                onSkipToPreviousUtterance = { viewModel.skipToPreviousUtterance() }
            )

            ReaderDrawer(
                viewModel = viewModel,
                isOpen = isDrawerOpen,
                bottomClearance = floatingMenuBottomClearance,
                onClose = { viewModel.showReaderDrawer(false) },
                onNoteClick = { note ->
                    // Handle note click, e.g., navigate to the note's location in the book
                    viewModel.showReaderDrawer(false)
                    viewModel.viewModelScope.launchIO {
                        viewModel.navigateTo(note.locatorInfo)
                    }
                },
                onUpdateNote = { updatedNote ->
                    viewModel.updateNote(updatedNote)
                },
                onRemoveNote = { note ->
                    viewModel.deleteNote(note)
                },
                onChapterSelect = { selectedChapter ->
                    viewModel.showReaderDrawer(false)
                    viewModel.viewModelScope.launchIO {
                        viewModel.onChapterClick(selectedChapter)
                    }
                },
                onBookmarkClick = { bookmark ->
                    viewModel.showReaderDrawer(false)
                    viewModel.viewModelScope.launchIO {
                        viewModel.navigateTo(bookmark.locatorInfo)
                    }
                },
                onRemoveBookmark = { bookmark ->
                    viewModel.deleteBookmark(bookmark)
                },
                onRemoveAnnotation = viewModel::deleteAnnotation,
                onUpdateAnnotation = viewModel::updateAnnotation,
                onClickAnnotation = { annotation ->
                    viewModel.showReaderDrawer(false)
                    viewModel.viewModelScope.launchIO {
                        viewModel.navigateTo(annotation.locatorInfo)
                    }
                },
            )

            appPreferences?.let { prefs ->
                ReaderUISettings(
                    visible = showReaderUISettings,
                    appPreferences = prefs,
                    viewModel = viewModel,
                    readerPreferences = readerPreferences,
                    bottomClearance = floatingMenuBottomClearance,
                    onDismiss = { viewModel.readerUISettingsOpen(false) },
                )
            }

            //阅读设置
            ReaderSettings(
                visible = showReaderSettings,
                viewModel = viewModel,
                readerPreferences = readerPreferences,
                bottomClearance = floatingMenuBottomClearance,
                onDismiss = { viewModel.readerSettingsOpen(false) },
            )

            if (chapterTranslationState.isSheetVisible) {
                val navBarBottom = WindowInsets.navigationBarsIgnoringVisibility
                    .asPaddingValues()
                    .calculateBottomPadding()
                val epubBook by viewModel.book.collectAsStateWithLifecycle()
                val epubFormat = epubBook?.filePath?.substringAfterLast('.', "")
                    ?.uppercase(java.util.Locale.US)
                    ?.ifBlank { "EPUB" }
                    ?: "EPUB"
                com.wxn.reader.presentation.sharedComponents.ReaderTranslateBottomSheet(
                    targetLang = chapterTranslationState.targetLang,
                    engine = chapterTranslationState.engine,
                    displayMode = chapterTranslationState.displayMode,
                    hasGeminiKeys = viewModel.hasGeminiKeysForTranslation(),
                    skipFootnotesInAudio = chapterTranslationState.skipFootnotesInAudio,
                    isTranslating = chapterTranslationState.isTranslating,
                    isCached = chapterTranslationState.cachedTranslation != null,
                    statusMessage = chapterTranslationState.statusMessage,
                    errorMessage = chapterTranslationState.errorMessage,
                    showFootnoteToggle = true,
                    bottomClearance = if (areToolbarsVisible) navBarBottom + 86.dp else navBarBottom + 16.dp,
                    bilingualAudioMode = chapterTranslationState.bilingualAudioMode,
                    hindiStyle = chapterTranslationState.hindiStyle,
                    bookFormat = epubFormat,
                    onTargetLangSelected = { viewModel.setChapterTranslateTargetLang(it) },
                    onEngineSelected = { viewModel.setChapterTranslateEngine(it) },
                    onDisplayModeSelected = { viewModel.setChapterTranslateDisplayMode(it) },
                    onBilingualAudioModeSelected = { viewModel.setBilingualAudioMode(it) },
                    onHindiStyleSelected = { viewModel.setHindiTranslationStyle(it) },
                    onSkipFootnotesChanged = { viewModel.setSkipFootnotesInAudio(it) },
                    onTranslateClick = { forceRefresh -> viewModel.translateCurrentChapter(forceRefresh) },
                    onTranslateOfflineClick = { viewModel.translateOfflineInstead() },
                    onListenClick = { viewModel.toggleTranslatedAudioListen() },
                    onDismiss = { viewModel.dismissChapterTranslateSheet() },
                )
            }

            Box(
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                BottomToolbar(
                    textPageFactory = viewModel.pageController.pageFactory,
                    showToolbar = areToolbarsVisible,
                    viewModel = viewModel,
                    isDrawerOpen = isDrawerOpen,
                    showReaderSettings = showReaderSettings,
                    showReaderUISettings = showReaderUISettings,
                    canEdit = canQuickEdit,
                    onEditClick = { viewModel.openQuickEdit() },
                    onToggleDrawer = {
                        val next = !isDrawerOpen
                        if (next) {
                            viewModel.readerSettingsOpen(false)
                            viewModel.readerUISettingsOpen(false)
                        }
                        viewModel.showReaderDrawer(next)
                    },
                    onToggleAppearanceSettings = {
                        val next = !showReaderUISettings
                        if (next) {
                            viewModel.showReaderDrawer(false)
                            viewModel.readerSettingsOpen(false)
                        }
                        viewModel.readerUISettingsOpen(next)
                    },
                    onToggleReaderSettings = {
                        val next = !showReaderSettings
                        if (next) {
                            viewModel.showReaderDrawer(false)
                            viewModel.readerUISettingsOpen(false)
                        }
                        viewModel.readerSettingsOpen(next)
                    },
                    onHeightChanged = { bottomBarHeightPx = it },
                    textToSpeech = {
                        // Android 13+ 需要通知权限
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            // 检查权限状态
                            when (ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            )) {
                                PackageManager.PERMISSION_GRANTED -> {
                                    // 已授予，直接启动 TTS
                                    viewModel.toggleTts()
                                }

                                else -> {
                                    // 未授予，先显示说明对话框
                                    showPermissionExplanationDialog.value = true
                                }
                            }
                        } else {
                            // Android 12 及以下，不需要该权限，直接启动
                            viewModel.toggleTts()
                        }
                    }
                )
            }

            if (showNoteDialog) {
                NoteDialog(
                    appPreferences = appPreferences!!,
                    selectedText = noteDialogSelectedText,
                    onSave = { noteText, selectedColor ->
                        viewModel.viewModelScope.launch {
                            viewModel.addNote(noteText, selectedColor)
                        }
                        viewModel.noteDialogOpen(false)
                    },
                    onDismiss = {
                        viewModel.noteDialogOpen(false)
                        viewModel.cancelTextSelected()
                    },
                    showPremiumModal = {
                        viewModel.noteDialogOpen(false)
                        navController.navigate(Screens.PremiumScreen.route)
                    }
                )
            }

            //选中的笔记
            selectedNote?.let { note ->
                NoteContent(
                    note = note,
                    onDismiss = {
                        viewModel.clearSelectedNote()
                        viewModel.cancelTextSelected()
                    },
                    onEdit = { editedNote ->
                        viewModel.updateNote(editedNote)
                        viewModel.clearSelectedNote()
                        viewModel.cancelTextSelected()
                    },
                    onDelete = { noteToDelete ->
                        viewModel.deleteNote(noteToDelete)
                        viewModel.clearSelectedNote()
                        viewModel.cancelTextSelected()
                    },

                )
            }

            if (showReadBgList) {
                ReadBgListPage(viewModel) {
                    viewModel.showReadBgList(false)
                }
            }

            var dp16 = remember { 0f }
            with(LocalDensity.current) {
                dp16 = 16.dp.toPx()
            }

            if (clickedLinkContent != null) { //点击的链接内容popup
                Popup(
                    popupPositionProvider = TopPopupPositionProvider(
                        Alignment.TopStart,
                        IntOffset(0, dp16.toInt()),
                        anchor = IntOffset(
                            clickedLinkContent?.clickX?.toInt() ?: 0,
                            clickedLinkContent?.clickY?.toInt() ?: 0
                        )
                    ),
                    onDismissRequest = {
                        viewModel.clearClickedLinkContent()
                    }
                ) {

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 32.dp)
                            .fillMaxWidth()

                            .background(MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        IconButton(
                            onClick = {
                                viewModel.clearClickedLinkContent()
                            },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 4.dp, end = 4.dp)
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close Popup",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(
                            Modifier
                                .padding(8.dp, 36.dp, 8.dp, 8.dp)
                                .heightIn(60.dp, 240.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = clickedLinkContent?.content.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        if (showTextToolbar) {
            Box(modifier = Modifier.fillMaxSize()) {
                TextToolbar(
                    navController = navController,
                    viewModel = viewModel,
                    selectedText = viewModel.selectedTextForSearch, // actionSelectedText,
                    rect = textToolbarRect,
                    onHighlight = { color ->    //高亮
                        viewModel.handleHighlight(color)
                    },
                    onUnderline = { color ->    //下划线
                        viewModel.handleUnderline(color)
                    },
                    onNote = {                  //新增笔记
                        viewModel.handleNote()
                        viewModel.textToolbarOpen(false)
                        //                showTextToolbar = false
                    },
                    onDismiss = {
                        viewModel.textToolbarOpen(false)
                        viewModel.cancelTextSelected()
                    },
                    onTranslatePanel = {
                        viewModel.onTranslateClicked()
                    },
                    onSearch = {
                        val text = viewModel.selectedTextForSearch
                        if (text != null) {
                            viewModel.startSearch(text)
                        }
                    },
                    onShare = {
                        // 分享本身不需要任何存储权限（FileProvider URI + ACTION_SEND）
                        // 保存到相册的 WRITE_EXTERNAL_STORAGE 权限申请延迟到 Dialog 内"保存到相册"按钮
                        viewModel.snapshotQuoteData()
                        showQuoteDialog = true
                    },
                    appPreferences = appPreferences!!,
                    selectedAnnotation = selectedAnnotation,
                    onRemoveAnnotation = {
                        viewModel.deleteAnnotation(it)
                    },
                    colorHistory = readerPreferences.colorHistory.map { it ->
                        Color(it.toCompatibleArgb())
                    },
                    onColorHistoryUpdated = { newHistory ->
                        viewModel.updateColorHistory(newHistory.mapNotNull { it -> it.toAndroidColor() }
                        )
                    },
                    showColorSelectionPanel = showColorSelectionPanel
                )
            }
        }

        // 书摘分享弹窗：Surface 叠加 + 渐显渐隐动画（X5 BackHandler 放外层，覆盖 exit 动画期间）
        var isQuoteDialogAnimatingExit by remember { mutableStateOf(false) }
        BackHandler(enabled = showQuoteDialog || isQuoteDialogAnimatingExit) {
            if (showQuoteDialog) {
                showQuoteDialog = false
                isQuoteDialogAnimatingExit = true
            }
        }
        // 资源清理延迟到 exit 动画结束后（S1：动画期间提前清理会导致 bitmap 变白）。
        // 仅在退出动画期间（isQuoteDialogAnimatingExit=true）执行，避免初始组合/旋转重建时误触发清理。
        LaunchedEffect(showQuoteDialog, isQuoteDialogAnimatingExit) {
            if (!showQuoteDialog && isQuoteDialogAnimatingExit) {
                delay(280)  // ≥ exit 动画 250ms + 余量
                viewModel.textToolbarOpen(false)
                viewModel.clearQuoteCardBitmaps()
                isQuoteDialogAnimatingExit = false
            }
        }
        AnimatedVisibility(
            visible = showQuoteDialog,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(250))
        ) {
            MaterialTheme {
                ShareQuoteCardDialog(
                    viewModel = viewModel,
                    onDismiss = { showQuoteDialog = false },
                    fontFamily = readerPreferences.font.let { font ->
                        readerPreferences.fontVariant.let { variant ->
                            com.wxn.reader.util.ShareQuoteCardUtil.resolveTypeface(
                                context, font, variant
                            ).let { tf ->
                                androidx.compose.ui.text.font.FontFamily(tf)
                            }
                        }
                    }
                )
            }
        }

        if (showTranslatePanel) {
            DisposableEffect(Unit) {
                onDispose {
                    // 兜底所有离开组合路径：关闭、翻页、退出阅读器、旋转屏、跨面板互关
                    viewModel.cancelTranslateRequest()
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (translatedTextContent != null || translateStatus == MainReadViewModel.TranslateStatus.ERROR) {
                            viewModel.hideTranslatePanel()
                            viewModel.cancelTextSelected()
                        } else {
                            viewModel.hideTranslatePanelAndShowToolbar()
                        }
                    }
            )

            Box(modifier = Modifier.fillMaxSize()) {
                TranslatePanel(
                    viewModel = viewModel,
                    rect = textToolbarRect,
                    selectedText = translateSelectedText,
                    targetLang = translateTargetLang,
                    translatedText = translatedTextContent,
                    supportedLanguages = supportedLanguages,
                    onTargetLangChange = { viewModel.updateTargetLang(it) },
                    onTranslate = { viewModel.translate() }
                )
            }
        }

        if (showTranslatePicker) {
            TranslatePickerSheet(
                items = translatorItems,
                currentSelectedId = translatorPrefs.lastSelectedTranslator,
                isSetAsDefault = translatorPrefs.lastSelectedTranslator.isNotBlank(),
                onConfirm = { translatorId, setAsDefault ->
                    viewModel.onTranslatorConfirmed(translatorId, setAsDefault)
                },
                onDismiss = {
                    viewModel.hideTranslatePicker()
                }
            )
        }

        if (showDictionaryPanel) {
            DisposableEffect(Unit) {
                onDispose {
                    // 兜底所有离开组合路径：关闭、翻页、退出阅读器、旋转屏、跨面板互关
                    viewModel.cancelDictionaryRequest()
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (dictionaryStatus == MainReadViewModel.DictionaryStatus.SUCCESS
                            || dictionaryStatus == MainReadViewModel.DictionaryStatus.NOT_FOUND
                            || dictionaryStatus == MainReadViewModel.DictionaryStatus.ERROR
                        ) {
                            viewModel.hideDictionaryPanel()
                        } else {
                            viewModel.hideDictionaryPanelAndShowToolbar()
                        }
                    }
            )
            Box(modifier = Modifier.fillMaxSize()) {
                DictionaryPanel(
                    viewModel = viewModel,
                    rect = textToolbarRect,
                    onDismiss = { viewModel.hideDictionaryPanel() }
                )
            }
        }

        if (showDictionaryPicker) {
            DictionaryPickerSheet(
                items = dictionaryItems,
                currentSelectedId = dictionaryPrefs.defaultLookupApp,
                isSetAsDefault = dictionaryPrefs.defaultLookupApp.isNotBlank(),
                onConfirm = { dictId, setAsDefault ->
                    viewModel.onDictionaryPickerConfirmed(dictId, setAsDefault)
                },
                onDismiss = {
                    viewModel.hideDictionaryPicker()
                }
            )
        }

        if (searchSheetState == SearchSheetState.EXPANDED) {
            SearchResultsBottomSheet(
                query = searchQuery,
                progress = searchProgress,
                returnLocator = returnLocatorState,
                returnChapterName = returnChapterName,
                onResultClick = { viewModel.navigateToSearchResult(it) },
                onReturnClick = { viewModel.navigateBackToReturnLocator() },
                onClose = { viewModel.closeSearchSheet() },
                onMinimize = { viewModel.minimizeSearchSheet() },
            )
        }

        if (showOutHrefDialog) {
            AlertDialog(
                onDismissRequest = {
                    viewModel.hideOutHrefDialog()

                },
                title = { Text("") },
                text = { Text(stringResource(R.string.dialog_content_to_out_href, outHref)) },
                dismissButton = {
                    Button(
                        onClick = {
                            viewModel.hideOutHrefDialog()
                        }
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
                            navigateToHref(outHref)
                            viewModel.hideOutHrefDialog()
                        }
                    ) {
                        Text(stringResource(R.string.navigate_to))
                    }
                },
            )
        }

        // 权限说明对话框
        if (showPermissionExplanationDialog.value) {
            AlertDialog(
                onDismissRequest = {
                    showPermissionExplanationDialog.value = false
                },
                title = {
                    Text(stringResource(R.string.notification_permission_explanation_title))
                },
                text = {
                    Text(stringResource(R.string.notification_permission_explanation_message))
                },
                confirmButton = {
                    Button(onClick = {
                        showPermissionExplanationDialog.value = false
                        // 用户确认后再请求权限
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }) {
                        Text(stringResource(R.string.notification_permission_continue))
                    }
                },
                dismissButton = {
                    Button(onClick = {
                        showPermissionExplanationDialog.value = false
                    }) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            )
        }

        // 电池优化对话框
        if (showBatteryDialog) {
            BatteryOptimizationDialog(
                onDismiss = { viewModel.dismissBatteryOptimizationDialog() },
                onConfirm = { viewModel.onBatteryOptimizationConfirm() },
                onSkip = { viewModel.onBatteryOptimizationSkip() },
                onNeverShowAgain = { viewModel.onBatteryOptimizationNeverShowAgain() }
            )
        }

        if (searchSheetState == SearchSheetState.MINIMIZED) {
            val fabBottomPadding by animateDpAsState(
                targetValue = if (areToolbarsVisible) 144.dp else 24.dp,
                animationSpec = tween(durationMillis = 220),
                label = "fabBottomPadding"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = 16.dp, bottom = fabBottomPadding),
                contentAlignment = Alignment.BottomEnd,
            ) {
                SearchFAB(
                    resultCount = searchProgress.results.size,
                    isSearching = !searchProgress.isComplete,
                    onClick = { viewModel.expandSearchSheet() },
                    onLongClick = { viewModel.closeSearchSheet() },
                    showHighlight = showSearchFabGuide,
                )

                if (showSearchFabGuide) {
                    SearchFabGuideTooltip(
                        onDismiss = { viewModel.markSearchFabGuideShown() }
                    )
                }
            }
        }

        // TTS播放计时器完成显示提示窗体
        if (showTimerExpired) {
            TimerExpiredLayer(
                onDismiss = { viewModel.markTimerLayerDismiss() }
            )
        }

        // 权限被拒绝提示对话框
        if (showPermissionDeniedDialog.value) {
            AlertDialog(
                onDismissRequest = {
                    showPermissionDeniedDialog.value = false
                },
                title = {
                    Text(stringResource(R.string.notification_permission_required_title))
                },
                text = {
                    Text(stringResource(R.string.notification_permission_required_message))
                },
                confirmButton = {
                    Button(onClick = {
                        showPermissionDeniedDialog.value = false
                        waitingForPermission.value = true
                        try {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            ).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        } catch (_: SecurityException) {
                            ToastUtil.show(R.string.action_launch_failed)
                        }
                    }) {
                        Text(stringResource(R.string.notification_permission_go_settings))
                    }
                },
                dismissButton = {
                    Button(onClick = {
                        showPermissionDeniedDialog.value = false
                    }) {
                        Text(stringResource(R.string.notification_permission_cancel))
                    }
                }
            )
        }

        // 阅读引导页覆盖层
        if (showReaderGuide && uiState is BookReaderUiState.LOAD_SUCCESS) {

            ReaderGuideOverlay(
                onDismiss = { viewModel.markReaderGuideShown() },
                leftHandMode = leftHandMode,
                isVScrollMode = readerPreferences.scroll == 6
            )
        }
        //show when toggling
        when (showClickAreaReaderGuide) {
            0 -> ReaderGuideOverlay(
                leftHandMode = leftHandMode,
                isVScrollMode = readerPreferences.scroll == 6,
                onDismiss = { viewModel.showClickAreaMode(-1, leftHandMode) }
            )

            1 -> ReaderGuideOverlay2(
                leftHandMode = leftHandMode,
                isVScrollMode = readerPreferences.scroll == 6,
                onDismiss = {
                    viewModel.showClickAreaMode(-1, leftHandMode)
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderOverlayEdgeFades(
    pageBackgroundColor: Color,
    scrimAlpha: Float,
) {
    val topSafeInset = WindowInsets.statusBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .asPaddingValues()
        .calculateTopPadding()
    val bottomSafeInset = WindowInsets.navigationBarsIgnoringVisibility
        .asPaddingValues()
        .calculateBottomPadding()

    val topFadeHeight = (topSafeInset + 98.dp).coerceAtLeast(128.dp)
    val bottomFadeHeight = (bottomSafeInset + 150.dp).coerceAtLeast(168.dp)

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(topFadeHeight)
                .background(
                    brush = Brush.verticalGradient(
                        0.0f to pageBackgroundColor.copy(alpha = 0.98f * scrimAlpha),
                        0.65f to pageBackgroundColor.copy(alpha = 0.98f * scrimAlpha),
                        0.85f to pageBackgroundColor.copy(alpha = 0.44f * scrimAlpha),
                        1.0f to Color.Transparent,
                    )
                )
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(bottomFadeHeight)
                .background(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.20f to pageBackgroundColor.copy(alpha = 0.36f * scrimAlpha),
                        0.50f to pageBackgroundColor.copy(alpha = 0.82f * scrimAlpha),
                        1.0f to pageBackgroundColor.copy(alpha = 0.95f * scrimAlpha),
                    )
                )
        )
    }
}

@Composable
private fun SearchFabGuideTooltip(
    onDismiss: () -> Unit,
) {
    Popup(
        alignment = Alignment.BottomEnd,
        offset = IntOffset(0, with(LocalDensity.current) { (-100).dp.roundToPx() }),
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
        onDismissRequest = onDismiss
    ) {
        Surface(
            modifier = Modifier
                .width(260.dp)
                .wrapContentHeight()
                .padding(end = 16.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            shadowElevation = 8.dp,
            tonalElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.search_fab_guide_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.search_fab_guide_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.7f),
                )
            }
        }
    }
}