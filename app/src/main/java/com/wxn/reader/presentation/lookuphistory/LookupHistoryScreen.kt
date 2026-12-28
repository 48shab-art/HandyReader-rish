package com.wxn.reader.presentation.lookuphistory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wxn.reader.R
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.presentation.home.components.HeaderCircleIconButton
import com.wxn.reader.presentation.sharedComponents.ExpressiveSubPageScaffold
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.LocalAmoledBlack

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LookupHistoryScreen(
    viewModel: LookupHistoryViewModel = hiltViewModel()
) {
    val navController = LocalNavController.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentPage by viewModel.currentPage.collectAsStateWithLifecycle()
    var showSortMenu by remember { mutableStateOf(false) }
    var showBookFilter by remember { mutableStateOf(false) }
    var showLangFilter by remember { mutableStateOf(false) }

    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isAmoled = LocalAmoledBlack.current
    val cardColor = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerLow

    ExpressiveSubPageScaffold(
        title = stringResource(R.string.lookup_history),
        onBack = { navController.navigateUp() },
        actions = {
            Box {
                HeaderCircleIconButton(
                    icon = Icons.Default.Sort,
                    contentDescription = stringResource(R.string.cd_sort),
                    onClick = { showSortMenu = true },
                )
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false },
                ) {
                    SortBy.entries.forEach { sortBy ->
                        DropdownMenuItem(
                            text = { Text(sortByLabel(sortBy)) },
                            onClick = {
                                viewModel.setSortBy(sortBy)
                                showSortMenu = false
                            },
                        )
                    }
                }
            }
        },
    ) { topContentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topContentPadding, bottom = navBottom + 32.dp)
        ) {
            FilterBar(
                uiState = uiState,
                onBookSelected = viewModel::selectBook,
                onLangSelected = viewModel::selectLang,
                showBookFilter = showBookFilter,
                onShowBookFilterChange = { showBookFilter = it },
                showLangFilter = showLangFilter,
                onShowLangFilterChange = { showLangFilter = it }
            )

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        ExpressiveLoadingIndicator()
                    }
                }

                uiState.error != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = cardColor,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.size(56.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.ErrorOutline,
                                            contentDescription = null,
                                            modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = uiState.error ?: stringResource(R.string.unknown_error),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                uiState.cards.isEmpty() -> {
                    EmptyState(cardColor = cardColor)
                }

                else -> {
                    LookupHistoryPager(
                        cards = uiState.cards,
                        currentPage = currentPage,
                        onPageChanged = viewModel::setCurrentPage,
                        totalCount = uiState.totalCount,
                        onRetryDefinition = viewModel::retryFetchDefinition
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState(
    cardColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardColor,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    shadowElevation = 0.dp,
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Translate,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.lookup_history_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.lookup_history_empty_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun TonalFilterPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        shadowElevation = 0.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun FilterBar(
    uiState: LookupHistoryUiState,
    onBookSelected: (Long?) -> Unit,
    onLangSelected: (Pair<String, String>?) -> Unit,
    showBookFilter: Boolean,
    onShowBookFilterChange: (Boolean) -> Unit,
    showLangFilter: Boolean,
    onShowLangFilterChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            TonalFilterPill(
                label = uiState.selectedBookId?.let { uiState.availableBooks[it] }
                    ?: stringResource(R.string.all_books),
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                selected = uiState.selectedBookId != null,
                onClick = { onShowBookFilterChange(true) },
                modifier = Modifier.fillMaxWidth(),
            )
            DropdownMenu(
                expanded = showBookFilter,
                onDismissRequest = { onShowBookFilterChange(false) }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.all_books)) },
                    onClick = { onBookSelected(null); onShowBookFilterChange(false) }
                )
                uiState.availableBooks.forEach { (id, title) ->
                    DropdownMenuItem(
                        text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        onClick = { onBookSelected(id); onShowBookFilterChange(false) }
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            TonalFilterPill(
                label = uiState.selectedLang?.second ?: stringResource(R.string.all_languages),
                icon = Icons.Outlined.Translate,
                selected = uiState.selectedLang != null,
                onClick = { onShowLangFilterChange(true) },
                modifier = Modifier.fillMaxWidth(),
            )
            DropdownMenu(
                expanded = showLangFilter,
                onDismissRequest = { onShowLangFilterChange(false) }
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.all_languages)) },
                    onClick = {
                        onLangSelected(null)
                        onShowLangFilterChange(false)
                    }
                )
                uiState.availableLangs.forEach { lang ->
                    DropdownMenuItem(
                        text = { Text(lang.second) },
                        onClick = {
                            onLangSelected(lang)
                            onShowLangFilterChange(false)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun sortByLabel(sortBy: SortBy): String {
    return when (sortBy) {
        SortBy.TIME_DESC -> stringResource(R.string.sort_by_time_desc)
        SortBy.TIME_ASC -> stringResource(R.string.sort_by_time_asc)
        SortBy.WORD_ASC -> stringResource(R.string.sort_by_word_asc)
        SortBy.WORD_DESC -> stringResource(R.string.sort_by_word_desc)
    }
}

@Composable
private fun LookupHistoryPager(
    cards: List<LookupHistoryCard>,
    currentPage: Int,
    onPageChanged: (Int) -> Unit,
    totalCount: Int,
    onRetryDefinition: (LookupHistoryCard) -> Unit = {}
) {
    val pagerState = rememberPagerState(
        initialPage = currentPage.coerceIn(0, (cards.size - 1).coerceAtLeast(0)),
        pageCount = { cards.size }
    )

    LaunchedEffect(pagerState.currentPage) {
        onPageChanged(pagerState.currentPage)
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { page ->
            if (page < cards.size) {
                LookupHistoryCardComposable(
                    card = cards[page],
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    onRetryDefinition = onRetryDefinition
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shadowElevation = 0.dp,
        ) {
            Text(
                text = "${pagerState.currentPage + 1} / $totalCount",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}
