package com.wxn.reader.util.tts.offline

import android.content.Context
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.util.Logger
import com.wxn.reader.util.tts.GeminiTtsClient
import com.wxn.reader.util.tts.PcmAudio
import com.wxn.reader.util.tts.TtsChunkCache
import com.wxn.reader.util.tts.TtsVoiceCatalog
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
 * Disk repository for the unified Chapter Audio Pool under
 * `filesDir/audio_pool/{bookId}/{chapterId}/{engine}_{model}_{voice}/`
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

    // (bookId, chapterIndex, folderName) -> live state (tracks active downloads + failures per voice/engine)
    private val activeStates = MutableStateFlow<Map<Triple<Long, Int, String>, OfflineChapterDownloadState>>(emptyMap())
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

    fun poolDir(
        bookId: Long,
        chapterIndex: Int,
        engine: String,
        model: String,
        voice: String,
    ): File {
        return TtsChunkCache.poolDirFor(rootDir, bookId, chapterIndex, engine, model, voice)
    }

    fun manifestFile(poolDir: File): File {
        return File(poolDir, TtsChunkCache.MANIFEST_FILE_NAME)
    }

    private fun countValidWavs(dir: File): Int {
        return dir.listFiles().orEmpty()
            .count { it.isFile && it.name.startsWith("seg_") && it.name.endsWith(".wav") && it.length() > 44L }
    }

    private fun resolvePoolDirAndManifest(
        bookId: Long,
        chapterIndex: Int,
        engine: String? = null,
        voice: String? = null,
        model: String? = null,
    ): Pair<File, OfflineChapterManifest>? {
        if (bookId <= 0L) return null
        if (!engine.isNullOrBlank() && !voice.isNullOrBlank()) {
            val resolvedModel = model.orEmpty().ifBlank { "default" }
            val dir = poolDir(bookId, chapterIndex, engine, resolvedModel, voice)
            val canonicalManifest = loadManifestForPool(dir)
            if (canonicalManifest != null && (canonicalManifest.pinned || countValidWavs(dir) > 0)) {
                return dir to canonicalManifest
            }

            val chDir = chapterBaseDir(bookId, chapterIndex)
            if (chDir.exists()) {
                val queryLang = extractLangTag(voice)
                val queryBaseVoice = when (engine) {
                    TTSEngineType.GEMINI.name -> GeminiTtsClient.sanitizeCoreVoiceName(voice)
                    TTSEngineType.EDGE_TTS.name -> voice.substringBefore("_pr_").substringBefore("_lang_")
                    else -> voice.substringBefore("_")
                }

                data class ScoredPool(
                    val dir: File,
                    val manifest: OfflineChapterManifest,
                    val exactVoice: Boolean,
                    val exactModel: Boolean,
                    val nonDualVoice: Boolean,
                    val wavCount: Int,
                )

                val scored = ArrayList<ScoredPool>()
                for (sub in chDir.listFiles().orEmpty()) {
                    if (!sub.isDirectory) continue
                    val m = loadManifestForPool(sub) ?: continue
                    if (m.engine != engine) continue
                    if (extractLangTag(m.voice) != queryLang) continue

                    val modelMatches = when (engine) {
                        TTSEngineType.GEMINI.name -> {
                            val alt = if (!model.isNullOrBlank()) GeminiTtsClient.alternateModelFor(model) else null
                            model.isNullOrBlank() ||
                                m.model == model ||
                                (alt != null && m.model == alt)
                        }
                        TTSEngineType.EDGE_TTS.name -> {
                            model.isNullOrBlank() ||
                                m.model == model ||
                                model == "default" ||
                                model == "neural" ||
                                m.model == "default" ||
                                m.model == "neural"
                        }
                        else -> model.isNullOrBlank() || m.model == model || (model == "default" && m.model.isNotBlank())
                    }
                    if (!modelMatches) continue

                    val manifestBaseVoice = when (engine) {
                        TTSEngineType.GEMINI.name -> GeminiTtsClient.sanitizeCoreVoiceName(m.voice)
                        TTSEngineType.EDGE_TTS.name -> m.voice.substringBefore("_pr_").substringBefore("_lang_")
                        else -> m.voice.substringBefore("_")
                    }
                    val voiceMatches = manifestBaseVoice.equals(
                        queryBaseVoice,
                        ignoreCase = engine == TTSEngineType.GEMINI.name,
                    )
                    if (!voiceMatches) continue

                    val wavCount = countValidWavs(sub)
                    if (wavCount <= 0 && !m.pinned) continue

                    scored.add(
                        ScoredPool(
                            dir = sub,
                            manifest = m,
                            exactVoice = m.voice == voice,
                            exactModel = model.isNullOrBlank() || m.model == model,
                            nonDualVoice = !m.voice.contains("_dv1_"),
                            wavCount = wavCount,
                        )
                    )
                }

                scored.maxWithOrNull(
                    compareBy<ScoredPool> { it.wavCount > 0 }
                        .thenBy { it.manifest.pinned && it.wavCount > 0 }
                        .thenBy { it.exactVoice }
                        .thenBy { it.exactModel }
                        .thenBy { it.nonDualVoice }
                        .thenBy { it.wavCount }
                )?.let { return it.dir to it.manifest }
            }

            if (canonicalManifest != null) return dir to canonicalManifest
            return null
        }

        val chDir = chapterBaseDir(bookId, chapterIndex)
        if (!chDir.exists()) return null
        val candidates = chDir.listFiles().orEmpty()
            .filter { it.isDirectory }
            .mapNotNull { dir ->
                val manifest = loadManifestForPool(dir) ?: return@mapNotNull null
                if (!engine.isNullOrBlank() && manifest.engine != engine) return@mapNotNull null
                if (!model.isNullOrBlank() && manifest.model.isNotBlank() && manifest.model != model) return@mapNotNull null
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

    fun isChapterDownloaded(
        bookId: Long,
        chapterIndex: Int,
        engine: String? = null,
        voice: String? = null,
        model: String? = null,
    ): Boolean {
        val resolved = resolvePoolDirAndManifest(bookId, chapterIndex, engine, voice, model) ?: return false
        return resolved.second.pinned && resolved.second.chunks.isNotEmpty()
    }

    fun loadManifest(
        bookId: Long,
        chapterIndex: Int,
        engine: String? = null,
        voice: String? = null,
        model: String? = null,
    ): OfflineChapterManifest? {
        return resolvePoolDirAndManifest(bookId, chapterIndex, engine, voice, model)?.second
    }

    fun loadManifestForPool(poolDir: File): OfflineChapterManifest? {
        val mf = manifestFile(poolDir)
        if (!mf.exists()) return null
        return runCatching {
            OfflineChapterManifest.fromJsonString(mf.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    fun loadChunkAudio(
        bookId: Long,
        chapterIndex: Int,
        chunkIndex: Int,
        engine: String? = null,
        voice: String? = null,
        model: String? = null,
    ): PcmAudio? {
        val (dir, manifest) = resolvePoolDirAndManifest(bookId, chapterIndex, engine, voice, model) ?: return null
        val chunkEntry = manifest.chunks.find { it.chunkIndex == chunkIndex }
        val file = if (chunkEntry != null) {
            File(dir, chunkEntry.fileName)
        } else {
            File(dir, TtsChunkCache.slotFileName(chunkIndex))
        }
        return TtsChunkCache.readWavFile(file)
    }

    /**
     * Offline tap-to-jump sync scoped strictly to `(engine, voice, model)`.
     */
    fun findParagraphTarget(
        bookId: Long,
        chapterIndex: Int,
        paragraphIndex: Int,
        engine: String? = null,
        voice: String? = null,
        model: String? = null,
    ): OfflineParagraphTarget? {
        val manifest = loadManifest(bookId, chapterIndex, engine, voice, model) ?: return null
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

    fun findSubBlockTarget(
        bookId: Long,
        chapterIndex: Int,
        paragraphIndex: Int,
        charOffset: Int,
        engine: String? = null,
        voice: String? = null,
        model: String? = null,
    ): OfflineParagraphTarget? {
        val manifest = loadManifest(bookId, chapterIndex, engine, voice, model) ?: return null
        if (charOffset >= 0) {
            for (mc in manifest.chunks) {
                val matchedSt = mc.sentenceTimings.firstOrNull { st ->
                    st.paragraphIndex == paragraphIndex &&
                        st.endTextOffset > st.startTextOffset &&
                        charOffset in st.startTextOffset until st.endTextOffset
                } ?: mc.sentenceTimings.lastOrNull { st ->
                    st.paragraphIndex == paragraphIndex &&
                        st.endTextOffset > st.startTextOffset &&
                        charOffset >= st.startTextOffset
                }
                if (matchedSt != null) {
                    val startInChunk = matchedSt.startMs.coerceAtLeast(0L)
                    return OfflineParagraphTarget(
                        chunkIndex = mc.chunkIndex,
                        sentenceIndex = matchedSt.sentenceIndex,
                        offsetMsInChunk = startInChunk,
                        offsetMsInChapter = mc.startMsInChapter + startInChunk,
                    )
                }
            }
        }
        return findParagraphTarget(bookId, chapterIndex, paragraphIndex, engine, voice, model)
    }

    fun findChapterPositionTarget(
        bookId: Long,
        chapterIndex: Int,
        positionMsInChapter: Long,
        engine: String? = null,
        voice: String? = null,
        model: String? = null,
    ): OfflineChapterPositionTarget? {
        val manifest = loadManifest(bookId, chapterIndex, engine, voice, model) ?: return null
        if (!manifest.pinned || manifest.chunks.isEmpty()) return null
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

    private fun folderMatchesIdentity(folderName: String, identity: VoicePoolIdentity): Boolean {
        val queryLang = extractLangTag(identity.voice)
        val folderLang = extractLangTag(folderName)
        if (queryLang != folderLang) return false

        val exact = TtsChunkCache.poolFolderName(identity.engine, identity.model, identity.voice)
        if (folderName == exact) return true
        return when (identity.engine) {
            TTSEngineType.GEMINI.name -> {
                val baseVoice = TtsChunkCache.sanitizeSegment(
                    GeminiTtsClient.sanitizeCoreVoiceName(identity.voice)
                )
                val models = listOfNotNull(
                    identity.model.takeIf { it.isNotBlank() },
                    GeminiTtsClient.alternateModelFor(identity.model),
                ).distinct()
                models.any { m ->
                    val prefix = "${TtsChunkCache.sanitizeSegment(identity.engine)}_${TtsChunkCache.sanitizeSegment(m)}_$baseVoice"
                    folderName == prefix || folderName.startsWith("${prefix}_")
                }
            }
            TTSEngineType.EDGE_TTS.name -> {
                val baseVoice = TtsChunkCache.sanitizeSegment(
                    identity.voice.substringBefore("_pr_").substringBefore("_lang_")
                )
                val models = listOf(identity.model.ifBlank { "default" }, "default", "neural").distinct()
                models.any { m ->
                    val prefix = "${TtsChunkCache.sanitizeSegment(identity.engine)}_${TtsChunkCache.sanitizeSegment(m)}_$baseVoice"
                    folderName == prefix || folderName.startsWith("${prefix}_pr_")
                }
            }
            TTSEngineType.OFFLINE_NEURAL_AI.name -> {
                val engineSeg = TtsChunkCache.sanitizeSegment(identity.engine)
                val voiceSeg = TtsChunkCache.sanitizeSegment(identity.voice)
                if (identity.model == "default" || identity.model.isBlank()) {
                    folderName.startsWith("${engineSeg}_") && folderName.endsWith("_$voiceSeg")
                } else {
                    val modelSeg = TtsChunkCache.sanitizeSegment(identity.model)
                    folderName == "${engineSeg}_${modelSeg}_$voiceSeg"
                }
            }
            else -> false
        }
    }

    private fun extractLangTag(voiceOrFolder: String): String? {
        val idx = voiceOrFolder.indexOf("_lang_")
        if (idx < 0) return null
        return voiceOrFolder.substring(idx + "_lang_".length).substringBefore("_").ifBlank { null }
    }

    private fun resolveInMemoryStateForIdentity(
        statesMap: Map<Triple<Long, Int, String>, OfflineChapterDownloadState>,
        bookId: Long,
        chapterIndex: Int,
        identity: VoicePoolIdentity,
    ): OfflineChapterDownloadState? {
        val folder = TtsChunkCache.poolFolderName(identity.engine, identity.model, identity.voice)
        statesMap[Triple(bookId, chapterIndex, folder)]
            ?.takeIf { it !is OfflineChapterDownloadState.NotDownloaded }
            ?.let { return it }
        val candidates = statesMap.entries
            .filter { (k, st) ->
                k.first == bookId &&
                    k.second == chapterIndex &&
                    st !is OfflineChapterDownloadState.NotDownloaded &&
                    folderMatchesIdentity(k.third, identity)
            }
        candidates.firstOrNull { it.value is OfflineChapterDownloadState.Downloading }?.let { return it.value }
        candidates.firstOrNull { it.value is OfflineChapterDownloadState.Queued }?.let { return it.value }
        candidates.firstOrNull { it.value is OfflineChapterDownloadState.Downloaded }?.let { return it.value }
        return candidates.firstOrNull()?.value
    }

    fun getChapterStatus(
        bookId: Long,
        chapterIndex: Int,
        identity: VoicePoolIdentity? = null,
    ): OfflineChapterDownloadState {
        if (identity != null) {
            resolveInMemoryStateForIdentity(activeStates.value, bookId, chapterIndex, identity)?.let { return it }
            return computeDiskStateForVoice(bookId, chapterIndex, identity)
        }
        val matching = activeStates.value.entries
            .filter { (k, st) -> k.first == bookId && k.second == chapterIndex && st !is OfflineChapterDownloadState.NotDownloaded }
        matching.firstOrNull { (k, _) -> k.third != "default" }?.let { return it.value }
        matching.firstOrNull()?.let { return it.value }
        return computeDiskState(bookId, chapterIndex)
    }

    private fun computeDiskStateForVoice(
        bookId: Long,
        chapterIndex: Int,
        identity: VoicePoolIdentity,
    ): OfflineChapterDownloadState {
        val (dir, manifest) = resolvePoolDirAndManifest(
            bookId = bookId,
            chapterIndex = chapterIndex,
            engine = identity.engine,
            voice = identity.voice,
            model = identity.model,
        ) ?: return OfflineChapterDownloadState.NotDownloaded
        return manifestToState(dir, manifest)
    }

    private fun computeDiskState(bookId: Long, chapterIndex: Int): OfflineChapterDownloadState {
        val (dir, manifest) = resolvePoolDirAndManifest(bookId, chapterIndex)
            ?: return OfflineChapterDownloadState.NotDownloaded
        return manifestToState(dir, manifest)
    }

    private fun manifestToState(dir: File, manifest: OfflineChapterManifest): OfflineChapterDownloadState {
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

    private fun cachedPercentForIdentity(
        bookId: Long,
        chapterIndex: Int,
        identity: VoicePoolIdentity,
    ): Int {
        val primary = when (val st = getChapterStatus(bookId, chapterIndex, identity)) {
            is OfflineChapterDownloadState.Downloaded -> 100
            is OfflineChapterDownloadState.Downloading -> (st.progress * 100f).toInt().coerceIn(0, 99)
            is OfflineChapterDownloadState.Partial -> (st.progress * 100f).toInt().coerceIn(1, 99)
            else -> 0
        }
        if (primary > 0 || identity.engine != TTSEngineType.GEMINI.name) return primary
        val altModel = GeminiTtsClient.alternateModelFor(identity.model) ?: return 0
        return when (val st = getChapterStatus(bookId, chapterIndex, identity.copy(model = altModel))) {
            is OfflineChapterDownloadState.Downloaded -> 100
            is OfflineChapterDownloadState.Downloading -> (st.progress * 100f).toInt().coerceIn(0, 99)
            is OfflineChapterDownloadState.Partial -> (st.progress * 100f).toInt().coerceIn(1, 99)
            else -> 0
        }
    }

    fun listSavedVoicesForChapter(
        bookId: Long,
        chapterIndex: Int,
    ): List<SavedChapterVoiceInfo> {
        if (bookId <= 0L) return emptyList()
        val chDir = chapterBaseDir(bookId, chapterIndex)
        if (!chDir.exists()) return emptyList()
        return chDir.listFiles().orEmpty()
            .filter { it.isDirectory }
            .mapNotNull { dir ->
                val manifest = loadManifestForPool(dir) ?: return@mapNotNull null
                val wavCount = dir.listFiles().orEmpty()
                    .count { it.isFile && it.name.startsWith("seg_") && it.name.endsWith(".wav") && it.length() > 44L }
                if (wavCount == 0 && !manifest.pinned) return@mapNotNull null
                val total = manifest.totalChunksInChapter.coerceAtLeast(wavCount).coerceAtLeast(1)
                val pct = if (manifest.pinned && wavCount > 0) 100 else ((wavCount * 100) / total).coerceIn(1, 99)
                SavedChapterVoiceInfo(
                    engine = manifest.engine,
                    model = manifest.model.ifBlank { "default" },
                    voice = manifest.voice,
                    displayName = formatVoiceDisplayLabel(manifest.engine, manifest.voice),
                    isPinned = manifest.pinned && wavCount > 0,
                    cachedPercent = pct,
                    sizeBytes = directorySizeBytes(dir),
                    totalDurationMs = manifest.totalDurationMs,
                )
            }
            .sortedWith(
                compareByDescending<SavedChapterVoiceInfo> { it.isPinned }
                    .thenByDescending { it.cachedPercent }
                    .thenBy { it.displayName }
            )
    }

    fun findPlayableSavedVoiceForChapter(
        bookId: Long,
        chapterIndex: Int,
        exclude: VoicePoolIdentity,
    ): SavedChapterVoiceInfo? {
        val excludeFolder = TtsChunkCache.poolFolderName(exclude.engine, exclude.model, exclude.voice)
        return listSavedVoicesForChapter(bookId, chapterIndex)
            .firstOrNull { saved ->
                saved.isPinned &&
                    TtsChunkCache.poolFolderName(saved.engine, saved.model, saved.voice) != excludeFolder
            }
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
            val bookEntries = map.entries.filter { it.key.first == bookId }
                .sortedBy { if (it.key.third == "default") 0 else 1 }
            for ((key, state) in bookEntries) {
                if (state is OfflineChapterDownloadState.NotDownloaded) {
                    result.remove(key.second)
                } else {
                    result[key.second] = state
                }
            }
            result
        }
    }

    fun observeBookScopedStatus(
        bookId: Long,
        activeIdentity: VoicePoolIdentity,
        geminiIdentity: VoicePoolIdentity,
        edgeIdentity: VoicePoolIdentity,
        offlineIdentity: VoicePoolIdentity,
    ): Flow<Map<Int, ScopedChapterDownloadStatus>> {
        val activeFolder = TtsChunkCache.poolFolderName(activeIdentity.engine, activeIdentity.model, activeIdentity.voice)
        return combine(activeStates, diskRevision) { statesMap, _ ->
            val result = HashMap<Int, ScopedChapterDownloadStatus>()
            val chapterIndices = HashSet<Int>()
            val bookDir = File(rootDir, "$bookId")
            if (bookDir.exists()) {
                bookDir.listFiles()?.forEach { chDir ->
                    if (chDir.isDirectory) {
                        chDir.name.toIntOrNull()?.let { chapterIndices.add(it) }
                    }
                }
            }
            for (k in statesMap.keys) {
                if (k.first == bookId) chapterIndices.add(k.second)
            }

            for (chIdx in chapterIndices) {
                val scopedInMemory = resolveInMemoryStateForIdentity(statesMap, bookId, chIdx, activeIdentity)
                val anyInFlight = if (scopedInMemory == null) {
                    val chapterEntries = statesMap.entries.filter { (k, st) ->
                        k.first == bookId &&
                            k.second == chIdx &&
                            (st is OfflineChapterDownloadState.Downloading ||
                                st is OfflineChapterDownloadState.Queued ||
                                st is OfflineChapterDownloadState.Failed)
                    }
                    chapterEntries.firstOrNull { it.value is OfflineChapterDownloadState.Downloading }?.value
                        ?: chapterEntries.firstOrNull { it.value is OfflineChapterDownloadState.Queued }?.value
                        ?: chapterEntries.firstOrNull { it.value is OfflineChapterDownloadState.Failed }?.value
                } else {
                    null
                }
                val activeState = scopedInMemory
                    ?: anyInFlight
                    ?: computeDiskStateForVoice(bookId, chIdx, activeIdentity).let { primaryDisk ->
                        if (primaryDisk !is OfflineChapterDownloadState.NotDownloaded ||
                            activeIdentity.engine != TTSEngineType.GEMINI.name
                        ) {
                            primaryDisk
                        } else {
                            val altModel = GeminiTtsClient.alternateModelFor(activeIdentity.model)
                            if (altModel != null) {
                                computeDiskStateForVoice(bookId, chIdx, activeIdentity.copy(model = altModel))
                            } else {
                                primaryDisk
                            }
                        }
                    }

                val allSaved = listSavedVoicesForChapter(bookId, chIdx)
                val otherSaved = allSaved.filter { saved ->
                    val folder = TtsChunkCache.poolFolderName(saved.engine, saved.model, saved.voice)
                    folder != activeFolder && saved.isPinned
                }
                val enginePcts = mapOf(
                    OfflineTtsMode.HIGH_QUALITY_GEMINI to cachedPercentForIdentity(bookId, chIdx, geminiIdentity),
                    OfflineTtsMode.FAST_EDGE to cachedPercentForIdentity(bookId, chIdx, edgeIdentity),
                    OfflineTtsMode.OFFLINE_NEURAL_AI to cachedPercentForIdentity(bookId, chIdx, offlineIdentity),
                )
                result[chIdx] = ScopedChapterDownloadStatus(
                    activeState = activeState,
                    otherSavedVoices = otherSaved,
                    enginePercentages = enginePcts,
                )
            }
            result
        }
    }

    /**
     * Returns voice keys (`"GEMINI:Sulafat"`, `"EDGE_TTS:en-US-AvaMultilingualNeural"`,
     * `"OFFLINE_NEURAL_AI:model_spk0"`) that have at least one pinned downloaded chapter on disk
     * (for [bookId] if > 0, or across all books if <= 0).
     */
    fun getDownloadedVoiceTags(bookId: Long = -1L): Set<String> {
        if (!rootDir.exists()) return emptySet()
        val tags = HashSet<String>()
        val bookDirs = if (bookId > 0L) {
            listOf(File(rootDir, "$bookId")).filter { it.exists() && it.isDirectory }
        } else {
            rootDir.listFiles().orEmpty().filter { it.isDirectory }
        }
        for (bDir in bookDirs) {
            for (chDir in bDir.listFiles().orEmpty().filter { it.isDirectory }) {
                for (voiceDir in chDir.listFiles().orEmpty().filter { it.isDirectory }) {
                    val m = loadManifestForPool(voiceDir) ?: continue
                    if (!m.pinned || m.chunks.isEmpty()) continue
                    when (m.engine) {
                        TTSEngineType.GEMINI.name -> {
                            val baseVoice = m.voice.substringBefore("_")
                            tags.add("GEMINI:$baseVoice")
                        }
                        TTSEngineType.EDGE_TTS.name -> {
                            tags.add("EDGE_TTS:${m.voice}")
                        }
                        TTSEngineType.OFFLINE_NEURAL_AI.name -> {
                            tags.add("OFFLINE_NEURAL_AI:${m.model}_${m.voice}")
                        }
                    }
                }
            }
        }
        return tags
    }

    fun observeDownloadedVoiceTags(bookId: Long = -1L): Flow<Set<String>> {
        return combine(activeStates, diskRevision) { _, _ ->
            getDownloadedVoiceTags(bookId)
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

    fun deleteChapter(
        bookId: Long,
        chapterIndex: Int,
        engine: String? = null,
        voice: String? = null,
        model: String? = null,
    ) {
        synchronized(ioLock) {
            if (!engine.isNullOrBlank() && !voice.isNullOrBlank()) {
                val resolvedDir = resolvePoolDirAndManifest(bookId, chapterIndex, engine, voice, model)?.first
                    ?: poolDir(bookId, chapterIndex, engine, model.orEmpty().ifBlank { "default" }, voice)
                resolvedDir.deleteRecursively()
                val chDir = chapterBaseDir(bookId, chapterIndex)
                if (chDir.exists() && chDir.listFiles().isNullOrEmpty()) {
                    chDir.delete()
                }
            } else {
                chapterBaseDir(bookId, chapterIndex).deleteRecursively()
            }
        }
        activeStates.update { current ->
            if (!engine.isNullOrBlank() && !voice.isNullOrBlank()) {
                val targetId = VoicePoolIdentity(
                    engine = engine,
                    model = model.orEmpty().ifBlank { "default" },
                    voice = voice,
                )
                current.filterKeys { k ->
                    !(k.first == bookId && k.second == chapterIndex && folderMatchesIdentity(k.third, targetId))
                }
            } else {
                current.filterKeys { !(it.first == bookId && it.second == chapterIndex) }
            }
        }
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
            val pinnedEntries = bookDir.listFiles().orEmpty()
                .filter { it.isDirectory }
                .flatMap { chDir ->
                    if (chDir.name.toIntOrNull() == null) return@flatMap emptyList()
                    chDir.listFiles().orEmpty()
                        .filter { it.isDirectory }
                        .mapNotNull { voiceDir ->
                            val manifest = loadManifestForPool(voiceDir) ?: return@mapNotNull null
                            if (!manifest.pinned) return@mapNotNull null
                            val actualBytes = directorySizeBytes(voiceDir).coerceAtLeast(manifest.totalBytes)
                            manifest.copy(totalBytes = actualBytes)
                        }
                }
                .sortedWith(compareBy<OfflineChapterManifest> { it.chapterIndex }.thenBy { it.engine }.thenBy { it.voice })
            if (pinnedEntries.isNotEmpty()) {
                val totalBytes = pinnedEntries.sumOf { it.totalBytes }
                summaries.add(
                    OfflineDownloadedBookSummary(
                        bookId = bookId,
                        totalBytes = totalBytes,
                        chapters = pinnedEntries,
                    )
                )
            }
        }
        return summaries.sortedByDescending { summary ->
            summary.chapters.maxOfOrNull { it.createdAtMs } ?: 0L
        }
    }

    fun getUnpinnedCacheSizeBytes(): Long {
        if (!rootDir.exists()) return 0L
        var total = 0L
        for (bookDir in rootDir.listFiles().orEmpty().filter { it.isDirectory }) {
            for (chDir in bookDir.listFiles().orEmpty().filter { it.isDirectory }) {
                for (voiceDir in chDir.listFiles().orEmpty().filter { it.isDirectory }) {
                    val manifest = loadManifestForPool(voiceDir)
                    if (manifest?.pinned != true) {
                        total += directorySizeBytes(voiceDir)
                    }
                }
            }
        }
        return total
    }

    fun observeUnpinnedCacheSizeBytes(): Flow<Long> {
        return combine(activeStates, diskRevision) { _, _ ->
            getUnpinnedCacheSizeBytes()
        }
    }

    fun clearUnpinnedCache() {
        synchronized(ioLock) {
            // Strictly clears only unpinned folders inside audio_pool/; filesDir/voice_previews/ is never touched
            if (!rootDir.exists()) return@synchronized
            for (bookDir in rootDir.listFiles().orEmpty().filter { it.isDirectory }) {
                for (chDir in bookDir.listFiles().orEmpty().filter { it.isDirectory }) {
                    for (voiceDir in chDir.listFiles().orEmpty().filter { it.isDirectory }) {
                        val manifest = loadManifestForPool(voiceDir)
                        if (manifest?.pinned != true) {
                            voiceDir.deleteRecursively()
                        }
                    }
                    if (chDir.listFiles().isNullOrEmpty()) {
                        chDir.delete()
                    }
                }
                if (bookDir.listFiles().isNullOrEmpty()) {
                    bookDir.delete()
                }
            }
        }
        diskRevision.update { it + 1L }
    }

    fun observeAllDownloadedBooks(): Flow<List<OfflineDownloadedBookSummary>> {
        return combine(activeStates, diskRevision) { _, _ ->
            listDownloadedBooks()
        }
    }

    internal fun updateState(
        bookId: Long,
        chapterIndex: Int,
        state: OfflineChapterDownloadState,
        folderName: String = "default",
    ) {
        activeStates.update { current ->
            val mutable = current.toMutableMap()
            if (state is OfflineChapterDownloadState.NotDownloaded) {
                if (folderName == "default") {
                    current.keys.filter { it.first == bookId && it.second == chapterIndex }.forEach {
                        mutable.remove(it)
                    }
                } else {
                    mutable.remove(Triple(bookId, chapterIndex, folderName))
                    mutable.remove(Triple(bookId, chapterIndex, "default"))
                }
            } else {
                if (folderName != "default" && (
                        state is OfflineChapterDownloadState.Downloading ||
                            state is OfflineChapterDownloadState.Downloaded ||
                            state is OfflineChapterDownloadState.Failed
                        )
                ) {
                    mutable.remove(Triple(bookId, chapterIndex, "default"))
                    current.entries
                        .filter { (k, st) ->
                            k.first == bookId &&
                                k.second == chapterIndex &&
                                k.third != folderName &&
                                (st is OfflineChapterDownloadState.Queued ||
                                    st is OfflineChapterDownloadState.Downloading ||
                                    (state is OfflineChapterDownloadState.Downloaded && st is OfflineChapterDownloadState.Failed))
                        }
                        .forEach { (k, _) -> mutable.remove(k) }
                }
                mutable[Triple(bookId, chapterIndex, folderName)] = state
            }
            mutable
        }
        if (state is OfflineChapterDownloadState.Downloaded) {
            diskRevision.update { it + 1L }
        }
    }

    internal fun clearDefaultState(bookId: Long, chapterIndex: Int) {
        activeStates.update { current ->
            val key = Triple(bookId, chapterIndex, "default")
            if (current.containsKey(key)) current - key else current
        }
        diskRevision.update { it + 1L }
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

    private fun formatVoiceDisplayLabel(engine: String, voice: String): String {
        return when (engine) {
            TTSEngineType.GEMINI.name -> {
                val base = voice.substringBefore("_")
                "Gemini $base"
            }
            TTSEngineType.EDGE_TTS.name -> {
                val opt = TtsVoiceCatalog.findEdgeVoice(voice)
                "Edge ${opt.displayName}"
            }
            TTSEngineType.OFFLINE_NEURAL_AI.name -> "Offline Neural"
            else -> voice
        }
    }

    private fun directorySizeBytes(dir: File): Long {
        return dir.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.sumOf { it.length() }
    }
}
