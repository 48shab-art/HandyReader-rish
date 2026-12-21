package com.wxn.reader.presentation.pdfReader

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import coil3.compose.AsyncImage
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.wxn.bookparser.parser.pdf.PdfTextCleaner
import com.wxn.reader.R
import com.wxn.reader.domain.repository.TranslateRepository
import com.wxn.reader.navigation.LocalNavController
import com.wxn.reader.navigation.navigateToHome
import com.wxn.reader.presentation.pdfReader.components.PdfReaderBottomBar
import com.wxn.reader.presentation.pdfReader.components.PdfReaderTopBar
import com.wxn.reader.presentation.sharedComponents.BookCover
import com.wxn.reader.presentation.sharedComponents.ReaderTranslateBottomSheet
import com.wxn.reader.ui.theme.ExpressiveLoadingIndicator
import com.wxn.reader.ui.theme.stringResource
import com.wxn.reader.util.FullScreenManager
import com.wxn.reader.util.KeepScreenOn
import com.wxn.reader.util.SetFullScreen
import com.wxn.reader.util.translation.BookTranslationManager
import com.wxn.reader.util.translation.CachedTranslation
import com.wxn.reader.util.translation.TranslatedAudioPlayer
import com.wxn.reader.util.translation.TranslationDisplayMode
import com.wxn.reader.util.translation.TranslationEngine
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PdfTranslateEntryPoint {
    fun translateRepository(): TranslateRepository
}

@Composable
fun PdfReaderScreen(
    viewModel: PdfReaderViewModel = hiltViewModel()
) {
    val navController: NavHostController = LocalNavController.current
    KeepScreenOn(true)
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var areToolbarsVisible by remember { mutableStateOf(false) }


    val book by viewModel.book.collectAsStateWithLifecycle()
    val pdfPages by viewModel.pdfPages.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val backgroundColor by viewModel.backgroundColor.collectAsStateWithLifecycle()
    val pageCount by viewModel.pageCount.collectAsStateWithLifecycle()
    val initialPage by viewModel.initialPage.collectAsStateWithLifecycle()
    val pageOffset by viewModel.pageOffset.collectAsStateWithLifecycle()
    val failedPages by viewModel.failedPages.collectAsStateWithLifecycle()

    var currentPage by remember { mutableIntStateOf(initialPage) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    var showReader by remember { mutableStateOf(false) }
    var coverAlpha by remember { mutableFloatStateOf(1f) }
    var readerAlpha by remember { mutableFloatStateOf(0f) }

    var pagerState = rememberPagerState(initialPage = initialPage) { pageCount }

    // Pass 5.2a: Reflow / Translate / Direct Listen state (zero heavy OCR)
    val translateRepo = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            PdfTranslateEntryPoint::class.java,
        ).translateRepository()
    }
    val geminiApiKeys = remember(translateRepo) { translateRepo.getGeminiApiKeys() }
    val hasGeminiKeys = geminiApiKeys.isNotEmpty()

    var isReflowMode by remember { mutableStateOf(false) }
    var showTranslateSheet by remember { mutableStateOf(false) }
    var targetLang by remember { mutableStateOf(BookTranslationManager.getSavedTargetLang(context)) }
    var engine by remember { mutableStateOf(BookTranslationManager.getSavedEngine(context, hasGeminiKeys)) }
    var displayMode by remember { mutableStateOf(TranslationDisplayMode.ORIGINAL) }
    var skipFootnotesInAudio by remember { mutableStateOf(BookTranslationManager.isSkipFootnotesInAudio(context)) }
    var isExtractingReflow by remember { mutableStateOf(false) }
    var reflowParagraphs by remember { mutableStateOf<List<String>>(emptyList()) }
    var skippedNoiseCount by remember { mutableIntStateOf(0) }
    var reflowExtractError by remember { mutableStateOf<String?>(null) }
    var cachedTranslation by remember { mutableStateOf<CachedTranslation?>(null) }
    var isTranslating by remember { mutableStateOf(false) }
    var translateStatus by remember { mutableStateOf<String?>(null) }
    var translateError by remember { mutableStateOf<String?>(null) }
    var isAudioPlaying by remember { mutableStateOf(false) }
    var audioJob by remember { mutableStateOf<Job?>(null) }
    var repeatedHeadersCache by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun stopAudio() {
        audioJob?.cancel()
        audioJob = null
        TranslatedAudioPlayer.stop()
        isAudioPlaying = false
    }

    fun startListenCurrentPage() {
        if (isAudioPlaying) {
            stopAudio()
            return
        }
        val activeTranslation = cachedTranslation
        val speakTranslated = displayMode != TranslationDisplayMode.ORIGINAL &&
            activeTranslation != null &&
            activeTranslation.translatedParagraphs.isNotEmpty()
        val paragraphs = if (speakTranslated) {
            activeTranslation!!.translatedParagraphs
        } else {
            reflowParagraphs
        }
        val lang = if (speakTranslated) activeTranslation!!.targetLang else (book?.language ?: "en")
        if (paragraphs.isEmpty()) return

        audioJob?.cancel()
        audioJob = coroutineScope.launch {
            isAudioPlaying = true
            TranslatedAudioPlayer.speakParagraphs(
                context = context,
                paragraphs = paragraphs,
                targetLang = lang,
                useGemini = hasGeminiKeys && engine == TranslationEngine.SMART_AI,
                geminiApiKeys = geminiApiKeys,
                skipFootnotes = skipFootnotesInAudio,
                onStateChanged = { playing, status ->
                    isAudioPlaying = playing
                    translateStatus = status
                },
            )
        }
    }

    // Load cached translation instantly whenever page or target language changes
    LaunchedEffect(book?.id, currentPage, targetLang) {
        val bid = book?.id ?: 0L
        cachedTranslation = if (bid > 0L) {
            withContext(Dispatchers.IO) {
                BookTranslationManager.loadCachedTranslation(
                    context = context,
                    bookId = bid,
                    chapterOrPageIndex = currentPage,
                    targetLang = targetLang,
                )
            }
        } else null
    }

    // Extract & clean embedded text from PDF page when entering Reflow mode or turning pages
    LaunchedEffect(isReflowMode, currentPage, book?.filePath) {
        if (!isReflowMode) return@LaunchedEffect
        val filePath = book?.filePath.orEmpty()
        if (filePath.isBlank()) {
            reflowExtractError = "PDF file path unavailable."
            return@LaunchedEffect
        }
        isExtractingReflow = true
        reflowExtractError = null
        val extracted = withContext(Dispatchers.IO) {
            extractAndCleanPdfPage(
                context = context,
                filePath = filePath,
                pageIndex0Based = currentPage,
                knownRepeatedHeaders = repeatedHeadersCache,
            )
        }
        isExtractingReflow = false
        if (extracted.first != null) {
            val (cleaned, updatedHeaders) = extracted.first!!
            reflowParagraphs = cleaned.paragraphs
            skippedNoiseCount = cleaned.skippedNoiseLines
            if (updatedHeaders.isNotEmpty() && repeatedHeadersCache.isEmpty()) {
                repeatedHeadersCache = updatedHeaders
            }
        } else {
            reflowParagraphs = emptyList()
            reflowExtractError = extracted.second ?: "Could not extract text from this page."
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            stopAudio()
        }
    }

    fun triggerTranslate(forceRefresh: Boolean) {
        if (isTranslating) return
        val bid = book?.id ?: 0L
        if (!forceRefresh && cachedTranslation != null &&
            cachedTranslation?.targetLang.equals(targetLang, ignoreCase = true) &&
            cachedTranslation?.chapterOrPageIndex == currentPage
        ) {
            if (displayMode == TranslationDisplayMode.ORIGINAL) {
                displayMode = TranslationDisplayMode.TRANSLATED
            }
            isReflowMode = true
            showTranslateSheet = false
            return
        }
        coroutineScope.launch {
            if (reflowParagraphs.isEmpty() && book?.filePath.orEmpty().isNotBlank()) {
                isTranslating = true
                translateStatus = "Cleaning page text..."
                val extracted = withContext(Dispatchers.IO) {
                    extractAndCleanPdfPage(
                        context = context,
                        filePath = book!!.filePath,
                        pageIndex0Based = currentPage,
                        knownRepeatedHeaders = repeatedHeadersCache,
                    )
                }
                extracted.first?.let { (cleaned, updatedHeaders) ->
                    reflowParagraphs = cleaned.paragraphs
                    skippedNoiseCount = cleaned.skippedNoiseLines
                    if (updatedHeaders.isNotEmpty() && repeatedHeadersCache.isEmpty()) {
                        repeatedHeadersCache = updatedHeaders
                    }
                }
            }
            val sourceParas = reflowParagraphs
            if (sourceParas.isEmpty()) {
                isTranslating = false
                translateStatus = null
                translateError = "No embedded text found on this PDF page."
                return@launch
            }
            isTranslating = true
            translateError = null
            val result = BookTranslationManager.translateParagraphs(
                context = context,
                bookId = bid,
                chapterOrPageIndex = currentPage,
                originalParagraphs = sourceParas,
                targetLang = targetLang,
                engine = engine,
                geminiApiKeys = geminiApiKeys,
                sourceLang = book?.language ?: "en",
                forceRefresh = forceRefresh,
                onStatus = { status -> translateStatus = status },
            )
            result.fold(
                onSuccess = { cached ->
                    cachedTranslation = cached
                    if (displayMode == TranslationDisplayMode.ORIGINAL) {
                        displayMode = TranslationDisplayMode.TRANSLATED
                    }
                    isReflowMode = true
                    isTranslating = false
                    translateStatus = null
                    showTranslateSheet = false
                },
                onFailure = { err ->
                    isTranslating = false
                    translateStatus = null
                    translateError = err.message ?: "Translation failed. Try Offline mode."
                },
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadInitialPages()
        delay(1000) // Delay to show the cover
        showReader = true
        // Animate the transition
        animate(1f, 0f, animationSpec = tween(durationMillis = 500)) { value, _ ->
            coverAlpha = value
        }
        animate(0f, 1f, animationSpec = tween(durationMillis = 500)) { value, _ ->
            readerAlpha = value
        }
    }

    DisposableEffect(Unit) {
        FullScreenManager.registerReadPage()
        onDispose {
            FullScreenManager.unregisterReadPage()
        }
    }

    DisposableEffect(currentPage) {
        onDispose {
            viewModel.saveReadingProgress(currentPage)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val screenWidth = size.width
                    val screenHeight = size.height
                    val middleThirdWidth = screenWidth / 3f
                    val middleThirdHeight = screenHeight / 3f

                    val middleThirdRect = Rect(
                        left = middleThirdWidth,
                        top = middleThirdHeight,
                        right = (2 * middleThirdWidth),
                        bottom = (2 * middleThirdHeight)
                    )

                    if (middleThirdRect.contains(offset)) {
                        areToolbarsVisible = !areToolbarsVisible
                    }
                }
            }
    ) {
        // Book cover
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .alpha(coverAlpha),
            contentAlignment = Alignment.Center
        ) {
            BookCover(
                coverImage = book?.coverImage,
                title = book?.title.orEmpty(),
                author = book?.author ?: "",
                isAudiobook = false,
                modifier = Modifier
                    .fillMaxSize(0.7f)
                    .padding(16.dp),
                shape = RoundedCornerShape(0.dp),
                contentScale = ContentScale.Fit,
            )
        }

        // PDF reader content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .alpha(readerAlpha)
        ) {
            when {
                isLoading -> {
                    ExpressiveLoadingIndicator(modifier = Modifier.align(Alignment.Center))
                }

                errorMessage != null -> {
                    val isDeleting by viewModel.isDeleting.collectAsStateWithLifecycle()
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = errorMessage,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = errorMessage ?: stringResource(R.string.book_file_not_found),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = {
                                    coroutineScope.launch {
                                        viewModel.removeCurrentBook()
                                        navigateToHome(navController)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                enabled = !isDeleting
                            ) {
                                if (isDeleting) {
                                    ExpressiveLoadingIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onError
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(stringResource(R.string.remove_from_library))
                            }
                            FilledTonalButton(
                                onClick = { navigateToHome(navController) }
                            ) {
                                Text(stringResource(R.string.ignore))
                            }
                        }
                    }
                }

                else -> {
                    pagerState = rememberPagerState(initialPage = initialPage) { pageCount }

                    LaunchedEffect(pageOffset) {
                        if (pageOffset != 0) {
                            if (pagerState.currentPage > 0 && pageOffset < 0) {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                            if (pagerState.currentPage < pagerState.pageCount - 1 && pageOffset > 0) {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                            viewModel.resetPageOffset()
                        }
                    }

                    LaunchedEffect(pagerState) {
                        snapshotFlow { pagerState.currentPage }.collect { page ->
                            currentPage = page
                            viewModel.onCurrentPageChanged(page)
                        }
                    }

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(1f, 3f)
                                    if (newScale == 1f) {
                                        offsetX = 0f
                                        offsetY = 0f
                                    } else {
                                        offsetX += pan.x
                                        offsetY += pan.y
                                    }
                                    scale = newScale
                                }
                            }
                    ) { page ->
                        LaunchedEffect(page) {
                            viewModel.loadPage(page)
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(backgroundColor),
                            contentAlignment = Alignment.Center
                        ) {
                            val pageBitmap = pdfPages.getOrElse(page) { null }
                            when {
                                pageBitmap != null -> AsyncImage(
                                    model = pageBitmap,
                                    contentDescription = "PDF page ${page + 1}",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(
                                            scaleX = scale,
                                            scaleY = scale,
                                            translationX = offsetX,
                                            translationY = offsetY
                                        ),
                                    contentScale = ContentScale.Fit
                                )
                                page in failedPages -> Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(48.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.pdf_page_load_failed),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    FilledTonalButton(onClick = { viewModel.loadPage(page) }) {
                                        Text(stringResource(R.string.retry))
                                    }
                                }
                                else -> ExpressiveLoadingIndicator()
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            modifier = Modifier
                .align(Alignment.TopCenter),
            visible = areToolbarsVisible,
            enter = slideInVertically(initialOffsetY = { -it }),
            exit = slideOutVertically(targetOffsetY = { -it })
        ) {
            PdfReaderTopBar(
                book = book,
                onBackClick = {
                    navController.navigateUp()
                }
            )
        }

        AnimatedVisibility(
            modifier = Modifier
                .align(Alignment.BottomCenter),
            visible = areToolbarsVisible && !isReflowMode,
            enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
            exit = fadeOut() + slideOutVertically(targetOffsetY = { it })
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 1-tap Reflow / Translate pill above the PDF bottom bar
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { isReflowMode = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shadowElevation = 4.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoStories,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Reflow / Translate",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    Surface(
                        onClick = { showTranslateSheet = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shadowElevation = 4.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Translate",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                PdfReaderBottomBar(
                    pageCount = pageCount,
                    currentPage = currentPage,
                    onPageChange = { newPage ->
                        currentPage = newPage
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(newPage - 1)
                        }
                    },
                )
            }
        }

        // Reflow / Translate reading overlay (accidental taps do NOT dismiss translation)
        if (isReflowMode) {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                ) {
                    // Persistent top action bar
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalIconButton(
                                onClick = { navController.navigateUp() },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            FilterChip(
                                selected = false,
                                onClick = {
                                    stopAudio()
                                    isReflowMode = false
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureAsPdf,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text("Original") },
                            )
                            FilterChip(
                                selected = displayMode != TranslationDisplayMode.ORIGINAL,
                                onClick = { showTranslateSheet = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Translate,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = {
                                    val langName = BookTranslationManager.findLanguage(targetLang).displayName
                                    Text(
                                        if (displayMode == TranslationDisplayMode.ORIGINAL) "Translate"
                                        else "${displayMode.label} · $langName"
                                    )
                                },
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            FilledTonalIconButton(
                                onClick = { startListenCurrentPage() },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    imageVector = if (isAudioPlaying) Icons.Rounded.StopCircle else Icons.Rounded.Headphones,
                                    contentDescription = if (isAudioPlaying) "Stop" else "Listen",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    // Body content
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when {
                            isExtractingReflow -> {
                                ExpressiveLoadingIndicator(modifier = Modifier.align(Alignment.Center))
                            }
                            reflowExtractError != null -> {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = reflowExtractError.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FilledTonalButton(onClick = { isReflowMode = false }) {
                                        Text("Back to PDF View")
                                    }
                                }
                            }
                            else -> {
                                val activeCache = cachedTranslation
                                val showTranslated = displayMode != TranslationDisplayMode.ORIGINAL &&
                                    activeCache != null &&
                                    activeCache.translatedParagraphs.isNotEmpty()
                                val itemsToShow = if (showTranslated) {
                                    activeCache!!.translatedParagraphs
                                } else {
                                    reflowParagraphs
                                }
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    if (skippedNoiseCount > 0) {
                                        item(key = "noise_notice") {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                            ) {
                                                Text(
                                                    text = "Cleaned $skippedNoiseCount symbol/table line${if (skippedNoiseCount == 1) "" else "s"} for easier reading & audio.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                    }
                                    itemsIndexed(itemsToShow) { idx, para ->
                                        val isSkipped = para == PdfTextCleaner.SKIPPED_PLACEHOLDER
                                        val orig = if (showTranslated) {
                                            activeCache?.originalParagraphs?.getOrNull(idx).orEmpty()
                                        } else ""
                                        if (isSkipped) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainer,
                                            ) {
                                                Text(
                                                    text = para,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontStyle = FontStyle.Italic,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                )
                                            }
                                        } else {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                if (displayMode == TranslationDisplayMode.BILINGUAL && showTranslated && orig.isNotBlank()) {
                                                    Text(
                                                        text = orig,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                Text(
                                                    text = para,
                                                    style = if (PdfTextCleaner.isFootnoteBlock(para)) {
                                                        MaterialTheme.typography.bodySmall
                                                    } else {
                                                        MaterialTheme.typography.bodyLarge
                                                    },
                                                    color = if (PdfTextCleaner.isFootnoteBlock(para)) {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom page navigation bar preserving exact PDF page progress
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            FilledTonalIconButton(
                                onClick = {
                                    if (currentPage > 0) {
                                        stopAudio()
                                        val prev = currentPage - 1
                                        currentPage = prev
                                        coroutineScope.launch { pagerState.scrollToPage(prev) }
                                    }
                                },
                                enabled = currentPage > 0,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous page")
                            }
                            Text(
                                text = "Page ${currentPage + 1} of ${pageCount.coerceAtLeast(1)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FilledTonalIconButton(
                                onClick = {
                                    if (currentPage < pageCount - 1) {
                                        stopAudio()
                                        val next = currentPage + 1
                                        currentPage = next
                                        coroutineScope.launch { pagerState.scrollToPage(next) }
                                    }
                                },
                                enabled = currentPage < pageCount - 1,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next page")
                            }
                        }
                    }
                }
            }
        }

        if (showTranslateSheet) {
            ReaderTranslateBottomSheet(
                targetLang = targetLang,
                engine = engine,
                displayMode = displayMode,
                hasGeminiKeys = hasGeminiKeys,
                skipFootnotesInAudio = skipFootnotesInAudio,
                isTranslating = isTranslating,
                isCached = cachedTranslation != null,
                statusMessage = translateStatus,
                errorMessage = translateError,
                showFootnoteToggle = true,
                onTargetLangSelected = { lang ->
                    targetLang = lang
                    BookTranslationManager.saveTargetLang(context, lang)
                    translateError = null
                },
                onEngineSelected = { eng ->
                    engine = eng
                    BookTranslationManager.saveEngine(context, eng)
                    translateError = null
                },
                onDisplayModeSelected = { mode ->
                    displayMode = mode
                    if (mode == TranslationDisplayMode.ORIGINAL) stopAudio()
                    translateError = null
                },
                onSkipFootnotesChanged = { skip ->
                    skipFootnotesInAudio = skip
                    BookTranslationManager.setSkipFootnotesInAudio(context, skip)
                },
                onTranslateClick = { forceRefresh -> triggerTranslate(forceRefresh) },
                onListenClick = {
                    showTranslateSheet = false
                    isReflowMode = true
                    startListenCurrentPage()
                },
                onDismiss = { showTranslateSheet = false },
            )
        }
    }

    SetFullScreen(context, showSystemBars = areToolbarsVisible || isReflowMode)
}

private fun extractAndCleanPdfPage(
    context: android.content.Context,
    filePath: String,
    pageIndex0Based: Int,
    knownRepeatedHeaders: Set<String>,
): Pair<Pair<PdfTextCleaner.CleanedPage, Set<String>>?, String?> {
    var inputStream: InputStream? = null
    return try {
        PDFBoxResourceLoader.init(context.applicationContext)
        inputStream = if (filePath.startsWith("content://") || filePath.startsWith("file://")) {
            context.contentResolver.openInputStream(Uri.parse(filePath))
        } else {
            File(filePath).takeIf { it.exists() }?.inputStream()
        } ?: return null to "Unable to open PDF file."

        PDDocument.load(inputStream, MemoryUsageSetting.setupTempFileOnly()).use { doc ->
            val totalPages = doc.numberOfPages
            if (totalPages == 0) return null to "PDF has no pages."
            val pageNum1Based = (pageIndex0Based + 1).coerceIn(1, totalPages)

            val stripper = PDFTextStripper()
            val repeatedHeaders = if (knownRepeatedHeaders.isNotEmpty()) {
                knownRepeatedHeaders
            } else {
                // Lightweight sample of up to 12 pages to detect repeated running headers/footers
                val sampleStart = (pageNum1Based - 4).coerceAtLeast(1)
                val sampleEnd = (sampleStart + 11).coerceAtMost(totalPages)
                val samples = mutableListOf<String>()
                for (p in sampleStart..sampleEnd) {
                    stripper.startPage = p
                    stripper.endPage = p
                    samples.add(stripper.getText(doc))
                }
                PdfTextCleaner.findRepeatedHeadersFooters(samples, minOccurrences = 3)
            }

            stripper.startPage = pageNum1Based
            stripper.endPage = pageNum1Based
            val rawPageText = stripper.getText(doc)
            val cleaned = PdfTextCleaner.cleanPageText(rawPageText, repeatedHeaders)
            (cleaned to repeatedHeaders) to null
        }
    } catch (e: Exception) {
        null to (e.message ?: "Failed to extract text from PDF page.")
    } finally {
        runCatching { inputStream?.close() }
    }
}





