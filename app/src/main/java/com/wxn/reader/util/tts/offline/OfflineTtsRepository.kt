package com.wxn.reader.util.tts.offline

import android.content.Context
import com.wxn.base.util.Logger
import com.wxn.reader.util.tts.PcmAudio
import com.wxn.reader.util.tts.TtsChunkCache
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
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
 * Disk repository for offline downloaded chapter audio (chunks + manifest.json)
 * plus live status, progress, storage size, delete, and tap-to-jump lookup APIs.
 */
@Singleton
class OfflineTtsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val rootDir: File by lazy {
        File(context.filesDir, OFFLINE_DIR_NAME).apply { mkdirs() }
    }

    private val ioLock = Any()

    // (bookId, chapterIndex) -> live state (tracks active downloads + cached disk states)
    private val activeStates = MutableStateFlow<Map<Pair<Long, Int>, OfflineChapterDownloadState>>(emptyMap())
    private val diskRevision = MutableStateFlow(0L)

    fun chapterDir(bookId: Long, chapterIndex: Int): File {
        return File(File(rootDir, "book_$bookId"), "ch_$chapterIndex")
    }

    fun tempChapterDir(bookId: Long, chapterIndex: Int): File {
        return File(File(rootDir, "book_$bookId"), "ch_${chapterIndex}.tmp")
    }

    fun manifestFile(bookId: Long, chapterIndex: Int): File {
        return File(chapterDir(bookId, chapterIndex), MANIFEST_FILE_NAME)
    }

    fun isChapterDownloaded(bookId: Long, chapterIndex: Int): Boolean {
        if (bookId <= 0L) return false
        val mf = manifestFile(bookId, chapterIndex)
        return mf.exists() && mf.length() > 0L
    }

    fun loadManifest(bookId: Long, chapterIndex: Int): OfflineChapterManifest? {
        if (bookId <= 0L) return null
        val mf = manifestFile(bookId, chapterIndex)
        if (!mf.exists()) return null
        return runCatching {
            OfflineChapterManifest.fromJsonString(mf.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    fun loadChunkAudio(bookId: Long, chapterIndex: Int, chunkIndex: Int): PcmAudio? {
        if (bookId <= 0L) return null
        val manifest = loadManifest(bookId, chapterIndex) ?: return null
        val chunkEntry = manifest.chunks.find { it.chunkIndex == chunkIndex } ?: return null
        val file = File(chapterDir(bookId, chapterIndex), chunkEntry.fileName)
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
        val manifest = loadManifest(bookId, chapterIndex)
        if (manifest != null) {
            return OfflineChapterDownloadState.Downloaded(
                sizeBytes = getChapterSizeBytes(bookId, chapterIndex),
                totalDurationMs = manifest.totalDurationMs,
                mode = manifest.mode,
                voice = manifest.voice,
            )
        }
        return OfflineChapterDownloadState.NotDownloaded
    }

    fun observeBookStatus(bookId: Long): Flow<Map<Int, OfflineChapterDownloadState>> {
        return activeStates.map { map ->
            val result = HashMap<Int, OfflineChapterDownloadState>()
            val bookDir = File(rootDir, "book_$bookId")
            if (bookDir.exists()) {
                bookDir.listFiles()?.forEach { dir ->
                    if (dir.isDirectory && dir.name.startsWith("ch_") && !dir.name.endsWith(".tmp")) {
                        val chIdx = dir.name.removePrefix("ch_").toIntOrNull()
                        if (chIdx != null) {
                            val manifest = loadManifest(bookId, chIdx)
                            if (manifest != null) {
                                result[chIdx] = OfflineChapterDownloadState.Downloaded(
                                    sizeBytes = directorySizeBytes(dir),
                                    totalDurationMs = manifest.totalDurationMs,
                                    mode = manifest.mode,
                                    voice = manifest.voice,
                                )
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
        val dir = chapterDir(bookId, chapterIndex)
        return if (dir.exists()) directorySizeBytes(dir) else 0L
    }

    fun getBookOfflineSizeBytes(bookId: Long): Long {
        val dir = File(rootDir, "book_$bookId")
        return if (dir.exists()) directorySizeBytes(dir) else 0L
    }

    fun getTotalOfflineSizeBytes(): Long {
        return if (rootDir.exists()) directorySizeBytes(rootDir) else 0L
    }

    fun deleteChapter(bookId: Long, chapterIndex: Int) {
        synchronized(ioLock) {
            chapterDir(bookId, chapterIndex).deleteRecursively()
            tempChapterDir(bookId, chapterIndex).deleteRecursively()
        }
        updateState(bookId, chapterIndex, OfflineChapterDownloadState.NotDownloaded)
        diskRevision.update { it + 1L }
    }

    fun deleteBook(bookId: Long) {
        synchronized(ioLock) {
            File(rootDir, "book_$bookId").deleteRecursively()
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
        val bookDirs = rootDir.listFiles().orEmpty()
            .filter { it.isDirectory && it.name.startsWith("book_") }
        for (bookDir in bookDirs) {
            val bookId = bookDir.name.removePrefix("book_").toLongOrNull() ?: continue
            val chapters = bookDir.listFiles().orEmpty()
                .filter { it.isDirectory && it.name.startsWith("ch_") && !it.name.endsWith(".tmp") }
                .mapNotNull { chDir ->
                    val chIdx = chDir.name.removePrefix("ch_").toIntOrNull() ?: return@mapNotNull null
                    loadManifest(bookId, chIdx)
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

    internal fun promoteTempChapter(
        bookId: Long,
        chapterIndex: Int,
        manifest: OfflineChapterManifest,
    ): Boolean {
        synchronized(ioLock) {
            val tmpDir = tempChapterDir(bookId, chapterIndex)
            val targetDir = chapterDir(bookId, chapterIndex)
            return try {
                val manifestTmp = File(tmpDir, MANIFEST_FILE_NAME)
                manifestTmp.writeText(manifest.toJsonString(), Charsets.UTF_8)
                if (targetDir.exists()) {
                    targetDir.deleteRecursively()
                }
                if (!tmpDir.renameTo(targetDir)) {
                    tmpDir.copyRecursively(targetDir, overwrite = true)
                    tmpDir.deleteRecursively()
                }
                diskRevision.update { it + 1L }
                true
            } catch (t: Throwable) {
                Logger.e("OfflineTtsRepository: failed promoting chapter $chapterIndex: ${t.message}")
                false
            }
        }
    }

    private fun directorySizeBytes(dir: File): Long {
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    companion object {
        private const val OFFLINE_DIR_NAME = "tts_offline_audio"
        private const val MANIFEST_FILE_NAME = "manifest.json"
    }
}
