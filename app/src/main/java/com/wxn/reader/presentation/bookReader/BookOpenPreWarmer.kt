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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Background IO pre-warmer triggered on book tap (parallel with the 380ms open animation)
 * and silently for the single Home hero book (~700ms after Home settles).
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

    fun preWarm(book: Book, isHeroBackground: Boolean = false) {
        if (book.id <= 0L || book.filePath.isBlank()) return
        val fileType = FileType.stringToFileType(book.fileType)
        if (fileType == FileType.AUDIOBOOK || fileType == FileType.UNKNOWN) return
        if (isHeroBackground && isReaderActive) return
        if (!inFlightIds.add(book.id)) return

        scope.launch {
            try {
                if (fileType == FileType.PDF) {
                    preWarmPdf(book)
                } else {
                    preWarmTextBook(book, isHeroBackground)
                }
            } catch (_: Throwable) {
                // Best-effort pre-warm; never crash or surface errors
            } finally {
                inFlightIds.remove(book.id)
            }
        }
    }

    private suspend fun preWarmPdf(book: Book) {
        val savedProgress = runCatching { getReadingProgressUseCase(book.id) }.getOrNull().orEmpty()
        val savedPage = (savedProgress.toIntOrNull() ?: book.locator?.toIntOrNull() ?: 0).coerceAtLeast(0)
        if (PdfInitialPageCache.has(book.id, savedPage)) return

        val uri = runCatching { Uri.parse(book.filePath) }.getOrNull() ?: return
        val total = pdfBitmapConverter.getPageCount(uri)
        if (total <= 0) return
        val targetPage = savedPage.coerceIn(0, total - 1)
        if (PdfInitialPageCache.has(book.id, targetPage)) return

        val metrics = context.resources.displayMetrics
        val preview = pdfBitmapConverter.pdfToBitmap(
            contentUri = uri,
            pageIndex = targetPage,
            displayWidth = metrics.widthPixels,
            displayHeight = metrics.heightPixels,
            qualityScale = 0.85f,
        )
        PdfInitialPageCache.put(book.id, targetPage, preview)
    }

    private suspend fun preWarmTextBook(book: Book, isHeroBackground: Boolean) {
        if (!BookParserEngine.retryLoad()) return
        val existingWarm = BookOpenMemoryCache.get(
            bookId = book.id,
            expectedFilePath = book.filePath,
            styleVersion = ChapterProvider.styleVersion.get(),
            layoutWidth = ChapterProvider.viewWidth,
            layoutHeight = ChapterProvider.viewHeight,
        )
        if (existingWarm?.activeTextChapter?.pages?.isNotEmpty() == true) return

        val freshBook = runCatching { booksRepository.getBookById(book.id) }.getOrNull() ?: book
        val chapters = BookMemoryCache.getChapters(freshBook.id, freshBook.filePath)
            ?: chaptersRepository.getAllChapters(freshBook.id).firstOrNull().orEmpty()
        if (chapters.isEmpty()) return

        BookMemoryCache.putChapters(freshBook.id, freshBook.filePath, chapters)

        val targetChapterIdx = freshBook.scrollIndex.coerceIn(0, chapters.size - 1)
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
        // (avoids touching ChapterProvider's shared ListOrderCalculator concurrently with an active reader).
        if (isReaderActive) return
        if (ChapterProvider.readerPreferencesUtil == null) {
            ChapterProvider.init(context, readTipPrefsUtil, readerPrefsUtil)
        }
        if (ChapterProvider.viewWidth <= 0 || ChapterProvider.viewHeight <= 0) {
            val metrics = context.resources.displayMetrics
            if (metrics.widthPixels > 0 && metrics.heightPixels > 0) {
                ChapterProvider.setViewSize(context, metrics.widthPixels, metrics.heightPixels)
            }
        }
        if (isHeroBackground && isReaderActive) return
        if (ChapterProvider.viewWidth <= 0 || ChapterProvider.viewHeight <= 0) {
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
        @Volatile
        var isReaderActive: Boolean = false
    }
}
