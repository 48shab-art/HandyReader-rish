package com.wxn.reader.util.tts.offline

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.wxn.base.bean.TTSEngineType
import com.wxn.bookread.data.model.preference.TtsPreferences
import com.wxn.bookread.data.source.local.TtsPreferencesUtil
import com.wxn.reader.util.translation.BookTranslationManager
import com.wxn.reader.util.tts.GeminiTtsClient
import com.wxn.reader.util.tts.TtsChunkCache
import com.wxn.reader.util.tts.TtsVoiceCatalog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.security.MessageDigest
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
    private val ttsPreferencesUtil: TtsPreferencesUtil,
) {
    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    @Volatile
    private var cachedTtsPrefs: TtsPreferences? = null

    private data class QueuedDownloadItem(
        val bookId: Long,
        val chapterIndex: Int,
        val mode: OfflineTtsMode,
        val priority: Int,
        val targetFolderName: String,
        val audioLang: String = "orig",
    )

    private val enqueuedLock = Any()
    private val enqueuedItems = LinkedHashMap<String, QueuedDownloadItem>()

    init {
        TtsDownloadPriorityCoordinator.activeDownloadManager = this
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            ttsPreferencesUtil.ttsPreferencesFlow.collect { prefs ->
                cachedTtsPrefs = prefs
            }
        }
    }

    private fun sha256Short(raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.trim().toByteArray(Charsets.UTF_8))
        return bytes.take(6).joinToString("") { "%02x".format(it) }
    }

    private fun resolveTargetFolderName(
        mode: OfflineTtsMode,
        audioLang: String,
        explicitFolderName: String,
    ): String {
        if (explicitFolderName.isNotBlank() && explicitFolderName != "default") {
            return explicitFolderName
        }
        val prefs = cachedTtsPrefs
        val normalizedLang = audioLang.trim().lowercase().ifBlank { "orig" }
        val targetLangOpt = if (normalizedLang != "orig") {
            BookTranslationManager.findLanguage(normalizedLang)
        } else {
            null
        }
        val engineName = when (mode) {
            OfflineTtsMode.HIGH_QUALITY_GEMINI -> TTSEngineType.GEMINI.name
            OfflineTtsMode.FAST_EDGE -> TTSEngineType.EDGE_TTS.name
            OfflineTtsMode.OFFLINE_NEURAL_AI -> TTSEngineType.OFFLINE_NEURAL_AI.name
        }
        val modelName = when (mode) {
            OfflineTtsMode.HIGH_QUALITY_GEMINI ->
                prefs?.geminiModel?.ifBlank { TtsPreferences.DEFAULT_GEMINI_MODEL }
                    ?: TtsPreferences.DEFAULT_GEMINI_MODEL
            OfflineTtsMode.OFFLINE_NEURAL_AI ->
                prefs?.selectedTTSModel.orEmpty().ifBlank { "default" }
            OfflineTtsMode.FAST_EDGE -> "neural"
        }
        val voiceKey = when (mode) {
            OfflineTtsMode.HIGH_QUALITY_GEMINI -> {
                val rawVoice = prefs?.geminiVoice ?: TtsPreferences.DEFAULT_GEMINI_VOICE
                val primaryCore = GeminiTtsClient.sanitizeCoreVoiceName(rawVoice)
                if (targetLangOpt != null) {
                    "${primaryCore}_lang_${targetLangOpt.code}"
                } else {
                    val geminiStyle = prefs?.geminiStylePrompt?.trim()
                        ?.ifEmpty { TtsPreferences.DEFAULT_GEMINI_STYLE_PROMPT }
                        ?: TtsPreferences.DEFAULT_GEMINI_STYLE_PROMPT
                    val styleTag = if (geminiStyle.isBlank()) "nostyle" else sha256Short(geminiStyle)
                    val baseVoiceKey = "${primaryCore}_$styleTag"
                    val dualVoiceEnabled = prefs?.dualVoiceHindiDialogue ?: false
                    val hindiDialogueVoice = prefs?.hindiDialogueVoice ?: TtsPreferences.DEFAULT_HINDI_VOICE
                    val secondaryCore = if (dualVoiceEnabled) {
                        TtsVoiceCatalog.resolveSecondaryGeminiVoice(primaryCore, hindiDialogueVoice)
                    } else {
                        ""
                    }
                    TtsChunkCache.voiceKeyForDualVoice(baseVoiceKey, dualVoiceEnabled, primaryCore, secondaryCore)
                }
            }
            OfflineTtsMode.FAST_EDGE -> {
                val rawEdgeVoice = prefs?.edgeVoice ?: TtsPreferences.DEFAULT_EDGE_VOICE
                val edgeVoice = if (targetLangOpt != null) {
                    val preserveChosen = rawEdgeVoice.isNotBlank() && (
                        rawEdgeVoice.startsWith(targetLangOpt.code, ignoreCase = true) ||
                            TtsVoiceCatalog.isMultilingualEdgeVoice(rawEdgeVoice)
                        )
                    if (preserveChosen) rawEdgeVoice else targetLangOpt.preferredEdgeVoice
                } else {
                    rawEdgeVoice
                }
                val pronHash = prefs?.customPronunciationsJson?.trim()?.takeIf { it.isNotEmpty() }
                    ?.let { "_pr_${sha256Short(it)}" }
                    .orEmpty()
                "$edgeVoice$pronHash"
            }
            OfflineTtsMode.OFFLINE_NEURAL_AI -> "spk${prefs?.selectedSpeaker ?: 0}"
        }
        return TtsChunkCache.poolFolderName(engineName, modelName, voiceKey)
    }

    fun downloadChapter(
        bookId: Long,
        chapterIndex: Int,
        mode: OfflineTtsMode,
        priority: Int = TtsDownloadPriorityCoordinator.PRIORITY_1_NEXT_CHAPTER_UP,
        targetFolderName: String = "default",
        audioLang: String = "orig",
    ) {
        if (bookId <= 0L || chapterIndex < 0) return
        val normalizedLang = audioLang.trim().lowercase().ifBlank { "orig" }
        val resolvedFolder = resolveTargetFolderName(mode, normalizedLang, targetFolderName)
        val workKey = "${bookId}_${chapterIndex}_${mode.name}"
        synchronized(enqueuedLock) {
            enqueuedItems[workKey] = QueuedDownloadItem(
                bookId = bookId,
                chapterIndex = chapterIndex,
                mode = mode,
                priority = priority,
                targetFolderName = resolvedFolder,
                audioLang = normalizedLang,
            )
        }
        priorityCoordinator.onWorkEnqueued(workKey)
        repository.updateState(bookId, chapterIndex, OfflineChapterDownloadState.Queued, resolvedFolder)
        val request = OfflineTtsDownloadWorker.buildRequest(
            bookId = bookId,
            chapterIndex = chapterIndex,
            mode = mode,
            priority = priority,
            audioLang = normalizedLang,
        )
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
        audioLang: String = "orig",
    ) {
        val normalizedLang = audioLang.trim().lowercase().ifBlank { "orig" }
        val resolvedFolder = resolveTargetFolderName(mode, normalizedLang, "default")
        val distinct = chapterIndices.distinct()
        // Pre-register all chapters in coordinator before enqueuing so multi-chapter queued
        // counts and session totals stay accurate across sequential chapter downloads.
        distinct.forEachIndexed { idx, chapterIndex ->
            if (bookId > 0L && chapterIndex >= 0) {
                val tier = if (idx == 0) firstPriority else TtsDownloadPriorityCoordinator.PRIORITY_2_QUEUED_CHAPTERS
                val workKey = "${bookId}_${chapterIndex}_${mode.name}"
                synchronized(enqueuedLock) {
                    enqueuedItems[workKey] = QueuedDownloadItem(
                        bookId = bookId,
                        chapterIndex = chapterIndex,
                        mode = mode,
                        priority = tier,
                        targetFolderName = resolvedFolder,
                        audioLang = normalizedLang,
                    )
                }
                priorityCoordinator.onWorkEnqueued(workKey)
            }
        }
        distinct.forEachIndexed { idx, chapterIndex ->
            val tier = if (idx == 0) firstPriority else TtsDownloadPriorityCoordinator.PRIORITY_2_QUEUED_CHAPTERS
            downloadChapter(
                bookId = bookId,
                chapterIndex = chapterIndex,
                mode = mode,
                priority = tier,
                targetFolderName = resolvedFolder,
                audioLang = normalizedLang,
            )
        }
    }

    val isDownloadsPaused: kotlinx.coroutines.flow.StateFlow<Boolean>
        get() = priorityCoordinator.isDownloadsPausedFlow

    fun pauseAllDownloads() {
        val pendingSnapshot = synchronized(enqueuedLock) {
            enqueuedItems.values.filter { item ->
                !repository.isChapterDownloaded(item.bookId, item.chapterIndex)
            }
        }
        priorityCoordinator.setPausedState(paused = true, pausedQueueCount = pendingSnapshot.size)
        workManager.cancelAllWorkByTag(OfflineTtsDownloadWorker.TAG_ALL_OFFLINE_TTS)
    }

    fun resumeAllDownloads() {
        priorityCoordinator.setPausedState(paused = false)
        val toResume = synchronized(enqueuedLock) {
            enqueuedItems.values.filter { item ->
                !repository.isChapterDownloaded(item.bookId, item.chapterIndex)
            }
        }
        if (toResume.isEmpty()) {
            priorityCoordinator.clearAllSessionState()
            return
        }
        toResume.forEach { item ->
            priorityCoordinator.onWorkEnqueued("${item.bookId}_${item.chapterIndex}_${item.mode.name}")
        }
        toResume.forEach { item ->
            downloadChapter(
                bookId = item.bookId,
                chapterIndex = item.chapterIndex,
                mode = item.mode,
                priority = item.priority,
                targetFolderName = item.targetFolderName,
                audioLang = item.audioLang,
            )
        }
    }

    private fun reconcileCancelledChapterState(bookId: Long, chapterIndex: Int) {
        // Clear any stale in-memory Queued/Downloading/Failed state across all voice folders for this
        // chapter so repository flows recompute the true disk state (preserving Downloaded or
        // Partial chunks if present on disk, otherwise resetting to NotDownloaded).
        repository.updateState(bookId, chapterIndex, OfflineChapterDownloadState.NotDownloaded, "default")
    }

    fun cancelChapterDownload(bookId: Long, chapterIndex: Int) {
        workManager.cancelUniqueWork(OfflineTtsDownloadWorker.uniqueWorkName(bookId, chapterIndex))
        OfflineTtsMode.entries.forEach { mode ->
            val workKey = "${bookId}_${chapterIndex}_${mode.name}"
            synchronized(enqueuedLock) { enqueuedItems.remove(workKey) }
            priorityCoordinator.onWorkRemovedFromQueue(workKey)
            workManager.cancelUniqueWork(OfflineTtsDownloadWorker.uniqueWorkName(bookId, chapterIndex, mode))
        }
        val remainingCount = synchronized(enqueuedLock) { enqueuedItems.size }
        if (remainingCount == 0) {
            priorityCoordinator.clearAllSessionState()
        }
        reconcileCancelledChapterState(bookId, chapterIndex)
    }

    fun cancelBookDownloads(bookId: Long) {
        val removedSnapshot = synchronized(enqueuedLock) {
            val matching = enqueuedItems.filterValues { it.bookId == bookId }
            val items = matching.values.toList()
            matching.keys.toList().forEach {
                enqueuedItems.remove(it)
                priorityCoordinator.onWorkRemovedFromQueue(it)
            }
            items
        }
        workManager.cancelAllWorkByTag(OfflineTtsDownloadWorker.bookTag(bookId))
        removedSnapshot
            .map { it.bookId to it.chapterIndex }
            .distinct()
            .forEach { (bId, chIdx) -> reconcileCancelledChapterState(bId, chIdx) }
        val remainingCount = synchronized(enqueuedLock) { enqueuedItems.size }
        if (remainingCount == 0) {
            priorityCoordinator.clearAllSessionState()
        }
    }

    fun cancelAllDownloads() {
        val snapshot = synchronized(enqueuedLock) {
            val items = enqueuedItems.values.toList()
            enqueuedItems.clear()
            items
        }
        workManager.cancelAllWorkByTag(OfflineTtsDownloadWorker.TAG_ALL_OFFLINE_TTS)
        priorityCoordinator.clearAllSessionState()
        snapshot
            .map { it.bookId to it.chapterIndex }
            .distinct()
            .forEach { (bId, chIdx) -> reconcileCancelledChapterState(bId, chIdx) }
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
