package com.wxn.reader.presentation.home.overview.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wxn.base.bean.Book
import com.wxn.reader.R
import com.wxn.reader.data.dto.FileType
import com.wxn.reader.data.dto.FileType.Companion.stringToFileType
import com.wxn.reader.data.model.RecentToggle
import com.wxn.reader.navigation.CoverSlotPriority
import com.wxn.reader.navigation.sharedBookCoverBounds
import com.wxn.reader.presentation.sharedComponents.BookCover

@Composable
fun RecentBooksSection(
    books: List<Book>,
    currentToggle: RecentToggle,
    onToggleSelected: (RecentToggle) -> Unit,
    onOpenBook: (Book) -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(currentToggle.labelRes),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Surface(
                onClick = { onToggleSelected(nextRecentToggle(currentToggle)) },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = stringResource(currentToggle.labelRes),
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(nextRecentToggle(currentToggle).labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        if (books.isEmpty() && isLoading) {
            Box(
                modifier = Modifier
                    .height(152.dp)
                    .fillMaxWidth(),
            )
        } else if (books.isEmpty()) {
            Box(
                modifier = Modifier
                    .height(152.dp)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(currentToggle.emptyStateRes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp, horizontal = 20.dp),
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(items = books, key = { it.id }) { book ->
                    RecentBookCover(book = book, onClick = { onOpenBook(book) })
                }
            }
        }
    }
}

private val RecentCoverBottomScrimBrush = Brush.verticalGradient(
    colors = listOf(
        Color.Transparent,
        Color.Black.copy(alpha = 0.58f),
    )
)

@Composable
private fun RecentBookCover(book: Book, onClick: () -> Unit) {
    val formatLabel = resolveBookFormatLabel(book)
    val normalizedFraction = (book.progress.takeIf { it.isFinite() } ?: 0f).div(100f).coerceIn(0f, 1f)
    val progressPercent = (normalizedFraction * 100f).toInt().coerceIn(0, 100)
    val showProgress = progressPercent >= 1
    val coverRectRef = androidx.compose.runtime.remember(book.id) { object { var rect: androidx.compose.ui.geometry.Rect? = null } }
    Column(
        modifier = Modifier
            .width(96.dp)
            .clickable(onClick = {
                com.wxn.reader.navigation.BookTransitionState.prepareOpen(
                    bookId = book.id,
                    coverPath = book.coverImage,
                    title = book.title,
                    fileType = book.fileType,
                    filePath = book.filePath,
                    sourceRect = coverRectRef.rect,
                )
                onClick()
            })
            .padding(bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .width(96.dp)
                .height(144.dp)
                .sharedBookCoverBounds(
                    bookId = book.id,
                    slotPriority = CoverSlotPriority.RECENT,
                    onBoundsUpdated = { coverRectRef.rect = it },
                )
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            BookCover(
                coverImage = book.coverImage,
                title = book.title,
                author = book.author,
                isAudiobook = stringToFileType(book.fileType) == FileType.AUDIOBOOK,
                modifier = Modifier.fillMaxSize(),
                bookSource = book.source,
                shape = RoundedCornerShape(18.dp),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(RecentCoverBottomScrimBrush),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.62f),
                    contentColor = Color.White,
                ) {
                    Text(
                        text = formatLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 11.sp,
                        ),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
                if (showProgress) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                        contentColor = Color.White,
                    ) {
                        Text(
                            text = "${progressPercent}%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 11.sp,
                            ),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = book.title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

private val RecentToggle.labelRes: Int
    get() = when (this) {
        RecentToggle.READ -> R.string.recently_read
        RecentToggle.ADDED -> R.string.recently_added
        RecentToggle.FAVORITE -> R.string.recently_favorited
    }

private val RecentToggle.emptyStateRes: Int
    get() = when (this) {
        RecentToggle.READ -> R.string.no_recent_read_books
        RecentToggle.ADDED -> R.string.no_recent_added_books
        RecentToggle.FAVORITE -> R.string.no_favorite_books
    }

private fun nextRecentToggle(current: RecentToggle): RecentToggle {
    return when (current) {
        RecentToggle.READ -> RecentToggle.ADDED
        RecentToggle.ADDED -> RecentToggle.FAVORITE
        RecentToggle.FAVORITE -> RecentToggle.READ
    }
}
