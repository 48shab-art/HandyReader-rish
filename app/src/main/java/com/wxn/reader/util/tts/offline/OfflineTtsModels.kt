package com.wxn.reader.util.tts.offline

import org.json.JSONArray
import org.json.JSONObject

enum class OfflineTtsMode {
    HIGH_QUALITY_GEMINI,
    FAST_EDGE,
    OFFLINE_NEURAL_AI;

    companion object {
        fun fromString(value: String?): OfflineTtsMode {
            return entries.find { it.name == value } ?: FAST_EDGE
        }
    }
}

data class VoicePoolIdentity(
    val engine: String,
    val model: String,
    val voice: String,
    val displayLabel: String = voice,
)

data class SavedChapterVoiceInfo(
    val engine: String,
    val model: String,
    val voice: String,
    val displayName: String,
    val isPinned: Boolean,
    val cachedPercent: Int,
    val sizeBytes: Long,
    val totalDurationMs: Long,
)

data class ScopedChapterDownloadStatus(
    val activeState: OfflineChapterDownloadState = OfflineChapterDownloadState.NotDownloaded,
    val otherSavedVoices: List<SavedChapterVoiceInfo> = emptyList(),
    val enginePercentages: Map<OfflineTtsMode, Int> = emptyMap(),
)

sealed class OfflineChapterDownloadState {
    data object NotDownloaded : OfflineChapterDownloadState()
    data class Partial(
        val cachedChunks: Int,
        val totalChunks: Int,
        val progress: Float,
        val sizeBytes: Long,
    ) : OfflineChapterDownloadState()
    data object Queued : OfflineChapterDownloadState()
    data class Downloading(
        val completedChunks: Int,
        val totalChunks: Int,
        val progress: Float,
        val etaSeconds: Long? = null,
    ) : OfflineChapterDownloadState()

    data class Downloaded(
        val sizeBytes: Long,
        val totalDurationMs: Long,
        val mode: OfflineTtsMode,
        val voice: String,
    ) : OfflineChapterDownloadState()

    data class Failed(
        val errorMessage: String,
    ) : OfflineChapterDownloadState()
}

data class ManifestWordTiming(
    val offsetMs: Long,
    val durationMs: Long,
    val text: String,
)

data class ManifestSentenceTiming(
    val sentenceIndex: Int,
    val paragraphIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val startTextOffset: Int = 0,
    val endTextOffset: Int = -1,
)

data class ManifestChunk(
    val chunkIndex: Int,
    val fileName: String,
    val durationMs: Long,
    val startMsInChapter: Long,
    val endMsInChapter: Long,
    val firstSentenceIndex: Int,
    val lastSentenceIndex: Int,
    val firstParagraphIndex: Int,
    val lastParagraphIndex: Int,
    val textLength: Int,
    val contentHash: String = "",
    val wordTimings: List<ManifestWordTiming> = emptyList(),
    val sentenceTimings: List<ManifestSentenceTiming> = emptyList(),
)

data class ManifestParagraphMapping(
    val paragraphIndex: Int,
    val sentenceStartIndex: Int,
    val sentenceEndIndex: Int,
    val chunkIndex: Int,
    val startMsInChunk: Long,
    val endMsInChunk: Long,
    val startMsInChapter: Long,
    val endMsInChapter: Long,
)

data class OfflineChapterManifest(
    val bookId: Long,
    val chapterIndex: Int,
    val chapterTitle: String,
    val mode: OfflineTtsMode,
    val engine: String,
    val model: String,
    val voice: String,
    val sampleRate: Int,
    val channelCount: Int,
    val totalDurationMs: Long,
    val totalBytes: Long,
    val createdAtMs: Long,
    val chunks: List<ManifestChunk>,
    val paragraphMappings: List<ManifestParagraphMapping>,
    val pinned: Boolean = true,
    val totalChunksInChapter: Int = chunks.size,
    val pcmPolished: Boolean = false,
    val polishVersion: Int = if (pcmPolished) 1 else 0,
) {
    fun toJsonString(): String {
        val chunkArray = JSONArray()
        for (c in chunks) {
            chunkArray.put(
                JSONObject().apply {
                    put("chunkIndex", c.chunkIndex)
                    put("fileName", c.fileName)
                    put("durationMs", c.durationMs)
                    put("startMsInChapter", c.startMsInChapter)
                    put("endMsInChapter", c.endMsInChapter)
                    put("firstSentenceIndex", c.firstSentenceIndex)
                    put("lastSentenceIndex", c.lastSentenceIndex)
                    put("firstParagraphIndex", c.firstParagraphIndex)
                    put("lastParagraphIndex", c.lastParagraphIndex)
                    put("textLength", c.textLength)
                    if (c.contentHash.isNotEmpty()) {
                        put("contentHash", c.contentHash)
                    }
                    if (c.wordTimings.isNotEmpty()) {
                        val wtArr = JSONArray()
                        for (wt in c.wordTimings) {
                            wtArr.put(
                                JSONObject().apply {
                                    put("offsetMs", wt.offsetMs)
                                    put("durationMs", wt.durationMs)
                                    put("text", wt.text)
                                }
                            )
                        }
                        put("wordTimings", wtArr)
                    }
                    if (c.sentenceTimings.isNotEmpty()) {
                        val stArr = JSONArray()
                        for (st in c.sentenceTimings) {
                            stArr.put(
                                JSONObject().apply {
                                    put("sentenceIndex", st.sentenceIndex)
                                    put("paragraphIndex", st.paragraphIndex)
                                    put("startMs", st.startMs)
                                    put("endMs", st.endMs)
                                    if (st.startTextOffset > 0) {
                                        put("startTextOffset", st.startTextOffset)
                                    }
                                    if (st.endTextOffset >= 0) {
                                        put("endTextOffset", st.endTextOffset)
                                    }
                                }
                            )
                        }
                        put("sentenceTimings", stArr)
                    }
                }
            )
        }

        val paraArray = JSONArray()
        for (p in paragraphMappings) {
            paraArray.put(
                JSONObject().apply {
                    put("paragraphIndex", p.paragraphIndex)
                    put("sentenceStartIndex", p.sentenceStartIndex)
                    put("sentenceEndIndex", p.sentenceEndIndex)
                    put("chunkIndex", p.chunkIndex)
                    put("startMsInChunk", p.startMsInChunk)
                    put("endMsInChunk", p.endMsInChunk)
                    put("startMsInChapter", p.startMsInChapter)
                    put("endMsInChapter", p.endMsInChapter)
                }
            )
        }

        return JSONObject().apply {
            put("version", 3)
            put("bookId", bookId)
            put("chapterIndex", chapterIndex)
            put("chapterTitle", chapterTitle)
            put("mode", mode.name)
            put("engine", engine)
            put("model", model)
            put("voice", voice)
            put("sampleRate", sampleRate)
            put("channelCount", channelCount)
            put("totalDurationMs", totalDurationMs)
            put("totalBytes", totalBytes)
            put("createdAtMs", createdAtMs)
            put("pinned", pinned)
            put("totalChunksInChapter", totalChunksInChapter)
            if (pcmPolished) {
                put("pcmPolished", true)
            }
            if (polishVersion > 0) {
                put("polishVersion", polishVersion)
            }
            put("chunks", chunkArray)
            put("paragraphMappings", paraArray)
        }.toString(2)
    }

    companion object {
        fun fromJsonString(raw: String): OfflineChapterManifest? {
            return runCatching {
                val root = JSONObject(raw)
                val chunksArr = root.optJSONArray("chunks") ?: JSONArray()
                val chunks = ArrayList<ManifestChunk>(chunksArr.length())
                for (i in 0 until chunksArr.length()) {
                    val obj = chunksArr.optJSONObject(i) ?: continue
                    val wtArr = obj.optJSONArray("wordTimings")
                    val wordTimings = if (wtArr != null) {
                        List(wtArr.length()) { j ->
                            val wObj = wtArr.optJSONObject(j)
                            ManifestWordTiming(
                                offsetMs = wObj?.optLong("offsetMs", 0L) ?: 0L,
                                durationMs = wObj?.optLong("durationMs", 0L) ?: 0L,
                                text = wObj?.optString("text", "").orEmpty(),
                            )
                        }
                    } else {
                        emptyList()
                    }
                    val stArr = obj.optJSONArray("sentenceTimings")
                    val sentenceTimings = if (stArr != null) {
                        List(stArr.length()) { j ->
                            val sObj = stArr.optJSONObject(j)
                            ManifestSentenceTiming(
                                sentenceIndex = sObj?.optInt("sentenceIndex", 0) ?: 0,
                                paragraphIndex = sObj?.optInt("paragraphIndex", 0) ?: 0,
                                startMs = sObj?.optLong("startMs", 0L) ?: 0L,
                                endMs = sObj?.optLong("endMs", 0L) ?: 0L,
                                startTextOffset = sObj?.optInt("startTextOffset", 0) ?: 0,
                                endTextOffset = sObj?.optInt("endTextOffset", -1) ?: -1,
                            )
                        }
                    } else {
                        emptyList()
                    }
                    chunks.add(
                        ManifestChunk(
                            chunkIndex = obj.getInt("chunkIndex"),
                            fileName = obj.getString("fileName"),
                            durationMs = obj.getLong("durationMs"),
                            startMsInChapter = obj.getLong("startMsInChapter"),
                            endMsInChapter = obj.getLong("endMsInChapter"),
                            firstSentenceIndex = obj.getInt("firstSentenceIndex"),
                            lastSentenceIndex = obj.getInt("lastSentenceIndex"),
                            firstParagraphIndex = obj.getInt("firstParagraphIndex"),
                            lastParagraphIndex = obj.getInt("lastParagraphIndex"),
                            textLength = obj.optInt("textLength", 0),
                            contentHash = obj.optString("contentHash", ""),
                            wordTimings = wordTimings,
                            sentenceTimings = sentenceTimings,
                        )
                    )
                }

                val paraArr = root.optJSONArray("paragraphMappings") ?: JSONArray()
                val paras = ArrayList<ManifestParagraphMapping>(paraArr.length())
                for (i in 0 until paraArr.length()) {
                    val obj = paraArr.optJSONObject(i) ?: continue
                    paras.add(
                        ManifestParagraphMapping(
                            paragraphIndex = obj.getInt("paragraphIndex"),
                            sentenceStartIndex = obj.getInt("sentenceStartIndex"),
                            sentenceEndIndex = obj.getInt("sentenceEndIndex"),
                            chunkIndex = obj.getInt("chunkIndex"),
                            startMsInChunk = obj.getLong("startMsInChunk"),
                            endMsInChunk = obj.getLong("endMsInChunk"),
                            startMsInChapter = obj.getLong("startMsInChapter"),
                            endMsInChapter = obj.getLong("endMsInChapter"),
                        )
                    )
                }

                OfflineChapterManifest(
                    bookId = root.getLong("bookId"),
                    chapterIndex = root.getInt("chapterIndex"),
                    chapterTitle = root.optString("chapterTitle", ""),
                    mode = OfflineTtsMode.fromString(root.optString("mode")),
                    engine = root.optString("engine", ""),
                    model = root.optString("model", ""),
                    voice = root.optString("voice", ""),
                    sampleRate = root.optInt("sampleRate", 24000),
                    channelCount = root.optInt("channelCount", 1),
                    totalDurationMs = root.optLong("totalDurationMs", 0L),
                    totalBytes = root.optLong("totalBytes", 0L),
                    createdAtMs = root.optLong("createdAtMs", 0L),
                    chunks = chunks,
                    paragraphMappings = paras,
                    pinned = root.optBoolean("pinned", true),
                    totalChunksInChapter = root.optInt("totalChunksInChapter", chunks.size),
                    pcmPolished = root.optBoolean("pcmPolished", false),
                    polishVersion = if (root.has("polishVersion")) {
                        root.optInt("polishVersion", 0)
                    } else if (root.optBoolean("pcmPolished", false)) {
                        1
                    } else {
                        0
                    },
                )
            }.getOrNull()
        }
    }
}

data class OfflineParagraphTarget(
    val chunkIndex: Int,
    val sentenceIndex: Int,
    val offsetMsInChunk: Long,
    val offsetMsInChapter: Long,
)

data class OfflineChapterPositionTarget(
    val chunkIndex: Int,
    val offsetMsInChunk: Long,
    val paragraphIndex: Int,
    val sentenceIndex: Int,
)
