package com.wxn.reader.util.tts

import android.content.Context
import android.content.SharedPreferences
import com.wxn.base.bean.TTSEngineType
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class BookVoiceMemory(
    val bookId: Long,
    val engineType: TTSEngineType,
    val geminiModel: String,
    val geminiVoice: String,
    val edgeVoice: String,
    val offlineModelName: String = "",
    val offlineSpeakerId: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Persists the last-used `(engine, model, voice)` per book so each book remembers its
 * narrator across reading sessions without interfering with other books.
 */
@Singleton
class PerBookVoiceStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun save(memory: BookVoiceMemory) {
        if (memory.bookId <= 0L) return
        val json = JSONObject().apply {
            put("bookId", memory.bookId)
            put("engineType", memory.engineType.name)
            put("geminiModel", memory.geminiModel)
            put("geminiVoice", memory.geminiVoice)
            put("edgeVoice", memory.edgeVoice)
            put("offlineModelName", memory.offlineModelName)
            put("offlineSpeakerId", memory.offlineSpeakerId)
            put("updatedAtMs", memory.updatedAtMs)
        }
        prefs.edit().putString(keyFor(memory.bookId), json.toString()).apply()
    }

    fun get(bookId: Long): BookVoiceMemory? {
        if (bookId <= 0L) return null
        val raw = prefs.getString(keyFor(bookId), null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            BookVoiceMemory(
                bookId = obj.getLong("bookId"),
                engineType = TTSEngineType.fromString(obj.optString("engineType")),
                geminiModel = obj.optString("geminiModel", ""),
                geminiVoice = obj.optString("geminiVoice", ""),
                edgeVoice = obj.optString("edgeVoice", ""),
                offlineModelName = obj.optString("offlineModelName", ""),
                offlineSpeakerId = obj.optInt("offlineSpeakerId", 0),
                updatedAtMs = obj.optLong("updatedAtMs", 0L),
            )
        }.getOrNull()
    }

    private fun keyFor(bookId: Long): String = "book_voice_$bookId"

    companion object {
        private const val PREFS_NAME = "per_book_tts_voice"
    }
}
