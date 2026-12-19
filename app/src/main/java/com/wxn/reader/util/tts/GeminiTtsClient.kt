package com.wxn.reader.util.tts

import android.util.Base64
import com.wxn.base.util.Logger
import com.wxn.bookread.data.model.preference.TtsPreferences
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class TtsSynthesisException(
    val userMessage: String,
    val isApiKeyIssue: Boolean = false,
    val isNetworkIssue: Boolean = false,
    val httpStatusCode: Int? = null,
    val wsCloseCode: Int? = null,
    val retryAfterMs: Long? = null,
    val isDailyQuotaExhausted: Boolean = false,
    cause: Throwable? = null,
) : Exception(userMessage, cause)

/**
 * Gemini 3.8 TTS REST client targeting the v1beta generateContent & voices endpoints.
 * Passes the optional Narrator Style Prompt strictly via structured
 * `annotations: [{"type": "speech_metadata", "style": ...}]` so stage directions are never spoken aloud.
 */
object GeminiTtsClient {

    interface QuotaListener {
        fun onKeyCalled(apiKey: String)
        fun onKeySuccess(apiKey: String)
        fun onKeyRateLimited(apiKey: String, cooldownUntilMs: Long, isDailyCap: Boolean)
    }

    @Volatile
    var quotaListener: QuotaListener? = null

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val keyCursor = java.util.concurrent.atomic.AtomicInteger(0)
    private val lastKeyRequestAtMs = ConcurrentHashMap<String, Long>()
    private val keyCooldownUntilMs = ConcurrentHashMap<String, Long>()

    const val MODEL_FLASH = "gemini-3.8-flash-tts"
    const val MODEL_FLASH_LITE = "gemini-3.8-flash-lite-tts"
    const val MIN_KEY_SPACING_MS = 22_000L
    const val MAX_RETRIES_PER_CHUNK = 2
    private const val DEFAULT_429_COOLDOWN_MS = 25_000L

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private fun alternateModelFor(model: String): String? {
        return when (model.trim()) {
            MODEL_FLASH -> MODEL_FLASH_LITE
            MODEL_FLASH_LITE -> MODEL_FLASH
            else -> null
        }
    }

    suspend fun synthesizeWithRotation(
        text: String,
        apiKeys: List<String>,
        model: String,
        voice: String,
        stylePrompt: String,
        alternateModel: Boolean = true,
        speakerVoices: Map<String, String>? = null,
        onStatus: ((String) -> Unit)? = null,
    ): PcmAudio {
        val cleanedKeys = apiKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanedKeys.isEmpty()) {
            throw TtsSynthesisException(
                userMessage = "Gemini API key is missing. Add it in TTS Settings.",
                isApiKeyIssue = true,
            )
        }
        val safeModel = model.trim().ifEmpty { TtsPreferences.DEFAULT_GEMINI_MODEL }
        val models = if (alternateModel) {
            listOfNotNull(safeModel, alternateModelFor(safeModel))
        } else {
            listOf(safeModel)
        }

        val startIdx = (keyCursor.getAndIncrement() and 0x7FFFFFFF) % cleanedKeys.size
        val orderedKeys = List(cleanedKeys.size) { i -> cleanedKeys[(startIdx + i) % cleanedKeys.size] }

        val now = System.currentTimeMillis()
        val availableKeys = orderedKeys.filter { (keyCooldownUntilMs[it] ?: 0L) <= now }
        if (availableKeys.isEmpty()) {
            val minWaitMs = orderedKeys.minOf { ((keyCooldownUntilMs[it] ?: now) - now).coerceAtLeast(1_000L) }
            val waitSec = ((minWaitMs + 999L) / 1000L).coerceAtLeast(1L)
            throw TtsSynthesisException(
                userMessage = "Gemini rate limit (429) — all keys cooling down (${waitSec}s).",
                httpStatusCode = 429,
                retryAfterMs = minWaitMs,
            )
        }

        // Prefer keys that have already cleared the 22s minimum spacing window
        val readyNow = availableKeys.filter {
            (now - (lastKeyRequestAtMs[it] ?: 0L)) >= MIN_KEY_SPACING_MS
        }
        val coolingSpacing = availableKeys.filterNot { it in readyNow }
        val prioritizedKeys = readyNow + coolingSpacing

        var lastError: TtsSynthesisException? = null
        var saw429 = false
        var all429Daily = true
        var retriesUsed = 0

        for (candidateModel in models) {
            for (candidateKey in prioritizedKeys) {
                val curNow = System.currentTimeMillis()
                val cooldownUntil = keyCooldownUntilMs[candidateKey] ?: 0L
                if (cooldownUntil > curNow) continue

                val lastReq = lastKeyRequestAtMs[candidateKey] ?: 0L
                val elapsed = curNow - lastReq
                if (lastReq > 0L && elapsed < MIN_KEY_SPACING_MS) {
                    val waitMs = MIN_KEY_SPACING_MS - elapsed
                    val waitSec = ((waitMs + 999L) / 1000L).coerceAtLeast(1L)
                    onStatus?.invoke("Gemini spacing (${waitSec}s)…")
                    delay(waitMs)
                }

                lastKeyRequestAtMs[candidateKey] = System.currentTimeMillis()
                quotaListener?.onKeyCalled(candidateKey)
                try {
                    val audio = synthesize(
                        text = text,
                        apiKey = candidateKey,
                        model = candidateModel,
                        voice = voice,
                        stylePrompt = stylePrompt,
                        speakerVoices = speakerVoices,
                    )
                    keyCooldownUntilMs.remove(candidateKey)
                    quotaListener?.onKeySuccess(candidateKey)
                    return audio
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: TtsSynthesisException) {
                    lastError = e
                    val is429 = e.httpStatusCode == 429
                    val canRotate = is429 || (e.isApiKeyIssue && cleanedKeys.size > 1)
                    if (!canRotate) {
                        throw e
                    }
                    if (is429) {
                        saw429 = true
                        if (!e.isDailyQuotaExhausted) {
                            all429Daily = false
                        }
                        val cooldownMs = (e.retryAfterMs ?: DEFAULT_429_COOLDOWN_MS)
                            .coerceAtLeast(MIN_KEY_SPACING_MS)
                        val cooldownUntil = System.currentTimeMillis() + cooldownMs
                        keyCooldownUntilMs[candidateKey] = cooldownUntil
                        quotaListener?.onKeyRateLimited(candidateKey, cooldownUntil, e.isDailyQuotaExhausted)
                    }
                    retriesUsed++
                    if (retriesUsed > MAX_RETRIES_PER_CHUNK) {
                        Logger.w("GeminiTtsClient reached max $MAX_RETRIES_PER_CHUNK retries on chunk; stopping cleanly.")
                        throw lastError
                    }
                    val masked = GeminiTtsCredentialStore.maskKey(candidateKey)
                    val reason = if (is429) "HTTP 429" else "HTTP ${e.httpStatusCode ?: "key"}"
                    Logger.w("GeminiTtsClient rotating from $candidateModel/$masked ($reason, retry $retriesUsed/$MAX_RETRIES_PER_CHUNK)")
                    onStatus?.invoke("Rotating key/model after $reason…")
                }
            }
        }

        if (saw429 && all429Daily) {
            throw TtsSynthesisException(
                userMessage = "Daily quota reached across ${cleanedKeys.size} key(s) (HTTP 429).",
                httpStatusCode = 429,
                isDailyQuotaExhausted = true,
                retryAfterMs = lastError?.retryAfterMs,
            )
        }
        throw lastError ?: TtsSynthesisException("Gemini TTS synthesis failed.")
    }

    suspend fun synthesize(
        text: String,
        apiKey: String,
        model: String,
        voice: String,
        stylePrompt: String,
        speakerVoices: Map<String, String>? = null,
    ): PcmAudio {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            throw TtsSynthesisException(
                userMessage = "Gemini API key is missing. Add it in TTS Settings.",
                isApiKeyIssue = true,
            )
        }

        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            throw TtsSynthesisException("Nothing to speak in this paragraph.")
        }

        val safeModel = model.trim().ifEmpty { TtsPreferences.DEFAULT_GEMINI_MODEL }
        val safeVoice = voice.trim().ifEmpty { TtsPreferences.DEFAULT_GEMINI_VOICE }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent"

        val payload = buildRequestPayload(
            text = cleanText,
            voice = safeVoice,
            stylePrompt = stylePrompt.trim(),
            speakerVoices = speakerVoices,
        )

        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", trimmedKey)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val response = try {
            executeCall(request)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: TtsSynthesisException) {
            throw e
        } catch (t: Throwable) {
            Logger.w("GeminiTtsClient synthesize error: ${t.message}")
            throw TtsSynthesisException(
                userMessage = "Network error reaching Gemini TTS. Check internet or switch to Edge TTS.",
                isNetworkIssue = true,
                cause = t,
            )
        }
        if (response.httpCode !in 200..299) {
            throw mapHttpError(response.httpCode, response.body, safeModel, response.retryAfterMs)
        }

        return try {
            parseAudioResponse(response.body)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: TtsSynthesisException) {
            throw e
        } catch (t: Throwable) {
            Logger.w("GeminiTtsClient audio decode error: ${t.message}")
            throw TtsSynthesisException(
                userMessage = "Failed to decode Gemini TTS audio: ${t.message ?: "Unknown error"}",
                cause = t,
            )
        }
    }

    suspend fun fetchAvailableVoices(apiKey: String): List<GeminiVoiceOption> {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) return emptyList()

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/voices")
            .header("x-goog-api-key", trimmedKey)
            .get()
            .build()

        val response = try {
            executeCall(request)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Logger.w("GeminiTtsClient fetchAvailableVoices failed: ${t.message}")
            return emptyList()
        }
        if (response.httpCode !in 200..299 || response.body.isBlank()) {
            Logger.w("GeminiTtsClient fetchAvailableVoices HTTP ${response.httpCode}")
            return emptyList()
        }

        return parseVoicesResponse(response.body)
    }

    internal fun parseVoicesResponse(body: String): List<GeminiVoiceOption> {
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val array = root.optJSONArray("voices") ?: return emptyList()
        val parsed = ArrayList<GeminiVoiceOption>(array.length())

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val rawName = obj.optString("name")
                .ifBlank { obj.optString("voiceId") }
                .ifBlank { obj.optString("id") }
                .trim()
            if (rawName.isEmpty()) continue
            val cleanId = rawName.substringAfterLast('/')

            val langs = buildList {
                val arr = obj.optJSONArray("languageCodes")
                if (arr != null) {
                    for (j in 0 until arr.length()) {
                        arr.optString(j).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
                obj.optString("languageCode").takeIf { it.isNotBlank() }?.let(::add)
            }
            val primaryLang = langs.firstOrNull {
                it.equals("en-IN", ignoreCase = true) || it.equals("hi-IN", ignoreCase = true)
            } ?: langs.firstOrNull()
                ?: when {
                    cleanId.contains("en-IN", ignoreCase = true) -> "en-IN"
                    cleanId.contains("hi-IN", ignoreCase = true) -> "hi-IN"
                    else -> "en-US"
                }

            val displayName = obj.optString("displayName")
                .ifBlank { cleanId.substringAfterLast('-') }
                .trim()
            val gender = obj.optString("ssmlGender")
                .ifBlank { obj.optString("gender") }
                .lowercase()
                .replaceFirstChar { it.uppercase() }
            val styleHint = obj.optString("description")
                .ifBlank {
                    listOfNotNull(
                        primaryLang.takeIf { it.equals("en-IN", true) || it.equals("hi-IN", true) }
                            ?.let { if (it.equals("hi-IN", true)) "Hindi (India)" else "English (India)" },
                        gender.takeIf { it.isNotBlank() && it != "Unspecified" },
                    ).joinToString(" · ").ifBlank { "Gemini Voice" }
                }

            parsed.add(
                GeminiVoiceOption(
                    id = cleanId,
                    displayName = displayName,
                    styleHint = styleHint,
                    languageCode = primaryLang,
                )
            )
        }
        return parsed
    }

    internal fun buildRequestPayload(
        text: String,
        voice: String,
        stylePrompt: String,
        speakerVoices: Map<String, String>? = null,
    ): JSONObject {
        val part = JSONObject().apply {
            put("text", text)
            if (stylePrompt.isNotBlank()) {
                put(
                    "annotations",
                    JSONArray().put(
                        JSONObject().apply {
                            put("type", "speech_metadata")
                            put("style", stylePrompt)
                        },
                    ),
                )
            }
        }

        val content = JSONObject().apply {
            put("role", "user")
            put("parts", JSONArray().put(part))
        }

        val generationConfig = JSONObject().apply {
            put("responseModalities", JSONArray().put("AUDIO"))
            put(
                "speechConfig",
                JSONObject().apply {
                    if (!speakerVoices.isNullOrEmpty()) {
                        val speakerConfigs = JSONArray()
                        for ((speakerName, speakerVoiceName) in speakerVoices) {
                            speakerConfigs.put(
                                JSONObject().apply {
                                    put("speaker", speakerName)
                                    put(
                                        "voiceConfig",
                                        JSONObject().apply {
                                            put(
                                                "prebuiltVoiceConfig",
                                                JSONObject().apply {
                                                    put("voiceName", speakerVoiceName)
                                                },
                                            )
                                        },
                                    )
                                },
                            )
                        }
                        put(
                            "multiSpeakerVoiceConfig",
                            JSONObject().apply {
                                put("speakerVoiceConfigs", speakerConfigs)
                            },
                        )
                    } else {
                        put(
                            "voiceConfig",
                            JSONObject().apply {
                                put(
                                    "prebuiltVoiceConfig",
                                    JSONObject().apply {
                                        put("voiceName", voice)
                                    },
                                )
                            },
                        )
                    }
                },
            )
        }

        return JSONObject().apply {
            put("contents", JSONArray().put(content))
            put("generationConfig", generationConfig)
        }
    }

    private data class HttpCallResult(
        val httpCode: Int,
        val body: String,
        val retryAfterMs: Long?,
    )

    private suspend fun executeCall(request: Request): HttpCallResult =
        suspendCancellableCoroutine { continuation ->
            val settled = AtomicBoolean(false)
            val call: Call = client.newCall(request)
            continuation.invokeOnCancellation {
                settled.set(true)
                try {
                    call.cancel()
                } catch (_: Throwable) {
                }
            }

            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (!settled.compareAndSet(false, true) || !continuation.isActive) return
                    Logger.w("GeminiTtsClient network failure: ${e.message}")
                    continuation.resumeWithException(
                        TtsSynthesisException(
                            userMessage = "Network error reaching Gemini TTS. Check internet or switch to System TTS.",
                            isNetworkIssue = true,
                            cause = e,
                        ),
                    )
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val bodyStr = try {
                            res.body?.string().orEmpty()
                        } catch (_: IOException) {
                            ""
                        }
                        val retryAfterMs = parseRetryAfterMs(res.header("Retry-After"))
                        if (settled.compareAndSet(false, true) && continuation.isActive) {
                            continuation.resume(HttpCallResult(res.code, bodyStr, retryAfterMs))
                        }
                    }
                }
            })
        }

    private fun parseRetryAfterMs(header: String?): Long? {
        val raw = header?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        raw.toLongOrNull()?.let { seconds ->
            return (seconds * 1000L).coerceAtLeast(500L)
        }
        return runCatching {
            val zdt = ZonedDateTime.parse(raw, DateTimeFormatter.RFC_1123_DATE_TIME)
            (zdt.toInstant().toEpochMilli() - System.currentTimeMillis()).coerceAtLeast(500L)
        }.getOrNull()
    }

    private fun mapHttpError(
        code: Int,
        body: String,
        model: String,
        retryAfterMs: Long?,
    ): TtsSynthesisException {
        val apiMsg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")

        val lower = apiMsg.lowercase()
        return when {
            code == 401 || code == 403 || (code == 400 && (lower.contains("api key") || lower.contains("api_key"))) -> {
                TtsSynthesisException(
                    userMessage = "Invalid or unauthorized Gemini API key (HTTP $code). Check TTS Settings.",
                    isApiKeyIssue = true,
                    httpStatusCode = code,
                )
            }
            code == 404 -> {
                TtsSynthesisException(
                    userMessage = "Gemini model '$model' is unavailable on v1beta (HTTP 404).",
                    httpStatusCode = code,
                )
            }
            code == 429 -> {
                val isDaily = lower.contains("perday") ||
                    lower.contains("per day") ||
                    lower.contains("daily") ||
                    lower.contains("quota exceeded for quota metric") ||
                    lower.contains("free_tier_requests")
                val msg = if (isDaily) {
                    val suffix = apiMsg.take(120).ifBlank { "quota exhausted" }
                    "Daily quota reached (HTTP 429): $suffix"
                } else {
                    val suffix = apiMsg.take(120).ifBlank { "rate limit hit" }
                    "Gemini rate limit (HTTP 429): $suffix"
                }
                TtsSynthesisException(
                    userMessage = msg,
                    httpStatusCode = code,
                    retryAfterMs = retryAfterMs,
                    isDailyQuotaExhausted = isDaily,
                )
            }
            else -> {
                val detail = apiMsg.ifBlank { "HTTP $code" }
                TtsSynthesisException(
                    userMessage = "HTTP $code: $detail",
                    httpStatusCode = code,
                    isNetworkIssue = code >= 500,
                )
            }
        }
    }

    private fun parseAudioResponse(responseBody: String): PcmAudio {
        if (responseBody.isBlank()) {
            throw TtsSynthesisException("Empty response from Gemini TTS.")
        }
        val root = try {
            JSONObject(responseBody)
        } catch (e: Exception) {
            throw TtsSynthesisException("Invalid JSON response from Gemini TTS.", cause = e)
        }

        val candidates = root.optJSONArray("candidates")
            ?: throw TtsSynthesisException("Gemini TTS returned no audio candidates.")
        if (candidates.length() == 0) {
            throw TtsSynthesisException("Gemini TTS returned no audio candidates.")
        }

        val parts = candidates.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?: throw TtsSynthesisException("Gemini TTS response missing audio parts.")

        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val inlineData = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data")
            if (inlineData != null) {
                val b64 = inlineData.optString("data")
                if (b64.isNotEmpty()) {
                    val mimeType = inlineData.optString("mimeType")
                        .ifEmpty { inlineData.optString("mime_type") }
                    val rawBytes = Base64.decode(b64, Base64.DEFAULT)
                    return PcmAudioDecoder.decodeWavOrPcm(rawBytes, mimeType)
                }
            }
        }

        throw TtsSynthesisException("Gemini TTS response did not include playable audio.")
    }
}
