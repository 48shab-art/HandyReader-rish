package com.wxn.reader.presentation.home.overview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.base.bean.Book
import com.wxn.reader.R
import com.wxn.reader.presentation.home.components.TopHeaderScrollFade
import com.wxn.reader.presentation.home.overview.components.HeatmapCard
import com.wxn.reader.presentation.home.overview.components.HeroReadingCard
import com.wxn.reader.presentation.home.overview.components.RecentBooksSection
import com.wxn.reader.ui.theme.LocalAmoledBlack

/****
 * 首页Tab页面
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeOverviewPanel(
    contentPadding: PaddingValues,
    onOpenBook: (Book) -> Unit,
    onListenBook: (Book) -> Unit = onOpenBook,
    onImportClick: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    activeAudioBookId: Long = -1L,
    isAudioPlaying: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
    extraBottomPadding: Dp = 0.dp,
    showRecentlyRead: Boolean = true,
    showReadingHabits: Boolean = true,
    showGreeting: Boolean = false,
    viewModel: HomeOverviewViewModel = hiltViewModel(),
) {
    val heroBook by viewModel.heroBook.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.CREATED)
    val recentBooks by viewModel.recentBooks.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.CREATED)
    val recentToggle by viewModel.recentToggle.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.CREATED)
    val heatmapData by viewModel.heatmapData.collectAsStateWithLifecycle()
    val isInitialLoading by viewModel.isInitialLoading.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.CREATED)
    val layoutDirection = LocalLayoutDirection.current
    val density = LocalDensity.current
    val isAmoled = LocalAmoledBlack.current
    val navBarBottom = WindowInsets.navigationBarsIgnoringVisibility.asPaddingValues().calculateBottomPadding()
    val statusBarInsets = WindowInsets.statusBarsIgnoringVisibility
    val displayCutoutInsets = WindowInsets.displayCutout
    val topInsets = remember(statusBarInsets, displayCutoutInsets) {
        statusBarInsets.union(displayCutoutInsets)
    }
    val statusBarTop = topInsets.asPaddingValues().calculateTopPadding()
    val headerTop = contentPadding.calculateTopPadding().coerceAtLeast(statusBarTop + 64.dp)
    val bottomContentPadding = (contentPadding.calculateBottomPadding() + 48.dp)
        .coerceAtLeast(156.dp + navBarBottom) + extraBottomPadding

    val greetingText = remember(showGreeting) {
        if (!showGreeting) {
            ""
        } else {
            when (java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)) {
                in 5..11 -> "Good morning"
                in 12..16 -> "Good afternoon"
                in 17..20 -> "Good evening"
                else -> "Good night"
            }
        }
    }

    val collapseRangePx = with(density) { 52.dp.toPx() }
    val collapseProgress by remember(listState, collapseRangePx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
            }
        }
    }
    val scrollFadeAlpha by remember {
        derivedStateOf { ((collapseProgress - 0.08f) / 0.52f).coerceIn(0f, 1f) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isInitialLoading) {
            HomeOverviewSkeleton(
                topPadding = statusBarTop + 8.dp,
                startPadding = contentPadding.calculateStartPadding(layoutDirection),
                endPadding = contentPadding.calculateEndPadding(layoutDirection),
                bottomPadding = bottomContentPadding,
                isAmoled = isAmoled,
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                flingBehavior = com.wxn.reader.navigation.rememberConfiguredFlingBehavior(),
                contentPadding = PaddingValues(
                    start = contentPadding.calculateStartPadding(layoutDirection),
                    top = statusBarTop + 8.dp,
                    end = contentPadding.calculateEndPadding(layoutDirection),
                    bottom = bottomContentPadding,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "home_large_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(start = 20.dp, end = 72.dp, top = 4.dp, bottom = 2.dp)
                            .graphicsLayer {
                                alpha = (1f - collapseProgress * 1.45f).coerceIn(0f, 1f)
                                translationY = -collapseProgress * 8.dp.toPx()
                            },
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (showGreeting && greetingText.isNotBlank()) {
                            Text(
                                text = greetingText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        Text(
                            text = stringResource(R.string.home),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 32.sp,
                                lineHeight = 38.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp,
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                        )
                    }
                }

                item(key = "home_hero") {
                    val isAudioActiveForHero = heroBook != null && activeAudioBookId > 0L && heroBook?.id == activeAudioBookId
                    HeroReadingCard(
                        book = heroBook,
                        isLoading = false,
                        onOpenBook = onOpenBook,
                        onListenBook = onListenBook,
                        onImportClick = onImportClick,
                        isAudioActiveForBook = isAudioActiveForHero,
                        isAudioPlayingForBook = isAudioActiveForHero && isAudioPlaying,
                    )
                }

                if (showRecentlyRead) {
                    item(key = "home_recent") {
                        RecentBooksSection(
                            books = recentBooks,
                            isLoading = false,
                            currentToggle = recentToggle,
                            onToggleSelected = viewModel::updateRecentToggle,
                            onOpenBook = onOpenBook,
                        )
                    }
                }

                if (showReadingHabits) {
                    item(key = "home_heatmap") {
                        HeatmapCard(
                            readingActivities = heatmapData,
                            windowStartMillis = viewModel.heatmapWindowStart,
                            onClick = onNavigateToStatistics,
                        )
                    }
                }
            }
        }

        if (!isInitialLoading && scrollFadeAlpha > 0.001f) {
            TopHeaderScrollFade(
                fadeHeight = headerTop + 10.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        alpha = scrollFadeAlpha
                    },
            )
        }
    }
}

@Composable
private fun HomeOverviewSkeleton(
    topPadding: Dp,
    startPadding: Dp,
    endPadding: Dp,
    bottomPadding: Dp,
    isAmoled: Boolean,
) {
    val blockColor = if (isAmoled) {
        Color(0xFF101014)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(
                start = startPadding,
                top = topPadding,
                end = endPadding,
                bottom = bottomPadding,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .padding(start = 20.dp, end = 72.dp, top = 4.dp, bottom = 2.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = stringResource(R.string.home),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 32.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
            )
        }

        // Hero card silhouette (28dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(196.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(blockColor),
        )

        // Recent section header + 3 horizontal cover silhouettes (18dp)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .width(124.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(blockColor),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .height(144.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(blockColor),
                    )
                }
            }
        }

        // Reading Habits card silhouette (28dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(180.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(blockColor),
        )

        Spacer(modifier = Modifier.height(8.dp))
    }
}
