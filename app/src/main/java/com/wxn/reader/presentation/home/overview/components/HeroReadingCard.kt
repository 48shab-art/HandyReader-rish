package com.wxn.reader.presentation.home.overview.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import com.wxn.reader.navigation.sharedBookCoverBounds
import com.wxn.reader.presentation.sharedComponents.BookCover
import com.wxn.reader.presentation.statistics.components.formatReadingTimeShort
import com.wxn.reader.ui.theme.WavyLinearProgressIndicator

@Composable
fun HeroReadingCard(
    book: Book?,
    onOpenBook: (Book) -> Unit,
    onImportClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
) {
    Card(
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        when {
            book != null -> HeroContent(book = book, onOpenBook = onOpenBook)
            isLoading -> Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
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
private fun HeroContent(book: Book, onOpenBook: (Book) -> Unit) {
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
            isAudiobook = stringToFileType(book.fileType) == FileType.AUDIOBOOK,
            modifier = Modifier
                .width(100.dp)
                .height(150.dp)
                .sharedBookCoverBounds(book.id)
                .clip(RoundedCornerShape(16.dp))
                .clickable { onOpenBook(book) },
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

            Spacer(Modifier.height(8.dp))

            HeroProgressSection(book = book)

            Spacer(Modifier.height(10.dp))

            HeroActionButton(book = book, onOpenBook = onOpenBook)
        }
    }
}

@Composable
private fun HeroProgressSection(book: Book) {
    val isFinished = book.readingStatus == ReadingStatus.FINISHED.ordinal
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

    val isAudiobook = stringToFileType(book.fileType) == FileType.AUDIOBOOK
    val progressLabel = if (isAudiobook) {
        val readingTimeText = formatReadingTimeShort(book.readingTime)
        val durationText = book.duration?.let { formatReadingTimeShort(it) }
        if (durationText != null) "$readingTimeText / $durationText" else readingTimeText
    } else {
        "${book.progress.toInt()}%"
    }

    Text(
        text = progressLabel,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
    Spacer(Modifier.height(6.dp))
    WavyLinearProgressIndicator(
        progress = (book.progress / 100f).coerceIn(0f, 1f),
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        strokeWidth = 4.5.dp,
        waveAmplitude = 2.2.dp,
        inactiveTrackHeight = 8.dp,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun HeroActionButton(book: Book, onOpenBook: (Book) -> Unit) {
    val isFinished = book.readingStatus == ReadingStatus.FINISHED.ordinal
    val isAudiobook = stringToFileType(book.fileType) == FileType.AUDIOBOOK
    val lastOpenedExists = book.lastOpened != null

    val buttonText = when {
        isFinished -> if (isAudiobook) R.string.listen_again else R.string.reread
        lastOpenedExists -> if (isAudiobook) R.string.continue_listening else R.string.continue_reading
        else -> if (isAudiobook) R.string.continue_listening else R.string.continue_reading
    }

    Button(
        onClick = { onOpenBook(book) },
        shape = CircleShape,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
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
}
