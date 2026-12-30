package com.wxn.reader.presentation.home.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.wxn.reader.data.model.AppPreferences
import com.wxn.base.bean.Book
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.presentation.home.HomeViewModel

@Composable
fun ListLayout(
    clearSearch: () -> Unit,
    selectionMode: Boolean,
    toggleSelection: (Book) -> Unit,
    viewModel: HomeViewModel,
    isLoading: Boolean,
    appPreferences: AppPreferences,
    openBook: (Book) -> Unit,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp = 0.dp,
    listState: LazyListState = rememberLazyListState(),
) {
    val navController: NavHostController = LocalNavController.current
    val context = LocalContext.current
    val isAddingBook by viewModel.isAddingBooks.collectAsState()
    val books by viewModel.books.collectAsStateWithLifecycle()

    val selectedBooks by viewModel.selectedBooks.collectAsStateWithLifecycle()
    val selectedBookIds = remember(selectedBooks) { selectedBooks.mapTo(HashSet()) { it.id } }

    LazyColumn(
        state = listState,
        userScrollEnabled = !isAddingBook,
        contentPadding = PaddingValues(
            start = 16.dp,
            top = 16.dp + topPadding,
            end = 16.dp,
            bottom = 16.dp + bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(
            count = books.size,
            key = { index -> books.getOrNull(index)?.id ?: index },
            contentType = { "book_list_item" },
        ) { index ->
            val book = books[index] ?: return@items
            val isSelected = book.id in selectedBookIds

            Box(
                modifier = Modifier.animateItem()
            ) {
                BookListCard(
                    book = book,
                    openBook = openBook,
                    updateLastOpened = {
                        viewModel.updateLastOpened(book.id)
                    },
                    selected = isSelected,
                    selectionMode = selectionMode,
                    toggleSelection = {
                        toggleSelection(it)
                    },
                    isLoading = isLoading,
                    appPreferences = appPreferences,
                    viewModel = viewModel
                )
            }
        }
    }
}


