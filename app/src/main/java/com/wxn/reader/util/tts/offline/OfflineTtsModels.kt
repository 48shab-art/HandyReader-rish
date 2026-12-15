package com.wxn.reader.util.tts.offline

import org.json.JSONArray
import org.json.JSONObject

enum class OfflineTtsMode {
    HIGH_QUALITY_GEMINI,
    FAST_EDGE;

    companion object {
        fun fromString(value: String?): OfflineTtsMode {
            return entries.find { it.name == value } ?: FAST_EDGE
        }
    }
}

sealed class OfflineChapterDownloadState {
    data object NotDownloaded : OfflineChapterDownloadState()
    data object Queued : OfflineChapterDownloadState()
    data class Downloading(
        val completedChunks: Int,
        val totalChunks: Int,
        val progress: Float,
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
            put("version", 1)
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
