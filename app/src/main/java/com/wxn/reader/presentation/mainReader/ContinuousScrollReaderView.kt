package com.wxn.reader.presentation.mainReader

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.text.TextPaint
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.withClip
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.wxn.base.bean.Book
import com.wxn.base.bean.CssVerticalAlign
import com.wxn.base.bean.DownloadFileType
import com.wxn.base.bean.InlineCssProps
import com.wxn.base.bean.InlineStyle
import com.wxn.base.bean.ReaderText
import com.wxn.base.bean.TextCssInfo
import com.wxn.base.bean.TextTag
import com.wxn.base.bean.TtsHighlightStyle
import com.wxn.base.bean.TtsPlaybackStatus
import com.wxn.reader.service.TtsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.derivedStateOf
import com.wxn.base.ext.isCJKChar
import com.wxn.base.ext.isPunctuation
import com.wxn.base.ext.toColor
import com.wxn.base.ext.toComposeColor
import com.wxn.base.util.Logger
import com.wxn.base.util.PathUtil
import com.wxn.bookread.data.model.TextChar
import com.wxn.bookread.data.model.TextChapter
import com.wxn.bookread.data.model.TextLine
import com.wxn.bookread.data.model.TextPage
import com.wxn.bookread.data.model.arrayIndexAt
import com.wxn.bookread.data.model.InfoBarSlots
import com.wxn.bookread.data.model.InfoBarSpec
import com.wxn.bookread.data.model.preference.ReaderPreferences
import com.wxn.bookread.data.model.textIndexAt
import com.wxn.bookread.data.model.visualSpan
import com.wxn.bookread.provider.ChapterProvider
import com.wxn.bookread.provider.ImageProvider
import com.wxn.bookread.provider.TableRenderProvider
import com.wxn.bookread.provider.TextSelectionHandler
import com.wxn.bookread.ui.ListDotRenderer
import com.wxn.bookread.ui.RenderResources
import com.wxn.bookread.ui.TextPageFactory
import com.wxn.reader.presentation.mainReader.autoread.AutoReadScrollAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/***
 * 连续垂直滚动模式下的阅读页面
 */
@Composable
fun ContinuousScrollReaderView(viewModel: MainReadViewModel) {

    val context = LocalContext.current
    val readerPreferences by viewModel.readerPreferences.collectAsStateWithLifecycle()
    val book by viewModel.book.collectAsStateWithLifecycle()

    val pageProvider by viewModel::pageProvider

    //屏幕的宽高。Activity 因 configChanges 旋转不重建，需要主动观察配置变化：
    //用 LocalConfiguration 的 orientation/screenWidthDp/screenHeightDp 作为 remember 的 key，
    //任一变化（旋转/分屏/折叠屏展开）→ screenSize 重算 → LaunchedEffect 重触发。
    val configuration = LocalConfiguration.current
    val screenSize = remember(
        configuration.orientation, configuration.screenWidthDp, configuration.screenHeightDp
    ) {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            android.util.Size(bounds.width(), bounds.height())
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            android.util.Size(metrics.widthPixels, metrics.heightPixels)
        }
    }

    //记录上次已应用尺寸，区分「冷启动首次」(prev==null) 与「旋转/尺寸变化」(prev!=null && prev!=screenSize)
    var lastAppliedSize by remember { mutableStateOf<android.util.Size?>(null) }

    //检测屏幕的宽高的变化
    LaunchedEffect(screenSize) {
        val w = screenSize.width
        val h = screenSize.height
        val prev = lastAppliedSize
        val sizeChanged = (prev != null && prev != screenSize)

        if (sizeChanged) {
            //===== 旋转/尺寸变化分支（镜像 PageView.onSizeChanged）=====

            //旋转重排前主动取消文本选区，防止选区缓存指向失效的旧 TextPage
            if (pageProvider.hasSelection() || viewModel.showTextToolbar.value) {
                viewModel.textToolbarOpen(false)
                viewModel.cancelTextSelected()
            }

            //同步更新度量（含等比缩放边距），不先 setViewSize（否则 synchronouslyUpdateLayout
            //会因 w==viewWidth 早返回失效）
            ChapterProvider.synchronouslyUpdateLayout(w, h, prev!!.width, prev!!.height)

            //重排前主动设置 pendingJump，确保 rebuildMergedPages 完成后滚动定位
            pageProvider.setPendingJump(
                viewModel.pageController.durChapterIndex,
                viewModel.pageController.durPageIndex
            )

            //复用既有唯一重排触发器：upStyle → loadContent(重分页3槽位) → callBack.upStyle(清preloaded)
            viewModel.pageController.updatePageViews(resetPageOffset = false)
        } else {
            //===== 冷启动首次分支（prev==null）或尺寸未变 =====
            //更新ChapterProvider
            ChapterProvider.setViewSize(context, w, h)
            viewModel.pageController.clickListener = viewModel
            viewModel.pageController.callBack = pageProvider
            viewModel.pageController.pageFactory =
                TextPageFactory(pageProvider, viewModel.pageController)

            viewModel.pageController.navigationLoadingListener = object: PageViewController.OnNavigationLoadingListener {
                override fun onNavigationLoadingStart(
                    targetChapterIndex: Int,
                    immediate: Boolean) {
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

            // pageFactory 就绪后触发文本层重绘：
            // 仅在 mergedPages 已存在时 bump，避免冷/热首开在列表为空时触发多余重绘。
            if (pageProvider.mergedPages.value.isNotEmpty()) {
                pageProvider.bumpContentRenderRevision()
            }

            //兜底刷新（首次冷启动或异常恢复）
            if (pageProvider.mergedPages.value.isEmpty()
                && viewModel.pageController.isInitFinish
                && viewModel.pageController.curTextChapter != null) {
                pageProvider.upContent(relativePosition = 0, resetPageOffset = false)
            }
        }

        lastAppliedSize = screenSize
    }

    //加载的页面集合
    val mergedPages by pageProvider.mergedPages.collectAsStateWithLifecycle()
    val showContinuousLoading by viewModel.continuousScrollLoading.collectAsStateWithLifecycle()
    val screenReaderUiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(screenReaderUiState, pageProvider) {
        if (screenReaderUiState is com.wxn.reader.presentation.bookReader.BookReaderUiState.LOAD_SUCCESS &&
            pageProvider.mergedPages.value.isEmpty() &&
            viewModel.pageController.isInitFinish &&
            viewModel.pageController.curTextChapter != null
        ) {
            pageProvider.upContent(relativePosition = 0, resetPageOffset = false)
        }
    }

    // 阅读信息条：底部条开启时，章节加载条上移避让（条高 + 呼吸间距，规格单一来源 InfoBarSpec）
    val tipPrefs by viewModel.readTipPreferences.collectAsStateWithLifecycle()
    val footerInfoBarVisible = tipPrefs?.let {
        InfoBarSpec.isEnabled(
            it.hideFooter,
            InfoBarSlots(it.tipFooterLeft, it.tipFooterMiddle, it.tipFooterRight)
        )
    } ?: false
    val loadingBarBottomOffset = if (footerInfoBarVisible) {
        (InfoBarSpec.BAR_HEIGHT_DP + InfoBarSpec.RESERVE_GAP_DP).dp
    } else {
        0.dp
    }
    //背景图
    val backgroundImageFile = remember(readerPreferences.backgroundImage) {
        val imgPath = readerPreferences.backgroundImage
        if (imgPath.isEmpty()) return@remember null

        val file = when {
            imgPath.startsWith("/") -> File(imgPath)
            else -> File(PathUtil.getDownloadFilePath(context, DownloadFileType.BG_IMAGE, imgPath, imgPath))
        }
        if (file.exists() && file.canRead()) file else null
    }

    //背景颜色
    val bgColor = remember(readerPreferences.backgroundColor) {
        readerPreferences.backgroundColor.toComposeColor()
    }
    // AS-1 §3.5 同步点 B：滚动模式背景色同步（滚动模式不经 PageView.upBg；SideEffect=每次成功
    // 重组后、本帧绘制前同步，保证绘制帧读到当前值，无首帧竞态。背景图场景用存储色近似，方案 RK-9。
    // AD-1：改调统一入口，背景变化时同步重烧自适应画笔）
    androidx.compose.runtime.SideEffect {
        RenderResources.onPageBgChanged(readerPreferences.backgroundColor)
    }

    var activeLazyListState by remember { mutableStateOf<LazyListState?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    var isHandleDragging by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.onContinuousScrollLoadingChanged(false)
            if (pageProvider.hasSelection()) {
                viewModel.textToolbarOpen(false)
                viewModel.cancelTextSelected()
            }
            if (viewModel.pageController.callBack === pageProvider) {
                viewModel.pageController.callBack = null
                viewModel.pageController.pageFactory = null
            }
        }
    }

    val currentMergedPages by rememberUpdatedState(mergedPages)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(pageProvider, activeLazyListState) {
                val lazyListState = activeLazyListState ?: return@pointerInput
                val longPressTimeout = 600L
                val slop = viewConfiguration.touchSlop
                val handleSlopPx = slop * 4
                val density = this@pointerInput.density
                val handleRadiusPx = with(density) { 10.dp.toPx() }
                val handleLineHeightPx = with(density) { 24.dp.toPx() }
                Logger.d("ContinuousScrollReaderView: pointerInput####")

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downPos = down.position
                    down.consume()

                    //TextToolbar操作过程中，不处理事件
                    if (viewModel.isToolbarTouchActive.value) {
                        return@awaitEachGesture
                    }

                    //已经处于文本选择状态下的操作
                    if (pageProvider.hasSelection()) {
                        Logger.d("ContinuousScrollReaderView: hasSelection() true##")
                        val handleMode = detectHandleHit(
                            downPos.x, downPos.y,
                            pageProvider, lazyListState, currentMergedPages,
                            handleSlopPx, handleRadiusPx, handleLineHeightPx
                        )
                        Logger.d("ContinuousScrollReaderView: handleMode=$handleMode")
                        //没有点击到开始结束的icon
                        if (handleMode != HandleDragMode.NONE) {
                            isHandleDragging = true
                            pageProvider.setSelectionGestureActive(true)
                            viewModel.onAutoReadOverlay(true)
                            try {
                                //处理开始结束icon的拖拽操作， 这里是一个循环操作
                                handleDragLoop(
                                    handleMode, downPos,
                                    viewModel, pageProvider, lazyListState, currentMergedPages,
                                    handleRadiusPx,
                                    handleLineHeightPx
                                )
                            } finally {
                                pageProvider.setSelectionGestureActive(false)
                                viewModel.onAutoReadOverlay(false)
                                isHandleDragging = false
                            }
                            return@awaitEachGesture
                        }
                    }

                    //抬起，取消，移动的操作类型判断
                    val upResult = withTimeoutOrNull(longPressTimeout) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull()
                                ?: return@withTimeoutOrNull "cancel"
                            if (change.changedToUpIgnoreConsumed()) return@withTimeoutOrNull "up"
                            val dx = abs(change.position.x - downPos.x)
                            val dy = abs(change.position.y - downPos.y)
                            if (dx > slop || dy > slop) {
                                return@withTimeoutOrNull "move"
                            }
                        }
                        "cancel"
                    }

                    when {
                        upResult == "up" -> { //手势抬起
                            Logger.d("ContinuousScrollReaderView: upResult=up")
                            if (pageProvider.hasSelection() || viewModel.showTextToolbar.value) {
                                //当处于文字选择状态或标注编辑弹窗打开时点击都会取消
                                viewModel.textToolbarOpen(false)
                                viewModel.cancelTextSelected()
                            } else {
                                //处理点击操作
                                handleTap(
                                    this@pointerInput, downPos, viewModel,
                                    readerPreferences, lazyListState,
                                    pageProvider, currentMergedPages
                                )
                            }
                        }

                        upResult == "move" -> {            // 移动时处理
                            Logger.d("ContinuousScrollReaderView: upResult=move")
                            if (pageProvider.hasSelection() || viewModel.showTextToolbar.value) {
                                //当处于文字选择状态或标注编辑弹窗打开时移动都会取消
                                viewModel.textToolbarOpen(false)
                                viewModel.cancelTextSelected()
                            }
                        }

                        upResult == null -> {
                            Logger.d("ContinuousScrollReaderView: upResult=null")
                            pageProvider.setSelectionGestureActive(true)
                            isHandleDragging = true
                            try {
                                performLongPress(
                                    downPos, viewModel, pageProvider,
                                    lazyListState, currentMergedPages, hapticFeedback
                                )
                                // 等待手指抬起，消耗剩余事件防止 MOVE 泄漏到 LazyColumn 导致误滚动
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull() ?: break
                                    change.consume()
                                    if (change.changedToUpIgnoreConsumed()) break
                                }
                            } finally {
                                pageProvider.setSelectionGestureActive(false)
                                isHandleDragging = false
                            }
                        }

                        else -> {
                            Logger.d("ContinuousScrollReaderView: else -> upResult")
                            // "cancel" 或其他意外值：取消选区
                            if (pageProvider.hasSelection() || viewModel.showTextToolbar.value) {
                                viewModel.textToolbarOpen(false)
                                viewModel.cancelTextSelected()
                            }
                        }
                    }
                }
            }
    ) {
        if (backgroundImageFile != null) {
            AsyncImage(
                model = backgroundImageFile,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
            )
        }

        var lastStablePages by remember(book?.id) { mutableStateOf(mergedPages) }
        if (mergedPages.isNotEmpty()) {
            lastStablePages = mergedPages
        }
        val hasPaintedPages = mergedPages.isNotEmpty() || lastStablePages.isNotEmpty()

        if (hasPaintedPages) {
            // Initialize LazyListState directly at the resolved reading page once mergedPages arrives,
            // eliminating the wasted page-0 layout pass and redundant scrollToItem on warm opens.
            val seedPages = if (mergedPages.isNotEmpty()) mergedPages else lastStablePages
            val initialScrollTarget = remember {
                ScrollInitialPositionPolicy.resolve(
                    seedPages,
                    pageProvider.pageController.durChapterIndex,
                    pageProvider.pageController.durPageIndex,
                )
            }
            val lazyListState = rememberLazyListState(
                initialFirstVisibleItemIndex = initialScrollTarget.coerceAtLeast(0),
            )
            val autoReadAdapter = remember(lazyListState) {
                AutoReadScrollAdapterImpl(
                    lazyListState = lazyListState,
                    mergedPagesProvider = { currentMergedPages },
                    chapterSizeProvider = { pageProvider.pageController.chapterSize },
                )
            }
            DisposableEffect(viewModel, lazyListState) {
                activeLazyListState = lazyListState
                viewModel.autoReadController.scrollAdapter = autoReadAdapter
                onDispose {
                    if (activeLazyListState === lazyListState) activeLazyListState = null
                    if (viewModel.autoReadController.scrollAdapter === autoReadAdapter) {
                        viewModel.autoReadController.scrollAdapter = null
                    }
                }
            }
            LaunchedEffect(lazyListState) {
                lazyListState.interactionSource.interactions.collect { interaction ->
                    when (interaction) {
                        is DragInteraction.Start -> viewModel.onAutoReadTouch(true)
                        is DragInteraction.Stop, is DragInteraction.Cancel -> viewModel.onAutoReadTouch(false)
                    }
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                ContinuousScrollContent(
                    context = context,
                    pageProvider = pageProvider,
                    viewModel = viewModel,
                    lazyListState = lazyListState,
                    isHandleDragging = isHandleDragging,
                )

                // Translated / Bilingual overlay with native typography, [N-1, N, N+1] sliding window & real TtsPlayer audio
                val translateState by viewModel.chapterTranslationState.collectAsStateWithLifecycle()
                val activeCached = translateState.cachedTranslation
                val hasWindow = translateState.chapterWindow.isNotEmpty()
                if (translateState.displayMode != com.wxn.reader.util.translation.TranslationDisplayMode.ORIGINAL &&
                    (hasWindow || (activeCached != null && activeCached.translatedParagraphs.isNotEmpty()))
                ) {
                    ChapterTranslatedOverlay(
                        viewModel = viewModel,
                        bgColor = bgColor,
                    )
                }
            }
        } else {
            var showSlowSkeleton by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(900L)
                showSlowSkeleton = true
            }
            val skeletonInkColor = remember(readerPreferences.textColor) {
                val rawInk = readerPreferences.textColor.toComposeColor()
                if (rawInk == Color.Unspecified || rawInk.alpha == 0f) Color.Unspecified else rawInk
            }
            AnimatedVisibility(
                visible = showSlowSkeleton,
                enter = fadeIn(animationSpec = tween(240)),
                exit = fadeOut(animationSpec = tween(160)),
                modifier = Modifier.fillMaxSize(),
            ) {
                com.wxn.reader.presentation.sharedComponents.CalmBookPageSkeleton(
                    backgroundColor = bgColor,
                    contentColor = if (skeletonInkColor == Color.Unspecified) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        skeletonInkColor
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/***
 * 纯书籍数据的渲染显示
 */
@OptIn(FlowPreview::class, ExperimentalLayoutApi::class)
@Composable
fun ContinuousScrollContent(
    context: Context,
    pageProvider: ContinuousPageProvider,
    viewModel: MainReadViewModel,
    lazyListState: LazyListState,
    isHandleDragging: Boolean,
) {
    val book by viewModel.book.collectAsStateWithLifecycle()
    val mergedPages by pageProvider.mergedPages.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val ttsPrefs by viewModel.ttsPrefs.collectAsStateWithLifecycle()
    val ttsPlayStatus by viewModel.ttsPlayStatus.collectAsStateWithLifecycle()
    val ttsPanelStatus by viewModel.ttsPanelStatus.collectAsStateWithLifecycle()
    val ttsPlayerDockStage by viewModel.ttsPlayerDockStage.collectAsStateWithLifecycle()
    val isTtsPlayerMinimized = ttsPlayerDockStage != TtsPlayerDockStage.FULL
    val autoScrollEnabled = ttsPrefs?.autoScrollWithNarration ?: true
    val liveWordHighlightEnabled = ttsPrefs?.liveWordHighlightEnabled ?: true
    val isTtsPlaying = ttsState.ttsPlayerStatus == TtsPlaybackStatus.PLAYING
    val isTtsPaused = ttsState.ttsPlayerStatus == TtsPlaybackStatus.PAUSED
    val liveWordFrontierState = rememberLiveSentenceProgressState(
        ttsState = ttsState,
        enabled = liveWordHighlightEnabled && (isTtsPlaying || isTtsPaused) && ttsState.currentLocator != null,
        isPlaying = isTtsPlaying,
    )
    val density = LocalDensity.current
    val playerOccludedPx = with(density) {
        when {
            ttsPanelStatus != com.wxn.reader.presentation.bookReader.util.TtsPlayerPanelStatus.PanelClose &&
                ttsPlayerDockStage == TtsPlayerDockStage.FULL -> 350.dp.roundToPx()
            ttsPanelStatus != com.wxn.reader.presentation.bookReader.util.TtsPlayerPanelStatus.PanelClose &&
                ttsPlayerDockStage == TtsPlayerDockStage.MINI_PILL -> 88.dp.roundToPx()
            ttsPanelStatus != com.wxn.reader.presentation.bookReader.util.TtsPlayerPanelStatus.PanelClose &&
                ttsPlayerDockStage == TtsPlayerDockStage.CORNER_CIRCLE -> 64.dp.roundToPx()
            else -> 0
        }
    }

    var autoScrollPausedByUser by remember { mutableStateOf(false) }
    var isProgrammaticAutoScroll by remember { mutableStateOf(false) }
    var offscreenDirection by remember { mutableIntStateOf(0) } // -1 = above, +1 = below
    var lastSpokenItemIndex by remember { mutableIntStateOf(-1) }
    var lastSpokenScrollOffset by remember { mutableIntStateOf(0) }
    val coroutineScope = rememberCoroutineScope()

    val collapseScrollThresholdPx = with(density) { 36.dp.toPx() }
    LaunchedEffect(lazyListState) {
        var lastIndex = lazyListState.firstVisibleItemIndex
        var lastOffset = lazyListState.firstVisibleItemScrollOffset
        var accumDeltaPx = 0f
        snapshotFlow {
            // Pack (inProgress bit 63 | index bits 32..62 | offset bits 0..31) — zero per-scroll alloc.
            val inProgressBit = if (lazyListState.isScrollInProgress) Long.MIN_VALUE else 0L
            inProgressBit or
                ((lazyListState.firstVisibleItemIndex.toLong() and 0x7FFFFFFFL) shl 32) or
                (lazyListState.firstVisibleItemScrollOffset.toLong() and 0xFFFFFFFFL)
        }.collect { packed ->
            val inProgress = packed < 0L
            val index = ((packed ushr 32) and 0x7FFFFFFFL).toInt()
            val offset = (packed and 0xFFFFFFFFL).toInt()
            if (!inProgress || isProgrammaticAutoScroll) {
                lastIndex = index
                lastOffset = offset
                accumDeltaPx = 0f
                return@collect
            }
            val currentStage = viewModel.ttsPlayerDockStage.value
            val panelOpen = viewModel.ttsPanelStatus.value !=
                com.wxn.reader.presentation.bookReader.util.TtsPlayerPanelStatus.PanelClose
            if (!panelOpen || currentStage == TtsPlayerDockStage.FULL) {
                lastIndex = index
                lastOffset = offset
                accumDeltaPx = 0f
                return@collect
            }
            val stepPx = when {
                index > lastIndex -> {
                    val prevH = lazyListState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == lastIndex }?.size
                        ?: 400
                    (prevH - lastOffset + offset).toFloat().coerceAtLeast(1f)
                }
                index < lastIndex -> {
                    val newH = lazyListState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == index }?.size
                        ?: 400
                    -(newH - offset + lastOffset).toFloat().coerceAtLeast(1f)
                }
                else -> (offset - lastOffset).toFloat()
            }
            lastIndex = index
            lastOffset = offset
            if ((stepPx > 0f && accumDeltaPx < 0f) || (stepPx < 0f && accumDeltaPx > 0f)) {
                accumDeltaPx = stepPx
            } else {
                accumDeltaPx += stepPx
            }
            if (accumDeltaPx >= collapseScrollThresholdPx && currentStage == TtsPlayerDockStage.MINI_PILL) {
                accumDeltaPx = 0f
                viewModel.setTtsPlayerDockStage(TtsPlayerDockStage.CORNER_CIRCLE, persistMinimized = false)
            } else if (accumDeltaPx <= -collapseScrollThresholdPx && currentStage == TtsPlayerDockStage.CORNER_CIRCLE) {
                accumDeltaPx = 0f
                viewModel.setTtsPlayerDockStage(TtsPlayerDockStage.MINI_PILL, persistMinimized = false)
            }
        }
    }

    // 当前可见的章节索引
    var currentVisibleChapter by remember { mutableIntStateOf(-1) }
    //当前可见的页面索引
    var currentVisiblePage by remember { mutableIntStateOf(-1) }
    //初始定位是否已解决（F3）：定位成功或超时放弃才置 true；未解决期间观察者/onDispose
    //禁止把列表可见位置写回 pageController（防把 item 0 反推的章节/页码持久化）
    var initialPositionResolved by remember {
        mutableStateOf(
            mergedPages.isNotEmpty() && ScrollInitialPositionPolicy.resolve(
                mergedPages,
                pageProvider.pageController.durChapterIndex,
                pageProvider.pageController.durPageIndex,
            ) == lazyListState.firstVisibleItemIndex
        )
    }

    val readerUiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navigationLoading by viewModel.navigationLoading.collectAsStateWithLifecycle()
    val continuousScrollLoading by viewModel.continuousScrollLoading.collectAsStateWithLifecycle()
    val targetChapterIndex = pageProvider.pageController.durChapterIndex
    val hasActiveBookPagesForTarget by remember(book?.id, targetChapterIndex, mergedPages) {
        derivedStateOf {
            val activeBookId = book?.id ?: return@derivedStateOf false
            activeBookId > 0L &&
                pageProvider.pageController.book?.id == activeBookId &&
                mergedPages.isNotEmpty() &&
                mergedPages.any { it.chapterIndex == targetChapterIndex }
        }
    }
    var firstRealTextLaidOut by remember(book?.id, targetChapterIndex) { mutableStateOf(false) }

    LaunchedEffect(initialPositionResolved) {
        if (initialPositionResolved) {
            pageProvider.pageController.hasFinishedInitialPosition = true
        }
    }

    val isLoadingOverlayClear = readerUiState is com.wxn.reader.presentation.bookReader.BookReaderUiState.LOAD_SUCCESS &&
        !navigationLoading.isLoading &&
        !continuousScrollLoading &&
        !com.wxn.reader.data.source.local.PerfColorTelemetry.isReaderLoadingOverlayActive

    LaunchedEffect(
        book?.id,
        targetChapterIndex,
        hasActiveBookPagesForTarget,
        initialPositionResolved,
        firstRealTextLaidOut,
        isLoadingOverlayClear,
    ) {
        val activeBook = book ?: return@LaunchedEffect
        if (hasActiveBookPagesForTarget &&
            initialPositionResolved &&
            firstRealTextLaidOut &&
            isLoadingOverlayClear
        ) {
            // Confirm 2 full frames AFTER all three honesty gates pass so HUD & Speed Log match what user sees.
            androidx.compose.runtime.withFrameNanos { }
            androidx.compose.runtime.withFrameNanos { }
            val stillClear = viewModel.uiState.value is com.wxn.reader.presentation.bookReader.BookReaderUiState.LOAD_SUCCESS &&
                !viewModel.navigationLoading.value.isLoading &&
                !viewModel.continuousScrollLoading.value &&
                !com.wxn.reader.data.source.local.PerfColorTelemetry.isReaderLoadingOverlayActive &&
                pageProvider.pageController.book?.id == activeBook.id &&
                pageProvider.mergedPages.value.any { it.chapterIndex == targetChapterIndex }
            if (!stillClear) return@LaunchedEffect
            val chIdx = pageProvider.pageController.durChapterIndex
            com.wxn.reader.data.source.local.PerfColorTelemetry.markBookFirstVisiblePaint(
                bookId = activeBook.id,
                title = activeBook.title,
                fileType = activeBook.fileType,
                warmHit = viewModel.wasLastOpenWarmHit,
                chapterIndex = chIdx,
                chapterName = viewModel.getChapterName(chIdx),
                chaptersCount = pageProvider.pageController.chapterSize,
            )
        }
    }

    val lastSaveReadTime = remember { AtomicLong(System.currentTimeMillis()) }

    // 滚动时取消选区（独立流，无 debounce）
    LaunchedEffect(lazyListState) {
        var lastIndex = lazyListState.firstVisibleItemIndex
        var lastOffset = lazyListState.firstVisibleItemScrollOffset

        snapshotFlow {
            // Pack (index bits 32..63 | offset bits 0..31) — zero per-scroll alloc.
            (lazyListState.firstVisibleItemIndex.toLong() shl 32) or
                (lazyListState.firstVisibleItemScrollOffset.toLong() and 0xFFFFFFFFL)
        }.debounce(100)  // 避免滚动过程中频繁取消
            .collect { packed ->
                val index = (packed ushr 32).toInt()
                val offset = (packed and 0xFFFFFFFFL).toInt()
                if ((index != lastIndex || abs(offset - lastOffset) > 50)
                    && !pageProvider.isSelectionGestureActive
                ) {
                    if (pageProvider.hasSelection() || viewModel.showTextToolbar.value) {
                        viewModel.textToolbarOpen(false)
                        viewModel.cancelTextSelected()
                    }
                }

                lastIndex = index
                lastOffset = offset
            }
    }

    // 初始定位（F3 加固）：三级定位决策见 ScrollInitialPositionPolicy。
    // 定位失败（目标章尚未进入 mergedPages，典型于样式变更/模式切换后的重建窗口）不再静默放弃，
    // mergedPages 每次变化（缺章被滚动加载补进列表）都会重试；成功才置位
    LaunchedEffect(mergedPages.size) {
        if (mergedPages.isNotEmpty() && !initialPositionResolved) {
            val target = ScrollInitialPositionPolicy.resolve(
                mergedPages,
                pageProvider.pageController.durChapterIndex,
                pageProvider.pageController.durPageIndex
            )
            if (target >= 0) {
                if (lazyListState.firstVisibleItemIndex != target) {
                    lazyListState.scrollToItem(target)
                }
                initialPositionResolved = true
            }
        }
    }

    // 定位超时放弃（F3）：目标章在超时窗口内始终未进入列表（病态场景，如解析失败）时
    // 接受现状并解除写回门控——"永不写回"比"写回错误位置"更危险。
    // 列表为空时不放弃：空列表时观察者 collect 本就早返回，无写回风险，继续等待内容
    LaunchedEffect(Unit) {
        delay(INITIAL_POSITION_TIMEOUT_MS)
        if (!initialPositionResolved && mergedPages.isNotEmpty()) {
            Logger.w("ContinuousScrollContent: 初始定位超时放弃(${INITIAL_POSITION_TIMEOUT_MS}ms), chapter=${pageProvider.pageController.durChapterIndex}")
            initialPositionResolved = true
        }
    }

    // 观察外部章节跳转请求（章节列表点击、书签导航等触发）
    LaunchedEffect(pageProvider) {
        pageProvider.scrollTarget.collect { target ->
            if (target != null
                && target.globalIndex >= 0
                && target.globalIndex < pageProvider.getPageCount()
            ) {
                val skipBecauseUserPausedTts = isTtsPlaying && (!autoScrollEnabled || autoScrollPausedByUser)
                Logger.d("ContinuousScrollContent: scrollToItem → ${target.globalIndex} (skip=$skipBecauseUserPausedTts)")
                try {
                    if (!skipBecauseUserPausedTts) {
                        if (isTtsPlaying) {
                            isProgrammaticAutoScroll = true
                        }
                        val keepOffset = if (target.preserveOffset) {
                            lazyListState.firstVisibleItemScrollOffset
                        } else {
                            0
                        }
                        lazyListState.scrollToItem(target.globalIndex, keepOffset)
                        pageProvider.currentScrollGlobalIndex = target.globalIndex
                    }
                } finally {
                    isProgrammaticAutoScroll = false
                    pageProvider.clearPendingJump() //滚动完成后清除，恢复观察者正常工作
                }
            }
        }
    }

    // Pause auto-follow when user manually scrolls (never fights touch gestures; pill lets user re-lock)
    LaunchedEffect(lazyListState) {
        snapshotFlow { lazyListState.isScrollInProgress }
            .collect { inProgress ->
                if (inProgress && !isProgrammaticAutoScroll && isTtsPlaying) {
                    autoScrollPausedByUser = true
                }
            }
    }

    LaunchedEffect(isTtsPlaying, autoScrollEnabled) {
        if (!isTtsPlaying) {
            autoScrollPausedByUser = false
            offscreenDirection = 0
        } else if (autoScrollEnabled) {
            autoScrollPausedByUser = false
        }
    }

    // Track Smart Auto-Follow offscreen direction & keep spoken paragraph smoothly centered above player
    LaunchedEffect(
        ttsState.currentLocator,
        isTtsPlaying,
        autoScrollEnabled,
        autoScrollPausedByUser,
        mergedPages.size,
        playerOccludedPx,
    ) {
        if (!isTtsPlaying) {
            offscreenDirection = 0
            return@LaunchedEffect
        }
        val locator = ttsState.currentLocator ?: return@LaunchedEffect
        if (mergedPages.isEmpty()) return@LaunchedEffect

        var targetItemIndex = -1
        var targetLineTop = 0f
        for (i in mergedPages.indices) {
            val page = mergedPages[i]
            if (page.chapterIndex != locator.chapterIndex) continue
            val matchingLine = page.page.textLines.firstOrNull { line ->
                line.paragraphIndex == locator.startParagraphIndex &&
                    locator.startTextOffset >= line.charStartOffset &&
                    locator.startTextOffset < line.charEndOffset
            } ?: page.page.textLines.firstOrNull { line ->
                line.paragraphIndex == locator.startParagraphIndex
            }
            if (matchingLine != null) {
                targetItemIndex = i
                targetLineTop = matchingLine.lineTop
                break
            }
        }
        if (targetItemIndex < 0) return@LaunchedEffect

        val layoutInfo = lazyListState.layoutInfo
        val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).coerceAtLeast(1)
        val readableHeight = (viewportHeight - playerOccludedPx).coerceAtLeast((viewportHeight * 0.35f).toInt())
        val desiredViewportY = (readableHeight * 0.36f).toInt()
        val rawScrollOffset = targetLineTop.toInt() - desiredViewportY
        val (finalIndex, finalOffset) = if (rawScrollOffset >= 0) {
            targetItemIndex to rawScrollOffset
        } else if (targetItemIndex > 0) {
            val prevHeight = layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == targetItemIndex - 1 }?.size
                ?: mergedPages[targetItemIndex - 1].page.height.toInt().takeIf { it > 0 }
                ?: viewportHeight
            (targetItemIndex - 1) to (prevHeight + rawScrollOffset).coerceAtLeast(0)
        } else {
            0 to 0
        }
        lastSpokenItemIndex = finalIndex
        lastSpokenScrollOffset = finalOffset

        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetItemIndex }
        if (autoScrollPausedByUser || !autoScrollEnabled) {
            val dir = when {
                visibleItem != null -> {
                    val lineScreenY = visibleItem.offset + targetLineTop.toInt()
                    when {
                        lineScreenY < layoutInfo.viewportStartOffset -> -1
                        lineScreenY > (readableHeight - 60).coerceAtLeast(0) -> 1
                        else -> 0
                    }
                }
                layoutInfo.visibleItemsInfo.isNotEmpty() -> {
                    val firstVis = layoutInfo.visibleItemsInfo.first().index
                    if (targetItemIndex < firstVis) -1 else 1
                }
                else -> 0
            }
            offscreenDirection = dir
            return@LaunchedEffect
        }

        offscreenDirection = 0
        if (visibleItem != null) {
            val lineScreenY = visibleItem.offset + targetLineTop.toInt()
            val minComfortY = (readableHeight * 0.14f).toInt()
            val maxComfortY = (readableHeight * 0.62f).toInt()
            if (lineScreenY in minComfortY..maxComfortY) {
                return@LaunchedEffect
            }
        }

        isProgrammaticAutoScroll = true
        try {
            lazyListState.animateScrollToItem(index = finalIndex, scrollOffset = finalOffset)
        } finally {
            isProgrammaticAutoScroll = false
        }
    }

    // 统一滚动状态监听：合并章节检测、阈值预加载、兜底预加载为单一数据流
    LaunchedEffect(lazyListState) {
        snapshotFlow {
            // Pack (firstVisibleIndex: 24 | pageCount: 24 | inPageStep: 4 | canFwd | canBwd | posResolved) — zero alloc.
            val firstIdx = lazyListState.firstVisibleItemIndex.coerceIn(0, 0x00FFFFFF).toLong()
            val count = mergedPages.size.coerceIn(0, 0x00FFFFFF).toLong()
            val firstItemSize = lazyListState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index == lazyListState.firstVisibleItemIndex }?.size ?: 0
            val inPageStep = if (firstItemSize > 0) {
                ((lazyListState.firstVisibleItemScrollOffset.toFloat() / firstItemSize.toFloat()) * 16f)
                    .toInt().coerceIn(0, 15).toLong()
            } else {
                0L
            }
            val fwdBit = if (lazyListState.canScrollForward) (1L shl 52) else 0L
            val bwdBit = if (lazyListState.canScrollBackward) (1L shl 53) else 0L
            val resolvedBit = if (initialPositionResolved) (1L shl 54) else 0L
            firstIdx or (count shl 24) or (inPageStep shl 48) or fwdBit or bwdBit or resolvedBit
        }
            .debounce(80)
            .collect { packed ->
                if (mergedPages.isEmpty()) return@collect

                val firstVisibleIndex = (packed and 0x00FFFFFFL).toInt()
                val expectedPageCount = ((packed ushr 24) and 0x00FFFFFFL).toInt()
                // Stale-snapshot guard: if mergedPages grew/shrank (e.g. ch N-1 prepended) during
                // debounce, skip this stale firstVisibleIndex until LazyColumn re-anchors cleanly.
                if (expectedPageCount != mergedPages.size) return@collect
                val inPageStep = ((packed ushr 48) and 0x0FL).toInt()
                val inPageFraction = (inPageStep.toDouble() / 16.0).coerceIn(0.0, 0.99)
                val canScrollForward = (packed and (1L shl 52)) != 0L
                val canScrollBackward = (packed and (1L shl 53)) != 0L
                val positionResolved = (packed and (1L shl 54)) != 0L

                val currentPageItem = mergedPages.getOrNull(firstVisibleIndex)
                val newChapterIndex = currentPageItem?.chapterIndex ?: -1
                val newPageIndex = currentPageItem?.pageIndex ?: -1
                if (!pageProvider.hasPendingJump() && !pageProvider.isRebuilding) {
                    pageProvider.currentScrollGlobalIndex = firstVisibleIndex
                }
                Logger.d("ContinuousScrollContent: firstVisibleIndex=$firstVisibleIndex, chapter=$newChapterIndex, page=$newPageIndex")

                // F3 R2 写回门控：初始定位未完成期间，列表可见位置不代表真实阅读位置——
                // 禁止覆写 durChapterIndex/durPageIndex（既保护定位目标，又阻断错误 saveRead），
                // 仅保留预加载评估；定位置位经 positionResolved 位触发重发射后恢复正常逻辑。
                // currentScrollGlobalIndex（上方）保持门控外：它服务 pendingJump 捕获比对，无阅读位置语义
                if (!positionResolved) {
                    pageProvider.evaluatePreload(
                        firstVisibleIndex = firstVisibleIndex,
                        canScrollForward = canScrollForward,
                        canScrollBackward = canScrollBackward
                    )
                    return@collect
                }
                if (pageProvider.hasPendingJump() || pageProvider.isRebuilding) {
                    return@collect
                }

                // 信息条页码槽：滚动模式实时喂数（currentPageItem 为 null 时以 -1/0 清空）
                viewModel.updateInfoBarPageFromScroll(
                    pageIndex0Based = newPageIndex,
                    chapterPageSize = currentPageItem?.chapterPageSize ?: 0
                )

                if (newChapterIndex >= 0 && newPageIndex >= 0) {
                    val oldChapterIndex = pageProvider.pageController.durChapterIndex
                    val oldPageIndex = pageProvider.pageController.durPageIndex
                    Logger.d("ContinuousScrollContent: oldChapterIndex=$oldChapterIndex, oldPageIndex=$oldPageIndex")

                    val chapterIndexChanged = (newChapterIndex != oldChapterIndex)
                    val pageIndexChanged = (newPageIndex != oldPageIndex)

                    val isBatchLoading = pageProvider.pageController.isBatchLoading
                    if (chapterIndexChanged && !pageProvider.hasPendingJump() && !isBatchLoading) {
                        pageProvider.loadChaptersForScroll(newChapterIndex)
                    }
                    if (!pageProvider.hasPendingJump() && !isBatchLoading) {
                        pageProvider.pageController.durPageIndex = newPageIndex
                    }

                    viewModel.updateReadingProgressionFromScroll(
                        chapterIndex = newChapterIndex,
                        pageIndex = newPageIndex,
                        pageSize = currentPageItem?.chapterPageSize ?: 1,
                        inPageFraction = inPageFraction,
                        chapterTitle = currentPageItem?.chapterTitle,
                    )

                    if (chapterIndexChanged || pageIndexChanged) {
                        pageProvider.pageController.clickListener?.onPageChange()
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastSaveReadTime.get() >= 5000) {
                        pageProvider.pageController.saveRead()
                        lastSaveReadTime.set(now)
                    }
                    currentVisibleChapter = newChapterIndex
                    currentVisiblePage = newPageIndex
                }
                // 预加载评估：不论章节是否变化都执行
                pageProvider.evaluatePreload(
                    firstVisibleIndex = firstVisibleIndex,
                    canScrollForward = canScrollForward,
                    canScrollBackward = canScrollBackward
                )
            }
    }

    DisposableEffect(Unit) {
        onDispose {
            // F3 R2：初始定位未完成时不写回——可见位置不代表真实阅读位置，
            // 防止把 item 0 反推的章节/页码持久化（回归"回到第一章第一页"根因链）
            if (initialPositionResolved && currentVisibleChapter >= 0) {
                pageProvider.pageController.durChapterIndex = currentVisibleChapter
                pageProvider.pageController.durPageIndex = currentVisiblePage
                pageProvider.pageController.saveRead()
                viewModel.persistScrollProgressOnExit(currentVisibleChapter, currentVisiblePage)
            }
        }
    }

    val topSafeInset = WindowInsets.statusBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .asPaddingValues()
        .calculateTopPadding()
    val bottomSafeInset = WindowInsets.navigationBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .asPaddingValues()
        .calculateBottomPadding()

    val extraTtsBottom by animateDpAsState(
        targetValue = when {
            ttsPlayStatus == TtsPlaybackStatus.IDLE -> 0.dp
            ttsPlayerDockStage == TtsPlayerDockStage.CORNER_CIRCLE -> 76.dp
            ttsPlayerDockStage == TtsPlayerDockStage.MINI_PILL -> 96.dp
            else -> 252.dp
        },
        animationSpec = tween(220),
        label = "continuousScrollBottomPadding",
    )

    val markFirstTextLaidOut = remember(book?.id, targetChapterIndex) {
        { firstRealTextLaidOut = true }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = lazyListState,
            contentPadding = PaddingValues(top = topSafeInset, bottom = bottomSafeInset + extraTtsBottom),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (initialPositionResolved) 1f else 0f },
            userScrollEnabled = !isHandleDragging
        ) {
            itemsIndexed(
                items = mergedPages,
                key = { _, item -> (item.chapterIndex.toLong() shl 32) or (item.pageIndex.toLong() and 0xFFFFFFFFL) },
                contentType = { _, item ->
                    if (item.isChapterStart && item.chapterTitle.isNotEmpty()) "chapterStart" else "mergedPage"
                }
            ) { index, mergedPageItem ->
                TextPageCanvas(
                    textPage = mergedPageItem.page,
                    book = book,
                    pageProvider = pageProvider,
                    context = context,
                    globalPageIndex = index,
                    liveWordHighlightEnabled = liveWordHighlightEnabled,
                    activeSpokenChapter = if (isTtsPlaying || ttsState.ttsPlayerStatus == TtsPlaybackStatus.PAUSED) {
                        ttsState.currentLocator?.chapterIndex ?: -1
                    } else {
                        -1
                    },
                    activeSpokenParagraph = if (isTtsPlaying || ttsState.ttsPlayerStatus == TtsPlaybackStatus.PAUSED) {
                        ttsState.currentLocator?.startParagraphIndex ?: -1
                    } else {
                        -1
                    },
                    liveWordFrontierState = liveWordFrontierState,
                    onTextContentLaidOut = if (!firstRealTextLaidOut &&
                        hasActiveBookPagesForTarget &&
                        mergedPageItem.chapterIndex == targetChapterIndex
                    ) {
                        markFirstTextLaidOut
                    } else {
                        null
                    },
                )
            }

            if (mergedPages.isNotEmpty()) {
                val lastPage = mergedPages.lastOrNull()
                if (lastPage != null && lastPage.isChapterEnd
                    && lastPage.chapterIndex >= pageProvider.pageController.chapterSize - 1
                ) {
                    item(key = "end_of_book") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(com.wxn.reader.R.string.end_of_book),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Smart Auto-Follow recenter pill when user scrolled away during active playback
        AnimatedVisibility(
            visible = isTtsPlaying && autoScrollPausedByUser && offscreenDirection != 0 && lastSpokenItemIndex >= 0,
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
                    autoScrollPausedByUser = false
                    offscreenDirection = 0
                    val idx = lastSpokenItemIndex
                    val off = lastSpokenScrollOffset
                    if (idx >= 0) {
                        coroutineScope.launch {
                            isProgrammaticAutoScroll = true
                            try {
                                lazyListState.animateScrollToItem(index = idx, scrollOffset = off)
                            } finally {
                                isProgrammaticAutoScroll = false
                            }
                        }
                    }
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                tonalElevation = 4.dp,
                shadowElevation = 4.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = if (offscreenDirection < 0) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = if (offscreenDirection < 0) "Playing above" else "Playing below",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

private sealed interface TranslatedListItem {
    val key: String
    val chapterIndex: Int

    data class ChapterHeader(
        override val key: String,
        override val chapterIndex: Int,
        val displayTitle: String,
        val originalTitleSubtitle: String?,
        val paragraphIndex: Int, // 0 when heading deduplicates paragraph 0, else -1
        val isSpoken: Boolean,
        val isTranslated: Boolean,
        val isPrefetching: Boolean,
        val showFallbackTranslatePill: Boolean,
    ) : TranslatedListItem

    data class Paragraph(
        override val key: String,
        override val chapterIndex: Int,
        val paragraphIndex: Int,
        val primaryText: String,
        val secondaryOriginalText: String?,
        val isTranslated: Boolean,
        val isSpoken: Boolean,
    ) : TranslatedListItem
}

private data class TranslatedAnchorRestore(
    val chapterIndex: Int,
    val paragraphIndex: Int, // -1 for header
    val scrollOffset: Int,
)

private fun resolveReaderFontFamily(fontPath: String, fallbackTypeface: android.graphics.Typeface): FontFamily {
    return when (fontPath.trim().lowercase()) {
        "serif" -> FontFamily.Serif
        "sans_serif", "sans-serif" -> FontFamily.SansSerif
        "monospace" -> FontFamily.Monospace
        "" -> FontFamily.Default
        else -> runCatching { FontFamily(fallbackTypeface) }.getOrDefault(FontFamily.Default)
    }
}

/**
 * Shared Translated / Bilingual continuous chapter reader overlay for EPUB/.md/.txt.
 * Mirrors native ReaderPreferences typography/colors/AMOLED Black, removes the alien top pill bar,
 * streams a [N-1, N, N+1] sliding window with 60% dwell-debounced lookahead prefetch,
 * zero-stall English fallback, and LOCKED Option B anti-jump swap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ChapterTranslatedOverlay(
    viewModel: MainReadViewModel,
    bgColor: Color,
) {
    val translateState by viewModel.chapterTranslationState.collectAsStateWithLifecycle()
    val readerPreferences by viewModel.readerPreferences.collectAsStateWithLifecycle()
    val ttsPrefs by viewModel.ttsPrefs.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val ttsPlayStatus by viewModel.ttsPlayStatus.collectAsStateWithLifecycle()
    val ttsPanelStatus by viewModel.ttsPanelStatus.collectAsStateWithLifecycle()
    val ttsPlayerDockStage by viewModel.ttsPlayerDockStage.collectAsStateWithLifecycle()
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current

    // Native Reader colors (exact #000000 AMOLED Black & theme text color parity)
    val rawPrefBg = remember(readerPreferences.backgroundColor) {
        readerPreferences.backgroundColor.toComposeColor()
    }
    val resolvedBgColor = if (rawPrefBg == Color.Unspecified || rawPrefBg.alpha == 0f) {
        bgColor
    } else {
        rawPrefBg.copy(alpha = 1f)
    }
    val rawPrefText = remember(readerPreferences.textColor) {
        readerPreferences.textColor.toComposeColor()
    }
    val resolvedTextColor = if (rawPrefText == Color.Unspecified || rawPrefText.alpha == 0f) {
        MaterialTheme.colorScheme.onSurface
    } else {
        rawPrefText.copy(alpha = 1f)
    }

    // Native Reader fonts (honors font / fontVariant / headingFont / headingFontVariant)
    val bodyFontFamily = remember(readerPreferences.font, readerPreferences.fontVariant, ChapterProvider.typeface) {
        resolveReaderFontFamily(readerPreferences.font, ChapterProvider.typeface)
    }
    val headingFontFamily = remember(
        readerPreferences.headingFont,
        readerPreferences.headingFontVariant,
        readerPreferences.font,
        readerPreferences.fontVariant,
        ChapterProvider.titleTypeface,
    ) {
        if (readerPreferences.headingFont.isBlank()) {
            bodyFontFamily
        } else {
            resolveReaderFontFamily(readerPreferences.headingFont, ChapterProvider.titleTypeface)
        }
    }

    // Exact native Reader typography metrics (matching ChapterProvider.kt formulas)
    val bodyFontSp = (readerPreferences.fontSize.toFloat().coerceIn(0.5f, 2.2f) * 16f).sp
    val lineHeightSp = (bodyFontSp.value * readerPreferences.lineHeight.toFloat().coerceIn(1.0f, 3.0f)).sp
    val letterSpacingEm = readerPreferences.letterSpacing.toFloat().coerceIn(-0.1f, 0.5f).em
    val horizontalMarginDp = (
        configuration.screenWidthDp *
            readerPreferences.pageHorizontalMargins.coerceIn(0.2, 5.0) * 0.05
        ).dp
    val paragraphIndentUnits = readerPreferences.paragraphIndent.toFloat().coerceIn(0f, 6f)
    val bodyTextIndent = remember(bodyFontSp, paragraphIndentUnits) {
        if (paragraphIndentUnits > 0f) {
            TextIndent(firstLine = (bodyFontSp.value * paragraphIndentUnits).sp)
        } else {
            TextIndent.None
        }
    }
    val paragraphSpacingDp = with(density) {
        val factor = readerPreferences.paragraphSpacing.toFloat().coerceIn(0f, 3f)
        if (factor > 0f) {
            (lineHeightSp.toPx() * factor).toDp()
        } else {
            (bodyFontSp.toPx() * 0.55f).toDp()
        }
    }
    val bodyTextAlign = remember(readerPreferences.forceAlignOverride, readerPreferences.userTextAlign) {
        if (readerPreferences.forceAlignOverride) {
            when (readerPreferences.userTextAlign) {
                1 -> TextAlign.Start
                2 -> TextAlign.End
                3 -> TextAlign.Center
                4 -> TextAlign.Justify
                else -> TextAlign.Justify
            }
        } else {
            when (readerPreferences.userTextAlign) {
                1 -> TextAlign.Start
                2 -> TextAlign.End
                3 -> TextAlign.Center
                4 -> TextAlign.Justify
                else -> TextAlign.Start
            }
        }
    }
    val titleFontSp = (bodyFontSp.value * if (readerPreferences.keepHeadingsDistinct) 1.8f else 1.5f).sp
    val titleTopSpacingDp = readerPreferences.titleTopSpacing.toFloat().coerceAtLeast(18f).dp
    val titleBottomSpacingDp = readerPreferences.titleBottomSpacing.toFloat().coerceAtLeast(14f).dp

    // Build effective sliding window (falls back cleanly to cachedTranslation on the very first frame)
    val effectiveWindow = remember(translateState.chapterWindow, translateState.cachedTranslation) {
        if (translateState.chapterWindow.isNotEmpty()) {
            translateState.chapterWindow
        } else {
            val cached = translateState.cachedTranslation
            if (cached != null && cached.translatedParagraphs.isNotEmpty()) {
                listOf(
                    MainReadViewModel.TranslatedChapterBlock(
                        chapterIndex = cached.chapterOrPageIndex,
                        chapterTitle = viewModel.getChapterName(cached.chapterOrPageIndex)
                            .ifBlank { "Chapter ${cached.chapterOrPageIndex + 1}" },
                        targetLang = cached.targetLang,
                        originalParagraphs = cached.originalParagraphs,
                        translatedParagraphs = cached.translatedParagraphs,
                        isTranslated = true,
                        isPrefetching = false,
                        cachedTranslation = cached,
                    )
                )
            } else {
                emptyList()
            }
        }
    }
    if (effectiveWindow.isEmpty()) return

    val isPlaying = ttsPlayStatus == TtsPlaybackStatus.PLAYING || ttsState.ttsPlayerStatus == TtsPlaybackStatus.PLAYING
    val isPausedWithTts = ttsPlayStatus == TtsPlaybackStatus.PAUSED || ttsState.ttsPlayerStatus == TtsPlaybackStatus.PAUSED
    val highlightStyle = ttsPrefs?.highlightStyle ?: TtsHighlightStyle.EXPRESSIVE_TYPE
    val liveWordHighlightEnabled = ttsPrefs?.liveWordHighlightEnabled ?: true
    val liveWordFrontierState = rememberLiveSentenceProgressState(
        ttsState = ttsState,
        enabled = liveWordHighlightEnabled && (isPlaying || isPausedWithTts),
        isPlaying = isPlaying,
    )
    val activeTtsChapterIdx = ttsState.currentLocator?.chapterIndex ?: translateState.activeChapterIndex
    val activeParaIndex = ttsState.currentLocator?.startParagraphIndex ?: -1
    val isBilingual = translateState.displayMode == com.wxn.reader.util.translation.TranslationDisplayMode.BILINGUAL
    val bilingualBothAudio = isBilingual &&
        translateState.bilingualAudioMode == com.wxn.reader.util.translation.BilingualAudioMode.BOTH

    val mappedActiveParaIdx = remember(activeParaIndex, isPlaying, bilingualBothAudio) {
        if (!isPlaying || activeParaIndex < 0) -1
        else if (bilingualBothAudio) activeParaIndex / 2
        else activeParaIndex
    }

    // Flatten [N-1, N, N+1] into stable-keyed items for a single uninterrupted LazyColumn
    val flatItems = remember(
        effectiveWindow,
        isBilingual,
        isPlaying,
        activeTtsChapterIdx,
        mappedActiveParaIdx,
        translateState.pendingReadyChapterIndex,
    ) {
        buildList {
            effectiveWindow.forEach { block ->
                val primaryList = if (block.isTranslated && block.translatedParagraphs.isNotEmpty()) {
                    block.translatedParagraphs
                } else {
                    block.originalParagraphs
                }
                val firstOrig = block.originalParagraphs.firstOrNull()?.trim().orEmpty()
                val rawTitle = block.chapterTitle.trim()
                val firstMatchesTitle = rawTitle.isNotEmpty() && firstOrig.isNotEmpty() && (
                    firstOrig.equals(rawTitle, ignoreCase = true) ||
                        (firstOrig.length <= 120 && rawTitle.contains(firstOrig, ignoreCase = true)) ||
                        (firstOrig.length <= 120 && firstOrig.contains(rawTitle, ignoreCase = true))
                    )
                val headerDisplayTitle = when {
                    firstMatchesTitle && primaryList.isNotEmpty() -> primaryList[0]
                    rawTitle.isNotEmpty() -> rawTitle
                    else -> "Chapter ${block.chapterIndex + 1}"
                }
                val headerOrigSubtitle = if (isBilingual && block.isTranslated && firstMatchesTitle && firstOrig.isNotBlank()) {
                    firstOrig
                } else {
                    null
                }
                val headerParaIdx = if (firstMatchesTitle) 0 else -1
                val headerSpoken = isPlaying &&
                    block.chapterIndex == activeTtsChapterIdx &&
                    headerParaIdx >= 0 &&
                    mappedActiveParaIdx == headerParaIdx

                add(
                    TranslatedListItem.ChapterHeader(
                        key = "ch_${block.chapterIndex}_header",
                        chapterIndex = block.chapterIndex,
                        displayTitle = headerDisplayTitle,
                        originalTitleSubtitle = headerOrigSubtitle,
                        paragraphIndex = headerParaIdx,
                        isSpoken = headerSpoken,
                        isTranslated = block.isTranslated,
                        isPrefetching = block.isPrefetching,
                        showFallbackTranslatePill = !block.isTranslated &&
                            !block.isPrefetching &&
                            translateState.pendingReadyChapterIndex != block.chapterIndex &&
                            block.originalParagraphs.isNotEmpty(),
                    )
                )

                val bodyStartIdx = if (firstMatchesTitle && primaryList.isNotEmpty()) 1 else 0
                for (pIdx in bodyStartIdx until primaryList.size) {
                    val primaryText = primaryList[pIdx]
                    val origText = if (isBilingual && block.isTranslated) {
                        block.originalParagraphs.getOrNull(pIdx)?.takeIf { it.isNotBlank() }
                    } else {
                        null
                    }
                    val spoken = isPlaying &&
                        block.chapterIndex == activeTtsChapterIdx &&
                        pIdx == mappedActiveParaIdx
                    add(
                        TranslatedListItem.Paragraph(
                            key = "ch_${block.chapterIndex}_p_$pIdx",
                            chapterIndex = block.chapterIndex,
                            paragraphIndex = pIdx,
                            primaryText = primaryText,
                            secondaryOriginalText = origText,
                            isTranslated = block.isTranslated,
                            isSpoken = spoken,
                        )
                    )
                }
            }
        }
    }

    val chapterItemRanges = remember(flatItems) {
        val ranges = mutableMapOf<Int, IntRange>()
        var start = 0
        while (start < flatItems.size) {
            val ch = flatItems[start].chapterIndex
            var end = start
            while (end + 1 < flatItems.size && flatItems[end + 1].chapterIndex == ch) {
                end++
            }
            ranges[ch] = start..end
            start = end + 1
        }
        ranges
    }

    val spokenFlatItemIndex = remember(flatItems, isPlaying, activeTtsChapterIdx, mappedActiveParaIdx) {
        if (!isPlaying || mappedActiveParaIdx < 0) -1
        else flatItems.indexOfFirst { item ->
            item.chapterIndex == activeTtsChapterIdx && when (item) {
                is TranslatedListItem.Paragraph -> item.paragraphIndex == mappedActiveParaIdx
                is TranslatedListItem.ChapterHeader -> item.paragraphIndex == mappedActiveParaIdx
            }
        }
    }

    val listState = rememberLazyListState()
    var initialAnchorApplied by remember { mutableStateOf(false) }
    var autoScrollPausedByUser by remember { mutableStateOf(false) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var offscreenDirection by remember { mutableIntStateOf(0) }
    var pendingAnchorRestore by remember { mutableStateOf<TranslatedAnchorRestore?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val latestFlatItems by rememberUpdatedState(flatItems)
    val latestChapterRanges by rememberUpdatedState(chapterItemRanges)

    // Position on the active chapter's heading once when the multi-chapter window first loads
    LaunchedEffect(effectiveWindow.isNotEmpty(), translateState.activeChapterIndex) {
        if (!initialAnchorApplied && flatItems.isNotEmpty()) {
            val targetIdx = flatItems.indexOfFirst {
                it is TranslatedListItem.ChapterHeader && it.chapterIndex == translateState.activeChapterIndex
            }.coerceAtLeast(0)
            isProgrammaticScroll = true
            try {
                listState.scrollToItem(targetIdx)
            } finally {
                isProgrammaticScroll = false
            }
            initialAnchorApplied = true
        }
    }

    // Handle explicit TOC / progress slider chapter jumps
    var handledJumpSeq by remember { mutableLongStateOf(translateState.jumpToChapterSeq) }
    LaunchedEffect(translateState.jumpToChapterSeq, flatItems) {
        val targetCh = translateState.jumpToChapterIndex ?: return@LaunchedEffect
        if (translateState.jumpToChapterSeq <= handledJumpSeq) return@LaunchedEffect
        val targetIdx = flatItems.indexOfFirst {
            it is TranslatedListItem.ChapterHeader && it.chapterIndex == targetCh
        }
        if (targetIdx >= 0) {
            handledJumpSeq = translateState.jumpToChapterSeq
            isProgrammaticScroll = true
            try {
                listState.scrollToItem(targetIdx)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    // Restore exact (chapterIndex, paragraphIndex) scroll anchor after Option B 1-tap swap
    LaunchedEffect(flatItems, pendingAnchorRestore) {
        val anchor = pendingAnchorRestore ?: return@LaunchedEffect
        val matchingIdx = flatItems.indexOfFirst { item ->
            item.chapterIndex == anchor.chapterIndex && when (item) {
                is TranslatedListItem.Paragraph -> item.paragraphIndex == anchor.paragraphIndex
                is TranslatedListItem.ChapterHeader -> anchor.paragraphIndex == -1 || item.paragraphIndex == anchor.paragraphIndex
            }
        }
        val fallbackIdx = if (matchingIdx >= 0) {
            matchingIdx
        } else {
            val range = chapterItemRanges[anchor.chapterIndex]
            if (range != null) {
                (range.first + anchor.paragraphIndex.coerceAtLeast(0)).coerceIn(range.first, range.last)
            } else {
                -1
            }
        }
        if (fallbackIdx >= 0) {
            isProgrammaticScroll = true
            try {
                listState.scrollToItem(fallbackIdx, anchor.scrollOffset)
            } finally {
                isProgrammaticScroll = false
            }
        }
        pendingAnchorRestore = null
    }

    // Track active visible chapter & in-chapter scroll progress continuously
    val viewportChapterProgress by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visible = layoutInfo.visibleItemsInfo
            val items = latestFlatItems
            val ranges = latestChapterRanges
            if (visible.isEmpty() || items.isEmpty()) {
                null
            } else {
                val viewportStart = layoutInfo.viewportStartOffset
                val viewportEnd = layoutInfo.viewportEndOffset
                val focusY = viewportStart + ((viewportEnd - viewportStart) * 0.35f).toInt()
                val focusInfo = visible.firstOrNull { focusY in it.offset..(it.offset + it.size) }
                    ?: visible.first()
                val focusItem = items.getOrNull(focusInfo.index)
                if (focusItem == null) {
                    null
                } else {
                    val ch = focusItem.chapterIndex
                    val range = ranges[ch]
                    val progress = if (range != null && !range.isEmpty()) {
                        val total = (range.last - range.first + 1).coerceAtLeast(1)
                        val lastVisInCh = visible
                            .lastOrNull { items.getOrNull(it.index)?.chapterIndex == ch }
                            ?: focusInfo
                        val localPos = (lastVisInCh.index - range.first).coerceIn(0, total - 1)
                        ((localPos + 1).toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    ch to progress
                }
            }
        }
    }

    val activeVisibleChapter = viewportChapterProgress?.first ?: translateState.activeChapterIndex

    LaunchedEffect(listState) {
        snapshotFlow { viewportChapterProgress }
            .collect { pair ->
                if (pair == null || !initialAnchorApplied) return@collect
                viewModel.onTranslatedActiveChapterChanged(
                    newChapterIndex = pair.first,
                    inChapterProgress = pair.second,
                )
            }
    }

    // 60% dwell-debounced lookahead prefetch (1,500 ms dwell prevents API calls while fast-scrubbing)
    LaunchedEffect(
        activeVisibleChapter,
        translateState.targetLang,
        translateState.hindiStyle,
        translateState.displayMode,
    ) {
        snapshotFlow {
            val pair = viewportChapterProgress
            pair != null && pair.first == activeVisibleChapter && pair.second >= 0.60f
        }
            .distinctUntilChanged()
            .collectLatest { pastSixty ->
                if (pastSixty) {
                    delay(1500L)
                    viewModel.triggerTranslatedLookaheadPrefetch(activeVisibleChapter)
                }
            }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .collect { busy ->
                if (busy && !isProgrammaticScroll && isPlaying) {
                    autoScrollPausedByUser = true
                }
            }
    }

    val collapseScrollThresholdPx = with(density) { 36.dp.toPx() }
    LaunchedEffect(listState) {
        var lastIndex = listState.firstVisibleItemIndex
        var lastOffset = listState.firstVisibleItemScrollOffset
        var accumDeltaPx = 0f
        snapshotFlow {
            val inProgressBit = if (listState.isScrollInProgress) Long.MIN_VALUE else 0L
            inProgressBit or
                ((listState.firstVisibleItemIndex.toLong() and 0x7FFFFFFFL) shl 32) or
                (listState.firstVisibleItemScrollOffset.toLong() and 0xFFFFFFFFL)
        }.collect { packed ->
            val inProgress = packed < 0L
            val index = ((packed ushr 32) and 0x7FFFFFFFL).toInt()
            val offset = (packed and 0xFFFFFFFFL).toInt()
            if (!inProgress || isProgrammaticScroll) {
                lastIndex = index
                lastOffset = offset
                accumDeltaPx = 0f
                return@collect
            }
            val currentStage = viewModel.ttsPlayerDockStage.value
            val panelOpen = viewModel.ttsPanelStatus.value !=
                com.wxn.reader.presentation.bookReader.util.TtsPlayerPanelStatus.PanelClose
            if (!panelOpen || currentStage == TtsPlayerDockStage.FULL) {
                lastIndex = index
                lastOffset = offset
                accumDeltaPx = 0f
                return@collect
            }
            val stepPx = when {
                index > lastIndex -> {
                    val prevH = listState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == lastIndex }?.size
                        ?: 400
                    (prevH - lastOffset + offset).toFloat().coerceAtLeast(1f)
                }
                index < lastIndex -> {
                    val newH = listState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == index }?.size
                        ?: 400
                    -(newH - offset + lastOffset).toFloat().coerceAtLeast(1f)
                }
                else -> (offset - lastOffset).toFloat()
            }
            lastIndex = index
            lastOffset = offset
            if ((stepPx > 0f && accumDeltaPx < 0f) || (stepPx < 0f && accumDeltaPx > 0f)) {
                accumDeltaPx = stepPx
            } else {
                accumDeltaPx += stepPx
            }
            if (accumDeltaPx >= collapseScrollThresholdPx && currentStage == TtsPlayerDockStage.MINI_PILL) {
                accumDeltaPx = 0f
                viewModel.setTtsPlayerDockStage(TtsPlayerDockStage.CORNER_CIRCLE, persistMinimized = false)
            } else if (accumDeltaPx <= -collapseScrollThresholdPx && currentStage == TtsPlayerDockStage.CORNER_CIRCLE) {
                accumDeltaPx = 0f
                viewModel.setTtsPlayerDockStage(TtsPlayerDockStage.MINI_PILL, persistMinimized = false)
            }
        }
    }

    val playerOccludedPx = with(density) {
        when {
            ttsPanelStatus != com.wxn.reader.presentation.bookReader.util.TtsPlayerPanelStatus.PanelClose &&
                ttsPlayerDockStage == TtsPlayerDockStage.FULL -> 350.dp.roundToPx()
            ttsPanelStatus != com.wxn.reader.presentation.bookReader.util.TtsPlayerPanelStatus.PanelClose &&
                ttsPlayerDockStage == TtsPlayerDockStage.MINI_PILL -> 88.dp.roundToPx()
            ttsPanelStatus != com.wxn.reader.presentation.bookReader.util.TtsPlayerPanelStatus.PanelClose &&
                ttsPlayerDockStage == TtsPlayerDockStage.CORNER_CIRCLE -> 64.dp.roundToPx()
            else -> 0
        }
    }

    LaunchedEffect(spokenFlatItemIndex, isPlaying, autoScrollPausedByUser, playerOccludedPx) {
        if (!isPlaying) {
            autoScrollPausedByUser = false
            offscreenDirection = 0
            return@LaunchedEffect
        }
        if (spokenFlatItemIndex < 0) return@LaunchedEffect
        val layoutInfo = listState.layoutInfo
        val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).coerceAtLeast(1)
        val readableHeight = (viewportHeight - playerOccludedPx).coerceAtLeast((viewportHeight * 0.35f).toInt())
        val desiredViewportY = (readableHeight * 0.36f).toInt()
        val vis = layoutInfo.visibleItemsInfo
        val visibleItem = vis.firstOrNull { it.index == spokenFlatItemIndex }
        if (autoScrollPausedByUser) {
            offscreenDirection = when {
                visibleItem != null -> when {
                    visibleItem.offset < layoutInfo.viewportStartOffset -> -1
                    visibleItem.offset > (readableHeight - 60).coerceAtLeast(0) -> 1
                    else -> 0
                }
                vis.isNotEmpty() && spokenFlatItemIndex < vis.first().index -> -1
                vis.isNotEmpty() -> 1
                else -> 0
            }
            return@LaunchedEffect
        }
        offscreenDirection = 0
        if (visibleItem != null) {
            val minComfortY = (readableHeight * 0.14f).toInt()
            val maxComfortY = (readableHeight * 0.62f).toInt()
            if (visibleItem.offset in minComfortY..maxComfortY) {
                return@LaunchedEffect
            }
        }
        isProgrammaticScroll = true
        try {
            listState.animateScrollToItem(index = spokenFlatItemIndex, scrollOffset = -desiredViewportY)
        } finally {
            isProgrammaticScroll = false
        }
    }

    val topSafeInset = WindowInsets.statusBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .asPaddingValues()
        .calculateTopPadding()
    val bottomSafeInset = WindowInsets.navigationBarsIgnoringVisibility
        .union(WindowInsets.displayCutout)
        .asPaddingValues()
        .calculateBottomPadding()
    val bottomClearance by animateDpAsState(
        targetValue = bottomSafeInset + when {
            ttsPlayStatus == TtsPlaybackStatus.IDLE -> 24.dp
            ttsPlayerDockStage == TtsPlayerDockStage.CORNER_CIRCLE -> 76.dp
            ttsPlayerDockStage == TtsPlayerDockStage.MINI_PILL -> 96.dp
            else -> 252.dp
        },
        animationSpec = tween(220),
        label = "translateBottomPad",
    )

    val pendingChapterIdx = translateState.pendingReadyChapterIndex
    val showOptionBReadyPill = pendingChapterIdx != null &&
        pendingChapterIdx == activeVisibleChapter &&
        !translateState.pendingReadyLangName.isNullOrBlank()

    Surface(
        color = resolvedBgColor,
        contentColor = resolvedTextColor,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var moved = false
                    var consumedByChild = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed) consumedByChild = true
                        if ((change.position - down.position).getDistance() > 24f) moved = true
                        if (change.changedToUpIgnoreConsumed()) {
                            if (!moved && !consumedByChild) {
                                if (viewModel.showMenu.value) viewModel.hideMenu() else viewModel.showMenu()
                            }
                            break
                        }
                    }
                }
            },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Uninterrupted full-bleed continuous reading canvas (alien top pill bar removed)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .displayCutoutPadding(),
                contentPadding = PaddingValues(
                    start = horizontalMarginDp,
                    end = horizontalMarginDp,
                    top = topSafeInset + 12.dp,
                    bottom = bottomClearance,
                ),
            ) {
                itemsIndexed(
                    items = flatItems,
                    key = { _, item -> item.key },
                    contentType = { _, item ->
                        when (item) {
                            is TranslatedListItem.ChapterHeader -> "chapterHeader"
                            is TranslatedListItem.Paragraph -> "paragraph"
                        }
                    },
                ) { _, item ->
                    when (item) {
                        is TranslatedListItem.ChapterHeader -> {
                            val dimAlpha = if (isPlaying && highlightStyle == TtsHighlightStyle.FOCUS_DIMMING && !item.isSpoken) {
                                0.42f
                            } else 1f
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = titleTopSpacingDp, bottom = titleBottomSpacingDp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (item.originalTitleSubtitle != null) {
                                    Text(
                                        text = item.originalTitleSubtitle,
                                        fontFamily = headingFontFamily,
                                        fontSize = (bodyFontSp.value * 0.95f).sp,
                                        lineHeight = (bodyFontSp.value * 1.25f).sp,
                                        letterSpacing = letterSpacingEm,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        color = resolvedTextColor.copy(alpha = 0.62f * dimAlpha),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                Text(
                                    text = item.displayTitle,
                                    fontFamily = headingFontFamily,
                                    fontSize = titleFontSp,
                                    lineHeight = (titleFontSp.value * 1.25f).sp,
                                    letterSpacing = letterSpacingEm,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    color = if (item.isSpoken && highlightStyle == TtsHighlightStyle.EXPRESSIVE_TYPE) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        resolvedTextColor.copy(alpha = dimAlpha)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                if (item.isPrefetching) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            ExpressiveLoadingIndicator(
                                                modifier = Modifier.size(16.dp),
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                strokeWidth = 2.dp,
                                            )
                                            Text(
                                                text = "Translating…",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                } else if (item.showFallbackTranslatePill) {
                                    Surface(
                                        onClick = { viewModel.translateChapterFromOverlay(item.chapterIndex) },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Translate,
                                                contentDescription = null,
                                                modifier = Modifier.size(13.dp),
                                            )
                                            Text(
                                                text = "Original · Translate",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        is TranslatedListItem.Paragraph -> {
                            val isSpoken = item.isSpoken
                            val dimAlpha = if (isPlaying && highlightStyle == TtsHighlightStyle.FOCUS_DIMMING && !isSpoken) {
                                0.42f
                            } else 1f
                            val containerColor = when {
                                isSpoken && highlightStyle == TtsHighlightStyle.SOFT_TONAL_PILL ->
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                isSpoken && highlightStyle == TtsHighlightStyle.LEFT_ACCENT_BAR ->
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                else -> Color.Transparent
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = containerColor,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = paragraphSpacingDp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min)
                                        .padding(
                                            horizontal = if (isSpoken && highlightStyle != TtsHighlightStyle.EXPRESSIVE_TYPE) 8.dp else 0.dp,
                                            vertical = if (isSpoken && highlightStyle != TtsHighlightStyle.EXPRESSIVE_TYPE) 3.dp else 0.dp,
                                        ),
                                ) {
                                    if (isSpoken && highlightStyle == TtsHighlightStyle.LEFT_ACCENT_BAR) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.5.dp)
                                                .fillMaxHeight()
                                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        if (item.secondaryOriginalText != null) {
                                            Text(
                                                text = item.secondaryOriginalText,
                                                fontFamily = bodyFontFamily,
                                                fontSize = (bodyFontSp.value * 0.90f).sp,
                                                lineHeight = (lineHeightSp.value * 0.90f).sp,
                                                letterSpacing = letterSpacingEm,
                                                textAlign = bodyTextAlign,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    textIndent = bodyTextIndent,
                                                ),
                                                color = resolvedTextColor.copy(alpha = 0.64f * dimAlpha),
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                        if (isSpoken && liveWordHighlightEnabled) {
                                            LiveWordSweepTranslatedText(
                                                text = item.primaryText,
                                                frontierState = liveWordFrontierState,
                                                highlightStyle = highlightStyle,
                                                resolvedTextColor = resolvedTextColor,
                                                accentColor = MaterialTheme.colorScheme.primary,
                                                fontFamily = bodyFontFamily,
                                                fontSize = bodyFontSp,
                                                lineHeight = lineHeightSp,
                                                letterSpacing = letterSpacingEm,
                                                textAlign = bodyTextAlign,
                                                textIndent = bodyTextIndent,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        } else {
                                            Text(
                                                text = item.primaryText,
                                                fontFamily = bodyFontFamily,
                                                fontSize = bodyFontSp,
                                                lineHeight = lineHeightSp,
                                                letterSpacing = letterSpacingEm,
                                                textAlign = bodyTextAlign,
                                                fontWeight = if (isSpoken && highlightStyle == TtsHighlightStyle.EXPRESSIVE_TYPE) {
                                                    FontWeight.SemiBold
                                                } else {
                                                    FontWeight.Normal
                                                },
                                                style = MaterialTheme.typography.bodyLarge.copy(
                                                    textIndent = bodyTextIndent,
                                                ),
                                                color = if (isSpoken && highlightStyle == TtsHighlightStyle.EXPRESSIVE_TYPE) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    resolvedTextColor.copy(alpha = dimAlpha)
                                                },
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val showRecenterPill = isPlaying && autoScrollPausedByUser && offscreenDirection != 0 && spokenFlatItemIndex >= 0
            // LOCKED Option B: Quiet floating 1-tap tonal pill when N+1 translation arrives while reading N+1 in English
            androidx.compose.animation.AnimatedVisibility(
                visible = showOptionBReadyPill,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(160)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .displayCutoutPadding()
                    .padding(bottom = bottomClearance + if (showRecenterPill) 56.dp else 12.dp),
            ) {
                val targetCh = pendingChapterIdx
                val langLabel = translateState.pendingReadyLangName.orEmpty()
                Surface(
                    onClick = {
                        if (targetCh != null) {
                            val anchorInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                                flatItems.getOrNull(info.index)?.chapterIndex == targetCh
                            } ?: listState.layoutInfo.visibleItemsInfo.firstOrNull()
                            val anchorItem = anchorInfo?.let { flatItems.getOrNull(it.index) }
                            if (anchorInfo != null && anchorItem != null) {
                                val anchorPara = when (anchorItem) {
                                    is TranslatedListItem.Paragraph -> anchorItem.paragraphIndex
                                    is TranslatedListItem.ChapterHeader -> anchorItem.paragraphIndex
                                }
                                val savedOffset = if (anchorInfo.index == listState.firstVisibleItemIndex) {
                                    listState.firstVisibleItemScrollOffset
                                } else {
                                    (-anchorInfo.offset).coerceAtLeast(0)
                                }
                                pendingAnchorRestore = TranslatedAnchorRestore(
                                    chapterIndex = anchorItem.chapterIndex,
                                    paragraphIndex = anchorPara,
                                    scrollOffset = savedOffset,
                                )
                            }
                            viewModel.applyPendingTranslatedChapter(targetCh)
                        }
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    tonalElevation = 4.dp,
                    shadowElevation = 4.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "$langLabel ready · Switch",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Smart Auto-Follow recenter pill when user scrolled away during active playback
            androidx.compose.animation.AnimatedVisibility(
                visible = isPlaying && autoScrollPausedByUser && offscreenDirection != 0 && spokenFlatItemIndex >= 0,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .displayCutoutPadding()
                    .padding(end = 16.dp, bottom = bottomClearance + 10.dp),
            ) {
                Surface(
                    onClick = {
                        autoScrollPausedByUser = false
                        offscreenDirection = 0
                        coroutineScope.launch {
                            isProgrammaticScroll = true
                            try {
                                val layoutInfo = listState.layoutInfo
                                val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).coerceAtLeast(1)
                                val readableHeight = (viewportHeight - playerOccludedPx).coerceAtLeast((viewportHeight * 0.35f).toInt())
                                val desiredViewportY = (readableHeight * 0.36f).toInt()
                                listState.animateScrollToItem(index = spokenFlatItemIndex, scrollOffset = -desiredViewportY)
                            } finally {
                                isProgrammaticScroll = false
                            }
                        }
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    tonalElevation = 4.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (offscreenDirection < 0) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (offscreenDirection < 0) "Playing above" else "Playing below",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

private fun checkTagInLineRect(
    tag: TextTag,
    line: TextLine,
    clickX: Float,
    localY: Float,
    padding: Float
): Boolean {
    Logger.i("ContinuousScrollReaderView::checkTagInLineRect:tag=$tag,line=$line, clickX=$clickX, localY=$localY,padding=$padding")
    var startIdx = -1
    var endIdx = -1

    if (tag.start >= line.charStartOffset && tag.start <= line.charEndOffset) {
        // 文本口径 → 数组口径（图片占数组位不占文本位，M2-③）
        startIdx = line.arrayIndexAt(tag.start - line.charStartOffset)
    } else if (tag.start < line.charStartOffset) {
        startIdx = 0
    }
    Logger.d("ContinuousScrollReaderView::checkTagInLineRect:startIdx=$startIdx")

    if (tag.end >= line.charStartOffset && tag.end <= line.charEndOffset) {
        endIdx = line.arrayIndexAt(tag.end - line.charStartOffset)
    } else if (tag.end > line.charEndOffset) {
        endIdx = line.textChars.size - 1
    }
    Logger.d("ContinuousScrollReaderView::checkTagInLineRect:endIdx=$endIdx")

    if (startIdx !in 0 until line.textChars.size) return false
    if (endIdx !in 1 .. line.textChars.size) return false

    // RTL 行 textChars 为逻辑序（视觉右→左），命中区间矩形必须取 min/max（对齐 PageView visualSpan 口径）
    val from = startIdx
    val to = minOf(endIdx, line.textChars.size - 1)   // 对应原 endChar = lastOrNull() 分支
    val (spanLeft, spanRight) = line.textChars.visualSpan { it in from..to } ?: return false

    val lineRect = RectF(
        spanLeft - padding,
        line.lineTop - padding,
        spanRight + padding,
        line.lineBottom + padding
    )

    Logger.d("ContinuousScrollReaderView::lineRect=$lineRect, clickX=$clickX,clickY=$localY")
    return lineRect.contains(clickX, localY)
}

/**
 * 高亮注释范围并返回屏幕矩形。
 *
 * 约束：当匹配的注释 tag 分布在多个非连续段落时，Locator 会覆盖中间段落，
 * 导致过度高亮。实际调用场景中注释几乎总在同一段落，此行为可接受。
 */
private fun highlightAnnotationAndGetRect(
    pageProvider: ContinuousPageProvider,
    mergedPages: List<ContinuousPageProvider.MergedPageItem>,
    globalIndex: Int,
    tagUuids: List<String>,
    tagNames: List<String>,
    itemOffset: Int,
    padding: Float
): RectF? {
    Logger.i("ContinuousScrollReaderView::highlightAnnotationAndGetRect:globalIndex=$globalIndex")
    val pageItem = mergedPages.getOrNull(globalIndex) ?: return null
    val textPage = pageItem.page
    val chapterIndex = textPage.chapterIndex
    val pageFactory = pageProvider.pageController.pageFactory ?: return null

    pageProvider.cancelTextSelected()

    var startChar: TextChar? = null
    var startLine: TextLine? = null
    var startCharIdx = -1
    var startLineIdx = -1
    var endChar: TextChar? = null
    var endLine: TextLine? = null
    var endCharIdx = -1
    var endLineIdx = -1

    for ((lIdx, line) in textPage.textLines.withIndex()) {
        if (line.isImage || line.isLine) continue
        val (tags, _) = pageFactory.getPagesAnnotation(
            chapterIndex,
            line.paragraphIndex,
            line.charStartOffset,
            line.charEndOffset
        )

        val matchingTags = tags.filter {
            tagUuids.contains(it.uuid) && tagNames.contains(it.name)
        }
        if (matchingTags.isEmpty()) continue

        for ((idx, ch) in line.textChars.withIndex()) {
            val charOffset = line.charStartOffset + line.textIndexAt(idx)
            val inRange = matchingTags.any { tag ->
                charOffset >= tag.start && charOffset < tag.end
            }
            if (inRange && !ch.isImage && ch.charData.isNotEmpty()) {
                if (startChar == null) {
                    startChar = ch
                    startLine = line
                    startCharIdx = idx
                    startLineIdx = lIdx
                }
                endChar = ch
                endLine = line
                endCharIdx = idx
                endLineIdx = lIdx
            }
        }
    }

    if (startChar == null || endChar == null || startLine == null || endLine == null) return null

    pageProvider.updateSelectionState(
        chapterIndex = chapterIndex,
        start = ContinuousPageProvider.SelectionEndpoint(
            startChar!!, startLine!!, itemOffset, startCharIdx, globalIndex, startLineIdx
        ),
        end = ContinuousPageProvider.SelectionEndpoint(
            endChar!!, endLine!!, itemOffset, endCharIdx, globalIndex, endLineIdx
        ),
        pageController = pageProvider.pageController
    )

    // RTL 行首尾端点视觉左右颠倒，返回矩形统一 min/max（现势消费面均中点锚定，零行为变化；防未来 .left/.width 消费踩雷）
    return RectF(
        minOf(startChar!!.start, endChar!!.end) - padding,
        itemOffset + startLine!!.lineTop,
        maxOf(startChar!!.start, endChar!!.end) + padding,
        itemOffset + endLine!!.lineBottom
    )
}

private data class TappedLineHit(
    val pageItem: ContinuousPageProvider.MergedPageItem,
    val globalIndex: Int,
    val itemOffset: Int,
    val line: TextLine,
)

private fun findTappedLineHit(
    offset: Offset,
    lazyListState: LazyListState,
    mergedPages: List<ContinuousPageProvider.MergedPageItem>,
    padding: Float = 10f,
): TappedLineHit? {
    val clickX = offset.x
    val clickY = offset.y
    var pageItem: ContinuousPageProvider.MergedPageItem? = null
    var globalIndex = -1
    var itemOffset = 0

    for (itemInfo in lazyListState.layoutInfo.visibleItemsInfo) {
        val itemTop = itemInfo.offset
        val itemBottom = itemTop + itemInfo.size
        if (clickY >= itemTop && clickY < itemBottom) {
            pageItem = mergedPages.getOrNull(itemInfo.index)
            globalIndex = itemInfo.index
            itemOffset = itemTop
            break
        }
    }
    val foundPage = pageItem ?: return null
    val localY = clickY - itemOffset
    var clickLine: TextLine? = null
    for (line in foundPage.page.textLines) {
        if (line.isLine) continue
        if (localY >= line.lineTop && localY <= line.lineBottom) {
            val span = line.textChars.visualSpan()
            if (span != null && clickX >= span.first - padding && clickX <= span.second + padding) {
                clickLine = line
                break
            }
            if (clickLine == null) clickLine = line
        }
    }
    val foundLine = clickLine ?: return null
    return TappedLineHit(
        pageItem = foundPage,
        globalIndex = globalIndex,
        itemOffset = itemOffset,
        line = foundLine,
    )
}

private fun handleAnnotationTap(
    offset: Offset,
    viewModel: MainReadViewModel,
    pageProvider: ContinuousPageProvider,
    lazyListState: LazyListState,
    mergedPages: List<ContinuousPageProvider.MergedPageItem>
): Boolean {
    Logger.i("ContinuousScrollReaderView::handleAnnotationTap:offset=$offset")
    val clickX = offset.x
    val clickY = offset.y
    val padding = 10f
    val res = RenderResources

    var pageItem: ContinuousPageProvider.MergedPageItem? = null
    var globalIndex = -1
    var itemOffset = 0

    for (itemInfo in lazyListState.layoutInfo.visibleItemsInfo) {
        val itemTop = itemInfo.offset
        val itemBottom = itemTop + itemInfo.size
        if (clickY >= itemTop && clickY < itemBottom) {
            pageItem = mergedPages.getOrNull(itemInfo.index)
            globalIndex = itemInfo.index
            itemOffset = itemTop
            break
        }
    }
    if (pageItem == null) {
        Logger.d("handleAnnotationTap::pageItem is null")
        return false
    }

    val textPage = pageItem.page
    val chapterIndex = textPage.chapterIndex
    val localY = clickY - itemOffset
    val pageFactory = pageProvider.pageController.pageFactory
    Logger.d("handleAnnotationTap::chapterIndex=$chapterIndex,localY=$localY,itemOffset=$itemOffset")

    if (clickX <= 3 * res.dp12 && pageFactory != null) {
        Logger.d("handleAnnotationTap::clickX <= 3 * res.dp12")
        for (line in textPage.textLines) {
            if (line.isImage || line.isLine) continue
            val dy = abs(localY - line.lineTop)
            if (dy > res.dp12 * 1.5f) continue

            val (tags, _) = pageFactory.getPagesAnnotation(
                chapterIndex,
                line.paragraphIndex,
                line.charStartOffset,
                line.charEndOffset
            )
            val noteTag = tags.firstOrNull {
                it.name == "note" && it.params.isNotEmpty() && it.params.contains("color")
            }
            if (noteTag != null) {
                Logger.d("handleAnnotationTap::noteTag not null, uuid=${noteTag}, then invoke onCheckedNote")
                val rect = highlightAnnotationAndGetRect(
                    pageProvider, mergedPages, globalIndex,
                    listOf(noteTag.uuid), listOf("note"), itemOffset, padding
                )
                viewModel.onCheckedNote(noteTag.uuid, rect ?: RectF())
                return true
            }
        }
    }

    val line = findTappedLineHit(offset, lazyListState, mergedPages, padding)?.line ?: run {
        Logger.d("handleAnnotationTap::clickLine is null")
        return false
    }
    Logger.d("handleAnnotationTap::line[$line]")

    val (tags, _) = pageFactory?.getPagesAnnotation(
        chapterIndex,
        line.paragraphIndex,
        line.charStartOffset,
        line.charEndOffset
    ) ?: (emptyList<TextTag>() to null)

    val filterTags = tags.filter { item ->
        (item.name == "a" && item.params.isNotEmpty() && item.params.contains("href")) ||
        ((item.name == "underline" || item.name == "highlight") &&
         item.params.isNotEmpty() && item.params.contains("color")) ||
        (item.name == "note" && item.params.isNotEmpty() && item.params.contains("color"))
    }
    if (filterTags.isEmpty()) {
        Logger.d("handleAnnotationTap::filterTags is empty")
        return false
    }
    Logger.d("handleAnnotationTap::filterTags[$filterTags]")

    val noteTag = filterTags.firstOrNull { it.name == "note" }
    if (noteTag != null) {
        Logger.d("handleAnnotationTap::noteLine not null,${noteTag}, then invoke onCheckedNote")
        val rect = highlightAnnotationAndGetRect(
            pageProvider, mergedPages, globalIndex,
            listOf(noteTag.uuid), listOf("note"), itemOffset, padding
        )
        viewModel.onCheckedNote(noteTag.uuid, rect ?: RectF())
        return true
    }

    val annoIds = arrayListOf<String>()
    for (itemTag in filterTags) {
        if (itemTag.name == "note") continue

        if (checkTagInLineRect(itemTag, line, clickX, localY, padding)) {
            if (itemTag.name == "a") {
                Logger.d("handleAnnotationTap::link hit, href=${itemTag.params}")
                viewModel.pageController.clickLink(itemTag, clickX, clickY)
                return true
            } else if (itemTag.name == "underline" || itemTag.name == "highlight") {
                annoIds.add(itemTag.uuid)
            }
        }
    }

    if (annoIds.isNotEmpty()) {
        Logger.d("handleAnnotationTap::annotation hit, ids=$annoIds")
        val rect = highlightAnnotationAndGetRect(
            pageProvider, mergedPages, globalIndex,
            annoIds, listOf("highlight", "underline"), itemOffset, padding
        )
        if (rect != null) {
            viewModel.onContinuousScrollCheckedAnnotation(annoIds, rect)
        }
        return true
    }

    return false
}

private object TtsDoubleTapTracker {
    private const val DOUBLE_TAP_TIMEOUT_MS = 320L
    var lastTapTimeMs: Long = 0L
    var lastChapterIndex: Int = -1
    var lastParagraphIndex: Int = -1

    fun registerAndCheckDoubleTap(chapterIndex: Int, paragraphIndex: Int): Boolean {
        val now = System.currentTimeMillis()
        val isDoubleTap = (now - lastTapTimeMs) <= DOUBLE_TAP_TIMEOUT_MS &&
            lastChapterIndex == chapterIndex &&
            lastParagraphIndex == paragraphIndex
        if (isDoubleTap) {
            lastTapTimeMs = 0L
            lastChapterIndex = -1
            lastParagraphIndex = -1
            return true
        }
        lastTapTimeMs = now
        lastChapterIndex = chapterIndex
        lastParagraphIndex = paragraphIndex
        return false
    }
}

/****
 * 页面上的点击操作，已经排除了 长按，以及文本选择模式
 */
private fun handleTap(
    scope: PointerInputScope,
    offset: Offset,
    viewModel: MainReadViewModel,
    readerPreferences: ReaderPreferences,
    lazyListState: LazyListState,
    pageProvider: ContinuousPageProvider,
    mergedPages: List<ContinuousPageProvider.MergedPageItem>
) {
    if (handleAnnotationTap(offset, viewModel, pageProvider, lazyListState, mergedPages)) {
        return
    }

    // 自动阅读运行中：单击接管全部区域，统一呼出常规菜单（方案 §7.5）
    if (viewModel.isAutoReadActive) {
        viewModel.pageController.clickCenter()
        return
    }

    // Double-tap paragraph to jump during active TTS playback; single-tap cleanly opens/closes Reader menus
    if (pageProvider.pageController.getSpeakBookStatus().speakingStatus != TtsPlaybackStatus.IDLE) {
        val hit = findTappedLineHit(offset, lazyListState, mergedPages)
        if (hit != null && !hit.line.isImage && !hit.line.isLine) {
            if (TtsDoubleTapTracker.registerAndCheckDoubleTap(hit.pageItem.page.chapterIndex, hit.line.paragraphIndex)) {
                if (viewModel.onReaderParagraphTappedForTts(hit.pageItem.page.chapterIndex, hit.line.paragraphIndex, hit.line.charStartOffset)) {
                    return
                }
            }
        }
    }

    val clickAreaMode = readerPreferences.clickAreaMode
    val size = scope.size
    val width = size.width
    val height = size.height
    val centerRectF = RectF(width * 0.33f, height * 0.33f, width * 0.66f, height * 0.66f)
    val topRectF = RectF(0f, 0f, width.toFloat(), height * 0.4f)
    val clickX = offset.x
    val clickY = offset.y

    val isClickMenuArea = when (clickAreaMode) {
        0 -> centerRectF.contains(clickX, clickY)
        1 -> topRectF.contains(clickX, clickY)
        else -> centerRectF.contains(clickX, clickY)
    }
    if (isClickMenuArea) {
        viewModel.pageController.clickCenter()
    }
}

private val EMPTY_INLINE_PROPS = InlineCssProps()

private fun isHeadingOrLinkTag(name: String): Boolean =
    name == "h1" || name == "h2" || name == "h3" || name == "h4" || name == "a"

private fun isHeadingOnlyTag(name: String): Boolean =
    name == "h1" || name == "h2" || name == "h3" || name == "h4"

private fun isPriorityHeadingTag(name: String): Boolean =
    name == "h1" || name == "h2" || name == "h3"

private fun isBoldTag(name: String): Boolean =
    name == "strong" || name == "b" || name == "big"

@Composable
private fun rememberLiveSentenceProgressState(
    ttsState: TtsState,
    enabled: Boolean,
    isPlaying: Boolean,
): State<Float> {
    val activeIdx = ttsState.currentSentenceIndex
    val timingIdx = ttsState.activeSentenceIndex
    val anchorPosMs = ttsState.activeSentencePositionMs
    val anchorDurMs = ttsState.activeSentenceDurationMs
    val anchorRate = ttsState.activeSentencePlaybackRate
    val anchorElapsedMs = ttsState.activeSentenceSyncedAtElapsedMs
    val sentenceLen = ttsState.speakingSentences.getOrNull(activeIdx)?.sentence?.length?.coerceAtLeast(1) ?: 40
    val fallbackSpeed = ttsState.speed

    val progressState = remember { mutableFloatStateOf(1f) }
    LaunchedEffect(
        enabled,
        isPlaying,
        activeIdx,
        timingIdx,
        anchorPosMs,
        anchorDurMs,
        anchorRate,
        anchorElapsedMs,
        sentenceLen,
        fallbackSpeed,
    ) {
        if (!enabled) {
            progressState.floatValue = 1f
            return@LaunchedEffect
        }
        val effectiveDurMs = if (timingIdx == activeIdx && anchorDurMs > 0L) {
            anchorDurMs
        } else {
            (sentenceLen * 66.7).toLong().coerceAtLeast(450L)
        }
        val basePosMs = if (timingIdx == activeIdx) anchorPosMs.coerceIn(0L, effectiveDurMs) else 0L
        val baseElapsedMs = if (timingIdx == activeIdx && anchorElapsedMs > 0L) {
            anchorElapsedMs
        } else {
            SystemClock.elapsedRealtime()
        }
        val rate = if (timingIdx == activeIdx && anchorRate > 0f) anchorRate else fallbackSpeed.coerceIn(0.25f, 3.0f)

        if (!isPlaying) {
            progressState.floatValue = (basePosMs.toFloat() / effectiveDurMs.toFloat()).coerceIn(0f, 1f)
            return@LaunchedEffect
        }

        while (true) {
            val nowElapsed = SystemClock.elapsedRealtime()
            val deltaMs = ((nowElapsed - baseElapsedMs).coerceAtLeast(0L) * rate).toLong()
            val currentPosMs = (basePosMs + deltaMs).coerceIn(0L, effectiveDurMs)
            val nextProgress = (currentPosMs.toFloat() / effectiveDurMs.toFloat()).coerceIn(0f, 1f)
            if (nextProgress >= 1f || abs(nextProgress - progressState.floatValue) >= 0.008f) {
                progressState.floatValue = nextProgress
            }
            if (nextProgress >= 1f) break
            delay(80L)
        }
    }
    return progressState
}

@Composable
private fun LiveWordSweepTranslatedText(
    text: String,
    frontierState: State<Float>,
    highlightStyle: TtsHighlightStyle,
    resolvedTextColor: Color,
    accentColor: Color,
    fontFamily: FontFamily,
    fontSize: androidx.compose.ui.unit.TextUnit,
    lineHeight: androidx.compose.ui.unit.TextUnit,
    letterSpacing: androidx.compose.ui.unit.TextUnit,
    textAlign: TextAlign,
    textIndent: TextIndent,
    modifier: Modifier = Modifier,
) {
    val frontier = frontierState.value.coerceIn(0f, 1f)
    val splitOffset = (text.length * frontier).toInt().coerceIn(0, text.length)
    val activeWeight = if (highlightStyle == TtsHighlightStyle.EXPRESSIVE_TYPE) {
        FontWeight.SemiBold
    } else {
        FontWeight.Normal
    }
    val spokenColor = when (highlightStyle) {
        TtsHighlightStyle.EXPRESSIVE_TYPE -> accentColor
        TtsHighlightStyle.FOCUS_DIMMING,
        TtsHighlightStyle.SOFT_TONAL_PILL,
        TtsHighlightStyle.LEFT_ACCENT_BAR -> resolvedTextColor
    }
    val unreadColor = when (highlightStyle) {
        TtsHighlightStyle.EXPRESSIVE_TYPE -> resolvedTextColor.copy(alpha = 0.50f)
        TtsHighlightStyle.FOCUS_DIMMING -> resolvedTextColor.copy(alpha = 0.50f)
        TtsHighlightStyle.SOFT_TONAL_PILL -> resolvedTextColor.copy(alpha = 0.52f)
        TtsHighlightStyle.LEFT_ACCENT_BAR -> resolvedTextColor.copy(alpha = 0.52f)
    }
    val annotated = remember(text, splitOffset, spokenColor, unreadColor) {
        buildAnnotatedString {
            if (splitOffset > 0) {
                withStyle(SpanStyle(color = spokenColor)) {
                    append(text.substring(0, splitOffset))
                }
            }
            if (splitOffset < text.length) {
                withStyle(SpanStyle(color = unreadColor)) {
                    append(text.substring(splitOffset))
                }
            }
        }
    }
    Text(
        text = annotated,
        fontFamily = fontFamily,
        fontSize = fontSize,
        lineHeight = lineHeight,
        letterSpacing = letterSpacing,
        textAlign = textAlign,
        fontWeight = activeWeight,
        style = MaterialTheme.typography.bodyLarge.copy(textIndent = textIndent),
        modifier = modifier,
    )
}

@Composable
fun TextPageCanvas(
    textPage: TextPage,
    book: Book?,
    pageProvider: ContinuousPageProvider,
    context: Context,
    globalPageIndex: Int,
    liveWordHighlightEnabled: Boolean = true,
    activeSpokenChapter: Int = -1,
    activeSpokenParagraph: Int = -1,
    liveWordFrontierState: State<Float>? = null,
    onTextContentLaidOut: (() -> Unit)? = null,
) {
    val density = LocalDensity.current
    val pageHeight = remember(textPage.height) {
        with(density) { maxOf(textPage.height, 1f).toDp() }
    }
    val containsSpokenSentence = remember(textPage, activeSpokenChapter, activeSpokenParagraph) {
        activeSpokenChapter >= 0 &&
            activeSpokenParagraph >= 0 &&
            textPage.chapterIndex == activeSpokenChapter &&
            textPage.textLines.any { !it.isImage && !it.isLine && it.paragraphIndex == activeSpokenParagraph }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(pageHeight)
    ) {
        // Layer 1: 选区背景（底层，文字之下）
        // 依赖 per-page revision，仅当前页选区变化时此层重绘（轻量）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    pageProvider.pageSelectionRevisions[globalPageIndex]
                    drawSelectionBackgrounds(
                        this.drawContext.canvas.nativeCanvas,
                        textPage,
                        pageProvider,
                        RenderResources.selectedPaint
                    )
                })

        //Layer 1.5: 注释背景（高亮/下划线/笔记）
        Box( modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                pageProvider.annotationRevision
                //绘制书籍内的搜索高亮
                drawSearchResultsBg(
                    this.drawContext.canvas.nativeCanvas,
                    textPage,
                    pageProvider,
                )
                //绘制高亮/下划线/笔记的高亮
                drawAnnotationBackgrounds(
                    this.drawContext.canvas.nativeCanvas,
                    textPage,
                    pageProvider
                )
                //绘制TTS的高亮
                drawTtsReadAloudBg(
                    this.drawContext.canvas.nativeCanvas,
                    textPage,
                    pageProvider
                )
            })

        // Layer 2: 文本内容（中层）
        // 不依赖 revision，选区变化时不重绘（避免昂贵的 drawTextChars）
        val hasVisiblePageContent = remember(textPage) {
            textPage.textLines.any { (!it.isImage && !it.isLine && it.text.isNotBlank()) || it.isImage }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (onTextContentLaidOut != null && hasVisiblePageContent) {
                        Modifier.onGloballyPositioned { coords ->
                            if (coords.isAttached && coords.size.width > 0 && coords.size.height > 0) {
                                onTextContentLaidOut()
                            }
                        }
                    } else {
                        Modifier
                    }
                )
                .drawBehind {
                    pageProvider.contentRenderRevision
                    // Read live word-fill state strictly in draw phase on the single active page only
                    val sweepFraction: Float? = if (liveWordHighlightEnabled && containsSpokenSentence) {
                        liveWordFrontierState?.value
                    } else {
                        null
                    }
                    drawPageContent(
                        drawScope = this,
                        context = context,
                        book = book,
                        textPage = textPage,
                        pageProvider = pageProvider,
                        liveWordSweepFraction = sweepFraction,
                    )
                })

        // Layer 3: 选区手柄（顶层，文字之上）
        // 依赖 per-page revision，仅当前页选区变化时此层重绘（轻量）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    pageProvider.pageSelectionRevisions[globalPageIndex]
                    drawSelectionHandles(
                        this, textPage, globalPageIndex,
                        pageProvider,
                        RenderResources.handlePaint,
                        RenderResources.handleStrokePaint,
                        RenderResources.handleRadiusPx,
                        RenderResources.handleLineHeightPx
                    )
                })
    }
}

private val scratchDrawImageRect = RectF()
private val scratchDrawLineTags = ArrayList<TextTag>(8)
private val scratchAnnotationLineTags = ArrayList<TextTag>(8)
private val scratchNoteIds = HashSet<String>(4)

private fun resolveTextChapterForDraw(
    pageProvider: ContinuousPageProvider,
    chapterIndex: Int,
): TextChapter? {
    val cur = pageProvider.pageController.textChapter(0)
    if (cur?.position == chapterIndex) return cur
    val prev = pageProvider.pageController.textChapter(-1)
    if (prev?.position == chapterIndex) return prev
    val next = pageProvider.pageController.textChapter(1)
    if (next?.position == chapterIndex) return next
    return pageProvider.findChapterByPosition(chapterIndex)
}

private fun fillLineTags(
    sourceTags: List<TextTag>?,
    lineStartOffset: Int,
    lineEndOffset: Int,
    out: ArrayList<TextTag>,
): List<TextTag> {
    if (sourceTags.isNullOrEmpty()) return emptyList()
    out.clear()
    for (i in 0 until sourceTags.size) {
        val tag = sourceTags[i]
        if (tag.start < lineEndOffset && tag.end > lineStartOffset) {
            out.add(tag)
        }
    }
    return if (out.isEmpty()) emptyList() else out
}

private fun drawSelectionBackgrounds(
    canvas: Canvas,
    textPage: TextPage,
    pageProvider: ContinuousPageProvider,
    selectedPaint: Paint
) {
    if (!pageProvider.hasActiveSelection) return
    val locator = pageProvider.pageController.getSelectionLocator() ?: return
    if (locator.chapterIndex != textPage.chapterIndex) return

    val clipLeft = ChapterProvider.paddingHorizontal.toFloat()
    val clipTop = ChapterProvider.paddingVertical.toFloat()
    val clipRight = ChapterProvider.visibleRight.toFloat()
    val clipBottom = (ChapterProvider.paddingVertical + ChapterProvider.visibleHeight).toFloat()

    canvas.withClip(clipLeft, clipTop, clipRight, clipBottom) {
        for (line in textPage.textLines) {
            if (line.isImage || line.isLine) continue
            if (line.paragraphIndex < locator.startParagraphIndex ||
                line.paragraphIndex > locator.endParagraphIndex) continue

            val (start, end) = line.textChars.visualSpan { i ->
                ContinuousPageProvider.isOffsetInTextSelection(
                    locator, line.paragraphIndex, line.textIndexAt(i) + line.charStartOffset
                )
            } ?: continue
            canvas.drawRect(start, line.lineTop, end, line.lineBottom, selectedPaint)
        }
    }
}

/***
 * 书籍页面渲染
 */
private fun drawPageContent(
    drawScope: DrawScope,
    context: Context,
    book: Book?,
    textPage: TextPage,
    pageProvider: ContinuousPageProvider,
    liveWordSweepFraction: Float? = null,
) {
    val canvas = drawScope.drawContext.canvas.nativeCanvas
    val chapterIndex = textPage.chapterIndex
    val textChapter = resolveTextChapterForDraw(pageProvider, chapterIndex)
    val annotationsMap = textChapter?.annotations
    val cssInfosMap = textChapter?.textCssInfos
    val readerTexts = textChapter?.readerTexts
    val speakStatus = pageProvider.pageController.getSpeakBookStatus()

    val clipLeft = ChapterProvider.paddingHorizontal.toFloat()
    val clipTop = ChapterProvider.paddingVertical.toFloat()
    val clipRight = ChapterProvider.visibleRight.toFloat()
    val clipBottom = (ChapterProvider.paddingVertical + ChapterProvider.visibleHeight).toFloat()

    var lastParagraphIndex = -1
    var cachedInlineStyles: List<InlineStyle>? = null
    var cachedParagraphTags: List<TextTag>? = null
    var cachedCssInfo: TextCssInfo? = null

    canvas.withClip(clipLeft, clipTop, clipRight, clipBottom) {
        val textLines = textPage.textLines
        for (index in 0 until textLines.size) {
            val textLine = textLines[index]
            val paragraphIndex = textLine.paragraphIndex
            if (lastParagraphIndex != paragraphIndex) {
                lastParagraphIndex = paragraphIndex
                RenderResources.shapedRunBuffer.clear()
                cachedInlineStyles = if (readerTexts != null && paragraphIndex >= 0 && paragraphIndex < readerTexts.size) {
                    (readerTexts[paragraphIndex] as? ReaderText.Text)?.inlineStyles
                } else {
                    null
                }
                cachedParagraphTags = if (!annotationsMap.isNullOrEmpty()) {
                    annotationsMap[paragraphIndex]
                } else {
                    null
                }
                cachedCssInfo = if (!cssInfosMap.isNullOrEmpty()) {
                    cssInfosMap[paragraphIndex]
                } else {
                    null
                }
            }
            val tags: List<TextTag> = fillLineTags(
                sourceTags = cachedParagraphTags,
                lineStartOffset = textLine.charStartOffset,
                lineEndOffset = textLine.charEndOffset,
                out = scratchDrawLineTags,
            )
            val cssInfo: TextCssInfo? = cachedCssInfo

            if (textLine.isImage) {
                val chars = textLine.textChars
                for (ci in 0 until chars.size) {
                    val ch = chars[ci]
                    canvas.drawRect(
                        ch.start,
                        textLine.lineTop,
                        ch.end,
                        textLine.lineBottom,
                        RenderResources.imagePlaceholderPaint
                    )
                    scratchDrawImageRect.set(ch.start, textLine.lineTop, ch.end, textLine.lineBottom)
                    val bmp = ImageProvider.getImage(
                        imgSrc = ch.charData,
                        targetWidth = scratchDrawImageRect.width().toInt().coerceAtLeast(1),
                        targetHeight = scratchDrawImageRect.height().toInt().coerceAtLeast(1)
                    )
                    if (bmp != null && !bmp.isRecycled) {
                        try {
                            canvas.drawBitmap(bmp, null, scratchDrawImageRect, null)
                        } catch (e: RuntimeException) {
                            Logger.e(
                                "ContinuousScrollReaderView::drawImage(inline) failed bmpSize=${bmp.width}x${bmp.height}",
                                e
                            )
                        }
                    }
                }
            } else if (textLine.isLine) {
                // 主题感知边框（S12）：与 ContentTextView 同口径——正文文字色派生，
                // 不取 lineColor 固定色（深色主题下 #333333 不可辨）
                RenderResources.linePaint.color =
                    TableRenderProvider.borderColorFor(ChapterProvider.contentPaint.color)
                RenderResources.linePaint.strokeWidth = if (textLine.lineBorder > 0) textLine.lineBorder else 1f
                canvas.drawLine(
                    textLine.lineStart.first, textLine.lineStart.second,
                    textLine.lineEnd.first, textLine.lineEnd.second,
                    RenderResources.linePaint
                )
            } else {
                drawTextChars(
                    canvas,
                    context,
                    book,
                    chapterIndex,
                    textLine,
                    tags,
                    cssInfo,
                    speakStatus,
                    isTitle = textLine.isTitle,
                    cachedInlineStyles,
                    liveWordSweepFraction = liveWordSweepFraction,
                )
            }
        }
    }

    if (textPage.bookmarkId >= 0) {
        val left = ChapterProvider.viewWidth - RenderResources.dp21
        RenderResources.bookmarkPath.reset()
        RenderResources.bookmarkPath.moveTo(left, 0f)
        RenderResources.bookmarkPath.lineTo(left + RenderResources.dp21, 0f)
        RenderResources.bookmarkPath.lineTo(left + RenderResources.dp21, RenderResources.dp21 * 2f)
        RenderResources.bookmarkPath.lineTo(left + RenderResources.dp21 * 0.5f, RenderResources.dp21 * 1.5f)
        RenderResources.bookmarkPath.lineTo(left, RenderResources.dp21 * 2f)
        RenderResources.bookmarkPath.close()
        canvas.drawPath(RenderResources.bookmarkPath, RenderResources.bookmarkPaint)
    }
}

private fun drawTextChars(
    canvas: Canvas,
    context: Context,
    book: Book?,
    chapterIndex: Int,
    textLine: TextLine,
    textTags: List<TextTag>,
    textCssInfo: TextCssInfo?,
    speakStatus: com.wxn.bookread.data.model.SpeekBookStatus,
    isTitle: Boolean,
    inlineStyles: List<InlineStyle>? = null,
    liveWordSweepFraction: Float? = null,
) {
    var lineTextTag: TextTag? = null

    var defaultTextPaint: TextPaint? = null
    if (isTitle) {
        defaultTextPaint = ChapterProvider.titlePaint
    } else {
        if (textTags.isEmpty()) {
            defaultTextPaint = ChapterProvider.contentPaint
        } else if (textTags.size == 1) {
            val tagStart = textTags[0].start
            val tagEnd = textTags[0].end
            val lineStartIndex = textLine.charStartOffset
            val lineEndIndex = textLine.charEndOffset

            if (tagEnd <= lineStartIndex || tagStart >= lineEndIndex) {
                defaultTextPaint = ChapterProvider.contentPaint
            } else if (lineStartIndex >= tagStart && lineEndIndex <= tagEnd) {
                lineTextTag = textTags[0]
                val tagName = textTags[0].name
                if (tagName != "highlight" && tagName != "underline") {
                    defaultTextPaint = ChapterProvider.getPaintByTagName(lineTextTag)
                }
            }
        }
    }

    ListDotRenderer.draw(canvas, textLine)

    val spokenLocator = if (speakStatus.speakingStatus != TtsPlaybackStatus.IDLE) {
        speakStatus.readBookLocator
    } else null
    val hasInlineStyles = !inlineStyles.isNullOrEmpty()

    var textOnlyIdx = 0
    textLine.textChars.forEachIndexed { index, ch ->
        var isHighlight = false
        var isBold = false
        var isSmall = false
        // 文本口径下标（图片占数组位、不占文本位，M2-③；UTF-16 码元口径，M3 §3.4）：
        // 标签/inlineStyle 匹配专用；ShapedRunBuffer 相邻探测（index+1）仍用数组口径 index。
        val textIdx = textOnlyIdx
        if (!ch.isImage) textOnlyIdx += ch.charData.length
        val charIndex = textLine.charStartOffset + textIdx

        val parentPaint = if (defaultTextPaint != null) defaultTextPaint else {
            val texttag = if (textTags.size == 1) {
                val tag = textTags[0]
                if (tag.start <= charIndex && charIndex < tag.end) {
                    val name = tag.name
                    when {
                        name == "highlight" -> isHighlight = true
                        isHeadingOrLinkTag(name) -> {}
                        isBoldTag(name) -> isBold = true
                        name == "small" -> isSmall = true
                    }
                    tag
                } else null
            } else {
                var priorityHeadingTag: TextTag? = null
                var firstMatchTag: TextTag? = null
                for (tag in textTags) {
                    if (tag.start <= charIndex && charIndex < tag.end) {
                        val name = tag.name
                        when {
                            isHeadingOrLinkTag(name) -> {
                                if (firstMatchTag == null) firstMatchTag = tag
                                if (priorityHeadingTag == null && isPriorityHeadingTag(name)) {
                                    priorityHeadingTag = tag
                                }
                            }
                            name == "highlight" -> isHighlight = true
                            isBoldTag(name) -> isBold = true
                            name == "small" -> isSmall = true
                        }
                    }
                }
                priorityHeadingTag ?: firstMatchTag
            }
            if (isHighlight && (texttag == null || !isHeadingOnlyTag(texttag.name))) {
                ChapterProvider.contentPaint
            } else {
                ChapterProvider.getPaintByTagName(texttag)
            }
        }

        RenderResources.drawingPaint.set(parentPaint)
        // N-Q1 渲染侧防御（与 ContentTextView.drawChars 同源同型，审查 R13）：见彼处注释。
        if (textLine.letterSpacingZeroed) {
            RenderResources.drawingPaint.letterSpacing = 0f
        }

        val resolved = if (hasInlineStyles && !isTitle && !ch.isImage && !textLine.isTableCell) {
            InlineStyle.resolve(inlineStyles, charIndex)
        } else {
            EMPTY_INLINE_PROPS
        }
        val inlineScale = resolved.fontScale ?: 1.0f
        val inlineColor = resolved.color
        val inlineVerticalAlign = resolved.verticalAlign
        val isDistinctHeading = parentPaint === ChapterProvider.h1Paint ||
            parentPaint === ChapterProvider.h2Paint ||
            parentPaint === ChapterProvider.h3Paint
        val isHeading = isDistinctHeading ||
            parentPaint === ChapterProvider.titlePaint ||
            parentPaint === ChapterProvider.h4Paint
        RenderResources.applyCharPaint(
            ch = ch,
            isTitle = isTitle,
            isBold = isBold,
            isSmall = isSmall,
            textCssInfo = textCssInfo,
            inlineScale = inlineScale,
            inlineColor = inlineColor,
            isHeading = isHeading,
            isDistinctHeading = isDistinctHeading,
        )

        // 计算 sup/sub 垂直偏移（在 applyCharPaint 之后，textSize 已是最终值）
        val baselineOffset = if (!ch.isImage && inlineVerticalAlign != null
            && inlineVerticalAlign != CssVerticalAlign.CssVerticalAlignBaseLine) {
            val parentSize = RenderResources.drawingPaint.textSize / inlineScale.coerceAtLeast(0.01f)  // 还原父字号
            when (inlineVerticalAlign) {
                CssVerticalAlign.CssVerticalAlignSuper -> -parentSize * 0.34f   // 上移（y 减小）
                CssVerticalAlign.CssVerticalAlignSub   ->  parentSize * 0.20f   // 下移（y 增大）
                else -> 0f
            }
        } else 0f

        if (ch.isImage) {
            drawImage(canvas, ch, textLine.lineTop, textLine.lineBottom)
        } else {
            if (spokenLocator != null) {
                val isSpoken = spokenLocator.chapterIndex == chapterIndex &&
                    spokenLocator.startParagraphIndex == textLine.paragraphIndex &&
                    charIndex in spokenLocator.startTextOffset until spokenLocator.endTextOffset
                if (liveWordSweepFraction != null && isSpoken) {
                    val spanLen = (spokenLocator.endTextOffset - spokenLocator.startTextOffset).coerceAtLeast(1)
                    val frontierOffset = spokenLocator.startTextOffset +
                        (spanLen * liveWordSweepFraction.coerceIn(0f, 1f)).toInt()
                    val isReached = charIndex < frontierOffset
                    if (isReached) {
                        RenderResources.applyTtsSpokenTextStyle(
                            paint = RenderResources.drawingPaint,
                            isSpokenChar = true,
                            style = speakStatus.highlightStyle,
                        )
                    } else {
                        // Unread tail inside the active sentence sweeps cleanly into full ink (no layout shift / no vertical bounce)
                        when (speakStatus.highlightStyle) {
                            TtsHighlightStyle.EXPRESSIVE_TYPE -> {
                                RenderResources.drawingPaint.alpha =
                                    (RenderResources.drawingPaint.alpha * 0.48f).toInt().coerceAtLeast(95)
                            }
                            TtsHighlightStyle.FOCUS_DIMMING -> {
                                RenderResources.drawingPaint.isFakeBoldText = false
                                RenderResources.drawingPaint.alpha =
                                    (RenderResources.drawingPaint.alpha * 0.50f).toInt().coerceAtLeast(95)
                            }
                            TtsHighlightStyle.SOFT_TONAL_PILL -> {
                                RenderResources.drawingPaint.alpha =
                                    (RenderResources.drawingPaint.alpha * 0.50f).toInt().coerceAtLeast(100)
                            }
                            TtsHighlightStyle.LEFT_ACCENT_BAR -> {
                                RenderResources.drawingPaint.alpha =
                                    (RenderResources.drawingPaint.alpha * 0.52f).toInt().coerceAtLeast(100)
                            }
                        }
                    }
                } else {
                    RenderResources.applyTtsSpokenTextStyle(
                        paint = RenderResources.drawingPaint,
                        isSpokenChar = isSpoken,
                        style = speakStatus.highlightStyle,
                    )
                }
            }
            RenderResources.shapedRunBuffer.draw(
                canvas,
                ch,
                textLine.lineBase + baselineOffset,
                RenderResources.drawingPaint,
                textLine.textChars.getOrNull(index + 1)
            )
        }
    }
}

private fun drawImage(
    canvas: Canvas,
    textChar: TextChar,
    lineTop: Float,
    lineBottom: Float
) {
    scratchDrawImageRect.set(textChar.start, lineTop, textChar.end, lineBottom)
    val bmp = ImageProvider.getImage(
        imgSrc = textChar.charData,
        targetWidth = scratchDrawImageRect.width().toInt().coerceAtLeast(1),
        targetHeight = scratchDrawImageRect.height().toInt().coerceAtLeast(1)
    )
    if (bmp != null && !bmp.isRecycled) {
        try {
            canvas.drawBitmap(bmp, null, scratchDrawImageRect, null)
        } catch (e: RuntimeException) {
            Logger.e(
                "ContinuousScrollReaderView::drawImage(private) failed bmpSize=${bmp.width}x${bmp.height}",
                e
            )
        }
    }
}

private fun getLineMargin(index: Int, line: TextLine, page: TextPage): Pair<Int, Int> {
    val mt = if (index > 0) (page.textLines[index - 1].lineBottom - line.lineTop).toInt()
        .coerceAtLeast(0) else 0
    val mb =
        if (index < page.textLines.size - 1) (line.lineBottom - page.textLines[index + 1].lineTop).toInt()
            .coerceAtLeast(0) else 0
    return mt to mb
}

// --- Text Selection Data Classes & Functions ---

private data class HitResult(
    val pageItem: ContinuousPageProvider.MergedPageItem,
    val globalItemIndex: Int,
    val itemOffset: Int,
    val textLine: TextLine,
    val lineIndex: Int,
    val charIndex: Int
)

private data class SelectionResult(
    val screenStartX: Float,
    val screenStartY: Float,
    val screenStartLineBottom: Float,
    val screenEndX: Float,
    val screenEndY: Float,
    val paragraphIndex: Int,
    val startInnerTextOffset: Int,
    val endInnerTextOffset: Int,
    val startLineIndex: Int,
    val startCharIndex: Int,
    val endLineIndex: Int,
    val endCharIndex: Int
)

private fun findTextCharAtPosition(
    x: Float,
    y: Float,
    lazyListState: LazyListState,
    mergedPages: List<ContinuousPageProvider.MergedPageItem>
): HitResult? {
    for (itemInfo in lazyListState.layoutInfo.visibleItemsInfo) {
        val itemTop = itemInfo.offset
        val itemBottom = itemTop + itemInfo.size
        if (y < itemTop || y >= itemBottom) continue

        val localY = y - itemTop
        val globalIndex = itemInfo.index
        val pageItem = mergedPages.getOrNull(globalIndex) ?: continue

        // 二维命中（S10 RC1）：同 Y 带跨格继续扫描；图片字符/间隙严格无命中（决策点①=B）
        val hitIdx = TextSelectionHandler.findTextPositionAt(pageItem.page.textLines, x, localY, 0f)
        if (hitIdx != null) {
            val (lineIndex, charIndex) = hitIdx
            val textLine = pageItem.page.textLines[lineIndex]
            if (textLine.textChars[charIndex].charData.isNotEmpty()) {
                return HitResult(pageItem, globalIndex, itemTop, textLine, lineIndex, charIndex)
            }
            return null
        }
        return null
    }
    return null
}

private fun selectWordAtChar(hitResult: HitResult): SelectionResult? {
    val page = hitResult.pageItem.page
    val textLine = hitResult.textLine
    val targetParagraphIndex = textLine.paragraphIndex

    data class CharInfo(val data: String, val lineIdx: Int, val charIdx: Int)

    val allChars = mutableListOf<CharInfo>()
    var pressedGlobalIndex = -1

    for ((lIdx, line) in page.textLines.withIndex()) {
        // 词边界分组（S10 RC2）：表格行收敛到单元格内，正文行维持 paragraphIndex 口径
        if (!TextSelectionHandler.sameWordGroup(textLine, line)) continue
        for ((cIdx, ch) in line.textChars.withIndex()) {
            allChars.add(CharInfo(ch.charData, lIdx, cIdx))
            if (lIdx == hitResult.lineIndex && cIdx == hitResult.charIndex) {
                pressedGlobalIndex = allChars.size - 1
            }
        }
    }
    if (pressedGlobalIndex < 0) return null

    val pressedChar = allChars[pressedGlobalIndex].data.firstOrNull() ?: return null
    val isCJK = pressedChar.isCJKChar()

    var startGlobal: Int
    var endGlobal: Int

    if (isCJK) {
        startGlobal = pressedGlobalIndex
        endGlobal = pressedGlobalIndex
    } else {
        startGlobal = pressedGlobalIndex
        for (i in (pressedGlobalIndex - 1) downTo 0) {
            val c = allChars[i].data.firstOrNull() ?: continue
            if (c.isWhitespace() || c.isPunctuation()) {
                startGlobal = i + 1
                break
            }
            if (i == 0) startGlobal = 0
        }

        endGlobal = pressedGlobalIndex
        for (i in (pressedGlobalIndex + 1) until allChars.size) {
            val c = allChars[i].data.firstOrNull() ?: continue
            if (c.isWhitespace() || c.isPunctuation()) {
                endGlobal = i - 1
                break
            }
            if (i == allChars.size - 1) endGlobal = allChars.size - 1
        }
    }

    if (startGlobal !in allChars.indices || endGlobal !in allChars.indices) return null

    val startInfo = allChars[startGlobal]
    val endInfo = allChars[endGlobal]

    val startLine = page.textLines.getOrNull(startInfo.lineIdx) ?: return null
    val startChar = startLine.textChars.getOrNull(startInfo.charIdx) ?: return null
    val endLine = page.textLines.getOrNull(endInfo.lineIdx) ?: return null
    val endChar = endLine.textChars.getOrNull(endInfo.charIdx) ?: return null
    val itemOffset = hitResult.itemOffset

    return SelectionResult(
        screenStartX = startChar.start,
        screenStartY = itemOffset + startLine.lineTop,
        screenStartLineBottom = itemOffset + startLine.lineBottom,
        screenEndX = endChar.end,
        screenEndY = itemOffset + endLine.lineBottom,
        paragraphIndex = targetParagraphIndex,
        // 文本口径（图片占数组位不占文本位，M2-③）：写入 Locator 的段内文本偏移
        startInnerTextOffset = startLine.charStartOffset + startLine.textIndexAt(startInfo.charIdx),
        endInnerTextOffset = endLine.charStartOffset + endLine.textIndexAt(endInfo.charIdx),
        startLineIndex = startInfo.lineIdx,
        startCharIndex = startInfo.charIdx,     // 视觉手柄锚点，保持数组口径
        endLineIndex = endInfo.lineIdx,
        endCharIndex = endInfo.charIdx
    )
}

/***
 * 长按时，触发文本选中模式，显示TextToolbar
 */
private fun performLongPress(
    offset: Offset,
    viewModel: MainReadViewModel,
    pageProvider: ContinuousPageProvider,
    lazyListState: LazyListState,
    mergedPages: List<ContinuousPageProvider.MergedPageItem>,
    hapticFeedback: HapticFeedback
) {
    val hit = findTextCharAtPosition(offset.x, offset.y, lazyListState, mergedPages)
    if (hit == null) {
        Logger.d("ContinuousScroll: long press hit nothing")
        return
    }

    if (pageProvider.hasSelection()) {
        viewModel.textToolbarOpen(false)
        viewModel.cancelTextSelected()
    }

    val selection = selectWordAtChar(hit)
    if (selection == null) {
        Logger.d("ContinuousScroll: selectWordAtChar returned null")
        return
    }

    val startLine = hit.pageItem.page.textLines.getOrNull(selection.startLineIndex) ?: return
    val startChar = startLine.textChars.getOrNull(selection.startCharIndex) ?: return
    val endLine = hit.pageItem.page.textLines.getOrNull(selection.endLineIndex) ?: return
    val endChar = endLine.textChars.getOrNull(selection.endCharIndex) ?: return

    pageProvider.updateSelectionState(
        chapterIndex = hit.pageItem.chapterIndex,
        start = ContinuousPageProvider.SelectionEndpoint(
            startChar, startLine, hit.itemOffset, selection.startCharIndex,
            hit.globalItemIndex, selection.startLineIndex
        ),
        end = ContinuousPageProvider.SelectionEndpoint(
            endChar, endLine, hit.itemOffset, selection.endCharIndex,
            hit.globalItemIndex, selection.endLineIndex
        ),
        pageController = viewModel.pageController
    )

    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)

    viewModel.onContinuousScrollTextSelected(
        selection.screenStartX, selection.screenStartY,
        selection.screenEndX, selection.screenEndY
    )

    Logger.d("ContinuousScroll: selection done, chapter=${hit.pageItem.chapterIndex}, paragraph=${selection.paragraphIndex}")
}

// --- Handle Drag ---

private enum class HandleDragMode { NONE, START, END }


/***
 * 根据按下的位置，确定是否是按在了选择区域的开始/结束位置
 */
private fun detectHandleHit(
    x: Float, y: Float,
    pageProvider: ContinuousPageProvider,
    lazyListState: LazyListState,
    mergedPages: List<ContinuousPageProvider.MergedPageItem>,
    handleSlopPx: Float,
    handleRadiusPx: Float,
    handleLineHeightPx: Float
): HandleDragMode {
    val positions = getSelectionHandlePositions(
        pageProvider, lazyListState, mergedPages,
        handleRadiusPx, handleLineHeightPx
    ) ?: run {
        Logger.d("detectHandleHit::未找到手柄位置 (null)")
        return HandleDragMode.NONE
    }

    val (startPos, endPos) = positions
    val slopSq = handleSlopPx * handleSlopPx

    val startDistSq = (x - startPos.first) * (x - startPos.first) +
            (y - startPos.second) * (y - startPos.second)
    val endDistSq = (x - endPos.first) * (x - endPos.first) +
            (y - endPos.second) * (y - endPos.second)

    Logger.d(
        "detectHandleHit: touch=($x,$y), start=${startPos}, end=${endPos}, " +
                "startDist=$startDistSq, endDist=$endDistSq, slopSq=$slopSq"
    )

    return when {
        startDistSq < slopSq && startDistSq <= endDistSq -> HandleDragMode.START
        endDistSq < slopSq -> HandleDragMode.END
        else -> HandleDragMode.NONE
    }
}

/****
 * 找到当前显示的文本选择区域的开始，结束icon的位置。
 * 从 cachedSelectionStart/End 缓存读取，O(1) 查找。
 */
private fun getSelectionHandlePositions(
    pageProvider: ContinuousPageProvider,
    lazyListState: LazyListState,
    mergedPages: List<ContinuousPageProvider.MergedPageItem>,
    handleRadiusPx: Float,
    handleLineHeightPx: Float
): Pair<Pair<Float, Float>, Pair<Float, Float>>? {
    val cachedStart = pageProvider.getCachedSelectionStart() ?: return null
    val cachedEnd = pageProvider.getCachedSelectionEnd() ?: return null

    val startItem = mergedPages.getOrNull(cachedStart.globalIndex) ?: return null
    val startLine = startItem.page.textLines.getOrNull(cachedStart.lineIndex) ?: return null
    val startChar = startLine.textChars.getOrNull(cachedStart.charIndex) ?: return null
    val startOffset = lazyListState.layoutInfo.visibleItemsInfo
        .firstOrNull { it.index == cachedStart.globalIndex }?.offset ?: return null

    val endItem = mergedPages.getOrNull(cachedEnd.globalIndex) ?: return null
    val endLine = endItem.page.textLines.getOrNull(cachedEnd.lineIndex) ?: return null
    val endChar = endLine.textChars.getOrNull(cachedEnd.charIndex) ?: return null
    val endOffset = lazyListState.layoutInfo.visibleItemsInfo
        .firstOrNull { it.index == cachedEnd.globalIndex }?.offset ?: return null

    val sY = startOffset + startLine.lineBottom + handleLineHeightPx - handleRadiusPx
    val eY = endOffset + endLine.lineBottom + handleLineHeightPx - handleRadiusPx
    return Pair(
        Pair(startChar.start, sY),
        Pair(endChar.end, eY)
    )
}

/****
 * 处理文本选中区域的开始，结束icon的拖动操作 的循环处理
 */
private suspend fun AwaitPointerEventScope.handleDragLoop(
    initialMode: HandleDragMode,
    downPos: Offset,
    viewModel: MainReadViewModel,
    pageProvider: ContinuousPageProvider,
    lazyListState: LazyListState,
    mergedPages: List<ContinuousPageProvider.MergedPageItem>,
    handleRadiusPx: Float,        //
    handleLineHeightPx: Float     //
) {
    Logger.d("ContinuousScrollReaderView::handleDragLoop::TouchEvent::drag")
//    viewModel.textToolbarOpen(false)
    var hasMoved = false
    while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull() ?: break
        change.consume()
        Logger.d("ContinuousScrollReaderView::handleDragLoop::loop::TouchEvent::drag::change=$change")

        //抬起事件
        if (change.changedToUpIgnoreConsumed()) {
            Logger.d("ContinuousScrollReaderView::handleDragLoop::TouchEvent::tap up##")
            if(hasMoved) { // 真正拖拽结束 → 更新选区
                updateSelectionFromHandles(viewModel, pageProvider, lazyListState, mergedPages)

                val startPos = pageProvider.getCachedSelectionStart()
                val endPos = pageProvider.getCachedSelectionEnd()
                if (startPos != null && endPos != null) {
                    val startPageItem = mergedPages.getOrNull(startPos.globalIndex)
                    val startLine = startPageItem?.page?.textLines?.getOrNull(startPos.lineIndex)
                    val startChar = startLine?.textChars?.getOrNull(startPos.charIndex)
                    val startOffset = lazyListState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == startPos.globalIndex }?.offset ?: 0

                    val endPageItem = mergedPages.getOrNull(endPos.globalIndex)
                    val endLine = endPageItem?.page?.textLines?.getOrNull(endPos.lineIndex)
                    val endChar = endLine?.textChars?.getOrNull(endPos.charIndex)
                    val endOffset = lazyListState.layoutInfo.visibleItemsInfo
                        .firstOrNull { it.index == endPos.globalIndex }?.offset ?: 0

                    if (startChar != null && startLine != null && endChar != null && endLine != null) {
                        viewModel.onContinuousScrollTextSelected(
                            startChar.start, startOffset + startLine.lineTop,
                            endChar.end, endOffset + endLine.lineBottom
                        )
                    }
                }
            }
            // 纯点击（无 MOVE）→ 不做任何修改，直接退出
            break
        }

        //按下事件，跳过，进入下一个循环，则只会有移动或者抬起事件的处理
        if (change.changedToDownIgnoreConsumed()) continue

        // 首次 MOVE → 才隐藏工具栏，启动拖拽
        if (!hasMoved) {
            viewModel.textToolbarOpen(false)
            hasMoved = true
        }

        val pos = change.position
        Logger.d("ContinuousScrollReaderView::handleDragLoop::pos=$pos")
        val handleYCompensation = handleLineHeightPx - handleRadiusPx

        when (initialMode) {
            HandleDragMode.START -> {
                val compensatedY = pos.y - handleYCompensation
                moveSelectionStart(
                    pos.x,
                    compensatedY,
                    viewModel,
                    pageProvider,
                    lazyListState,
                    mergedPages
                )
            }

            HandleDragMode.END -> {
                val compensatedY = pos.y - handleYCompensation
                moveSelectionEnd(
                    pos.x,
                    compensatedY,
                    viewModel,
                    pageProvider,
                    lazyListState,
                    mergedPages
                )
            }

            HandleDragMode.NONE -> break
        }
    }
}

private fun moveSelectionStart(
    x: Float, y: Float,
    viewModel: MainReadViewModel,
    pageProvider: ContinuousPageProvider,
    lazyListState: LazyListState,
    mergedPages: List<ContinuousPageProvider.MergedPageItem>
) {
    Logger.d("moveSelectionStart:x=$x,y=$y")
    val hit = findTextCharAtPosition(x, y, lazyListState, mergedPages) ?: return

    val endInfo = pageProvider.getCachedSelectionEnd() ?: return

    if (hit.globalItemIndex > endInfo.globalIndex) return
    if (hit.globalItemIndex == endInfo.globalIndex && hit.lineIndex > endInfo.lineIndex) return
    if (hit.globalItemIndex == endInfo.globalIndex && hit.lineIndex == endInfo.lineIndex
        && hit.charIndex >= endInfo.charIndex
    ) return

    val endPageItem = mergedPages.getOrNull(endInfo.globalIndex) ?: return
    val endLine = endPageItem.page.textLines.getOrNull(endInfo.lineIndex) ?: return
    val endChar = endLine.textChars.getOrNull(endInfo.charIndex) ?: return
    val endItemOffset = lazyListState.layoutInfo.visibleItemsInfo
        .firstOrNull { it.index == endInfo.globalIndex }?.offset ?: 0

    val startLine = hit.textLine
    val startChar = startLine.textChars.getOrNull(hit.charIndex) ?: return

    pageProvider.updateSelectionState(
        chapterIndex = hit.pageItem.chapterIndex,
        start = ContinuousPageProvider.SelectionEndpoint(
            startChar, startLine, hit.itemOffset, hit.charIndex,
            hit.globalItemIndex, hit.lineIndex
        ),
        end = ContinuousPageProvider.SelectionEndpoint(
            endChar, endLine, endItemOffset, endInfo.charIndex,
            endInfo.globalIndex, endInfo.lineIndex
        ),
        pageController = viewModel.pageController
    )
}

private fun moveSelectionEnd(
    x: Float, y: Float,
    viewModel: MainReadViewModel,
    pageProvider: ContinuousPageProvider,
    lazyListState: LazyListState,
    mergedPages: List<ContinuousPageProvider.MergedPageItem>
) {
    Logger.d("moveSelectionEnd:x=$x,y=$y")
    val hit = findTextCharAtPosition(x, y, lazyListState, mergedPages) ?: return

    val startInfo = pageProvider.getCachedSelectionStart() ?: return

    if (hit.globalItemIndex < startInfo.globalIndex) return
    if (hit.globalItemIndex == startInfo.globalIndex && hit.lineIndex < startInfo.lineIndex) return
    if (hit.globalItemIndex == startInfo.globalIndex && hit.lineIndex == startInfo.lineIndex
        && hit.charIndex <= startInfo.charIndex
    ) return

    val startPageItem = mergedPages.getOrNull(startInfo.globalIndex) ?: return
    val startLine = startPageItem.page.textLines.getOrNull(startInfo.lineIndex) ?: return
    val startChar = startLine.textChars.getOrNull(startInfo.charIndex) ?: return
    val startItemOffset = lazyListState.layoutInfo.visibleItemsInfo
        .firstOrNull { it.index == startInfo.globalIndex }?.offset ?: 0

    val endLine = hit.textLine
    val endChar = endLine.textChars.getOrNull(hit.charIndex) ?: return

    pageProvider.updateSelectionState(
        chapterIndex = startPageItem.chapterIndex,
        start = ContinuousPageProvider.SelectionEndpoint(
            startChar, startLine, startItemOffset, startInfo.charIndex,
            startInfo.globalIndex, startInfo.lineIndex
        ),
        end = ContinuousPageProvider.SelectionEndpoint(
            endChar, endLine, hit.itemOffset, hit.charIndex,
            hit.globalItemIndex, hit.lineIndex
        ),
        pageController = viewModel.pageController
    )
}

private fun updateSelectionFromHandles(
    viewModel: MainReadViewModel,
    pageProvider: ContinuousPageProvider,
    lazyListState: LazyListState,
    mergedPages: List<ContinuousPageProvider.MergedPageItem>
) {
    val startPos = pageProvider.getCachedSelectionStart() ?: return
    val endPos = pageProvider.getCachedSelectionEnd() ?: return

    val startPageItem = mergedPages.getOrNull(startPos.globalIndex) ?: return
    val startLine = startPageItem.page.textLines.getOrNull(startPos.lineIndex) ?: return
    val startChar = startLine.textChars.getOrNull(startPos.charIndex) ?: return
    val startItemOffset = lazyListState.layoutInfo.visibleItemsInfo
        .firstOrNull { it.index == startPos.globalIndex }?.offset ?: 0

    val endPageItem = mergedPages.getOrNull(endPos.globalIndex) ?: return
    val endLine = endPageItem.page.textLines.getOrNull(endPos.lineIndex) ?: return
    val endChar = endLine.textChars.getOrNull(endPos.charIndex) ?: return
    val endItemOffset = lazyListState.layoutInfo.visibleItemsInfo
        .firstOrNull { it.index == endPos.globalIndex }?.offset ?: 0

    pageProvider.updateSelectionState(
        chapterIndex = startPageItem.chapterIndex,
        start = ContinuousPageProvider.SelectionEndpoint(
            startChar, startLine, startItemOffset, startPos.charIndex,
            startPos.globalIndex, startPos.lineIndex
        ),
        end = ContinuousPageProvider.SelectionEndpoint(
            endChar, endLine, endItemOffset, endPos.charIndex,
            endPos.globalIndex, endPos.lineIndex
        ),
        pageController = viewModel.pageController
    )
}

// --- Drawing Selection Handles ---

private fun drawSelectionHandles(
    drawScope: DrawScope,
    textPage: TextPage,
    globalPageIndex: Int,
    pageProvider: ContinuousPageProvider,
    handlePaint: android.graphics.Paint,
    handleStrokePaint: android.graphics.Paint,
    handleRadiusPx: Float,
    handleLineHeightPx: Float
) {
    if (!pageProvider.hasActiveSelection) return
    val startPos = pageProvider.getCachedSelectionStart() ?: return
    val endPos = pageProvider.getCachedSelectionEnd() ?: return
    val startLine = textPage.textLines.getOrNull(startPos.lineIndex)
    val endLine = textPage.textLines.getOrNull(endPos.lineIndex)

    if (globalPageIndex == startPos.globalIndex && startLine != null) {
        val startChar = startLine.textChars.getOrNull(startPos.charIndex)
        if (startChar != null) {
            drawHandle(
                drawScope,
                startChar.start,
                startLine.lineBottom,
                handlePaint,
                handleStrokePaint,
                handleRadiusPx,
                handleLineHeightPx
            )
        }
    }

    if (globalPageIndex == endPos.globalIndex && endLine != null) {
        val endChar = endLine.textChars.getOrNull(endPos.charIndex)
        if (endChar != null) {
            drawHandle(
                drawScope,
                endChar.end,
                endLine.lineBottom,
                handlePaint,
                handleStrokePaint,
                handleRadiusPx,
                handleLineHeightPx
            )
        }
    }
}

private fun drawHandle(
    drawScope: DrawScope,
    x: Float,
    lineBottom: Float,
    handlePaint: android.graphics.Paint,
    handleStrokePaint: android.graphics.Paint,
    handleRadiusPx: Float,
    handleLineHeightPx: Float
) {
    val canvas = drawScope.drawContext.canvas.nativeCanvas
    val r = handleRadiusPx
    val h = handleLineHeightPx
    val cy = lineBottom + h - r
    canvas.drawLine(x, lineBottom, x, cy, handlePaint)
    canvas.drawCircle(x, cy, r, handlePaint)
    canvas.drawCircle(x, cy, r, handleStrokePaint)
}

/**
 * 绘制 TTS 朗读高亮背景层。
 * 逻辑参照 ContentTextView.tryDrawReadAloudBg()（非连续模式）。
 *
 * 注意：speakingStatus 非 Compose State，此处重绘依赖 Layer 1.5 的
 * annotationRevision 快照状态被 bump。TTS 句子推进通过 refreshView() →
 * upContent() → bumpAnnotationRevision() 触发重绘。
 */
private fun drawTtsReadAloudBg(
    canvas: Canvas,
    textPage: TextPage,
    pageProvider: ContinuousPageProvider,
) {
    val speakBookStatus = pageProvider.pageController.getSpeakBookStatus()
    if (speakBookStatus.speakingStatus == TtsPlaybackStatus.IDLE) return
    val locator = speakBookStatus.readBookLocator ?: return

    val curChapterIndex = textPage.chapterIndex

    for (textLine in textPage.textLines) {
        if (textLine.isImage || textLine.isLine) continue
        if (locator.chapterIndex != curChapterIndex) continue
        if (locator.startParagraphIndex != textLine.paragraphIndex) continue

        val lineStartOffset = textLine.charStartOffset
        val lineEndOffset = textLine.charEndOffset
        val start = locator.startTextOffset
        val end = locator.endTextOffset

        if (lineStartOffset > end || lineEndOffset < start) continue

        val (left, right) = textLine.textChars.visualSpan { index ->
            (textLine.textIndexAt(index) + lineStartOffset) in start until end
        } ?: continue
        val top = textLine.lineTop - RenderResources.dp4
        val bottom = textLine.lineBottom + RenderResources.dp4

        RenderResources.drawTtsHighlightBg(
            canvas = canvas,
            style = speakBookStatus.highlightStyle,
            left = left,
            top = top,
            right = right,
            bottom = bottom,
            isRtl = textLine.isRtl,
            marginHorizontalPx = ChapterProvider.paddingHorizontal.toFloat(),
        )
    }
}

/**
 * 绘制搜索结果高亮背景。
 *
 * 逻辑参照 ContentTextView.tryDrawSearchResultsBg()（非连续模式）。
 *
 * 注意：searchedLocators 非 Compose State，此处重绘依赖 Layer 1.5 的
 * annotationRevision 快照状态被 bump。所有修改 searchedLocators 的路径
 * （addSearchHighlight / clearSearchHighlights）均通过 upContent() 触发
 * bumpAnnotationRevision()，确保重绘生效。
 */
private fun drawSearchResultsBg(
    canvas: Canvas,
    textPage: TextPage,
    pageProvider: ContinuousPageProvider,
) {
    val highlights = pageProvider.pageController.getSearchHighlights()
    if (highlights.isEmpty()) return

    val curChapterIndex = textPage.chapterIndex

    for (textLine in textPage.textLines) {
        if (textLine.isImage || textLine.isLine) continue
        val curLineParagraphIndex = textLine.paragraphIndex

        for (locator in highlights) {
            if (locator.chapterIndex != curChapterIndex) continue
            if (locator.startParagraphIndex != curLineParagraphIndex) continue

            val lineStartOffset = textLine.charStartOffset
            val lineEndOffset = textLine.charEndOffset
            val matchStart = locator.startTextOffset
            val matchEnd = locator.endTextOffset

            if (lineStartOffset >= matchEnd || lineEndOffset <= matchStart) continue

            val (left, right) = textLine.textChars.visualSpan { index ->
                (index + lineStartOffset) in matchStart until matchEnd
            } ?: continue
            val top = textLine.lineTop - RenderResources.dp4
            val bottom = textLine.lineBottom + RenderResources.dp4

            reusableHighlightRect.set(left, top, right, bottom)
            canvas.drawRoundRect(
                reusableHighlightRect, 4f, 4f,
                RenderResources.searchHighlightPaint
            )
        }
    }
}

/**
 * 绘制注释背景层（高亮、下划线、笔记背景）。
 * 类似 drawSelectionBackgrounds，是轻量级 overlay，独立于文本绘制（Layer 2）。
 *
 * 绘制顺序：
 * 1. 笔记背景（整行宽度矩形）
 * 2. 逐字符高亮矩形（RoundRect）
 * 3. 逐字符下划线（Line）
 */
private val reusableHighlightRect = RectF()

private fun drawAnnotationBackgrounds(
    canvas: Canvas,
    textPage: TextPage,
    pageProvider: ContinuousPageProvider,
) {
    val chapterIndex = textPage.chapterIndex
    val textChapter = resolveTextChapterForDraw(pageProvider, chapterIndex) ?: return
    val annotationsMap = textChapter.annotations
    if (annotationsMap.isEmpty()) return

    val textLines = textPage.textLines
    val lineCount = textLines.size
    scratchNoteIds.clear()

    for (index in 0 until lineCount) {
        val textLine = textLines[index]
        // 图片行和分隔线行不含可选中文本字符，跳过
        if (textLine.isImage || textLine.isLine) continue

        val tags = fillLineTags(
            sourceTags = annotationsMap[textLine.paragraphIndex],
            lineStartOffset = textLine.charStartOffset,
            lineEndOffset = textLine.charEndOffset,
            out = scratchAnnotationLineTags,
        )
        if (tags.isEmpty()) continue

        val marginTop = if (index > 0) (textLines[index - 1].lineBottom - textLine.lineTop).toInt().coerceAtLeast(0) else 0
        val marginBottom = if (index < lineCount - 1) (textLine.lineBottom - textLines[index + 1].lineTop).toInt().coerceAtLeast(0) else 0

        // 1. 笔记背景 + 图标（行跨度，空行回退全页宽——对齐 ContentTextView.tryDrawNote）
        tags.firstOrNull { it.name == "note" }?.let { noteTag ->
            val colorStr = noteTag.paramsPairs().firstOrNull { it.first == "color" }
                ?.second ?: RenderResources.NOTE_DEFAULT_COLOR_HEX
            RenderResources.noteBgPaint.color = colorStr.toColor() ?: RenderResources.resolved.noteFallback
            RenderResources.noteBgPaint.alpha = RenderResources.NOTE_BG_ALPHA

            val span = textLine.textChars.visualSpan()
            canvas.drawRect(
                span?.first ?: 0f, textLine.lineTop - marginTop / 2f,
                span?.second ?: ChapterProvider.viewWidth.toFloat(),
                textLine.lineBottom + marginBottom / 2f,
                RenderResources.noteBgPaint
            )

            // 笔记图标——锚定阅读方向起点（同 ContentTextView.tryDrawNote / R1 N1-a）
            if (!scratchNoteIds.contains(noteTag.uuid)) {
                RenderResources.noteIconBmp?.let { noteIcon ->
                    // M6：方向判定收敛为 isRtl（统一引擎下文本字符 renderGroup 恒 ≥1，
                    // 不能再用 renderGroup>0 推断方向，否则 LTR 行图标误贴右缘）
                    val lineRtl = textLine.isRtl
                    val iconDiameter = 2 * RenderResources.dp12
                    val iconLeft = when {
                        span == null -> 0f                        // 空行兜底，维持旧行为
                        lineRtl -> span.second - iconDiameter     // RTL：贴右缘
                        else -> span.first                        // LTR：贴左缘
                    }
                    val iconTop = textLine.lineTop - RenderResources.dp12
                    RenderResources.noteCirclePaint.color = colorStr.toColor() ?: RenderResources.resolved.noteFallback
                    canvas.drawCircle(
                        iconLeft + RenderResources.dp12,
                        iconTop + RenderResources.dp12,
                        RenderResources.dp12,
                        RenderResources.noteCirclePaint
                    )
                    RenderResources.noteIconRect.set(
                        iconLeft + RenderResources.dp6, iconTop + RenderResources.dp6,
                        iconLeft + 3 * RenderResources.dp6, iconTop + 3 * RenderResources.dp6
                    )
                    canvas.drawBitmap(noteIcon, null, RenderResources.noteIconRect, null)
                    scratchNoteIds.add(noteTag.uuid)
                }
            }
        }

        var hasHighlightOrUnderline = false
        for (i in 0 until tags.size) {
            val name = tags[i].name
            if (name == "highlight" || name == "underline") {
                hasHighlightOrUnderline = true
                break
            }
        }
        if (!hasHighlightOrUnderline) continue

        // 2. 逐字符绘制高亮背景和下划线
        var textOnlyIdx = 0
        textLine.textChars.forEachIndexed { _, ch ->
            // 文本口径（图片占数组位不占文本位，M2-③）：标签区间匹配专用
            val textIdx = textOnlyIdx
            if (!ch.isImage) textOnlyIdx += ch.charData.length
            val charIndex = textLine.charStartOffset + textIdx
            for (tag in tags) {
                if (tag.start <= charIndex && charIndex < tag.end) {
                    when (tag.name) {
                        "highlight" -> {
                            val colorStr = tag.paramsPairs()
                                .firstOrNull { it.first == "color" }?.second
                            RenderResources.highlightPaint.color =
                                colorStr?.toColor() ?: RenderResources.resolved.highlightFallback
                            reusableHighlightRect.set(
                                ch.start - 1f,
                                textLine.lineTop - 10f,
                                ch.end + 1f,
                                textLine.lineBottom + 10f
                            )
                            canvas.drawRoundRect(
                                reusableHighlightRect,
                                1f, 1f, RenderResources.highlightPaint
                            )
                        }
                        "underline" -> {
                            val colorStr = tag.paramsPairs()
                                .firstOrNull { it.first == "color" }?.second
                            RenderResources.underlinePaint.color =
                                colorStr?.toColor() ?: RenderResources.resolved.underlineFallback
                            RenderResources.underlinePaint.strokeWidth = 3f
                            canvas.drawLine(
                                ch.start, textLine.lineBottom,
                                ch.end, textLine.lineBottom,
                                RenderResources.underlinePaint
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 初始定位超时放弃窗口（F3）：章节解析通常亚秒级，5s 已覆盖低端机慢解析；
 *  超时后接受现状解除写回门控，避免"永不写回"拖垮正常的位置保存 */
private const val INITIAL_POSITION_TIMEOUT_MS = 5_000L

/**
 * 自动阅读滚动驱动适配器（方案 §6）：匀速 scrollBy + 进度环取值 + 平均字宽测量。
 * mergedPages 经 rememberUpdatedState 供给，避免持有过期列表。
 */
private class AutoReadScrollAdapterImpl(
    private val lazyListState: LazyListState,
    private val mergedPagesProvider: () -> List<ContinuousPageProvider.MergedPageItem>,
    private val chapterSizeProvider: () -> Int,
) : AutoReadScrollAdapter {

    private var lastPxPerChar = 0f

    override suspend fun scrollByPx(px: Float): Boolean {
        if (px > 0f) lazyListState.scrollBy(px)
        if (lazyListState.canScrollForward) return true
        // 列表已见底：仅当末页确属全书最后一章末页时才算书末（与 LazyColumn "end_of_book"
        // 尾项条件一致）；否则是下一章分页未就绪、mergedPages 尚未增长，返回 true 等待内容
        // 到位后继续推进，避免章节边界处误停（代码审查 FIX-A）
        val last = mergedPagesProvider().lastOrNull() ?: return true
        return !(last.isChapterEnd && last.chapterIndex >= chapterSizeProvider() - 1)
    }

    override fun viewportHeightPx(): Float {
        val info = lazyListState.layoutInfo
        return (info.viewportEndOffset - info.viewportStartOffset).toFloat()
    }

    override fun verticalPxPerChar(): Float {
        val viewport = viewportHeightPx()
        if (viewport <= 0f) return lastPxPerChar
        val page = mergedPagesProvider().getOrNull(lazyListState.firstVisibleItemIndex)?.page ?: return lastPxPerChar
        var chars = 0
        page.textLines.forEach { line -> chars += line.textChars.size }
        if (chars > 0) lastPxPerChar = viewport / chars   //每字垂直步进=视口高/屏字数：整屏耗时=屏字数/速度×60s，与覆盖模式一致（真机验收修订）
        return lastPxPerChar
    }

    /** 一页一圈：当前 item 滚过比例（item 即合并页，与翻页模式进度环语义对齐，方案 §7.3） */
    override fun pageProgressFraction(): Float {
        val viewport = viewportHeightPx()
        if (viewport <= 0f) return 0f
        return lazyListState.firstVisibleItemScrollOffset / viewport
    }
}
