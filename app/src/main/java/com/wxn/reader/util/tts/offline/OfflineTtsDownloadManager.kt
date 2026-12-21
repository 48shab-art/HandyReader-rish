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
 * Coordinates background chapter audio downloads across 4 priority tiers, cancellation,
 * voice-scoped status observation, storage footprint reporting, and deletion.
 */
@Singleton
class OfflineTtsDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: OfflineTtsRepository,
    private val priorityCoordinator: TtsDownloadPriorityCoordinator,
) {
    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    fun downloadChapter(
        bookId: Long,
        chapterIndex: Int,
        mode: OfflineTtsMode,
        priority: Int = TtsDownloadPriorityCoordinator.PRIORITY_1_NEXT_CHAPTER_UP,
        targetFolderName: String = "default",
    ) {
        if (bookId <= 0L || chapterIndex < 0) return
        repository.updateState(bookId, chapterIndex, OfflineChapterDownloadState.Queued, targetFolderName)
        val request = OfflineTtsDownloadWorker.buildRequest(bookId, chapterIndex, mode, priority)
        workManager.enqueueUniqueWork(
            OfflineTtsDownloadWorker.uniqueWorkName(bookId, chapterIndex, mode),
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun downloadChapters(
        bookId: Long,
        chapterIndices: List<Int>,
        mode: OfflineTtsMode,
        firstPriority: Int = TtsDownloadPriorityCoordinator.PRIORITY_1_NEXT_CHAPTER_UP,
    ) {
        val distinct = chapterIndices.distinct()
        distinct.forEachIndexed { idx, chapterIndex ->
            val tier = if (idx == 0) firstPriority else TtsDownloadPriorityCoordinator.PRIORITY_2_QUEUED_CHAPTERS
            downloadChapter(bookId, chapterIndex, mode, priority = tier)
        }
    }

    fun cancelChapterDownload(bookId: Long, chapterIndex: Int) {
        workManager.cancelUniqueWork(OfflineTtsDownloadWorker.uniqueWorkName(bookId, chapterIndex))
        OfflineTtsMode.entries.forEach { mode ->
            workManager.cancelUniqueWork(OfflineTtsDownloadWorker.uniqueWorkName(bookId, chapterIndex, mode))
        }
        repository.updateState(bookId, chapterIndex, OfflineChapterDownloadState.NotDownloaded)
    }

    fun cancelBookDownloads(bookId: Long) {
        workManager.cancelAllWorkByTag(OfflineTtsDownloadWorker.bookTag(bookId))
    }

    fun cancelAllDownloads() {
        workManager.cancelAllWorkByTag(OfflineTtsDownloadWorker.TAG_ALL_OFFLINE_TTS)
        priorityCoordinator.clearAllSessionState()
    }

    fun isChapterDownloaded(
        bookId: Long,
        chapterIndex: Int,
        engine: String? = null,
        voice: String? = null,
        model: String? = null,
    ): Boolean {
        return repository.isChapterDownloaded(bookId, chapterIndex, engine, voice, model)
    }

    fun getChapterStatus(
        bookId: Long,
        chapterIndex: Int,
        identity: VoicePoolIdentity? = null,
    ): OfflineChapterDownloadState {
        return repository.getChapterStatus(bookId, chapterIndex, identity)
    }

    fun observeBookStatus(bookId: Long): Flow<Map<Int, OfflineChapterDownloadState>> {
        return repository.observeBookStatus(bookId)
    }

    fun observeBookScopedStatus(
        bookId: Long,
        activeIdentity: VoicePoolIdentity,
        geminiIdentity: VoicePoolIdentity,
        edgeIdentity: VoicePoolIdentity,
        offlineIdentity: VoicePoolIdentity,
    ): Flow<Map<Int, ScopedChapterDownloadStatus>> {
        return repository.observeBookScopedStatus(
            bookId = bookId,
            activeIdentity = activeIdentity,
            geminiIdentity = geminiIdentity,
            edgeIdentity = edgeIdentity,
            offlineIdentity = offlineIdentity,
        )
    }

    fun observeDownloadedVoiceTags(bookId: Long = -1L): Flow<Set<String>> {
        return repository.observeDownloadedVoiceTags(bookId)
    }

    fun findPlayableSavedVoiceForChapter(
        bookId: Long,
        chapterIndex: Int,
        exclude: VoicePoolIdentity,
    ): SavedChapterVoiceInfo? {
        return repository.findPlayableSavedVoiceForChapter(bookId, chapterIndex, exclude)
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

    fun deleteChapter(
        bookId: Long,
        chapterIndex: Int,
        engine: String? = null,
        voice: String? = null,
        model: String? = null,
    ) {
        cancelChapterDownload(bookId, chapterIndex)
        repository.deleteChapter(bookId, chapterIndex, engine, voice, model)
    }

    fun rebuildChapter(
        bookId: Long,
        chapterIndex: Int,
        engineType: TTSEngineType,
        voice: String? = null,
        model: String? = null,
    ) {
        if (bookId <= 0L || chapterIndex < 0) return
        deleteChapter(bookId, chapterIndex, engineType.name, voice, model)
        val mode = when (engineType) {
            TTSEngineType.GEMINI -> OfflineTtsMode.HIGH_QUALITY_GEMINI
            TTSEngineType.OFFLINE_NEURAL_AI -> OfflineTtsMode.OFFLINE_NEURAL_AI
            TTSEngineType.EDGE_TTS,
            TTSEngineType.SYSTEM -> OfflineTtsMode.FAST_EDGE
        }
        downloadChapter(bookId, chapterIndex, mode, priority = TtsDownloadPriorityCoordinator.PRIORITY_1_NEXT_CHAPTER_UP)
    }

    fun deleteBook(bookId: Long) {
        cancelBookDownloads(bookId)
        repository.deleteBook(bookId)
    }

    fun deleteAll() {
        cancelAllDownloads()
        repository.deleteAll()
    }
}
