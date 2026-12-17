package com.wxn.reader.util.tts

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class TtsResumeState(
    val bookId: Long,
    val chapterIndex: Int,
    val chunkIndex: Int,
    val paragraphIndex: Int,
    val sentenceIndex: Int,
    val currentPositionMs: Long,
    val engine: String = "",
    val voice: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Persists exact TTS playback resume position (chunkIndex, paragraphIndex, sentenceIndex,
 * currentPositionMs) per book so pause/resume, scrubbing, or transient errors never restart
 * from the beginning.
 */
@Singleton
class TtsResumeStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun save(state: TtsResumeState) {
        if (state.bookId <= 0L) return
        val json = JSONObject().apply {
            put("bookId", state.bookId)
            put("chapterIndex", state.chapterIndex)
            put("chunkIndex", state.chunkIndex)
            put("paragraphIndex", state.paragraphIndex)
            put("sentenceIndex", state.sentenceIndex)
            put("currentPositionMs", state.currentPositionMs.coerceAtLeast(0L))
            put("engine", state.engine)
            put("voice", state.voice)
            put("updatedAtMs", state.updatedAtMs)
        }
        prefs.edit()
            .putString(keyForBook(state.bookId), json.toString())
            .apply()
    }

    fun get(bookId: Long): TtsResumeState? {
        if (bookId <= 0L) return null
        val raw = prefs.getString(keyForBook(bookId), null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            TtsResumeState(
                bookId = obj.getLong("bookId"),
                chapterIndex = obj.getInt("chapterIndex"),
                chunkIndex = obj.getInt("chunkIndex"),
                paragraphIndex = obj.getInt("paragraphIndex"),
                sentenceIndex = obj.getInt("sentenceIndex"),
                currentPositionMs = obj.getLong("currentPositionMs").coerceAtLeast(0L),
                engine = obj.optString("engine", ""),
                voice = obj.optString("voice", ""),
                updatedAtMs = obj.optLong("updatedAtMs", 0L),
            )
        }.getOrNull()
    }

    fun clear(bookId: Long) {
        if (bookId <= 0L) return
        prefs.edit().remove(keyForBook(bookId)).apply()
    }

    private fun keyForBook(bookId: Long): String = "resume_book_$bookId"

    companion object {
        private const val PREFS_NAME = "tts_resume_state"
    }
}
