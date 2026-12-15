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
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class TtsSynthesisException(
    val userMessage: String,
    val isApiKeyIssue: Boolean = false,
    val isNetworkIssue: Boolean = false,
    cause: Throwable? = null,
) : Exception(userMessage, cause)

/**
 * Gemini 3.8 TTS REST client targeting the v1beta generateContent endpoint.
 * Passes the optional Narrator Style Prompt strictly via structured `speech_metadata`
 * so stage directions are never spoken aloud.
 */
object GeminiTtsClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun synthesize(
        text: String,
        apiKey: String,
        model: String,
        voice: String,
        stylePrompt: String,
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
        )

        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", trimmedKey)
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val (httpCode, responseBody) = executeCall(request)
        if (httpCode !in 200..299) {
            throw mapHttpError(httpCode, responseBody, safeModel)
        }

        return parseAudioResponse(responseBody)
    }

    internal fun buildRequestPayload(
        text: String,
        voice: String,
        stylePrompt: String,
    ): JSONObject {
        val part = JSONObject().apply {
            put("text", text)
            if (stylePrompt.isNotBlank()) {
                put(
                    "speech_metadata",
                    JSONObject().apply {
                        put("style", stylePrompt)
                    },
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
                },
            )
        }

        return JSONObject().apply {
            put("contents", JSONArray().put(content))
            put("generationConfig", generationConfig)
        }
    }

    private suspend fun executeCall(request: Request): Pair<Int, String> =
        suspendCancellableCoroutine { continuation ->
            val call: Call = client.newCall(request)
            continuation.invokeOnCancellation { call.cancel() }

            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isCancelled) return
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
                        } catch (e: IOException) {
                            ""
                        }
                        if (!continuation.isCancelled) {
                            continuation.resume(res.code to bodyStr)
                        }
                    }
                }
            })
        }

    private fun mapHttpError(code: Int, body: String, model: String): TtsSynthesisException {
        val apiMsg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("")

        val lower = apiMsg.lowercase()
        return when {
            code == 401 || code == 403 || (code == 400 && (lower.contains("api key") || lower.contains("api_key"))) -> {
                TtsSynthesisException(
                    userMessage = "Invalid or unauthorized Gemini API key. Check TTS Settings.",
                    isApiKeyIssue = true,
                )
            }
            code == 404 -> {
                TtsSynthesisException(
                    userMessage = "Gemini model '$model' is unavailable on v1beta.",
                )
            }
            code == 429 -> {
                TtsSynthesisException(
                    userMessage = "Gemini rate limit reached. Wait a moment or switch to Edge TTS.",
                )
            }
            else -> {
                val detail = apiMsg.ifBlank { "HTTP $code" }
                TtsSynthesisException("Gemini TTS error: $detail")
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
