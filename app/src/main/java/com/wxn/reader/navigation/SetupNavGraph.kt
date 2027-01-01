package com.wxn.reader.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.LocalOwnersProvider
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.wxn.reader.data.source.local.AppPreferencesUtil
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
import com.wxn.reader.ui.theme.M3Motion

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
    val homeBackStackEntry = remember(currentBackStackEntry) {
        runCatching { navController.getBackStackEntry(Screens.HomeScreen.route) }.getOrNull()
    }
    val isHomeDirectlyBelowCurrent = remember(currentBackStackEntry, isHomeRoute) {
        !isHomeRoute &&
            navController.previousBackStackEntry?.destination?.route == Screens.HomeScreen.route
    }
    val homeSaveableStateHolder = rememberSaveableStateHolder()

    Box(modifier = Modifier.fillMaxSize()) {
        // Keep Home/Library/Mine visibly mounted directly behind any direct child route so
        // predictive-back drags reveal live content with zero flicker or empty Spacer frames.
        if (homeBackStackEntry != null && (isHomeRoute || isHomeDirectlyBelowCurrent)) {
            homeBackStackEntry.LocalOwnersProvider(homeSaveableStateHolder) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (!isHomeRoute) {
                                Modifier.clearAndSetSemantics {}
                            } else {
                                Modifier
                            }
                        ),
                ) {
                    HomeScreen(isActiveRoute = isHomeRoute)
                }
            }
        }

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
                ) + fadeOut(animationSpec = tween(200))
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
        composable(
            route = Screens.AudiobookReaderScreen.route + "/{bookId}/{bookUri}",
        ) {
            AudiobookReaderScreen()
        }
        composable(
            route = Screens.BookDetailsScreen.route + "/{bookId}/{bookUri}",
        ) {
            BookDetailsScreen()
        }
        composable(
            route = Screens.GeneralSettingsScreen.route,
        ) {
            GeneralSettings()
        }
        composable(
            route = Screens.ThemeScreen.route,
        ) {
            ThemeScreen()
        }
        composable(
            route = Screens.ShelvesScreen.route,
        ) {
            ShelvesScreen()
        }
        composable(
            route = Screens.DeletedBooksScreen.route,
        ) {
            DeletedBooksScreen()
        }

        composable(
            route = Screens.NotesScreen.route,
        ) {
            NotesScreenV2()
        }
        composable(
            route = Screens.StatisticsScreen.route,
        ) {
            StatisticsScreen()
        }
        composable(
            route = Screens.PremiumScreen.route,
        ) {
            PremiumScreen()
        }
        composable(
            route = Screens.TtsSetScreen.route,
        ) {
            SpeakerScreen()
        }
        composable(
            route = Screens.FeedbackScreen.route,
        ) {
            FeedbackScreen()
        }

        composable(
            route = Screens.DownloadHistoryScreen.route,
        ) {
            DownloadHistoryScreen()
        }
        composable(
            route = Screens.TTSModelsListPageScreen.route,
        ) {
            TTSModelsListPage()
        }
        composable(
            route = Screens.FontManagementScreen.route
        ) {
            FontManagementScreen()
        }

        composable(
            route = Screens.LookupHistoryScreen.route,
        ) {
            LookupHistoryScreen()
        }

        composable(
            route = Screens.OpdsCatalogListScreen.route
        ) {
            OpdsCatalogListScreen()
        }
        composable(
            route = Screens.OpdsBrowseScreen.route + "/{catalogId}",
            arguments = listOf(
                navArgument("catalogId") { type = NavType.LongType }
            )
        ) {
            OpdsBrowseScreen()
        }

        // ★ 同步方案 §7.2:备份与还原入口
        composable(
            route = Screens.BackupSettingsScreen.route,
        ) {
            com.wxn.reader.presentation.settings.backup.BackupSettingsScreen()
        }

        composable(
            route = Screens.AboutAppScreen.route,
        ) {
            AboutAppScreen()
        }

        composable(
            route = Screens.AudioEnginesVoicesScreen.route,
        ) {
            AudioEnginesVoicesScreen()
        }

        composable(
            route = Screens.AudioPlayerHighlightsScreen.route,
        ) {
            AudioPlayerHighlightsScreen()
        }

        composable(
            route = Screens.AudioMiniBarCoversScreen.route,
        ) {
            AudioMiniBarCoversScreen()
        }

        composable(
            route = Screens.AudioOfflineManagerScreen.route,
        ) {
            AudioOfflineManagerScreen()
        }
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