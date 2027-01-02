package com.wxn.reader.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.launch
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.LocalOwnersProvider
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.wxn.reader.data.source.local.AppPreferencesUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.wxn.reader.presentation.audioBookReader.AudiobookReaderScreen
import com.wxn.reader.presentation.bookDetails.BookDetailsScreen
import com.wxn.reader.presentation.gettingStarted.GettingStartedScreen
import com.wxn.reader.presentation.home.HomeScreen
import com.wxn.reader.presentation.mainReader.MainReadScreen
import com.wxn.reader.presentation.notes.NotesScreenV2
import com.wxn.reader.presentation.pdfReader.PdfReaderScreen
import com.wxn.reader.presentation.settings.components.DeletedBooksScreen
import com.wxn.reader.presentation.settings.components.DownloadHistoryScreen
import com.wxn.reader.presentation.settings.components.FeedbackScreen
import com.wxn.reader.presentation.settings.components.GeneralSettings
import com.wxn.reader.presentation.settings.components.SpeakerScreen
import com.wxn.reader.presentation.settings.components.AboutAppScreen
import com.wxn.reader.presentation.settings.components.AudioEnginesVoicesScreen
import com.wxn.reader.presentation.settings.components.AudioMiniBarCoversScreen
import com.wxn.reader.presentation.settings.components.AudioOfflineManagerScreen
import com.wxn.reader.presentation.settings.components.AudioPlayerHighlightsScreen
import com.wxn.reader.presentation.shelves.ShelvesScreen
import com.wxn.reader.presentation.settings.components.ThemeScreen
import com.wxn.reader.presentation.sharedComponents.PremiumScreen
import com.wxn.reader.presentation.statistics.StatisticsScreen
import com.wxn.reader.presentation.ttsModels.TTSModelsListPage
import com.wxn.reader.presentation.fonts.FontManagementScreen
import com.wxn.reader.presentation.lookuphistory.LookupHistoryScreen
import com.wxn.reader.presentation.opds.OpdsBrowseScreen
import com.wxn.reader.presentation.opds.OpdsCatalogListScreen

@Composable
fun SetupNavGraph(
    startDestination: String,
    pendingNavRoute: String? = null,
    onPendingNavRouteConsumed: () -> Unit = {},
) {
    val navController : NavHostController = LocalNavController.current
    val context = LocalContext.current
    val appPrefsUtil = remember(context) { AppPreferencesUtil(context.applicationContext) }
    LaunchedEffect(appPrefsUtil) {
        appPrefsUtil.appPrefsFlow
            .map { BookOpenAnimationStyle.fromKey(it.bookOpenAnimationStyle) }
            .distinctUntilChanged()
            .collect { style ->
                BookTransitionState.animationStyle = style
            }
    }
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route.orEmpty()
    LaunchedEffect(pendingNavRoute, currentRoute) {
        val targetRoute = pendingNavRoute ?: return@LaunchedEffect
        if (currentRoute.isBlank()) return@LaunchedEffect
        onPendingNavRouteConsumed()
        if (currentRoute != targetRoute) {
            val alreadyInBackStack = runCatching {
                navController.getBackStackEntry(targetRoute)
            }.isSuccess
            navController.navigate(targetRoute) {
                if (alreadyInBackStack) {
                    popUpTo(targetRoute) { inclusive = true }
                }
                launchSingleTop = true
            }
        }
    }
    val isHomeRoute = currentRoute == Screens.HomeScreen.route
    val isReaderRoute = currentRoute.startsWith(Screens.MainReaderScreen.route) ||
        currentRoute.startsWith(Screens.PdfReaderScreen.route)
    val homeBackStackEntry = remember(currentBackStackEntry) {
        runCatching { navController.getBackStackEntry(Screens.HomeScreen.route) }.getOrNull()
    }
    val isHomeDirectlyBelowCurrent = remember(currentBackStackEntry, isHomeRoute) {
        !isHomeRoute &&
            navController.previousBackStackEntry?.destination?.route == Screens.HomeScreen.route
    }
    val homeSaveableStateHolder = rememberSaveableStateHolder()
    val subRouteDepthState = remember { SubRouteBackDepthState() }
    val isSubRouteDirectlyAboveHome = isHomeDirectlyBelowCurrent &&
        !isReaderRoute &&
        subRouteDepthState.activeCount > 0
    val fallbackRestore = remember { Animatable(0f) }

    LaunchedEffect(isHomeRoute, isSubRouteDirectlyAboveHome) {
        if (isHomeRoute) {
            androidx.compose.runtime.snapshotFlow { subRouteDepthState.pendingRestoreFromRecess }
                .collect { pending ->
                    if (pending > 0.001f) {
                        fallbackRestore.snapTo(pending.coerceIn(0f, 1f))
                        subRouteDepthState.pendingRestoreFromRecess = 0f
                        fallbackRestore.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        )
                    }
                }
        } else {
            subRouteDepthState.pendingRestoreFromRecess = 0f
            if (fallbackRestore.value > 0.001f || fallbackRestore.isRunning) {
                fallbackRestore.snapTo(0f)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Keep Home/Library/Mine visibly mounted directly behind any direct child route so
        // predictive-back drags reveal live content with zero flicker or empty Spacer frames.
        if (homeBackStackEntry != null && (isHomeRoute || isHomeDirectlyBelowCurrent)) {
            homeBackStackEntry.LocalOwnersProvider(homeSaveableStateHolder) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val recess = when {
                                isReaderRoute -> 0f
                                isSubRouteDirectlyAboveHome -> subRouteDepthState.currentSubRouteRecess()
                                isHomeRoute -> maxOf(
                                    fallbackRestore.value,
                                    subRouteDepthState.pendingRestoreFromRecess,
                                ).coerceIn(0f, 1f)
                                else -> 0f
                            }
                            if (recess > 0.0001f) {
                                val scale = 1f - recess * 0.055f
                                val parallaxDir = if (
                                    isSubRouteDirectlyAboveHome &&
                                    subRouteDepthState.isDraggingOrCommitting &&
                                    subRouteDepthState.swipeEdge == BackEventCompat.EDGE_RIGHT
                                ) {
                                    1f
                                } else {
                                    -1f
                                }
                                scaleX = scale
                                scaleY = scale
                                translationX = parallaxDir * recess * 18.dp.toPx()
                            } else {
                                scaleX = 1f
                                scaleY = 1f
                                translationX = 0f
                            }
                        }
                        .then(
                            if (!isHomeRoute) {
                                Modifier.clearAndSetSemantics {}
                            } else {
                                Modifier
                            }
                        ),
                ) {
                    HomeScreen(isActiveRoute = isHomeRoute)
                    // Subtle full-screen dim scrim synchronized with underneath recess (peaks ~0.24f, fades to 0f).
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val recess = when {
                                    isReaderRoute -> 0f
                                    isSubRouteDirectlyAboveHome -> subRouteDepthState.currentSubRouteRecess()
                                    isHomeRoute -> maxOf(
                                        fallbackRestore.value,
                                        subRouteDepthState.pendingRestoreFromRecess,
                                    ).coerceIn(0f, 1f)
                                    else -> 0f
                                }
                                alpha = (recess * 0.24f).coerceIn(0f, 0.24f)
                            }
                            .background(Color.Black),
                    )
                }
            }
        }

        CompositionLocalProvider(LocalSubRouteBackDepthState provides subRouteDepthState) {
        NavHost(
            navController = navController,
            startDestination = startDestination,
            enterTransition = {
                slideInHorizontally(
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                    initialOffsetX = { (it * 0.12f).toInt() },
                ) + fadeIn(animationSpec = tween(200))
            },
            exitTransition = {
                scaleOut(
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                    targetScale = 0.96f,
                ) + fadeOut(animationSpec = tween(180))
            },
            popEnterTransition = {
                scaleIn(
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                    initialScale = 0.94f,
                ) + fadeIn(animationSpec = tween(200))
            },
            popExitTransition = {
                scaleOut(
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                    targetScale = 0.88f,
                    transformOrigin = TransformOrigin(0.5f, 0.5f),
                ) + slideOutHorizontally(
                    animationSpec = tween(260, easing = FastOutSlowInEasing),
                    targetOffsetX = { (it * 0.14f).toInt() },
                )
            },
        ) {
            composable(
                route = Screens.GettingStartedScreen.route,
                exitTransition = { ExitTransition.None }
            ) {
                GettingStartedScreen()
            }
            composable(
                route = Screens.HomeScreen.route,
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None },
            ) {
                // HomeScreen is rendered persistently in the parent Box behind Reader routes.
                Spacer(modifier = Modifier.fillMaxSize())
            }
            composable(
                route = Screens.MainReaderScreen.route + "/{bookId}/{bookUri}/{coverImage}/{title}/{author}",
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None },
            ) {
                MainReadScreen()
            }
            composable(
                route = Screens.PdfReaderScreen.route + "/{bookId}/{bookUri}",
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None },
            ) {
                PdfReaderScreen()
            }
            googleFilesSubRoute(
                route = Screens.AudiobookReaderScreen.route + "/{bookId}/{bookUri}",
                navController = navController,
            ) {
                AudiobookReaderScreen()
            }
            googleFilesSubRoute(
                route = Screens.BookDetailsScreen.route + "/{bookId}/{bookUri}",
                navController = navController,
            ) {
                BookDetailsScreen()
            }
            googleFilesSubRoute(
                route = Screens.GeneralSettingsScreen.route,
                navController = navController,
            ) {
                GeneralSettings()
            }
            googleFilesSubRoute(
                route = Screens.ThemeScreen.route,
                navController = navController,
            ) {
                ThemeScreen()
            }
            googleFilesSubRoute(
                route = Screens.ShelvesScreen.route,
                navController = navController,
            ) {
                ShelvesScreen()
            }
            googleFilesSubRoute(
                route = Screens.DeletedBooksScreen.route,
                navController = navController,
            ) {
                DeletedBooksScreen()
            }
            googleFilesSubRoute(
                route = Screens.NotesScreen.route,
                navController = navController,
            ) {
                NotesScreenV2()
            }
            googleFilesSubRoute(
                route = Screens.StatisticsScreen.route,
                navController = navController,
            ) {
                StatisticsScreen()
            }
            googleFilesSubRoute(
                route = Screens.PremiumScreen.route,
                navController = navController,
            ) {
                PremiumScreen()
            }
            googleFilesSubRoute(
                route = Screens.TtsSetScreen.route,
                navController = navController,
            ) {
                SpeakerScreen()
            }
            googleFilesSubRoute(
                route = Screens.FeedbackScreen.route,
                navController = navController,
            ) {
                FeedbackScreen()
            }
            googleFilesSubRoute(
                route = Screens.DownloadHistoryScreen.route,
                navController = navController,
            ) {
                DownloadHistoryScreen()
            }
            googleFilesSubRoute(
                route = Screens.TTSModelsListPageScreen.route,
                navController = navController,
            ) {
                TTSModelsListPage()
            }
            googleFilesSubRoute(
                route = Screens.FontManagementScreen.route,
                navController = navController,
            ) {
                FontManagementScreen()
            }
            googleFilesSubRoute(
                route = Screens.LookupHistoryScreen.route,
                navController = navController,
            ) {
                LookupHistoryScreen()
            }
            googleFilesSubRoute(
                route = Screens.OpdsCatalogListScreen.route,
                navController = navController,
            ) {
                OpdsCatalogListScreen()
            }
            googleFilesSubRoute(
                route = Screens.OpdsBrowseScreen.route + "/{catalogId}",
                arguments = listOf(
                    navArgument("catalogId") { type = NavType.LongType }
                ),
                navController = navController,
            ) {
                OpdsBrowseScreen()
            }
            // ★ 同步方案 §7.2:备份与还原入口
            googleFilesSubRoute(
                route = Screens.BackupSettingsScreen.route,
                navController = navController,
            ) {
                com.wxn.reader.presentation.settings.backup.BackupSettingsScreen()
            }
            googleFilesSubRoute(
                route = Screens.AboutAppScreen.route,
                navController = navController,
            ) {
                AboutAppScreen()
            }
            googleFilesSubRoute(
                route = Screens.AudioEnginesVoicesScreen.route,
                navController = navController,
            ) {
                AudioEnginesVoicesScreen()
            }
            googleFilesSubRoute(
                route = Screens.AudioPlayerHighlightsScreen.route,
                navController = navController,
            ) {
                AudioPlayerHighlightsScreen()
            }
            googleFilesSubRoute(
                route = Screens.AudioMiniBarCoversScreen.route,
                navController = navController,
            ) {
                AudioMiniBarCoversScreen()
            }
            googleFilesSubRoute(
                route = Screens.AudioOfflineManagerScreen.route,
                navController = navController,
            ) {
                AudioOfflineManagerScreen()
            }
        }
        }
    }
}

internal class SubRouteBackDepthState {
    var activeCount by mutableIntStateOf(0)
    var enterProgress by mutableFloatStateOf(0f)
    var backProgress by mutableFloatStateOf(0f)
    var commitProgress by mutableFloatStateOf(0f)
    var swipeEdge by mutableIntStateOf(BackEventCompat.EDGE_LEFT)
    var isDraggingOrCommitting by mutableStateOf(false)
    var pendingRestoreFromRecess by mutableFloatStateOf(0f)
    var activeOwnerToken: Any? = null

    fun currentSubRouteRecess(): Float {
        val enter = enterProgress.coerceIn(0f, 1f)
        if (enter <= 0f) return 0f
        return if (isDraggingOrCommitting) {
            val p = backProgress.coerceIn(0f, 1f)
            val c = commitProgress.coerceIn(0f, 1f)
            val reveal = (p * 0.55f + (1f - p * 0.55f) * c).coerceIn(0f, 1f)
            (1f - reveal) * enter
        } else {
            enter
        }
    }
}

internal val LocalSubRouteBackDepthState = compositionLocalOf<SubRouteBackDepthState?> { null }

private fun NavGraphBuilder.googleFilesSubRoute(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    navController: NavHostController,
    content: @Composable () -> Unit,
) {
    composable(
        route = route,
        arguments = arguments,
        enterTransition = {
            slideInHorizontally(
                animationSpec = tween(240, easing = FastOutSlowInEasing),
                initialOffsetX = { (it * 0.20f).toInt() },
            )
        },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
    ) {
        val isDirectChildOfHome = remember {
            navController.previousBackStackEntry?.destination?.route == Screens.HomeScreen.route
        }
        GoogleFilesPredictiveBackContainer(
            onBack = { navController.popBackStack() },
            isDirectChildOfHome = isDirectChildOfHome,
            content = content,
        )
    }
}

@Composable
fun GoogleFilesPredictiveBackContainer(
    onBack: () -> Unit,
    isDirectChildOfHome: Boolean = true,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val latestOnBack by rememberUpdatedState(onBack)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val hostView = LocalView.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0
    val depthState = LocalSubRouteBackDepthState.current
    val ownerToken = remember { Any() }

    val maxShiftPx = with(density) { 24.dp.toPx() }
    val enterAnim = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }
    val commitProgress = remember { Animatable(0f) }
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var isCommitting by remember { mutableStateOf(false) }

    fun syncDepthState() {
        if (!isDirectChildOfHome || depthState == null || depthState.activeOwnerToken !== ownerToken) return
        val p = progress.value.coerceIn(0f, 1f)
        val c = commitProgress.value.coerceIn(0f, 1f)
        depthState.backProgress = p
        depthState.commitProgress = c
        depthState.swipeEdge = swipeEdge
        depthState.isDraggingOrCommitting = p > 0.001f || c > 0.001f || isCommitting
    }

    DisposableEffect(depthState, ownerToken, isDirectChildOfHome) {
        if (isDirectChildOfHome && depthState != null) {
            depthState.activeCount++
            depthState.activeOwnerToken = ownerToken
            depthState.pendingRestoreFromRecess = 0f
            depthState.enterProgress = enterAnim.value.coerceIn(0f, 1f)
            depthState.backProgress = progress.value.coerceIn(0f, 1f)
            depthState.commitProgress = commitProgress.value.coerceIn(0f, 1f)
            depthState.swipeEdge = swipeEdge
            depthState.isDraggingOrCommitting = progress.value > 0.001f || commitProgress.value > 0.001f || isCommitting
        }
        onDispose {
            if (isDirectChildOfHome && depthState != null) {
                if (depthState.activeOwnerToken === ownerToken) {
                    val exitingRecess = depthState.currentSubRouteRecess()
                    if (exitingRecess > 0.001f) {
                        depthState.pendingRestoreFromRecess = maxOf(
                            depthState.pendingRestoreFromRecess,
                            exitingRecess,
                        )
                    }
                    depthState.enterProgress = 0f
                    depthState.backProgress = 0f
                    depthState.commitProgress = 0f
                    depthState.swipeEdge = BackEventCompat.EDGE_LEFT
                    depthState.isDraggingOrCommitting = false
                    depthState.activeOwnerToken = null
                }
                depthState.activeCount = (depthState.activeCount - 1).coerceAtLeast(0)
            }
        }
    }

    LaunchedEffect(depthState, ownerToken, isDirectChildOfHome) {
        if (enterAnim.value < 1f) {
            enterAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
            ) {
                if (isDirectChildOfHome && depthState != null && depthState.activeOwnerToken === ownerToken) {
                    depthState.enterProgress = value.coerceIn(0f, 1f)
                }
            }
        }
        if (isDirectChildOfHome && depthState != null && depthState.activeOwnerToken === ownerToken) {
            depthState.enterProgress = 1f
        }
    }

    // Keep enabled independent of isCommitting so setting isCommitting=true never self-cancels commitProgress.
    PredictiveBackHandler(enabled = !isImeVisible) { progressFlow ->
        if (isCommitting) {
            try {
                progressFlow.collect {}
            } catch (_: CancellationException) {}
            return@PredictiveBackHandler
        }
        var committed = false
        try {
            progressFlow.collect { backEvent ->
                swipeEdge = backEvent.swipeEdge
                progress.snapTo(backEvent.progress.coerceIn(0f, 1f))
                syncDepthState()
            }
            committed = true
            isCommitting = true
            syncDepthState()
            scope.launch {
                try {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                    com.wxn.reader.util.ImeUtil.hideKeyboard(hostView)
                    commitProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
                    ) {
                        syncDepthState()
                    }
                    syncDepthState()
                    latestOnBack()
                } finally {
                    isCommitting = false
                    syncDepthState()
                }
            }
        } catch (_: CancellationException) {
            if (!committed && !isCommitting) {
                scope.launch {
                    progress.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
                    ) {
                        syncDepthState()
                    }
                    syncDepthState()
                }
            }
        }
    }

    // When the soft keyboard is visible, Back dismisses the IME first instead of shrinking/popping the page.
    BackHandler(enabled = isImeVisible) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        com.wxn.reader.util.ImeUtil.hideKeyboard(hostView)
    }

    val surfaceBg = MaterialTheme.colorScheme.background
    val useInnerScrim = !isDirectChildOfHome || depthState == null

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (!useInnerScrim) {
                        alpha = 0f
                        return@graphicsLayer
                    }
                    val e = enterAnim.value.coerceIn(0f, 1f)
                    val p = progress.value.coerceIn(0f, 1f)
                    val c = commitProgress.value.coerceIn(0f, 1f)
                    val recess = if (p > 0.001f || c > 0.001f || isCommitting) {
                        val reveal = (p * 0.55f + (1f - p * 0.55f) * c).coerceIn(0f, 1f)
                        (1f - reveal) * e
                    } else {
                        e
                    }
                    alpha = (recess * 0.24f).coerceIn(0f, 0.24f)
                }
                .background(Color.Black),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    val c = commitProgress.value.coerceIn(0f, 1f)
                    val dir = if (swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                    val scale = (1f - p * 0.12f) * (1f - c * 0.08f)
                    scaleX = scale
                    scaleY = scale
                    translationX = dir * p * maxShiftPx + dir * c * size.width * 0.92f
                    alpha = 1f
                    val cornerProgress = maxOf(p, c * 0.65f)
                    if (cornerProgress > 0.001f) {
                        shape = RoundedCornerShape((cornerProgress * 28f).coerceIn(0f, 28f).dp)
                        clip = true
                    } else {
                        clip = false
                    }
                }
                .background(surfaceBg),
        ) {
            content()
        }
    }
}

fun NavHostController.navigateToScreen(route: String) {
    this.navigate(route) {
        // Pop up to the start destination of the graph to
        // avoid building up a large stack of destinations
        // on the back stack as users select items
        popUpTo(this@navigateToScreen.graph.startDestinationId) {
            saveState = true
        }
        // Avoid multiple copies of the same destination when
        // reelecting the same item
        launchSingleTop = true
        // Restore state when reelecting a previously selected item
        restoreState = true
    }
}