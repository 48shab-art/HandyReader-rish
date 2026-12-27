package com.wxn.reader.util.translation

import android.content.Context
import android.content.SharedPreferences
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.wxn.base.util.Logger
import com.wxn.bookparser.parser.pdf.PdfTextCleaner
import com.wxn.reader.util.ErrorReportManager
import com.wxn.reader.util.HttpStatusException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Display modes for translated chapter/page reading.
 */
enum class TranslationDisplayMode(val label: String) {
    ORIGINAL("Original"),
    TRANSLATED("Translated"),
    BILINGUAL("Bilingual"),
}

/**
 * Audio playback language mode when reading in Bilingual mode.
 * Defaults to [TRANSLATED_ONLY].
 */
enum class BilingualAudioMode(val label: String) {
    TRANSLATED_ONLY("Translated"),
    ORIGINAL_ONLY("Original"),
    BOTH("Both"),
}

/**
 * Translation engine choice.
 * - [SMART_AI]: Uses gemini-3.5-flash-lite on the separate text quota pool (works even when Gemini Voice hits 100%).
 * - [OFFLINE]: Uses ML Kit on-device Translation (~30MB pack, NO requireWifi() so 5G/cellular works).
 */
enum class TranslationEngine(val label: String, val subtitle: String) {
    SMART_AI("Smart AI", "Repairs scan typos & archaic English"),
    OFFLINE("Offline", "Private on-device (~30 MB pack)"),
}

/**
 * Smart AI Hindi translation register choice.
 * - [NATURAL_MIXED]: Contemporary Devanagari Hindi preserving in-world terms, names, skills/ranks, and natural English loanwords.
 * - [PURE_HINDI]: Traditional literary Hindi.
 */
enum class HindiTranslationStyle(val label: String, val subtitle: String) {
    NATURAL_MIXED("Natural Mixed", "Keeps terms, names & loanwords"),
    PURE_HINDI("Pure Hindi", "Traditional literary Hindi"),
}

data class TranslationLanguageOption(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val mlKitCode: String?,
    val preferredEdgeVoice: String,
    val ttsLocaleTag: String,
)

@Serializable
data class CachedTranslation(
    val bookId: Long,
    val chapterOrPageIndex: Int,
    val sourceLang: String = "en",
    val targetLang: String,
    val engine: String,
    val updatedAtMs: Long,
    val originalParagraphs: List<String>,
    val translatedParagraphs: List<String>,
    val hindiStyle: String = HindiTranslationStyle.NATURAL_MIXED.name,
    @kotlinx.serialization.Transient
    val fallbackNotice: String? = null,
)

/**
 * Cache-first translation manager supporting EPUB, .md, .txt, and embedded-text PDFs.
 *
 * Disk cache layout:
 * `filesDir/translations/{bookId}/{chapterOrPageIndex}_{targetLang}.json`
 */
object BookTranslationManager {

    private const val PREFS_NAME = "handyreader_translate_prefs"
    private const val KEY_TARGET_LANG = "target_lang"
    private const val KEY_ENGINE = "engine"
    private const val KEY_SKIP_FOOTNOTES_AUDIO = "skip_footnotes_audio"
    private const val KEY_BILINGUAL_AUDIO_MODE = "bilingual_audio_mode"
    private const val KEY_HINDI_TRANSLATION_STYLE = "hindi_translation_style"

    const val GEMINI_TEXT_MODEL = "gemini-3.5-flash-lite"
    const val BACKUP_GEMINI_TEXT_MODEL = "gemini-3.5-flash"

    val supportedLanguages: List<TranslationLanguageOption> = listOf(
        TranslationLanguageOption("hi", "Hindi", "हिन्दी", TranslateLanguage.HINDI, "hi-IN-SwaraNeural", "hi-IN"),
        TranslationLanguageOption("gu", "Gujarati", "ગુજરાતી", TranslateLanguage.GUJARATI, "gu-IN-DhwaniNeural", "gu-IN"),
        TranslationLanguageOption("mr", "Marathi", "मराठी", TranslateLanguage.MARATHI, "mr-IN-AarohiNeural", "mr-IN"),
        TranslationLanguageOption("en", "English", "English", TranslateLanguage.ENGLISH, "en-IN-NeerjaNeural", "en-IN"),
        TranslationLanguageOption("bn", "Bengali", "বাংলা", TranslateLanguage.BENGALI, "bn-IN-TanishaaNeural", "bn-IN"),
        TranslationLanguageOption("ta", "Tamil", "தமிழ்", TranslateLanguage.TAMIL, "ta-IN-PallaviNeural", "ta-IN"),
        TranslationLanguageOption("te", "Telugu", "తెలుగు", TranslateLanguage.TELUGU, "te-IN-ShrutiNeural", "te-IN"),
        TranslationLanguageOption("es", "Spanish", "Español", TranslateLanguage.SPANISH, "es-ES-ElviraNeural", "es-ES"),
        TranslationLanguageOption("fr", "French", "Français", TranslateLanguage.FRENCH, "fr-FR-DeniseNeural", "fr-FR"),
        TranslationLanguageOption("de", "German", "Deutsch", TranslateLanguage.GERMAN, "de-DE-KatjaNeural", "de-DE"),
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    fun findLanguage(code: String): TranslationLanguageOption {
        return supportedLanguages.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: supportedLanguages.first()
    }

    private fun prefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getSavedTargetLang(context: Context): String {
        return prefs(context).getString(KEY_TARGET_LANG, "hi").orEmpty().ifBlank { "hi" }
    }

    fun saveTargetLang(context: Context, langCode: String) {
        prefs(context).edit().putString(KEY_TARGET_LANG, langCode).apply()
    }

    fun getSavedEngine(context: Context, hasGeminiKeys: Boolean): TranslationEngine {
        val raw = prefs(context).getString(KEY_ENGINE, null)
        val defaultEngine = if (hasGeminiKeys) TranslationEngine.SMART_AI else TranslationEngine.OFFLINE
        if (raw.isNullOrBlank()) return defaultEngine
        val parsed = runCatching { TranslationEngine.valueOf(raw) }.getOrNull() ?: defaultEngine
        return if (parsed == TranslationEngine.SMART_AI && !hasGeminiKeys) TranslationEngine.OFFLINE else parsed
    }

    fun saveEngine(context: Context, engine: TranslationEngine) {
        prefs(context).edit().putString(KEY_ENGINE, engine.name).apply()
    }

    fun isSkipFootnotesInAudio(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_SKIP_FOOTNOTES_AUDIO, true)
    }

    fun setSkipFootnotesInAudio(context: Context, skip: Boolean) {
        prefs(context).edit().putBoolean(KEY_SKIP_FOOTNOTES_AUDIO, skip).apply()
    }

    fun getBilingualAudioMode(context: Context): BilingualAudioMode {
        val raw = prefs(context).getString(KEY_BILINGUAL_AUDIO_MODE, null)
        return runCatching { raw?.let { BilingualAudioMode.valueOf(it) } }
            .getOrNull() ?: BilingualAudioMode.TRANSLATED_ONLY
    }

    fun saveBilingualAudioMode(context: Context, mode: BilingualAudioMode) {
        prefs(context).edit().putString(KEY_BILINGUAL_AUDIO_MODE, mode.name).apply()
    }

    fun getHindiTranslationStyle(context: Context): HindiTranslationStyle {
        val raw = prefs(context).getString(KEY_HINDI_TRANSLATION_STYLE, null)
        return runCatching { raw?.let { HindiTranslationStyle.valueOf(it) } }
            .getOrNull() ?: HindiTranslationStyle.NATURAL_MIXED
    }

    fun saveHindiTranslationStyle(context: Context, style: HindiTranslationStyle) {
        prefs(context).edit().putString(KEY_HINDI_TRANSLATION_STYLE, style.name).apply()
    }

    fun getSavedBookDisplayMode(context: Context, bookId: Long): TranslationDisplayMode {
        if (bookId <= 0L) return TranslationDisplayMode.ORIGINAL
        val raw = prefs(context).getString("book_display_mode_$bookId", null)
        return runCatching { raw?.let { TranslationDisplayMode.valueOf(it) } }
            .getOrNull() ?: TranslationDisplayMode.ORIGINAL
    }

    fun saveBookDisplayMode(context: Context, bookId: Long, mode: TranslationDisplayMode) {
        if (bookId <= 0L) return
        prefs(context).edit().putString("book_display_mode_$bookId", mode.name).apply()
    }

    fun cacheFile(
        context: Context,
        bookId: Long,
        chapterOrPageIndex: Int,
        targetLang: String,
        hindiStyle: HindiTranslationStyle = getHindiTranslationStyle(context),
    ): File {
        val safeLang = targetLang.lowercase().replace(Regex("[^a-z0-9_-]"), "")
        val dir = File(context.applicationContext.filesDir, "translations/$bookId")
        val suffix = if (safeLang == "hi") {
            if (hindiStyle == HindiTranslationStyle.PURE_HINDI) "_pure" else "_mixed_v2"
        } else {
            ""
        }
        return File(dir, "${chapterOrPageIndex}_${safeLang}${suffix}.json")
    }

    fun loadCachedTranslation(
        context: Context,
        bookId: Long,
        chapterOrPageIndex: Int,
        targetLang: String,
        hindiStyle: HindiTranslationStyle = getHindiTranslationStyle(context),
    ): CachedTranslation? {
        return try {
            val file = cacheFile(context, bookId, chapterOrPageIndex, targetLang, hindiStyle)
            if (!file.exists() || file.length() == 0L) return null
            json.decodeFromString(CachedTranslation.serializer(), file.readText())
        } catch (e: Exception) {
            Logger.w("BookTranslationManager: failed to read cache: ${e.message}")
            null
        }
    }

    fun saveCachedTranslation(context: Context, translation: CachedTranslation) {
        try {
            val style = runCatching { HindiTranslationStyle.valueOf(translation.hindiStyle) }
                .getOrNull() ?: HindiTranslationStyle.NATURAL_MIXED
            val file = cacheFile(context, translation.bookId, translation.chapterOrPageIndex, translation.targetLang, style)
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(CachedTranslation.serializer(), translation))
        } catch (e: Exception) {
            Logger.e("BookTranslationManager: failed to write cache: ${e.message}")
        }
    }

    /**
     * Cache-first translation: returns instantly from disk if present and [forceRefresh] is false.
     */
    suspend fun translateParagraphs(
        context: Context,
        bookId: Long,
        chapterOrPageIndex: Int,
        originalParagraphs: List<String>,
        targetLang: String,
        engine: TranslationEngine,
        geminiApiKeys: List<String>,
        sourceLang: String = "en",
        bookFormat: String = "Unknown",
        forceRefresh: Boolean = false,
        hindiStyle: HindiTranslationStyle = getHindiTranslationStyle(context),
        onStatus: ((String) -> Unit)? = null,
    ): Result<CachedTranslation> = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            loadCachedTranslation(context, bookId, chapterOrPageIndex, targetLang, hindiStyle)?.let { cached ->
                return@withContext Result.success(cached)
            }
        }

        val cleanedInput = originalParagraphs.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanedInput.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("No readable text found to translate."))
        }

        val targetOption = findLanguage(targetLang)
        var effectiveEngine = if (engine == TranslationEngine.SMART_AI && geminiApiKeys.isNotEmpty()) {
            TranslationEngine.SMART_AI
        } else {
            TranslationEngine.OFFLINE
        }

        var fallbackNotice: String? = null
        val translateResult: Result<List<String>> = when (effectiveEngine) {
            TranslationEngine.SMART_AI -> {
                onStatus?.invoke("Translating with Smart AI (${targetOption.displayName})...")
                val geminiAttempt = translateWithGemini(
                    context = context,
                    paragraphs = cleanedInput,
                    targetLanguage = targetOption,
                    apiKeys = geminiApiKeys,
                    bookFormat = bookFormat,
                    hindiStyle = hindiStyle,
                    onStatus = onStatus,
                )
                geminiAttempt.fold(
                    onSuccess = { (translated, notice) ->
                        fallbackNotice = notice
                        Result.success(translated)
                    },
                    onFailure = { error ->
                        val mapped = ErrorReportManager.mapError(error)
                        if (mapped.isTransientRateOrBusy || mapped.isNetworkOrTimeout) {
                            effectiveEngine = TranslationEngine.OFFLINE
                            val offlineMsg = if (mapped.isTransientRateOrBusy) {
                                "Smart AI busy — translated offline"
                            } else {
                                "Weak or no internet — translated offline"
                            }
                            fallbackNotice = offlineMsg
                            onStatus?.invoke(
                                if (mapped.isTransientRateOrBusy) {
                                    "Smart AI busy — switching to Offline mode..."
                                } else {
                                    "Weak or no internet. Using Offline mode..."
                                }
                            )
                            translateWithMlKit(
                                paragraphs = cleanedInput,
                                sourceLangCode = sourceLang,
                                targetLanguage = targetOption,
                                onStatus = onStatus,
                            )
                        } else {
                            Result.failure(IllegalStateException(mapped.userMessage, error))
                        }
                    },
                )
            }
            TranslationEngine.OFFLINE -> {
                onStatus?.invoke("Preparing ${targetOption.displayName} offline pack...")
                translateWithMlKit(
                    paragraphs = cleanedInput,
                    sourceLangCode = sourceLang,
                    targetLanguage = targetOption,
                    onStatus = onStatus,
                )
            }
        }

        translateResult.map { translatedList ->
            val cached = CachedTranslation(
                bookId = bookId,
                chapterOrPageIndex = chapterOrPageIndex,
                sourceLang = sourceLang,
                targetLang = targetLang,
                engine = effectiveEngine.name,
                updatedAtMs = System.currentTimeMillis(),
                originalParagraphs = cleanedInput,
                translatedParagraphs = translatedList,
                hindiStyle = hindiStyle.name,
                fallbackNotice = fallbackNotice,
            )
            saveCachedTranslation(context, cached)
            cached
        }
    }

    /**
     * Calls [GEMINI_TEXT_MODEL] with 1500ms retry on HTTP 503/429 and automatic switch to
     * [BACKUP_GEMINI_TEXT_MODEL] (`gemini-3.5-flash` <-> `gemini-3.5-flash-lite`) if the primary
     * model is busy or rate-limited.
     */
    private suspend fun translateWithGemini(
        context: Context,
        paragraphs: List<String>,
        targetLanguage: TranslationLanguageOption,
        apiKeys: List<String>,
        bookFormat: String,
        hindiStyle: HindiTranslationStyle,
        onStatus: ((String) -> Unit)? = null,
    ): Result<Pair<List<String>, String?>> {
        if (apiKeys.isEmpty()) {
            return Result.failure(IllegalStateException("No Gemini API key available. Switch to Offline mode."))
        }

        val separator = "\n[[[PARA]]]\n"
        val chunks = chunkParagraphs(paragraphs, maxChars = 4200)
        val allTranslated = mutableListOf<String>()
        val modelOrder = listOf(GEMINI_TEXT_MODEL, BACKUP_GEMINI_TEXT_MODEL)
        var preferredModelIdx = 0
        var switchedNotice: String? = null

        for (chunk in chunks) {
            val joined = chunk.joinToString(separator)
            val isHindi = targetLanguage.code.equals("hi", ignoreCase = true)
            val prompt = buildString {
                if (isHindi && hindiStyle == HindiTranslationStyle.NATURAL_MIXED) {
                    appendLine("Translate the following book paragraphs into natural, casual, spoken contemporary Devanagari Hindi (like polished anime subtitles / modern conversational Hindi fiction).")
                    appendLine("Rules:")
                    appendLine("1. Use everyday spoken Hindi grammar and natural phrasing that sounds like a real person telling a story.")
                    appendLine("2. PRONOUNS: Strictly use casual singular pronouns (वो / उसने / उसे / उसका / उसकी) for an individual character. NEVER use stiff textbook honorific pronouns (वे / उन्होंने / उन्हें / उनका / उनकी) for a single character unless genuinely plural or when addressing an elder/royalty directly in dialogue.")
                    appendLine("3. AVOID HEAVY SANSKRIT/NCERT WORDS: Never use stiff bookish words like समानांतर, मोमबत्तीनुमा, आध्यात्मिक सामग्रियां, धारणा, खलल, or कृपा प्राप्त. Use natural everyday Hindi/Hinglish equivalents instead (e.g., के साथ-साथ, मोमबत्तियां, सोच, डिस्टर्ब, आशीर्वाद / मदद).")
                    appendLine("4. Preserve in-world series terms, character names, place names, attack/skill/technique/rank names, titles, and natural English technical/commerce/modern loanwords untouched in English.")
                    appendLine("5. Naturally repair any OCR/scan typos and clarify archaic English without losing storytelling flow.")
                    appendLine("6. Keep every paragraph separated by the exact token [[[PARA]]]. Do NOT add numbering, headings, or commentary.")
                    appendLine("7. Keep the placeholder [Symbol / Table skipped] unchanged if present.")
                    appendLine("8. Preserve exact paragraph count (${chunk.size} paragraphs).")
                } else if (isHindi && hindiStyle == HindiTranslationStyle.PURE_HINDI) {
                    appendLine("Translate the following book paragraphs into faithful, literary Devanagari Hindi (Shuddh Hindi).")
                    appendLine("Rules:")
                    appendLine("1. Translate narration, dialogue, and general vocabulary into natural, polished traditional Hindi.")
                    appendLine("2. Naturally repair any OCR/scan typos and clarify archaic English without losing literary tone.")
                    appendLine("3. Keep every paragraph separated by the exact token [[[PARA]]]. Do NOT add numbering, headings, or commentary.")
                    appendLine("4. Keep the placeholder [Symbol / Table skipped] unchanged if present.")
                    appendLine("5. Preserve exact paragraph count (${chunk.size} paragraphs).")
                } else {
                    appendLine("Translate the following book paragraphs into natural, faithful ${targetLanguage.displayName} (${targetLanguage.nativeName}).")
                    appendLine("Rules:")
                    appendLine("1. Naturally repair any OCR/scan typos and clarify archaic English without losing literary tone.")
                    appendLine("2. Keep every paragraph separated by the exact token [[[PARA]]]. Do NOT add numbering, headings, or commentary.")
                    appendLine("3. Keep the placeholder [Symbol / Table skipped] unchanged if present.")
                    appendLine("4. Preserve exact paragraph count (${chunk.size} paragraphs).")
                }
                appendLine()
                append(joined)
            }

            var chunkResult: List<String>? = null
            var lastError: Throwable? = null

            val candidateModels = if (preferredModelIdx == 0) {
                listOf(modelOrder[0], modelOrder[1])
            } else {
                listOf(modelOrder[1], modelOrder[0])
            }

            modelLoop@ for ((attemptModelPos, model) in candidateModels.withIndex()) {
                if (attemptModelPos > 0) {
                    val notice = "Google's server is busy — switched to backup model"
                    switchedNotice = notice
                    onStatus?.invoke(notice)
                }

                for (rawKey in apiKeys) {
                    val trimmedKey = rawKey.trim()
                    if (trimmedKey.isEmpty()) continue
                    var attempt = 0
                    while (attempt < 2) {
                        try {
                            val responseText = callGeminiTextApi(trimmedKey, model, prompt)
                            val split = responseText
                                .split("[[[PARA]]]")
                                .map { it.trim() }
                            chunkResult = alignParagraphCount(expected = chunk.size, original = chunk, translated = split)
                            preferredModelIdx = modelOrder.indexOf(model).coerceAtLeast(0)
                            break@modelLoop
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            lastError = e
                            val mapped = ErrorReportManager.recordAndMap(
                                context = context,
                                throwable = e,
                                bookFormat = bookFormat,
                                modelCalled = model,
                            )
                            Logger.w("BookTranslationManager: Gemini $model attempt ${attempt + 1} failed (${mapped.httpCode}): ${ErrorReportManager.sanitizeSecrets(e.message)}")
                            if (mapped.isTransientRateOrBusy && attempt == 0) {
                                attempt++
                                delay(1500L)
                                continue
                            }
                            if (mapped.isNetworkOrTimeout) {
                                return Result.failure(e)
                            }
                            break
                        }
                    }
                }
            }

            if (chunkResult == null) {
                return Result.failure(lastError ?: IllegalStateException("Smart AI translation failed."))
            }
            allTranslated.addAll(chunkResult)
        }

        return Result.success(allTranslated to switchedNotice)
    }

    private fun callGeminiTextApi(apiKey: String, model: String, prompt: String): String {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
        val payload = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.25)
                }
            )
        }

        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val safeBody = ErrorReportManager.sanitizeSecrets(bodyStr.take(240))
                throw HttpStatusException(
                    code = response.code,
                    message = "HTTP ${response.code}: $safeBody",
                )
            }
            val root = JSONObject(bodyStr)
            val candidates = root.optJSONArray("candidates")
                ?: throw IllegalStateException("Empty Smart AI response.")
            val first = candidates.optJSONObject(0)
                ?: throw IllegalStateException("No translation returned.")
            val parts = first.optJSONObject("content")?.optJSONArray("parts")
                ?: throw IllegalStateException("Malformed Smart AI response.")
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val text = parts.optJSONObject(i)?.optString("text").orEmpty()
                sb.append(text)
            }
            val out = sb.toString().trim()
            if (out.isEmpty()) throw IllegalStateException("Empty translated text.")
            return out
        }
    }

    /**
     * On-device ML Kit Translation.
     * Deliberately does NOT call .requireWifi() so 5G/cellular users can download the ~30MB pack.
     */
    private suspend fun translateWithMlKit(
        paragraphs: List<String>,
        sourceLangCode: String,
        targetLanguage: TranslationLanguageOption,
        onStatus: ((String) -> Unit)? = null,
    ): Result<List<String>> {
        val targetMl = targetLanguage.mlKitCode
            ?: return Result.failure(IllegalStateException("${targetLanguage.displayName} is not supported offline."))
        val sourceMl = mapToMlKitCode(sourceLangCode)

        if (sourceMl == targetMl) {
            return Result.success(paragraphs)
        }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(sourceMl)
            .setTargetLanguage(targetMl)
            .build()
        val translator = Translation.getClient(options)

        return try {
            // Do NOT call .requireWifi() so 5G/cellular users can download the ~30MB language pack.
            val conditions = DownloadConditions.Builder().build()
            onStatus?.invoke("Downloading ${targetLanguage.displayName} pack if needed...")
            awaitTask(translator.downloadModelIfNeeded(conditions))

            val output = mutableListOf<String>()
            paragraphs.forEachIndexed { index, para ->
                if (para == PdfTextCleaner.SKIPPED_PLACEHOLDER) {
                    output.add(para)
                } else {
                    onStatus?.invoke("Translating paragraph ${index + 1} of ${paragraphs.size}...")
                    val translated = awaitTask(translator.translate(para))
                    output.add(translated.trim())
                }
            }
            Result.success(output)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Logger.e("BookTranslationManager: ML Kit failed: ${e.message}")
            Result.failure(e)
        } finally {
            translator.close()
        }
    }

    private suspend fun <T> awaitTask(task: com.google.android.gms.tasks.Task<T>): T {
        return suspendCancellableCoroutine { cont ->
            task
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener { error ->
                    if (cont.isActive) cont.resumeWithException(error)
                }
        }
    }

    private fun mapToMlKitCode(code: String): String {
        val base = code.lowercase().substringBefore('-').substringBefore('_')
        return when (base) {
            "hi" -> TranslateLanguage.HINDI
            "gu" -> TranslateLanguage.GUJARATI
            "mr" -> TranslateLanguage.MARATHI
            "bn" -> TranslateLanguage.BENGALI
            "ta" -> TranslateLanguage.TAMIL
            "te" -> TranslateLanguage.TELUGU
            "es" -> TranslateLanguage.SPANISH
            "fr" -> TranslateLanguage.FRENCH
            "de" -> TranslateLanguage.GERMAN
            else -> TranslateLanguage.ENGLISH
        }
    }

    private fun chunkParagraphs(paragraphs: List<String>, maxChars: Int): List<List<String>> {
        val chunks = mutableListOf<List<String>>()
        val current = mutableListOf<String>()
        var size = 0
        for (p in paragraphs) {
            if (current.isNotEmpty() && size + p.length > maxChars) {
                chunks.add(current.toList())
                current.clear()
                size = 0
            }
            current.add(p)
            size += p.length + 12
        }
        if (current.isNotEmpty()) chunks.add(current.toList())
        return chunks
    }

    private fun alignParagraphCount(
        expected: Int,
        original: List<String>,
        translated: List<String>,
    ): List<String> {
        val clean = translated.filter { it.isNotEmpty() }
        if (clean.size == expected) return clean
        if (clean.isEmpty()) return original
        val result = MutableList(expected) { idx ->
            if (idx < clean.size) clean[idx] else original.getOrElse(idx) { "" }
        }
        if (clean.size > expected) {
            result[expected - 1] = clean.drop(expected - 1).joinToString(" ")
        }
        return result
    }
}
