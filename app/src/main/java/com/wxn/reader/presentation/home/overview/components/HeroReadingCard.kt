package com.wxn.reader.presentation.home.overview.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wxn.base.bean.Book
import com.wxn.reader.R
import com.wxn.reader.data.dto.FileType
import com.wxn.reader.data.dto.FileType.Companion.stringToFileType
import com.wxn.reader.data.dto.ReadingStatus
import com.wxn.reader.navigation.CoverSlotPriority
import com.wxn.reader.navigation.sharedBookCoverBounds
import com.wxn.reader.presentation.sharedComponents.BookCover
import com.wxn.reader.ui.theme.LocalAmoledBlack

internal fun resolveBookFormatLabel(book: Book): String {
    val fileType = stringToFileType(book.fileType)
    val decodedPath = Uri.decode(book.filePath).orEmpty()
    val ext = decodedPath
        .substringBefore('?')
        .substringBefore('#')
        .substringAfterLast('.', "")
        .lowercase()
    return when {
        fileType == FileType.MD || ext == "md" || ext == "markdown" -> "MD"
        fileType == FileType.AUDIOBOOK -> "AUDIO"
        fileType != FileType.UNKNOWN -> fileType.name
        ext.isNotBlank() && ext.length <= 5 -> ext.uppercase()
        else -> "BOOK"
    }
}

private fun formatCompactReadingTime(timeInMillis: Long): String {
    val totalMinutes = (timeInMillis / 60_000L).coerceAtLeast(0L)
    if (totalMinutes <= 0L) return ""
    val hours = totalMinutes / 60L
    val mins = totalMinutes % 60L
    return when {
        hours > 0L && mins > 0L -> "${hours}h ${mins}m"
        hours > 0L -> "${hours}h"
        else -> "${mins}m"
    }
}

@Composable
fun HeroReadingCard(
    book: Book?,
    onOpenBook: (Book) -> Unit,
    onListenBook: (Book) -> Unit = onOpenBook,
    onImportClick: () -> Unit,
    isAudioActiveForBook: Boolean = false,
    isAudioPlayingForBook: Boolean = false,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
) {
    val isAmoled = LocalAmoledBlack.current
    Card(
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        border = null,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        when {
            book != null -> HeroContent(
                book = book,
                onOpenBook = onOpenBook,
                onListenBook = onListenBook,
                isAudioActiveForBook = isAudioActiveForBook,
                isAudioPlayingForBook = isAudioPlayingForBook,
            )
            isLoading -> Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(196.dp)
            )
            else -> HeroEmptyState(onImportClick = onImportClick)
        }
    }
}

@Composable
private fun HeroEmptyState(onImportClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(52.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = null,
                modifier = Modifier.padding(14.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.import_first_book_desc),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onImportClick,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Text(stringResource(R.string.open_first_book))
        }
    }
}

@Composable
private fun HeroContent(
    book: Book,
    onOpenBook: (Book) -> Unit,
    onListenBook: (Book) -> Unit,
    isAudioActiveForBook: Boolean,
    isAudioPlayingForBook: Boolean,
) {
    val formatLabel = resolveBookFormatLabel(book)
    val isAudiobook = stringToFileType(book.fileType) == FileType.AUDIOBOOK
    val readingTimeText = formatCompactReadingTime(book.readingTime)
    val normalizedProgress = (book.progress.takeIf { it.isFinite() } ?: 0f).coerceIn(0f, 100f)
    val isFinished = book.readingStatus == ReadingStatus.FINISHED.value && normalizedProgress >= 99.5f
    val normalizedFraction = (normalizedProgress / 100f).coerceIn(0f, 1f)
    val progressPercent = if (isFinished) {
        100
    } else {
        normalizedProgress.toInt().coerceIn(0, 99)
    }

    val metadataText = buildString {
        append(formatLabel)
        if (isAudiobook) {
            val durationText = book.duration?.let { formatCompactReadingTime(it) }.orEmpty()
            if (readingTimeText.isNotEmpty() && durationText.isNotEmpty()) {
                append(" · ")
                append(readingTimeText)
                append(" / ")
                append(durationText)
            } else if (durationText.isNotEmpty()) {
                append(" · ")
                append(durationText)
            } else {
                append(" · ")
                append("${progressPercent}%")
            }
        } else if (isFinished) {
            append(" · ")
            append(stringResource(R.string.finished))
            if (readingTimeText.isNotEmpty()) {
                append(" · ")
                append(readingTimeText)
            }
        } else {
            append(" · ")
            append("${progressPercent}%")
            if (readingTimeText.isNotEmpty()) {
                append(" · ")
                append(readingTimeText)
            }
        }
    }

    val heroCoverRectRef = androidx.compose.runtime.remember(book.id) { object { var rect: androidx.compose.ui.geometry.Rect? = null } }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookCover(
            coverImage = book.coverImage,
            title = book.title,
            author = book.author,
            isAudiobook = isAudiobook,
            modifier = Modifier
                .width(104.dp)
                .height(156.dp)
                .sharedBookCoverBounds(
                    bookId = book.id,
                    slotPriority = CoverSlotPriority.HERO,
                    onBoundsUpdated = { heroCoverRectRef.rect = it },
                )
                .clip(RoundedCornerShape(16.dp))
                .clickable {
                    com.wxn.reader.navigation.BookTransitionState.prepareOpen(
                        bookId = book.id,
                        coverPath = book.coverImage,
                        title = book.title,
                        fileType = book.fileType,
                        filePath = book.filePath,
                        sourceRect = heroCoverRectRef.rect,
                    )
                    onOpenBook(book)
                },
            bookSource = book.source,
            shape = RoundedCornerShape(16.dp),
            showText = true,
            contentScale = ContentScale.Crop,
        )

        Spacer(Modifier.width(18.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = book.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (book.author.isNotBlank()) {
                Text(
                    text = book.author,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = metadataText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(6.dp))

            HeroProgressSection(book = book)

            Spacer(Modifier.height(10.dp))

            HeroActionRow(
                book = book,
                isAudioActiveForBook = isAudioActiveForBook,
                isAudioPlayingForBook = isAudioPlayingForBook,
                onOpenBook = onOpenBook,
                onListenBook = onListenBook,
            )
        }
    }
}

@Composable
private fun HeroProgressSection(book: Book) {
    val normalizedProgress = (book.progress.takeIf { it.isFinite() } ?: 0f).coerceIn(0f, 100f)
    val isFinished = book.readingStatus == ReadingStatus.FINISHED.value && normalizedProgress >= 99.5f
    if (isFinished) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Text(
                text = stringResource(R.string.finished),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        return
    }

    val fraction = (normalizedProgress / 100f).coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun HeroActionRow(
    book: Book,
    isAudioActiveForBook: Boolean,
    isAudioPlayingForBook: Boolean,
    onOpenBook: (Book) -> Unit,
    onListenBook: (Book) -> Unit,
) {
    val normalizedProgress = (book.progress.takeIf { it.isFinite() } ?: 0f).coerceIn(0f, 100f)
    val isFinished = book.readingStatus == ReadingStatus.FINISHED.value && normalizedProgress >= 99.5f
    val isAudiobook = stringToFileType(book.fileType) == FileType.AUDIOBOOK

    val buttonText = when {
        isFinished -> if (isAudiobook) R.string.listen_again else R.string.reread
        else -> if (isAudiobook) R.string.continue_listening else R.string.continue_reading
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = { onOpenBook(book) },
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier
                .weight(1f)
                .height(44.dp),
        ) {
            Icon(
                imageVector = if (isAudiobook) Icons.Rounded.PlayArrow else Icons.AutoMirrored.Rounded.MenuBook,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(buttonText),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(8.dp))

        val activePlaying = isAudioActiveForBook && isAudioPlayingForBook
        Surface(
            onClick = { onListenBook(book) },
            shape = CircleShape,
            color = if (activePlaying) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
            contentColor = if (activePlaying) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            },
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.size(44.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (activePlaying) Icons.Rounded.Pause else Icons.Rounded.Headphones,
                    contentDescription = stringResource(
                        if (isAudioActiveForBook) R.string.continue_listening else R.string.reader_action_listen
                    ),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
