package com.wxn.reader.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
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

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SetupNavGraph(startDestination: String) {
    val navController : NavHostController = LocalNavController.current
    val context = LocalContext.current
    val appPrefsUtil = remember(context) { AppPreferencesUtil(context.applicationContext) }
    LaunchedEffect(appPrefsUtil) {
        appPrefsUtil.appPrefsFlow
            .map {
                BookOpenAnimationStyle.fromKey(it.bookOpenAnimationStyle) to
                    BookOpenAnimationSpeed.fromKey(it.bookOpenAnimationSpeed)
            }
            .distinctUntilChanged()
            .collect { (style, speed) ->
                BookTransitionState.animationStyle = style
                BookTransitionState.animationSpeed = speed
            }
    }
    SharedTransitionLayout {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
            NavHost(
                navController = navController,
                startDestination = startDestination
            ) {
                composable(
                    route = Screens.GettingStartedScreen.route,
                    exitTransition = { ExitTransition.None }
                ) {
                    GettingStartedScreen()
                }
                composable(
                    route = Screens.HomeScreen.route,
                    enterTransition = { fadeIn(animationSpec = tween(M3Motion.Duration.LONG, easing = M3Motion.EmphasizedDecelerate)) },
                    exitTransition = { ExitTransition.None },
                    popEnterTransition = { EnterTransition.None },
                ) {
                    CompositionLocalProvider(LocalAnimatedContentScope provides this) {
                        HomeScreen()
                    }
                }
                composable(
                    route = Screens.MainReaderScreen.route + "/{bookId}/{bookUri}/{coverImage}/{title}/{author}",
                    enterTransition = { EnterTransition.None },
                    exitTransition = { ExitTransition.None },
                    popExitTransition = { ExitTransition.None },
                ) {
                    CompositionLocalProvider(LocalAnimatedContentScope provides this) {
                        MainReadScreen()
                    }
                }
        composable(
            route = Screens.PdfReaderScreen.route + "/{bookId}/{bookUri}",
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popExitTransition = { ExitTransition.None },
        ) {
            CompositionLocalProvider(LocalAnimatedContentScope provides this) {
                PdfReaderScreen()
            }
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