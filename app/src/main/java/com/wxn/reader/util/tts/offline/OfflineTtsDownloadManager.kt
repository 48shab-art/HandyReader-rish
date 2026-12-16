package com.wxn.reader.util.tts.offline

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.wxn.base.bean.TTSEngineType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates background chapter audio downloads, cancellation, status observation,
 * storage footprint reporting, and deletion.
 */
@Singleton
class OfflineTtsDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: OfflineTtsRepository,
) {
    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    fun downloadChapter(
        bookId: Long,
        chapterIndex: Int,
        mode: OfflineTtsMode,
    ) {
        if (bookId <= 0L || chapterIndex < 0) return
        repository.updateState(bookId, chapterIndex, OfflineChapterDownloadState.Queued)
        val request = OfflineTtsDownloadWorker.buildRequest(bookId, chapterIndex, mode)
        workManager.enqueueUniqueWork(
            OfflineTtsDownloadWorker.uniqueWorkName(bookId, chapterIndex),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun downloadChapters(
        bookId: Long,
        chapterIndices: List<Int>,
        mode: OfflineTtsMode,
    ) {
        for (chapterIndex in chapterIndices.distinct()) {
            downloadChapter(bookId, chapterIndex, mode)
        }
    }

    fun cancelChapterDownload(bookId: Long, chapterIndex: Int) {
        workManager.cancelUniqueWork(OfflineTtsDownloadWorker.uniqueWorkName(bookId, chapterIndex))
        if (!repository.isChapterDownloaded(bookId, chapterIndex)) {
            repository.updateState(bookId, chapterIndex, OfflineChapterDownloadState.NotDownloaded)
        }
    }

    fun cancelBookDownloads(bookId: Long) {
        workManager.cancelAllWorkByTag(OfflineTtsDownloadWorker.bookTag(bookId))
    }

    fun getChapterStatus(bookId: Long, chapterIndex: Int): OfflineChapterDownloadState {
        return repository.getChapterStatus(bookId, chapterIndex)
    }

    fun observeBookStatus(bookId: Long): Flow<Map<Int, OfflineChapterDownloadState>> {
        return repository.observeBookStatus(bookId)
    }

    fun getChapterSizeBytes(bookId: Long, chapterIndex: Int): Long {
        return repository.getChapterSizeBytes(bookId, chapterIndex)
    }

    fun getBookSizeBytes(bookId: Long): Long {
        return repository.getBookOfflineSizeBytes(bookId)
    }

    fun getTotalOfflineSizeBytes(): Long {
        return repository.getTotalOfflineSizeBytes()
    }

    fun observeAllDownloadedBooks(): Flow<List<OfflineDownloadedBookSummary>> {
        return repository.observeAllDownloadedBooks()
    }

    fun deleteChapter(bookId: Long, chapterIndex: Int) {
        cancelChapterDownload(bookId, chapterIndex)
        repository.deleteChapter(bookId, chapterIndex)
    }

    fun rebuildChapter(
        bookId: Long,
        chapterIndex: Int,
        engineType: TTSEngineType,
    ) {
        if (bookId <= 0L || chapterIndex < 0) return
        deleteChapter(bookId, chapterIndex)
        val mode = when (engineType) {
            TTSEngineType.GEMINI -> OfflineTtsMode.HIGH_QUALITY_GEMINI
            TTSEngineType.OFFLINE_NEURAL_AI -> OfflineTtsMode.OFFLINE_NEURAL_AI
            TTSEngineType.EDGE_TTS,
            TTSEngineType.SYSTEM -> OfflineTtsMode.FAST_EDGE
        }
        downloadChapter(bookId, chapterIndex, mode)
    }

    fun deleteBook(bookId: Long) {
        cancelBookDownloads(bookId)
        repository.deleteBook(bookId)
    }

    fun deleteAll() {
        repository.deleteAll()
    }
}
