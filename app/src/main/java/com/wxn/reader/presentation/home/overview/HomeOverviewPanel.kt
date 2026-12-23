package com.wxn.reader.presentation.home.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.base.bean.Book
import com.wxn.reader.presentation.home.components.TopHeaderScrollFade
import com.wxn.reader.presentation.home.overview.components.HeatmapCard
import com.wxn.reader.presentation.home.overview.components.HeroReadingCard
import com.wxn.reader.presentation.home.overview.components.RecentBooksSection

/****
 * 首页Tab页面
 */
@Composable
fun HomeOverviewPanel(
    contentPadding: PaddingValues,
    onOpenBook: (Book) -> Unit,
    onImportClick: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    extraBottomPadding: Dp = 0.dp,
    viewModel: HomeOverviewViewModel = hiltViewModel(),
) {
    val heroBook by viewModel.heroBook.collectAsStateWithLifecycle()
    val recentBooks by viewModel.recentBooks.collectAsStateWithLifecycle()
    val recentToggle by viewModel.recentToggle.collectAsStateWithLifecycle()
    val heatmapData by viewModel.heatmapData.collectAsStateWithLifecycle()
    val isInitialLoading by viewModel.isInitialLoading.collectAsStateWithLifecycle()
    val layoutDirection = LocalLayoutDirection.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusBarTop = WindowInsets.statusBars.union(WindowInsets.displayCutout)
        .asPaddingValues().calculateTopPadding()
    val headerTop = contentPadding.calculateTopPadding().coerceAtLeast(statusBarTop + 64.dp)
    val bottomContentPadding = (contentPadding.calculateBottomPadding() + 32.dp)
        .coerceAtLeast(132.dp + navBarBottom) + extraBottomPadding

    Box(modifier = Modifier.fillMaxSize()) {
        if (isInitialLoading) {
            // Quiet theme-matched surface while first Room emission settles (prevents new-user flash)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                flingBehavior = com.wxn.reader.navigation.rememberConfiguredFlingBehavior(),
                contentPadding = PaddingValues(
                    start = contentPadding.calculateStartPadding(layoutDirection),
                    top = headerTop + 16.dp,
                    end = contentPadding.calculateEndPadding(layoutDirection),
                    bottom = bottomContentPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    HeroReadingCard(
                        book = heroBook,
                        isLoading = false,
                        onOpenBook = onOpenBook,
                        onImportClick = onImportClick,
                    )
                }

                item {
                    RecentBooksSection(
                        books = recentBooks,
                        isLoading = false,
                        currentToggle = recentToggle,
                        onToggleSelected = viewModel::updateRecentToggle,
                        onOpenBook = onOpenBook,
                    )
                }

                item {
                    HeatmapCard(
                        readingActivities = heatmapData,
                        windowStartMillis = viewModel.heatmapWindowStart,
                        onClick = onNavigateToStatistics,
                    )
                }
            }
        }

        TopHeaderScrollFade(
            fadeHeight = headerTop + 10.dp,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}
