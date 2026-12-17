package com.wxn.reader.util.tts

import android.content.Context
import com.wxn.base.util.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class PronunciationRule(
    val bookSpelling: String,
    val spokenSpelling: String,
)

/**
 * Applies user Custom Pronunciation rules (before all TTS engines) and optional
 * Devanagari Hinglish Audio conversion (cached on disk, TTS payload only).
 */
object TtsTextPreprocessor {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun parsePronunciations(json: String?): List<PronunciationRule> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            val out = ArrayList<PronunciationRule>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val book = obj.optString("book", "").trim()
                val spoken = obj.optString("spoken", "").trim()
                if (book.isNotEmpty() && spoken.isNotEmpty()) {
                    out.add(PronunciationRule(book, spoken))
                }
            }
            out
        }.getOrDefault(emptyList())
    }

    fun serializePronunciations(rules: List<PronunciationRule>): String {
        val arr = JSONArray()
        for (rule in rules) {
            val book = rule.bookSpelling.trim()
            val spoken = rule.spokenSpelling.trim()
            if (book.isNotEmpty() && spoken.isNotEmpty()) {
                arr.put(
                    JSONObject()
                        .put("book", book)
                        .put("spoken", spoken)
                )
            }
        }
        return arr.toString()
    }

    fun applyCustomPronunciations(text: String, rules: List<PronunciationRule>): String {
        if (text.isBlank() || rules.isEmpty()) return text
        var result = text
        for (rule in rules) {
            val escaped = Regex.escape(rule.bookSpelling)
            val regex = if (rule.bookSpelling.all { it.isLetterOrDigit() || it == '_' }) {
                Regex("\\b$escaped\\b", RegexOption.IGNORE_CASE)
            } else {
                Regex(escaped, RegexOption.IGNORE_CASE)
            }
            result = regex.replace(result, Regex.escapeReplacement(rule.spokenSpelling))
        }
        return result
    }

    fun applyCustomPronunciations(text: String, customPronunciationsJson: String?): String {
        val rules = parsePronunciations(customPronunciationsJson)
        return applyCustomPronunciations(text, rules)
    }

    fun isSingleLanguageEnglishSherpaModel(modelLocale: String?, modelName: String?): Boolean {
        val loc = modelLocale.orEmpty().trim().lowercase()
        val name = modelName.orEmpty().trim().lowercase()
        if (loc.startsWith("en")) return true
        return name.contains("en_us") || name.contains("en-us") ||
            name.contains("en_gb") || name.contains("en-gb") ||
            name.contains("nano-en")
    }

    /**
     * Converts Romanized Hindi words/names to Devanagari script for TTS pronunciation only.
     * Results are cached on disk under `filesDir/hinglish_cache/`.
     */
    suspend fun convertHinglishToDevanagariCached(
        context: Context,
        text: String,
        apiKeys: List<String>,
    ): String {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || apiKeys.isEmpty()) return text

        val cacheDir = File(context.filesDir, "hinglish_cache").apply { mkdirs() }
        val cacheKey = sha256Hex("v2:$trimmed")
        val cacheFile = File(cacheDir, "$cacheKey.txt")
        if (cacheFile.exists() && cacheFile.length() > 0L) {
            val cached = runCatching { cacheFile.readText(Charsets.UTF_8) }.getOrNull()
            if (!cached.isNullOrBlank()) return cached
        }

        val apiKey = apiKeys.firstOrNull { it.isNotBlank() }?.trim() ?: return text
        return try {
            val converted = withContext(Dispatchers.IO) {
                callGeminiHinglishConversion(trimmed, apiKey)
            }
            if (converted.isNotBlank()) {
                runCatching { cacheFile.writeText(converted, Charsets.UTF_8) }
                converted
            } else {
                text
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Logger.w("TtsTextPreprocessor: Devanagari pre-pass skipped (${t.message})")
            text
        }
    }

    private suspend fun callGeminiHinglishConversion(text: String, apiKey: String): String {
        val prompt = """
            Convert any Romanized Hindi/Hinglish words, phrases, and Indian personal or place names (e.g., Rishab, Savita, Arjun, Mumbai, Varanasi) into natural Devanagari script so a multilingual TTS pronounces them accurately—EVEN when they appear inside pure English narration sentences.
            Keep all other English words, punctuation, numbers, and sentence structure completely unchanged.
            Return ONLY the converted text with no explanations or markdown.

            Text:
            $text
        """.trimIndent()

        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", prompt))
                        )
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.1)
                }
            )
        }

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent")
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val bodyStr = suspendCancellableCoroutine<String> { cont ->
            val call = httpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val body = res.body?.string().orEmpty()
                        if (!res.isSuccessful) {
                            if (cont.isActive) cont.resumeWithException(IOException("HTTP ${res.code}"))
                        } else if (cont.isActive) {
                            cont.resume(body)
                        }
                    }
                }
            })
        }

        val root = JSONObject(bodyStr)
        val candidates = root.optJSONArray("candidates") ?: return text
        val first = candidates.optJSONObject(0) ?: return text
        val content = first.optJSONObject("content") ?: return text
        val parts = content.optJSONArray("parts") ?: return text
        val out = StringBuilder()
        for (i in 0 until parts.length()) {
            val partText = parts.optJSONObject(i)?.optString("text").orEmpty()
            out.append(partText)
        }
        return out.toString().trim().ifEmpty { text }
    }

    private fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
