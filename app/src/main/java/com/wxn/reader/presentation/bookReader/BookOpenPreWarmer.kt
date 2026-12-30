package com.wxn.reader.presentation.bookReader

import android.content.Context
import android.net.Uri
import com.wxn.base.bean.Book
import com.wxn.base.bean.ReaderText
import com.wxn.bookparser.BookParserEngine
import com.wxn.bookparser.TextParser
import com.wxn.bookparser.domain.file.BookMemoryCache
import com.wxn.bookread.data.source.local.ReadTipPreferencesUtil
import com.wxn.bookread.data.source.local.ReaderPreferencesUtil
import com.wxn.bookread.provider.ChapterProvider
import com.wxn.reader.data.dto.FileType
import com.wxn.reader.data.source.local.AppPreferencesUtil
import com.wxn.reader.domain.repository.BooksRepository
import com.wxn.reader.domain.repository.ChaptersRepository
import com.wxn.reader.domain.use_case.chapters.BookHelper
import com.wxn.reader.domain.use_case.reading_progress.GetReadingProgressUseCase
import com.wxn.reader.presentation.pdfReader.PdfInitialPageCache
import com.wxn.reader.util.PdfBitmapConverter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tiered background IO pre-warmer inspired by feed pre-loading:
 * - Direct tap (`preWarm`): immediately warms the tapped book at full Tier-1 quality.
 * - Background queue (`preWarmQueue`): gently warms the user's top 12 daily/recent books
 *   sequentially on IO (Tier 1 top 5 full ready, Tier 2 next 7 lightweight snapshot),
 *   stopping immediately whenever a reader opens so scrolling/reading never stutters.
 */
@Singleton
class BookOpenPreWarmer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val booksRepository: BooksRepository,
    private val chaptersRepository: ChaptersRepository,
    private val appPreferencesUtil: AppPreferencesUtil,
    private val readerPrefsUtil: ReaderPreferencesUtil,
    private val readTipPrefsUtil: ReadTipPreferencesUtil,
    private val textParser: TextParser,
    private val pdfBitmapConverter: PdfBitmapConverter,
    private val getReadingProgressUseCase: GetReadingProgressUseCase,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlightIds = ConcurrentHashMap.newKeySet<Long>()
    private val frequencyPrefs by lazy {
        context.getSharedPreferences(PREFS_OPEN_FREQUENCY, Context.MODE_PRIVATE)
    }

    @Volatile
    private var queueJob: Job? = null

    fun recordBookOpened(bookId: Long) {
        if (bookId <= 0L) return
        val key = bookId.toString()
        val next = (frequencyPrefs.getInt(key, 0) + 1).coerceAtMost(10_000)
        frequencyPrefs.edit().putInt(key, next).apply()
    }

    private fun openCount(bookId: Long): Int =
        if (bookId <= 0L) 0 else frequencyPrefs.getInt(bookId.toString(), 0)

    fun preWarm(book: Book, isHeroBackground: Boolean = false) {
        if (book.id <= 0L || book.filePath.isBlank()) return
        val fileType = FileType.stringToFileType(book.fileType)
        if (fileType == FileType.AUDIOBOOK || fileType == FileType.UNKNOWN) return
        if (isHeroBackground && isReaderActive) return
        if (!inFlightIds.add(book.id)) return

        scope.launch {
            try {
                preWarmInternal(book, fileType, isHeroBackground = isHeroBackground, tier1 = true)
            } catch (_: Throwable) {
                // Best-effort pre-warm; never crash or surface errors
            } finally {
                inFlightIds.remove(book.id)
            }
        }
    }

    fun preWarmQueue(books: List<Book>) {
        if (books.isEmpty() || isReaderActive) return
        val valid = books
            .asSequence()
            .filter { it.id > 0L && it.filePath.isNotBlank() }
            .distinctBy { it.id }
            .filter {
                val ft = FileType.stringToFileType(it.fileType)
                ft != FileType.AUDIOBOOK && ft != FileType.UNKNOWN
            }
            .toList()
        if (valid.isEmpty()) return

        // Keep the very first (active Hero) book pinned #1; rank the rest by open frequency then recency.
        val hero = valid.first()
        val rest = valid.drop(1).sortedWith(
            compareByDescending<Book> { openCount(it.id) }
                .thenByDescending { it.lastOpened ?: 0L },
        )
        val ranked = (listOf(hero) + rest).take(MAX_QUEUE_BOOKS)

        queueJob?.cancel()
        queueJob = scope.launch {
            for ((index, book) in ranked.withIndex()) {
                if (isReaderActive) break
                val tier1 = index < TIER1_COUNT
                val fileType = FileType.stringToFileType(book.fileType)
                if (!inFlightIds.add(book.id)) continue
                try {
                    preWarmInternal(
                        book = book,
                        fileType = fileType,
                        isHeroBackground = true,
                        tier1 = tier1,
                    )
                } catch (_: Throwable) {
                    // Best-effort background warm; never crash or interrupt Home.
                } finally {
                    inFlightIds.remove(book.id)
                }
                if (index < ranked.lastIndex && !isReaderActive) {
                    delay(QUEUE_STEP_DELAY_MS)
                }
            }
        }
    }

    private suspend fun preWarmInternal(
        book: Book,
        fileType: FileType,
        isHeroBackground: Boolean,
        tier1: Boolean,
    ) {
        if (fileType == FileType.PDF) {
            preWarmPdf(book, tier1 = tier1)
        } else {
            preWarmTextBook(book, isHeroBackground = isHeroBackground, tier1 = tier1)
        }
    }

    private suspend fun preWarmPdf(book: Book, tier1: Boolean) {
        val savedProgress = runCatching { getReadingProgressUseCase(book.id) }.getOrNull().orEmpty()
        val savedPage = (savedProgress.toIntOrNull() ?: book.locator.toIntOrNull() ?: 0).coerceAtLeast(0)
        if (PdfInitialPageCache.has(book.id, savedPage)) return

        val uri = runCatching { Uri.parse(book.filePath) }.getOrNull() ?: return
        val total = pdfBitmapConverter.getPageCount(uri)
        if (total <= 0) return
        val targetPage = savedPage.coerceIn(0, total - 1)
        if (PdfInitialPageCache.has(book.id, targetPage)) return

        val metrics = context.resources.displayMetrics
        val scale = if (tier1) TIER1_PDF_SCALE else TIER2_PDF_SCALE
        val preview = pdfBitmapConverter.pdfToBitmap(
            contentUri = uri,
            pageIndex = targetPage,
            displayWidth = metrics.widthPixels,
            displayHeight = metrics.heightPixels,
            qualityScale = scale,
        )
        PdfInitialPageCache.put(book.id, targetPage, preview)
    }

    private suspend fun preWarmTextBook(book: Book, isHeroBackground: Boolean, tier1: Boolean) {
        if (!BookParserEngine.retryLoad()) return
        val existingWarm = BookOpenMemoryCache.get(
            bookId = book.id,
            expectedFilePath = book.filePath,
            styleVersion = ChapterProvider.styleVersion.get(),
            layoutWidth = ChapterProvider.viewWidth,
            layoutHeight = ChapterProvider.viewHeight,
        )
        if (tier1 && existingWarm?.activeTextChapter?.pages?.isNotEmpty() == true) return
        if (!tier1 && existingWarm?.chapters?.isNotEmpty() == true) return

        val freshBook = runCatching { booksRepository.getBookById(book.id) }.getOrNull() ?: book
        val chapters = BookMemoryCache.getChapters(freshBook.id, freshBook.filePath)
            ?: chaptersRepository.getAllChapters(freshBook.id).firstOrNull().orEmpty()
        if (chapters.isEmpty()) return

        BookMemoryCache.putChapters(freshBook.id, freshBook.filePath, chapters)

        val targetChapterIdx = freshBook.scrollIndex.coerceIn(0, chapters.size - 1)
        // Tier 2 books stay feather-light: cache chapter list & metadata only, skip heavy pagination.
        if (!tier1) {
            BookOpenMemoryCache.put(
                book = freshBook,
                chapters = chapters,
                activeChapterIndex = targetChapterIdx,
                activeTextChapter = null,
                styleVersion = ChapterProvider.styleVersion.get(),
                layoutWidth = ChapterProvider.viewWidth,
                layoutHeight = ChapterProvider.viewHeight,
            )
            return
        }

        val activeChapter = chaptersRepository.getChapter(freshBook.id, targetChapterIdx).firstOrNull()
            ?: chapters.getOrNull(targetChapterIdx)
            ?: return

        val rawTexts = BookMemoryCache.getActiveChapterData(
            freshBook.id,
            targetChapterIdx,
            freshBook.filePath,
        ) ?: run {
            val loaded = BookHelper.loadChapterContent(context, freshBook, activeChapter, textParser)
            if (loaded.isNotEmpty()) {
                BookMemoryCache.putActiveChapterData(freshBook.id, freshBook.filePath, targetChapterIdx, loaded)
            }
            loaded
        }

        if (rawTexts.isEmpty()) {
            BookOpenMemoryCache.put(
                book = freshBook,
                chapters = chapters,
                activeChapterIndex = targetChapterIdx,
                activeTextChapter = null,
                styleVersion = ChapterProvider.styleVersion.get(),
                layoutWidth = ChapterProvider.viewWidth,
                layoutHeight = ChapterProvider.viewHeight,
            )
            return
        }

        // Only build TextChapter pagination if ChapterProvider is already sized AND reader is not active
        // (avoids touching ChapterProvider's shared ListOrderCalculator concurrently with an active reader
        // or writing displayMetrics that disagree with the reader's getRealMetrics).
        if (isReaderActive) return
        if (ChapterProvider.readerPreferencesUtil == null) {
            ChapterProvider.init(context, readTipPrefsUtil, readerPrefsUtil)
        }
        if (ChapterProvider.viewWidth <= 0 || ChapterProvider.viewHeight <= 0 || (isHeroBackground && isReaderActive)) {
            BookOpenMemoryCache.put(
                book = freshBook,
                chapters = chapters,
                activeChapterIndex = targetChapterIdx,
                activeTextChapter = null,
                styleVersion = ChapterProvider.styleVersion.get(),
                layoutWidth = ChapterProvider.viewWidth,
                layoutHeight = ChapterProvider.viewHeight,
            )
            return
        }

        val disposed = BookHelper.disposeContent(appPreferencesUtil, activeChapter, rawTexts)
        val cssInfoMaps = hashMapOf<Int, com.wxn.base.bean.TextCssInfo>()
        var wordCount = 0L
        for ((index, content) in disposed.withIndex()) {
            if (content is ReaderText.Text) {
                cssInfoMaps[index] = content.textCssInfo
                wordCount += content.line.length
            }
        }
        if (isReaderActive) return
        val textChapter = ChapterProvider.getTextChapter(
            chapter = activeChapter,
            contents = disposed,
            imageStyles = "",
            chapterSize = chapters.size,
        )
        textChapter?.textCssInfos = cssInfoMaps
        textChapter?.readerTexts = disposed
        textChapter?.wordCount = wordCount
        textChapter?.totalWordCount = freshBook.wordCount
        textChapter?.chapterProgress = activeChapter.chapterProgress

        BookOpenMemoryCache.put(
            book = freshBook,
            chapters = chapters,
            activeChapterIndex = targetChapterIdx,
            activeTextChapter = textChapter,
            styleVersion = ChapterProvider.styleVersion.get(),
            layoutWidth = ChapterProvider.viewWidth,
            layoutHeight = ChapterProvider.viewHeight,
        )
    }

    companion object {
        private const val PREFS_OPEN_FREQUENCY = "book_open_frequency"
        private const val TIER1_COUNT = 5
        private const val MAX_QUEUE_BOOKS = 12
        private const val QUEUE_STEP_DELAY_MS = 180L
        private const val TIER1_PDF_SCALE = 0.85f
        private const val TIER2_PDF_SCALE = 0.42f

        @Volatile
        var isReaderActive: Boolean = false
    }
}
