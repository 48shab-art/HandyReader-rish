package com.wxn.reader.presentation.lookuphistory

import android.media.AudioManager
import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle.Companion.Italic
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.wxn.reader.R
import com.wxn.reader.data.model.DictDefinition
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.LocalAmoledBlack
import kotlinx.coroutines.delay

private enum class AudioPlaybackState { IDLE, LOADING, PLAYING, ERROR }

private fun lookupInnerSegmentShape(index: Int, count: Int): RoundedCornerShape = when {
    count <= 1 -> RoundedCornerShape(20.dp)
    index == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
    else -> RoundedCornerShape(4.dp)
}

@Composable
fun LookupHistoryCardComposable(
    card: LookupHistoryCard,
    modifier: Modifier = Modifier,
    onRetryDefinition: (LookupHistoryCard) -> Unit = {}
) {
    val context = LocalContext.current
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var playbackState by remember { mutableStateOf(AudioPlaybackState.IDLE) }
    var volumeToggle by remember { mutableIntStateOf(0) }
    val isAmoled = LocalAmoledBlack.current
    val cardColor = if (isAmoled) Color(0xFF101014) else MaterialTheme.colorScheme.surfaceContainerLow
    val subCardColor = if (isAmoled) Color(0xFF18181E) else MaterialTheme.colorScheme.surfaceContainer

    LaunchedEffect(playbackState) {
        if (playbackState == AudioPlaybackState.PLAYING) {
            while (true) {
                delay(300)
                volumeToggle = (volumeToggle + 1) % 3
            }
        }
    }

    LaunchedEffect(card.word) {
        mediaPlayer?.release()
        mediaPlayer = null
        playbackState = AudioPlaybackState.IDLE
    }

    DisposableEffect(Unit) {
        onDispose {
            mediaPlayer?.release()
            mediaPlayer = null
        }
    }

    val audioUrl = card.wordResult?.phonetics?.firstOrNull { it.hasAudio }?.audio

    val onPlayAudio: (String) -> Unit = { url ->
        when (playbackState) {
            AudioPlaybackState.LOADING -> {}
            AudioPlaybackState.PLAYING -> {
                mediaPlayer?.release()
                mediaPlayer = null
                playbackState = AudioPlaybackState.IDLE
            }
            AudioPlaybackState.IDLE,
            AudioPlaybackState.ERROR -> {
                playbackState = AudioPlaybackState.LOADING
                mediaPlayer?.release()
                mediaPlayer = MediaPlayer().apply {
                    setDataSource(context, android.net.Uri.parse(url))
                    setAudioStreamType(AudioManager.STREAM_MUSIC)
                    setOnPreparedListener {
                        start()
                        playbackState = AudioPlaybackState.PLAYING
                    }
                    setOnCompletionListener {
                        playbackState = AudioPlaybackState.IDLE
                    }
                    setOnErrorListener { _, _, _ ->
                        playbackState = AudioPlaybackState.ERROR
                        true
                    }
                    prepareAsync()
                }
            }
        }
    }

    Surface(
        modifier = modifier,
        color = cardColor,
        shadowElevation = 0.dp,
        shape = RoundedCornerShape(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = card.word,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )

            if (!card.wordResult?.phonetic.isNullOrBlank() || !audioUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!card.wordResult?.phonetic.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            shadowElevation = 0.dp,
                        ) {
                            Text(
                                text = card.wordResult!!.phonetic!!,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (!audioUrl.isNullOrBlank()) {
                        Surface(
                            onClick = {
                                if (playbackState != AudioPlaybackState.LOADING) {
                                    onPlayAudio(audioUrl)
                                }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = if (playbackState == AudioPlaybackState.ERROR) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            shadowElevation = 0.dp,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                when (playbackState) {
                                    AudioPlaybackState.LOADING -> {
                                        ExpressiveLoadingIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    AudioPlaybackState.PLAYING -> {
                                        Icon(
                                            imageVector = when (volumeToggle) {
                                                0 -> Icons.Default.VolumeUp
                                                1 -> Icons.Default.VolumeDown
                                                else -> Icons.Default.VolumeMute
                                            },
                                            contentDescription = stringResource(R.string.cd_play_pronunciation),
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    AudioPlaybackState.ERROR -> {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = stringResource(R.string.cd_retry),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    AudioPlaybackState.IDLE -> {
                                        Icon(
                                            imageVector = Icons.Default.VolumeUp,
                                            contentDescription = stringResource(R.string.cd_play_pronunciation),
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            when {
                card.wordResult != null && card.wordResult.definitions.isNotEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        card.wordResult.definitions.forEachIndexed { index, definition ->
                            DefinitionItem(
                                definition = definition,
                                shape = lookupInnerSegmentShape(index, card.wordResult.definitions.size),
                                containerColor = subCardColor,
                            )
                        }
                    }
                }

                card.isLoadingDefinition -> {
                    ExpressiveLoadingIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                card.fetchFailed -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "\u2014",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = { onRetryDefinition.invoke(card) }) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.dict_retry))
                        }
                    }
                }

                else -> {
                    Text(
                        text = "\u2014",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            val synonyms = card.wordResult?.synonyms.orEmpty()
            if (synonyms.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                WordGroupLabel(stringResource(R.string.synonyms), synonyms)
            }

            val antonyms = card.wordResult?.antonyms.orEmpty()
            if (antonyms.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                WordGroupLabel(stringResource(R.string.antonyms), antonyms)
            }

            if (card.positions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.book_positions),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    card.positions.forEachIndexed { index, position ->
                        PositionItem(
                            position = position,
                            word = card.word,
                            shape = lookupInnerSegmentShape(index, card.positions.size),
                            containerColor = subCardColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DefinitionItem(
    definition: DictDefinition,
    shape: RoundedCornerShape,
    containerColor: Color,
) {
    Surface(
        shape = shape,
        color = containerColor,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    shadowElevation = 0.dp,
                ) {
                    Text(
                        text = definition.partOfSpeech,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = definition.definition,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
            if (!definition.example.isNullOrBlank()) {
                Text(
                    text = "\u201C${definition.example}\u201D",
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun WordGroupLabel(label: String, words: List<String>) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            words.forEach { word ->
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    shadowElevation = 0.dp,
                ) {
                    Text(
                        text = word,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PositionItem(
    position: LookupHistoryPosition,
    word: String,
    shape: RoundedCornerShape,
    containerColor: Color,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = containerColor,
        shadowElevation = 0.dp,
        shape = shape,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Outlined.Book,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = position.bookTitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (position.sentenceText.isNotBlank()) {
                Text(
                    text = buildHighlightedSentence(position.sentenceText, word),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun buildHighlightedSentence(sentence: String, word: String): AnnotatedString {
    val highlightColor = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        val lowerSentence = sentence.lowercase()
        val lowerWord = word.lowercase()
        var startIndex = 0
        while (startIndex < lowerSentence.length) {
            val index = lowerSentence.indexOf(lowerWord, startIndex)
            if (index == -1) {
                append(sentence.substring(startIndex))
                break
            }
            append(sentence.substring(startIndex, index))
            withStyle(
                SpanStyle(
                    color = highlightColor,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(sentence.substring(index, index + word.length))
            }
            startIndex = index + word.length
        }
    }
}
