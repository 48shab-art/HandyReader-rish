package com.wxn.reader.util.tts.offline

import android.content.Context
import com.wxn.base.util.Logger
import com.wxn.reader.util.tts.PcmAudio
import com.wxn.reader.util.tts.TtsChunkCache
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class OfflineDownloadedBookSummary(
    val bookId: Long,
    val totalBytes: Long,
    val chapters: List<OfflineChapterManifest>,
)

/**
 * Disk repository for the ViTune-style unified Chapter Audio Pool under
 * `filesDir/audio_pool/{bookId}/{chapterId}/{engine}_{voice}/`
 * containing deterministic `seg_000.wav`, `seg_001.wav`, ... slots and `manifest.json`.
 */
@Singleton
class OfflineTtsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val chunkCache: TtsChunkCache,
) {
    private val rootDir: File by lazy {
        File(context.filesDir, TtsChunkCache.AUDIO_POOL_DIR_NAME).apply { mkdirs() }
    }

    private val ioLock = Any()

    // (bookId, chapterIndex) -> live state (tracks active downloads + failures)
    private val activeStates = MutableStateFlow<Map<Pair<Long, Int>, OfflineChapterDownloadState>>(emptyMap())
    private val diskRevision = MutableStateFlow(0L)

    init {
        chunkCache.setPoolUpdateListener {
            diskRevision.update { it + 1L }
        }
    }

    fun notifyPoolChanged() {
        diskRevision.update { it + 1L }
    }

    fun chapterBaseDir(bookId: Long, chapterIndex: Int): File {
        return File(File(rootDir, "$bookId"), "$chapterIndex")
    }

    fun poolDir(bookId: Long, chapterIndex: Int, engine: String, voice: String): File {
        return TtsChunkCache.poolDirFor(rootDir, bookId, chapterIndex, engine, voice)
    }

    fun manifestFile(poolDir: File): File {
        return File(poolDir, TtsChunkCache.MANIFEST_FILE_NAME)
    }

    private fun resolveBestPoolDirAndManifest(
        bookId: Long,
        chapterIndex: Int,
    ): Pair<File, OfflineChapterManifest>? {
        if (bookId <= 0L) return null
        val chDir = chapterBaseDir(bookId, chapterIndex)
        if (!chDir.exists()) return null
        val candidates = chDir.listFiles().orEmpty()
            .filter { it.isDirectory }
            .mapNotNull { dir ->
                val mf = manifestFile(dir)
                if (!mf.exists()) return@mapNotNull null
                val manifest = runCatching {
                    OfflineChapterManifest.fromJsonString(mf.readText(Charsets.UTF_8))
                }.getOrNull() ?: return@mapNotNull null
                dir to manifest
            }
        if (candidates.isEmpty()) return null
        return candidates
            .sortedWith(
                compareByDescending<Pair<File, OfflineChapterManifest>> { it.second.pinned }
                    .thenByDescending { it.second.createdAtMs }
            )
            .first()
    }

    fun isChapterDownloaded(bookId: Long, chapterIndex: Int): Boolean {
        val resolved = resolveBestPoolDirAndManifest(bookId, chapterIndex) ?: return false
        return resolved.second.pinned && resolved.second.chunks.isNotEmpty()
    }

    fun loadManifest(bookId: Long, chapterIndex: Int): OfflineChapterManifest? {
        return resolveBestPoolDirAndManifest(bookId, chapterIndex)?.second
    }

    fun loadManifestForPool(poolDir: File): OfflineChapterManifest? {
        val mf = manifestFile(poolDir)
        if (!mf.exists()) return null
        return runCatching {
            OfflineChapterManifest.fromJsonString(mf.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    fun loadChunkAudio(bookId: Long, chapterIndex: Int, chunkIndex: Int): PcmAudio? {
        val (dir, manifest) = resolveBestPoolDirAndManifest(bookId, chapterIndex) ?: return null
        val chunkEntry = manifest.chunks.find { it.chunkIndex == chunkIndex }
        val file = if (chunkEntry != null) {
            File(dir, chunkEntry.fileName)
        } else {
            File(dir, TtsChunkCache.slotFileName(chunkIndex))
        }
        return TtsChunkCache.readWavFile(file)
    }

    /**
     * Offline tap-to-jump sync: resolves a tapped paragraphIndex to the exact chunkIndex
     * and millisecond offset within that chunk using manifest.json.
     */
    fun findParagraphTarget(
        bookId: Long,
        chapterIndex: Int,
        paragraphIndex: Int,
    ): OfflineParagraphTarget? {
        val manifest = loadManifest(bookId, chapterIndex) ?: return null
        val mapping = manifest.paragraphMappings.firstOrNull { it.paragraphIndex == paragraphIndex }
            ?: manifest.paragraphMappings.firstOrNull { it.paragraphIndex >= paragraphIndex }
            ?: manifest.paragraphMappings.lastOrNull()
            ?: return null
        return OfflineParagraphTarget(
            chunkIndex = mapping.chunkIndex,
            sentenceIndex = mapping.sentenceStartIndex,
            offsetMsInChunk = mapping.startMsInChunk.coerceAtLeast(0L),
            offsetMsInChapter = mapping.startMsInChapter.coerceAtLeast(0L),
        )
    }

    /**
     * Resolves a chapter-level millisecond position (e.g. notification seekbar)
     * to the corresponding chunkIndex, intra-chunk offset, paragraphIndex, and sentenceIndex.
     */
    fun findChapterPositionTarget(
        bookId: Long,
        chapterIndex: Int,
        positionMsInChapter: Long,
    ): OfflineChapterPositionTarget? {
        val manifest = loadManifest(bookId, chapterIndex) ?: return null
        if (manifest.chunks.isEmpty()) return null
        val clamped = positionMsInChapter.coerceIn(0L, manifest.totalDurationMs.coerceAtLeast(0L))
        val chunk = manifest.chunks.firstOrNull { clamped in it.startMsInChapter..it.endMsInChapter }
            ?: manifest.chunks.last()
        val offsetInChunk = (clamped - chunk.startMsInChapter).coerceIn(0L, chunk.durationMs.coerceAtLeast(0L))
        val para = manifest.paragraphMappings.firstOrNull {
            it.chunkIndex == chunk.chunkIndex && clamped in it.startMsInChapter..it.endMsInChapter
        } ?: manifest.paragraphMappings.firstOrNull { it.chunkIndex == chunk.chunkIndex }
        return OfflineChapterPositionTarget(
            chunkIndex = chunk.chunkIndex,
            offsetMsInChunk = offsetInChunk,
            paragraphIndex = para?.paragraphIndex ?: chunk.firstParagraphIndex,
            sentenceIndex = para?.sentenceStartIndex ?: chunk.firstSentenceIndex,
        )
    }

    fun getChapterStatus(bookId: Long, chapterIndex: Int): OfflineChapterDownloadState {
        activeStates.value[bookId to chapterIndex]?.let { state ->
            if (state !is OfflineChapterDownloadState.NotDownloaded) return state
        }
        return computeDiskState(bookId, chapterIndex)
    }

    private fun computeDiskState(bookId: Long, chapterIndex: Int): OfflineChapterDownloadState {
        val (dir, manifest) = resolveBestPoolDirAndManifest(bookId, chapterIndex)
            ?: return OfflineChapterDownloadState.NotDownloaded
        val sizeBytes = directorySizeBytes(dir)
        if (manifest.pinned && manifest.chunks.isNotEmpty()) {
            return OfflineChapterDownloadState.Downloaded(
                sizeBytes = sizeBytes,
                totalDurationMs = manifest.totalDurationMs,
                mode = manifest.mode,
                voice = manifest.voice,
            )
        }
        val wavCount = dir.listFiles().orEmpty()
            .count { it.isFile && it.name.startsWith("seg_") && it.name.endsWith(".wav") && it.length() > 44L }
        if (wavCount > 0) {
            val total = manifest.totalChunksInChapter.coerceAtLeast(wavCount)
            val progress = (wavCount.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            return OfflineChapterDownloadState.Partial(
                cachedChunks = wavCount,
                totalChunks = total,
                progress = progress,
                sizeBytes = sizeBytes,
            )
        }
        return OfflineChapterDownloadState.NotDownloaded
    }

    fun observeBookStatus(bookId: Long): Flow<Map<Int, OfflineChapterDownloadState>> {
        return combine(activeStates, diskRevision) { map, _ ->
            val result = HashMap<Int, OfflineChapterDownloadState>()
            val bookDir = File(rootDir, "$bookId")
            if (bookDir.exists()) {
                bookDir.listFiles()?.forEach { chDir ->
                    if (chDir.isDirectory) {
                        val chIdx = chDir.name.toIntOrNull()
                        if (chIdx != null) {
                            val diskState = computeDiskState(bookId, chIdx)
                            if (diskState !is OfflineChapterDownloadState.NotDownloaded) {
                                result[chIdx] = diskState
                            }
                        }
                    }
                }
            }
            for ((key, state) in map) {
                if (key.first == bookId) {
                    if (state is OfflineChapterDownloadState.NotDownloaded) {
                        result.remove(key.second)
                    } else {
                        result[key.second] = state
                    }
                }
            }
            result
        }
    }

    fun getChapterSizeBytes(bookId: Long, chapterIndex: Int): Long {
        val dir = chapterBaseDir(bookId, chapterIndex)
        return if (dir.exists()) directorySizeBytes(dir) else 0L
    }

    fun getBookOfflineSizeBytes(bookId: Long): Long {
        val dir = File(rootDir, "$bookId")
        return if (dir.exists()) directorySizeBytes(dir) else 0L
    }

    fun getTotalOfflineSizeBytes(): Long {
        return if (rootDir.exists()) directorySizeBytes(rootDir) else 0L
    }

    fun deleteChapter(bookId: Long, chapterIndex: Int) {
        synchronized(ioLock) {
            chapterBaseDir(bookId, chapterIndex).deleteRecursively()
        }
        updateState(bookId, chapterIndex, OfflineChapterDownloadState.NotDownloaded)
        diskRevision.update { it + 1L }
    }

    fun deleteBook(bookId: Long) {
        synchronized(ioLock) {
            File(rootDir, "$bookId").deleteRecursively()
        }
        activeStates.update { current ->
            current.filterKeys { it.first != bookId }
        }
        diskRevision.update { it + 1L }
    }

    fun deleteAll() {
        synchronized(ioLock) {
            rootDir.deleteRecursively()
            rootDir.mkdirs()
        }
        activeStates.value = emptyMap()
        diskRevision.update { it + 1L }
    }

    fun listDownloadedBooks(): List<OfflineDownloadedBookSummary> {
        if (!rootDir.exists()) return emptyList()
        val summaries = mutableListOf<OfflineDownloadedBookSummary>()
        val bookDirs = rootDir.listFiles().orEmpty().filter { it.isDirectory }
        for (bookDir in bookDirs) {
            val bookId = bookDir.name.toLongOrNull() ?: continue
            val chapters = bookDir.listFiles().orEmpty()
                .filter { it.isDirectory }
                .mapNotNull { chDir ->
                    val chIdx = chDir.name.toIntOrNull() ?: return@mapNotNull null
                    val (_, manifest) = resolveBestPoolDirAndManifest(bookId, chIdx) ?: return@mapNotNull null
                    if (!manifest.pinned) return@mapNotNull null
                    manifest
                }
                .sortedBy { it.chapterIndex }
            if (chapters.isNotEmpty()) {
                val totalBytes = chapters.sumOf { ch ->
                    getChapterSizeBytes(bookId, ch.chapterIndex).coerceAtLeast(ch.totalBytes)
                }
                summaries.add(
                    OfflineDownloadedBookSummary(
                        bookId = bookId,
                        totalBytes = totalBytes,
                        chapters = chapters,
                    )
                )
            }
        }
        return summaries.sortedByDescending { summary ->
            summary.chapters.maxOfOrNull { it.createdAtMs } ?: 0L
        }
    }

    fun observeAllDownloadedBooks(): Flow<List<OfflineDownloadedBookSummary>> {
        return combine(activeStates, diskRevision) { _, _ ->
            listDownloadedBooks()
        }
    }

    internal fun updateState(bookId: Long, chapterIndex: Int, state: OfflineChapterDownloadState) {
        activeStates.update { current ->
            val mutable = current.toMutableMap()
            if (state is OfflineChapterDownloadState.NotDownloaded) {
                mutable.remove(bookId to chapterIndex)
            } else {
                mutable[bookId to chapterIndex] = state
            }
            mutable
        }
    }

    internal fun writeManifest(poolDir: File, manifest: OfflineChapterManifest): Boolean {
        synchronized(ioLock) {
            return try {
                poolDir.mkdirs()
                val mf = manifestFile(poolDir)
                val tmp = File(poolDir, "${mf.name}.tmp")
                tmp.writeText(manifest.toJsonString(), Charsets.UTF_8)
                if (mf.exists()) mf.delete()
                if (!tmp.renameTo(mf)) {
                    tmp.copyTo(mf, overwrite = true)
                    tmp.delete()
                }
                diskRevision.update { it + 1L }
                true
            } catch (t: Throwable) {
                Logger.e("OfflineTtsRepository: failed writing manifest: ${t.message}")
                false
            }
        }
    }

    private fun directorySizeBytes(dir: File): Long {
        return dir.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.sumOf { it.length() }
    }
}
