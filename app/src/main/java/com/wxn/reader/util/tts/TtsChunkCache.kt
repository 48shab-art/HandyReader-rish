package com.wxn.reader.util.tts

import android.content.Context
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.util.Logger
import com.wxn.reader.util.tts.offline.ManifestChunk
import com.wxn.reader.util.tts.offline.ManifestSentenceTiming
import com.wxn.reader.util.tts.offline.ManifestWordTiming
import com.wxn.reader.util.tts.offline.OfflineChapterManifest
import com.wxn.reader.util.tts.offline.OfflineTtsMode
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class CacheHitKind {
    EXACT,
    COMPATIBLE_VOICE_POOL,
}

data class CachedChunkAudio(
    val audio: PcmAudio,
    val boundaries: List<EdgeBoundary>,
    val pcmPolished: Boolean = false,
    val polishVersion: Int = if (pcmPolished) 1 else 0,
)

data class CacheLookupResult(
    val cached: CachedChunkAudio,
    val hitKind: CacheHitKind,
    val resolvedFolder: String,
    val resolvedEngine: String,
    val resolvedModel: String,
    val resolvedVoice: String,
)

/**
 * Unified audio pool cache under `filesDir/audio_pool/{bookId}/{chapterId}/{engine}_{model}_{voice}/`
 * using deterministic paragraph-locked chunk slots (`seg_000.wav`, `seg_001.wav`, ...) and `manifest.json`.
 * Unpinned live-cached chapters obey the configurable LRU storage limit; pinned chapters and
 * `filesDir/voice_previews/` are preserved.
 */
@Singleton
class TtsChunkCache @Inject constructor(
    @ApplicationContext val context: Context,
) {

    data class CacheKey(
        val bookId: Long,
        val chapterIndex: Int,
        val chunkIndex: Int,
        val engine: String,
        val model: String = "default",
        val voice: String,
        val dualVoiceEnabled: Boolean = false,
        val primaryVoice: String = voice,
        val secondaryVoice: String = "",
        val contentHash: String = "",
    )

    val rootDir: File by lazy {
        File(context.filesDir, AUDIO_POOL_DIR_NAME).apply { mkdirs() }
    }

    private val ioLock = Any()

    @Volatile
    private var poolUpdateListener: (() -> Unit)? = null

    fun setPoolUpdateListener(listener: (() -> Unit)?) {
        poolUpdateListener = listener
    }

    fun poolDirFor(key: CacheKey): File {
        return poolDirFor(rootDir, key.bookId, key.chapterIndex, key.engine, key.model, key.voice)
    }

    fun get(key: CacheKey): CachedChunkAudio? = getDetailed(key)?.cached

    fun getDetailed(key: CacheKey): CacheLookupResult? {
        val candidates = resolveExistingDirs(key, chunkIndexFilter = key.chunkIndex)
        for ((dir, hitKind) in candidates) {
            val wavFile = File(dir, slotFileName(key.chunkIndex))
            val metaFile = File(dir, slotMetaFileName(key.chunkIndex))
            if (!wavFile.exists() || wavFile.length() <= 44L) continue

            val manifestFile = File(dir, MANIFEST_FILE_NAME)
            val manifest = if (manifestFile.exists()) {
                runCatching {
                    OfflineChapterManifest.fromJsonString(manifestFile.readText(Charsets.UTF_8))
                }.getOrNull()
            } else {
                null
            }
            if (key.contentHash.isNotEmpty()) {
                val mc = manifest?.chunks?.firstOrNull { it.chunkIndex == key.chunkIndex }
                if (mc != null && mc.contentHash.isNotEmpty() && mc.contentHash != key.contentHash) {
                    continue
                }
            }

            val cached = try {
                val audio = readWavFile(wavFile) ?: continue
                val boundaries = readBoundaries(metaFile)
                val now = System.currentTimeMillis()
                wavFile.setLastModified(now)
                if (metaFile.exists()) metaFile.setLastModified(now)
                dir.setLastModified(now)
                CachedChunkAudio(
                    audio = audio,
                    boundaries = boundaries,
                    pcmPolished = manifest?.pcmPolished ?: false,
                    polishVersion = manifest?.polishVersion ?: if (manifest?.pcmPolished == true) 1 else 0,
                )
            } catch (t: Throwable) {
                Logger.w("TtsChunkCache: failed reading chunk ${key.chunkIndex}: ${t.message}")
                null
            }
            if (cached != null) {
                return CacheLookupResult(
                    cached = cached,
                    hitKind = hitKind,
                    resolvedFolder = dir.name,
                    resolvedEngine = manifest?.engine?.ifBlank { key.engine } ?: key.engine,
                    resolvedModel = manifest?.model?.ifBlank { key.model } ?: key.model,
                    resolvedVoice = manifest?.voice?.ifBlank { key.voice } ?: key.voice,
                )
            }
        }
        return null
    }

    fun contains(key: CacheKey): Boolean {
        val candidates = resolveExistingDirs(key, chunkIndexFilter = key.chunkIndex)
        for ((dir, _) in candidates) {
            val wavFile = File(dir, slotFileName(key.chunkIndex))
            if (!wavFile.exists() || wavFile.length() <= 44L) continue
            if (key.contentHash.isNotEmpty()) {
                val manifestFile = File(dir, MANIFEST_FILE_NAME)
                val manifest = if (manifestFile.exists()) {
                    runCatching {
                        OfflineChapterManifest.fromJsonString(manifestFile.readText(Charsets.UTF_8))
                    }.getOrNull()
                } else {
                    null
                }
                val mc = manifest?.chunks?.firstOrNull { it.chunkIndex == key.chunkIndex }
                if (mc != null && mc.contentHash.isNotEmpty() && mc.contentHash != key.contentHash) {
                    continue
                }
            }
            return true
        }
        return false
    }

    /**
     * Read-only helper returning normalized `[start..end]` cached chunk spans in `[0f, 1f]`
     * for YouTube-style scrubber buffering indicators. Safe to call on `Dispatchers.IO`.
     */
    fun getCachedChunkSpans(
        bookId: Long,
        chapterIndex: Int,
        engine: String,
        model: String,
        voice: String,
        totalChunksFallback: Int = 0,
    ): List<ClosedFloatingPointRange<Float>> {
        if (bookId <= 0L || chapterIndex < 0) return emptyList()
        val lookupKey = CacheKey(
            bookId = bookId,
            chapterIndex = chapterIndex,
            chunkIndex = 0,
            engine = engine,
            model = model.ifBlank { "default" },
            voice = voice,
        )
        val dir = resolveExistingDirs(lookupKey, chunkIndexFilter = null)
            .firstOrNull { (candidate, _) ->
                candidate.listFiles().orEmpty().any {
                    it.isFile && it.name.startsWith("seg_") && it.name.endsWith(".wav") && it.length() > 44L
                }
            }?.first ?: return emptyList()

        val manifestFile = File(dir, MANIFEST_FILE_NAME)
        val manifest = if (manifestFile.exists()) {
            runCatching { OfflineChapterManifest.fromJsonString(manifestFile.readText(Charsets.UTF_8)) }.getOrNull()
        } else null

        val wavIndices = dir.listFiles().orEmpty()
            .filter { it.isFile && it.name.startsWith("seg_") && it.name.endsWith(".wav") && it.length() > 44L }
            .mapNotNull { it.name.removePrefix("seg_").removeSuffix(".wav").toIntOrNull() }
            .toSet()
        if (wavIndices.isEmpty()) return emptyList()

        val totalChunks = maxOf(
            manifest?.totalChunksInChapter ?: 0,
            totalChunksFallback,
            (wavIndices.maxOrNull() ?: 0) + 1,
        ).coerceAtLeast(1)

        if (manifest != null && manifest.pinned && manifest.chunks.size >= totalChunks && manifest.totalDurationMs > 0L) {
            return listOf(0f..1f)
        }

        val rawRanges = wavIndices.sorted().map { idx ->
            val start = (idx.toFloat() / totalChunks.toFloat()).coerceIn(0f, 1f)
            val end = ((idx + 1).toFloat() / totalChunks.toFloat()).coerceIn(start, 1f)
            start..end
        }
        return mergeNormalizedSpans(rawRanges)
    }

    /**
     * Scans `audio_pool/{bookId}/{chapterIndex}/` and returns compact saved audio badges
     * such as `"HI · Edge"`, `"GU · Gemini"`, or `"EN · Edge"`.
     */
    fun listSavedLanguageEngineBadges(bookId: Long, chapterIndex: Int): List<String> {
        if (bookId <= 0L || chapterIndex < 0) return emptyList()
        val chDir = File(File(rootDir, "$bookId"), "$chapterIndex")
        if (!chDir.exists() || !chDir.isDirectory) return emptyList()
        val badges = LinkedHashSet<String>()
        for (sub in chDir.listFiles().orEmpty().filter { it.isDirectory }) {
            val mf = File(sub, MANIFEST_FILE_NAME)
            val manifest = if (mf.exists()) {
                runCatching { OfflineChapterManifest.fromJsonString(mf.readText(Charsets.UTF_8)) }.getOrNull()
            } else null
            val hasAudio = sub.listFiles().orEmpty()
                .any { it.isFile && it.name.startsWith("seg_") && it.name.endsWith(".wav") && it.length() > 44L }
            if (manifest == null || (!manifest.pinned && !hasAudio)) continue
            val engineShort = when (manifest.engine) {
                TTSEngineType.GEMINI.name -> "Gemini"
                TTSEngineType.EDGE_TTS.name -> "Edge"
                TTSEngineType.OFFLINE_NEURAL_AI.name -> "Offline"
                else -> "System"
            }
            val langTag = when {
                manifest.voice.contains("_lang_hi", ignoreCase = true) ||
                    manifest.voice.startsWith("hi-", ignoreCase = true) -> "HI"
                manifest.voice.contains("_lang_gu", ignoreCase = true) ||
                    manifest.voice.startsWith("gu-", ignoreCase = true) -> "GU"
                manifest.voice.contains("_lang_mr", ignoreCase = true) ||
                    manifest.voice.startsWith("mr-", ignoreCase = true) -> "MR"
                else -> null
            }
            if (langTag != null) {
                badges.add("$langTag · $engineShort")
            }
        }
        return badges.toList()
    }

    private fun mergeNormalizedSpans(spans: List<ClosedFloatingPointRange<Float>>): List<ClosedFloatingPointRange<Float>> {
        if (spans.isEmpty()) return emptyList()
        val sorted = spans.sortedBy { it.start }
        val merged = ArrayList<ClosedFloatingPointRange<Float>>(sorted.size)
        var curStart = sorted.first().start
        var curEnd = sorted.first().endInclusive
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (next.start <= curEnd + 0.004f) {
                curEnd = maxOf(curEnd, next.endInclusive)
            } else {
                merged.add(curStart..curEnd)
                curStart = next.start
                curEnd = next.endInclusive
            }
        }
        merged.add(curStart..curEnd)
        return merged
    }

    fun resolveExistingDir(key: CacheKey): File? {
        return resolveExistingDirs(key, chunkIndexFilter = key.chunkIndex).firstOrNull()?.first
    }

    fun resolveExistingDirs(
        key: CacheKey,
        chunkIndexFilter: Int? = null,
    ): List<Pair<File, CacheHitKind>> {
        if (key.bookId <= 0L || key.chapterIndex < 0) return emptyList()
        val results = ArrayList<Pair<File, CacheHitKind>>()
        val seenPaths = HashSet<String>()

        fun hasSlotIfNeeded(dir: File): Boolean {
            if (chunkIndexFilter == null) return true
            val wav = File(dir, slotFileName(chunkIndexFilter))
            return wav.exists() && wav.length() > 44L
        }

        val canonical = poolDirFor(rootDir, key.bookId, key.chapterIndex, key.engine, key.model, key.voice)
        if (canonical.exists() && canonical.isDirectory && hasSlotIfNeeded(canonical)) {
            results.add(canonical to CacheHitKind.EXACT)
            seenPaths.add(canonical.absolutePath)
        }

        val chDir = File(File(rootDir, "${key.bookId}"), "${key.chapterIndex}")
        if (!chDir.exists() || !chDir.isDirectory) return results

        val queryLangTag = extractLangTag(key.voice)
        val primaryBaseVoice = extractPrimaryBaseVoice(key.engine, key.primaryVoice.ifBlank { key.voice })

        data class ScoredCandidate(
            val dir: File,
            val exactVoice: Boolean,
            val nonDualVoice: Boolean,
            val pinned: Boolean,
            val wavCount: Int,
        )

        val candidates = ArrayList<ScoredCandidate>()
        for (sub in chDir.listFiles().orEmpty()) {
            if (!sub.isDirectory || !seenPaths.add(sub.absolutePath)) continue
            if (!hasSlotIfNeeded(sub)) continue

            val mf = File(sub, MANIFEST_FILE_NAME)
            val manifest = if (mf.exists()) {
                runCatching { OfflineChapterManifest.fromJsonString(mf.readText(Charsets.UTF_8)) }.getOrNull()
            } else {
                null
            }
            if (!isCompatiblePoolDir(
                    dirName = sub.name,
                    manifest = manifest,
                    engine = key.engine,
                    model = key.model,
                    primaryBaseVoice = primaryBaseVoice,
                    queryLangTag = queryLangTag,
                )
            ) {
                continue
            }

            val candidateVoice = manifest?.voice ?: sub.name
            val wavCount = sub.listFiles().orEmpty()
                .count { it.isFile && it.name.startsWith("seg_") && it.name.endsWith(".wav") && it.length() > 44L }
            candidates.add(
                ScoredCandidate(
                    dir = sub,
                    exactVoice = manifest?.voice == key.voice,
                    nonDualVoice = !candidateVoice.contains("_dv1_"),
                    pinned = manifest?.pinned == true,
                    wavCount = wavCount,
                )
            )
        }

        candidates
            .sortedWith(
                compareByDescending<ScoredCandidate> { it.exactVoice }
                    .thenByDescending { it.pinned }
                    .thenByDescending { it.nonDualVoice }
                    .thenByDescending { it.wavCount }
            )
            .forEach { results.add(it.dir to CacheHitKind.COMPATIBLE_VOICE_POOL) }

        return results
    }

    private fun extractLangTag(voice: String): String? {
        val idx = voice.indexOf("_lang_")
        if (idx < 0) return null
        return voice.substring(idx + "_lang_".length).substringBefore("_").ifBlank { null }
    }

    private fun extractPrimaryBaseVoice(engine: String, voice: String): String {
        return when (engine) {
            TTSEngineType.GEMINI.name -> GeminiTtsClient.sanitizeCoreVoiceName(voice)
            TTSEngineType.EDGE_TTS.name -> voice.substringBefore("_pr_").substringBefore("_lang_")
            else -> voice.substringBefore("_")
        }
    }

    private fun isCompatiblePoolDir(
        dirName: String,
        manifest: OfflineChapterManifest?,
        engine: String,
        model: String,
        primaryBaseVoice: String,
        queryLangTag: String?,
    ): Boolean {
        val candidateLang = manifest?.voice?.let(::extractLangTag) ?: extractLangTag(dirName)
        if (queryLangTag != candidateLang) return false

        if (manifest != null) {
            if (manifest.engine != engine) return false
            val modelMatches = when (engine) {
                TTSEngineType.GEMINI.name -> {
                    val alt = GeminiTtsClient.alternateModelFor(model)
                    model.isBlank() ||
                        manifest.model == model ||
                        (alt != null && manifest.model == alt)
                }
                TTSEngineType.EDGE_TTS.name -> {
                    model.isBlank() ||
                        manifest.model.isBlank() ||
                        manifest.model == model ||
                        model == "default" ||
                        model == "neural" ||
                        manifest.model == "default" ||
                        manifest.model == "neural"
                }
                else -> model.isBlank() || manifest.model == model || (model == "default" && manifest.model.isNotBlank())
            }
            if (!modelMatches) return false
            val manifestBaseVoice = extractPrimaryBaseVoice(engine, manifest.voice)
            return manifestBaseVoice.equals(primaryBaseVoice, ignoreCase = engine == TTSEngineType.GEMINI.name)
        }

        val baseSeg = sanitizeSegment(primaryBaseVoice)
        val candidateModels = when (engine) {
            TTSEngineType.GEMINI.name -> listOfNotNull(
                model.takeIf { it.isNotBlank() },
                GeminiTtsClient.alternateModelFor(model),
            ).distinct()
            TTSEngineType.EDGE_TTS.name -> listOf(model.ifBlank { "neural" }, "default", "neural").distinct()
            else -> listOf(model.ifBlank { "default" })
        }
        return candidateModels.any { candidateModel ->
            val prefix = "${sanitizeSegment(engine)}_${sanitizeSegment(candidateModel)}_$baseSeg"
            dirName == prefix || dirName.startsWith("${prefix}_")
        }
    }

    fun put(
        key: CacheKey,
        audio: PcmAudio,
        boundaries: List<EdgeBoundary> = emptyList(),
        chunk: SpeakChunk? = null,
        totalChunksInChapter: Int = 0,
        maxUnpinnedBytes: Long = DEFAULT_MAX_UNPINNED_BYTES,
        pcmPolished: Boolean = false,
        polishVersion: Int = if (pcmPolished) GeminiPcmPolish.POLISH_VERSION else 0,
    ) {
        if (audio.pcmBytes.isEmpty()) return
        synchronized(ioLock) {
            try {
                val dir = poolDirFor(key)
                dir.mkdirs()
                val wavFile = File(dir, slotFileName(key.chunkIndex))
                val tmpWav = File(dir, "${wavFile.name}.tmp")
                writeWavFile(tmpWav, audio)
                if (wavFile.exists()) wavFile.delete()
                if (!tmpWav.renameTo(wavFile)) {
                    tmpWav.copyTo(wavFile, overwrite = true)
                    tmpWav.delete()
                }

                val metaFile = File(dir, slotMetaFileName(key.chunkIndex))
                if (boundaries.isNotEmpty()) {
                    val tmpMeta = File(dir, "${metaFile.name}.tmp")
                    writeBoundaries(tmpMeta, boundaries)
                    if (metaFile.exists()) metaFile.delete()
                    if (!tmpMeta.renameTo(metaFile)) {
                        tmpMeta.copyTo(metaFile, overwrite = true)
                        tmpMeta.delete()
                    }
                } else if (metaFile.exists()) {
                    metaFile.delete()
                }

                updateManifestForLiveChunkLocked(
                    dir = dir,
                    key = key,
                    audio = audio,
                    wavFile = wavFile,
                    boundaries = boundaries,
                    chunk = chunk,
                    totalChunksInChapter = totalChunksInChapter,
                    pcmPolished = pcmPolished,
                    polishVersion = polishVersion,
                )

                if (maxUnpinnedBytes > 0L) {
                    trimUnpinnedToMaxSizeLocked(maxUnpinnedBytes)
                }
            } catch (t: Throwable) {
                Logger.w("TtsChunkCache: failed writing chunk ${key.chunkIndex}: ${t.message}")
            }
        }
        poolUpdateListener?.invoke()
    }

    fun trimUnpinnedToMaxSize(maxBytes: Long) {
        if (maxBytes <= 0L) return
        synchronized(ioLock) {
            trimUnpinnedToMaxSizeLocked(maxBytes)
        }
        poolUpdateListener?.invoke()
    }

    fun clearBook(bookId: Long) {
        synchronized(ioLock) {
            File(rootDir, "$bookId").deleteRecursively()
        }
        poolUpdateListener?.invoke()
    }

    /**
     * Returns `true` when any cached voice pool for `(bookId, chapterIndex)` holds a valid WAV
     * chunk whose manifest `contentHash` matches [paragraphHash].
     */
    fun hasChunkForParagraphHash(
        bookId: Long,
        chapterIndex: Int,
        paragraphHash: String,
    ): Boolean {
        if (bookId <= 0L || chapterIndex < 0 || paragraphHash.isBlank()) return false
        val chDir = File(File(rootDir, "$bookId"), "$chapterIndex")
        if (!chDir.exists() || !chDir.isDirectory) return false
        for (sub in chDir.listFiles().orEmpty().filter { it.isDirectory }) {
            val mf = File(sub, MANIFEST_FILE_NAME)
            if (!mf.exists()) continue
            val manifest = runCatching {
                OfflineChapterManifest.fromJsonString(mf.readText(Charsets.UTF_8))
            }.getOrNull() ?: continue
            val matchingChunk = manifest.chunks.firstOrNull {
                it.contentHash.isNotEmpty() && it.contentHash == paragraphHash
            } ?: continue
            val wavFile = File(sub, matchingChunk.fileName.ifBlank { slotFileName(matchingChunk.chunkIndex) })
            if (wavFile.exists() && wavFile.length() > 44L) {
                return true
            }
        }
        return false
    }

    /**
     * Invalidates ONLY chunk slots whose text hash is in [dirtyParagraphHashes] or whose paragraph
     * range overlaps [dirtyParagraphIndices]. Untouched chunks remain cached and existing
     * `pinned` / `pcmPolished` / `polishVersion` metadata on surviving chunks is preserved strictly
     * (never marking unpolished chunks as polished).
     *
     * @return total number of chunk slots removed across voice pools for this chapter.
     */
    fun invalidateModifiedParagraphs(
        bookId: Long,
        chapterIndex: Int,
        dirtyParagraphHashes: Set<String>,
        dirtyParagraphIndices: Set<Int> = emptySet(),
    ): Int {
        if (bookId <= 0L || chapterIndex < 0) return 0
        if (dirtyParagraphHashes.isEmpty() && dirtyParagraphIndices.isEmpty()) return 0

        var totalInvalidated = 0
        synchronized(ioLock) {
            val chDir = File(File(rootDir, "$bookId"), "$chapterIndex")
            if (!chDir.exists() || !chDir.isDirectory) return 0

            for (sub in chDir.listFiles().orEmpty().filter { it.isDirectory }) {
                try {
                    val manifestFile = File(sub, MANIFEST_FILE_NAME)
                    if (!manifestFile.exists()) continue
                    val manifest = runCatching {
                        OfflineChapterManifest.fromJsonString(manifestFile.readText(Charsets.UTF_8))
                    }.getOrNull() ?: continue

                    val (dirtyChunks, cleanChunks) = manifest.chunks.partition { mc ->
                        val hashMatch = mc.contentHash.isNotEmpty() && mc.contentHash in dirtyParagraphHashes
                        val indexMatch = dirtyParagraphIndices.isNotEmpty() &&
                            mc.firstParagraphIndex <= mc.lastParagraphIndex &&
                            (mc.firstParagraphIndex..mc.lastParagraphIndex).any { it in dirtyParagraphIndices }
                        hashMatch || indexMatch
                    }
                    if (dirtyChunks.isEmpty()) continue

                    for (mc in dirtyChunks) {
                        val wavFile = File(sub, mc.fileName.ifBlank { slotFileName(mc.chunkIndex) })
                        if (wavFile.exists()) wavFile.delete()
                        val metaFile = File(sub, slotMetaFileName(mc.chunkIndex))
                        if (metaFile.exists()) metaFile.delete()
                        totalInvalidated++
                    }

                    var cursorMs = 0L
                    val reindexed = cleanChunks.sortedBy { it.chunkIndex }.map { mc ->
                        val start = cursorMs
                        val end = start + mc.durationMs
                        cursorMs = end
                        mc.copy(startMsInChapter = start, endMsInChapter = end)
                    }
                    val survivingChunkIndices = reindexed.mapTo(HashSet()) { it.chunkIndex }
                    val survivingMappings = manifest.paragraphMappings.filter { it.chunkIndex in survivingChunkIndices }
                    val dirBytes = sub.listFiles().orEmpty().filter { it.isFile }.sumOf { it.length() }
                    val updatedManifest = manifest.copy(
                        totalDurationMs = cursorMs,
                        totalBytes = dirBytes,
                        createdAtMs = System.currentTimeMillis(),
                        chunks = reindexed,
                        paragraphMappings = survivingMappings,
                        pcmPolished = manifest.pcmPolished,
                        polishVersion = manifest.polishVersion,
                    )
                    val tmpManifest = File(sub, "$MANIFEST_FILE_NAME.tmp")
                    tmpManifest.writeText(updatedManifest.toJsonString(), Charsets.UTF_8)
                    if (manifestFile.exists()) manifestFile.delete()
                    if (!tmpManifest.renameTo(manifestFile)) {
                        tmpManifest.copyTo(manifestFile, overwrite = true)
                        tmpManifest.delete()
                    }
                } catch (t: Throwable) {
                    Logger.w("TtsChunkCache: failed invalidating paragraphs for book=$bookId ch=$chapterIndex in ${sub.name}: ${t.message}")
                }
            }
        }
        if (totalInvalidated > 0) {
            poolUpdateListener?.invoke()
        }
        return totalInvalidated
    }

    private fun updateManifestForLiveChunkLocked(
        dir: File,
        key: CacheKey,
        audio: PcmAudio,
        wavFile: File,
        boundaries: List<EdgeBoundary>,
        chunk: SpeakChunk?,
        totalChunksInChapter: Int,
        pcmPolished: Boolean,
        polishVersion: Int,
    ) {
        val manifestFile = File(dir, MANIFEST_FILE_NAME)
        val existing = if (manifestFile.exists()) {
            runCatching { OfflineChapterManifest.fromJsonString(manifestFile.readText(Charsets.UTF_8)) }.getOrNull()
        } else {
            null
        }
        val safeRate = audio.sampleRate.coerceAtLeast(8000)
        val safeChannels = audio.channelCount.coerceIn(1, 2)
        val bytesPerFrame = 2 * safeChannels
        val frames = (audio.pcmBytes.size / bytesPerFrame).toLong()
        val durationMs = ((frames * 1000L) / safeRate).coerceAtLeast(1L)

        val wordTimings = boundaries.filter { it.isWord }.map {
            ManifestWordTiming(offsetMs = it.offsetMs, durationMs = it.durationMs, text = it.text)
        }
        val sentenceTimings = if (chunk != null) {
            TtsChunker.computeSegmentTimings(chunk, durationMs, boundaries).map {
                ManifestSentenceTiming(
                    sentenceIndex = it.sentenceIndex,
                    paragraphIndex = it.paragraphIndex,
                    startMs = it.startMs,
                    endMs = it.endMs,
                    startTextOffset = it.locator.startTextOffset,
                    endTextOffset = it.locator.endTextOffset,
                )
            }
        } else {
            emptyList()
        }

        val updatedChunks = (existing?.chunks.orEmpty().filter { it.chunkIndex != key.chunkIndex } + ManifestChunk(
            chunkIndex = key.chunkIndex,
            fileName = wavFile.name,
            durationMs = durationMs,
            startMsInChapter = 0L,
            endMsInChapter = durationMs,
            firstSentenceIndex = chunk?.firstSentenceIndex ?: 0,
            lastSentenceIndex = chunk?.lastSentenceIndex ?: 0,
            firstParagraphIndex = chunk?.firstParagraphIndex ?: 0,
            lastParagraphIndex = chunk?.lastParagraphIndex ?: 0,
            textLength = chunk?.text?.length ?: 0,
            contentHash = chunk?.contentHash ?: key.contentHash,
            wordTimings = wordTimings,
            sentenceTimings = sentenceTimings,
        )).sortedBy { it.chunkIndex }

        var cursorMs = 0L
        val reindexedChunks = updatedChunks.map { mc ->
            val start = cursorMs
            val end = start + mc.durationMs
            cursorMs = end
            mc.copy(startMsInChapter = start, endMsInChapter = end)
        }

        val mode = existing?.mode ?: when (key.engine) {
            TTSEngineType.GEMINI.name -> OfflineTtsMode.HIGH_QUALITY_GEMINI
            TTSEngineType.OFFLINE_NEURAL_AI.name -> OfflineTtsMode.OFFLINE_NEURAL_AI
            else -> OfflineTtsMode.FAST_EDGE
        }
        val resolvedTotalChunks = maxOf(
            totalChunksInChapter,
            existing?.totalChunksInChapter ?: 0,
            reindexedChunks.size,
        )
        val resolvedPolishVersion = if (pcmPolished) {
            polishVersion.coerceAtLeast(GeminiPcmPolish.POLISH_VERSION)
        } else {
            minOf(polishVersion, existing?.polishVersion ?: 0)
        }
        val dirBytes = dir.listFiles().orEmpty().filter { it.isFile }.sumOf { it.length() }
        val updatedManifest = OfflineChapterManifest(
            bookId = key.bookId,
            chapterIndex = key.chapterIndex,
            chapterTitle = existing?.chapterTitle.orEmpty(),
            mode = mode,
            engine = key.engine,
            model = key.model.ifBlank { existing?.model.orEmpty() },
            voice = key.voice,
            sampleRate = safeRate,
            channelCount = safeChannels,
            totalDurationMs = cursorMs,
            totalBytes = dirBytes,
            createdAtMs = System.currentTimeMillis(),
            chunks = reindexedChunks,
            paragraphMappings = existing?.paragraphMappings.orEmpty(),
            pinned = existing?.pinned ?: false,
            totalChunksInChapter = resolvedTotalChunks,
            pcmPolished = pcmPolished || (existing?.pcmPolished == true && resolvedPolishVersion > 0),
            polishVersion = if (pcmPolished) resolvedPolishVersion else (existing?.polishVersion ?: 0),
        )
        val tmpManifest = File(dir, "$MANIFEST_FILE_NAME.tmp")
        tmpManifest.writeText(updatedManifest.toJsonString(), Charsets.UTF_8)
        if (manifestFile.exists()) manifestFile.delete()
        if (!tmpManifest.renameTo(manifestFile)) {
            tmpManifest.copyTo(manifestFile, overwrite = true)
            tmpManifest.delete()
        }
    }

    private fun writeBoundaries(file: File, boundaries: List<EdgeBoundary>) {
        val arr = JSONArray()
        for (b in boundaries) {
            arr.put(
                JSONObject().apply {
                    put("offsetMs", b.offsetMs)
                    put("durationMs", b.durationMs)
                    put("text", b.text)
                    put("isWord", b.isWord)
                }
            )
        }
        val root = JSONObject().put("boundaries", arr)
        file.writeText(root.toString(), Charsets.UTF_8)
    }

    private fun readBoundaries(file: File): List<EdgeBoundary> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val arr = root.optJSONArray("boundaries") ?: return emptyList()
            val out = ArrayList<EdgeBoundary>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                out.add(
                    EdgeBoundary(
                        offsetMs = obj.optLong("offsetMs", 0L),
                        durationMs = obj.optLong("durationMs", 0L),
                        text = obj.optString("text", ""),
                        isWord = obj.optBoolean("isWord", false),
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun trimUnpinnedToMaxSizeLocked(maxBytes: Long) {
        if (!rootDir.exists()) return
        data class UnpinnedPoolEntry(
            val dir: File,
            val sizeBytes: Long,
            val lastModified: Long,
        )
        val unpinnedDirs = mutableListOf<UnpinnedPoolEntry>()
        var totalUnpinnedBytes = 0L

        for (bookDir in rootDir.listFiles().orEmpty().filter { it.isDirectory }) {
            for (chDir in bookDir.listFiles().orEmpty().filter { it.isDirectory }) {
                for (voiceDir in chDir.listFiles().orEmpty().filter { it.isDirectory }) {
                    val mf = File(voiceDir, MANIFEST_FILE_NAME)
                    val isPinned = if (mf.exists()) {
                        runCatching {
                            OfflineChapterManifest.fromJsonString(mf.readText(Charsets.UTF_8))?.pinned
                        }.getOrNull() == true
                    } else {
                        false
                    }
                    if (!isPinned) {
                        val files = voiceDir.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.toList()
                        val bytes = files.sumOf { it.length() }
                        val mtime = files.maxOfOrNull { it.lastModified() } ?: voiceDir.lastModified()
                        totalUnpinnedBytes += bytes
                        unpinnedDirs.add(UnpinnedPoolEntry(voiceDir, bytes, mtime))
                    }
                }
            }
        }

        if (totalUnpinnedBytes <= maxBytes) return
        val targetBytes = (maxBytes * 0.85).toLong()
        for (entry in unpinnedDirs.sortedBy { it.lastModified }) {
            if (totalUnpinnedBytes <= targetBytes) break
            if (entry.dir.deleteRecursively()) {
                totalUnpinnedBytes -= entry.sizeBytes
            }
        }
    }

    companion object {
        const val AUDIO_POOL_DIR_NAME = "audio_pool"
        const val MANIFEST_FILE_NAME = "manifest.json"
        const val DEFAULT_MAX_UNPINNED_BYTES = 500L * 1024L * 1024L

        fun sanitizeSegment(raw: String): String {
            return raw.ifBlank { "default" }
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .take(120)
        }

        fun voiceKeyForDualVoice(
            baseVoiceKey: String,
            dualVoiceEnabled: Boolean,
            primaryVoice: String,
            secondaryVoice: String,
        ): String {
            if (!dualVoiceEnabled) return baseVoiceKey
            val primaryTag = sanitizeSegment(primaryVoice)
            val secondaryTag = sanitizeSegment(secondaryVoice)
            return "${baseVoiceKey}_dv1_${primaryTag}_to_${secondaryTag}"
        }

        fun slotFileName(chunkIndex: Int): String {
            return String.format(Locale.US, "seg_%03d.wav", chunkIndex.coerceAtLeast(0))
        }

        fun slotMetaFileName(chunkIndex: Int): String {
            return String.format(Locale.US, "seg_%03d.meta.json", chunkIndex.coerceAtLeast(0))
        }

        fun poolFolderName(engine: String, model: String, voice: String): String {
            return "${sanitizeSegment(engine)}_${sanitizeSegment(model)}_${sanitizeSegment(voice)}"
        }

        fun poolDirFor(
            rootDir: File,
            bookId: Long,
            chapterIndex: Int,
            engine: String,
            model: String,
            voice: String,
        ): File {
            return File(
                File(File(rootDir, "$bookId"), "$chapterIndex"),
                poolFolderName(engine, model, voice),
            )
        }

        fun writeWavFile(file: File, audio: PcmAudio) {
            val pcm = audio.pcmBytes
            val sampleRate = audio.sampleRate.coerceAtLeast(8000)
            val channels = audio.channelCount.coerceIn(1, 2)
            val bitsPerSample = 16
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = channels * bitsPerSample / 8
            val dataSize = pcm.size
            val chunkSize = 36 + dataSize

            val header = ByteArray(44)
            header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte(); header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
            putIntLE(header, 4, chunkSize)
            header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte(); header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
            header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte(); header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
            putIntLE(header, 16, 16) // PCM fmt chunk size
            putShortLE(header, 20, 1) // PCM format
            putShortLE(header, 22, channels)
            putIntLE(header, 24, sampleRate)
            putIntLE(header, 28, byteRate)
            putShortLE(header, 32, blockAlign)
            putShortLE(header, 34, bitsPerSample)
            header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte(); header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
            putIntLE(header, 40, dataSize)

            file.outputStream().use { out ->
                out.write(header)
                out.write(pcm)
            }
        }

        fun writeFloatSamplesAsWav(file: File, samples: FloatArray, sampleRate: Int) {
            val pcm = ByteArray(samples.size * 2)
            for (i in samples.indices) {
                val clamped = samples[i].coerceIn(-1f, 1f)
                val s = (clamped * 32767f).toInt().toShort().toInt()
                pcm[i * 2] = (s and 0xFF).toByte()
                pcm[i * 2 + 1] = ((s ushr 8) and 0xFF).toByte()
            }
            writeWavFile(file, PcmAudio(pcmBytes = pcm, sampleRate = sampleRate, channelCount = 1))
        }

        fun readWavFile(file: File): PcmAudio? {
            if (!file.exists() || file.length() <= 44L) return null
            val bytes = file.readBytes()
            return PcmAudioDecoder.decodeWavOrPcm(bytes, "audio/wav")
        }

        private fun putIntLE(buf: ByteArray, offset: Int, value: Int) {
            buf[offset] = (value and 0xFF).toByte()
            buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
            buf[offset + 2] = ((value ushr 16) and 0xFF).toByte()
            buf[offset + 3] = ((value ushr 24) and 0xFF).toByte()
        }

        private fun putShortLE(buf: ByteArray, offset: Int, value: Int) {
            buf[offset] = (value and 0xFF).toByte()
            buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        }
    }
}
