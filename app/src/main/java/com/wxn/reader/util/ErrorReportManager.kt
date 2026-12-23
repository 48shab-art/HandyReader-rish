package com.wxn.reader.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import com.wxn.reader.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.net.ssl.SSLException

/**
 * Lightweight exception carrying an HTTP status code from remote API calls so
 * retry / model-switching and plain-English error mapping can inspect the exact status.
 */
class HttpStatusException(
    val code: Int,
    override val message: String,
) : IllegalStateException(message)

/**
 * Result of mapping a raw exception or error code into user-friendly plain English.
 */
data class PlainErrorMapping(
    val userMessage: String,
    val httpCode: Int? = null,
    val isTransientRateOrBusy: Boolean = false,
    val isNetworkOrTimeout: Boolean = false,
    val isAuthFailure: Boolean = false,
)

/**
 * Recorded diagnostic entry stored inside the bounded local error ring buffer.
 * API keys and bearer tokens are stripped before storage.
 */
data class ErrorReportEntry(
    val timestamp: String,
    val buildInfo: String,
    val deviceModel: String,
    val displayScale: String,
    val bookFormat: String,
    val modelCalled: String,
    val httpCode: Int?,
    val rawError: String,
)

/**
 * Central plain-English error translator, redacting 15-entry ring buffer,
 * and 1-tap WhatsApp / clipboard bug report builder for Pass E2.
 */
object ErrorReportManager {

    private const val PREFS_NAME = "handy_error_ring_buffer"
    private const val KEY_ENTRIES = "entries_json"
    private const val MAX_ENTRIES = 15

    private val apiKeyQueryRegex = Regex("""([?&]key=)[^&\s"']+""", RegexOption.IGNORE_CASE)
    private val googleApiKeyRegex = Regex("""AIza[0-9A-Za-z_-]{10,}""")
    private val bearerRegex = Regex("""(Bearer\s+)[A-Za-z0-9._-]+""", RegexOption.IGNORE_CASE)
    private val headerKeyRegex = Regex("""(x-goog-api-key\s*[:=]\s*)[^\s,;]+""", RegexOption.IGNORE_CASE)
    private val httpCodeRegex = Regex("""\b(400|401|403|404|408|429|500|502|503|504)\b""")

    private val lock = Any()

    fun sanitizeSecrets(input: String?): String {
        if (input.isNullOrBlank()) return ""
        var out = input
        out = apiKeyQueryRegex.replace(out) { "${it.groupValues[1]}[REDACTED]" }
        out = googleApiKeyRegex.replace(out, "[REDACTED_KEY]")
        out = bearerRegex.replace(out) { "${it.groupValues[1]}[REDACTED]" }
        out = headerKeyRegex.replace(out) { "${it.groupValues[1]}[REDACTED]" }
        return out.take(600)
    }

    fun extractHttpCode(throwable: Throwable?, rawMessage: String? = throwable?.message): Int? {
        if (throwable is HttpStatusException) return throwable.code
        val cause = throwable?.cause
        if (cause is HttpStatusException) return cause.code
        val msg = rawMessage.orEmpty()
        val match = httpCodeRegex.find(msg) ?: return null
        return match.groupValues[1].toIntOrNull()
    }

    fun mapError(
        throwable: Throwable? = null,
        rawMessage: String? = null,
        explicitHttpCode: Int? = null,
    ): PlainErrorMapping {
        val msg = sanitizeSecrets(rawMessage ?: throwable?.message ?: throwable?.toString().orEmpty())
        val lower = msg.lowercase(Locale.US)
        val httpCode = explicitHttpCode ?: extractHttpCode(throwable, msg)

        val isNetwork = throwable is UnknownHostException ||
            throwable is SocketTimeoutException ||
            throwable is ConnectException ||
            throwable is InterruptedIOException ||
            throwable is SSLException ||
            throwable?.cause is UnknownHostException ||
            throwable?.cause is SocketTimeoutException ||
            throwable?.cause is ConnectException ||
            lower.contains("timeout") ||
            lower.contains("timed out") ||
            lower.contains("unable to resolve host") ||
            lower.contains("failed to connect") ||
            lower.contains("network") ||
            lower.contains("offline") ||
            lower.contains("no address associated")

        return when {
            httpCode == 503 || lower.contains("service unavailable") || lower.contains("overloaded") -> {
                PlainErrorMapping(
                    userMessage = "Google's AI server is temporarily busy. Switched to backup or try Offline mode.",
                    httpCode = httpCode ?: 503,
                    isTransientRateOrBusy = true,
                )
            }
            httpCode == 429 || lower.contains("rate limit") || lower.contains("quota") || lower.contains("resource_exhausted") -> {
                PlainErrorMapping(
                    userMessage = "Daily/minute AI limit reached. Switched to backup or try later.",
                    httpCode = httpCode ?: 429,
                    isTransientRateOrBusy = true,
                )
            }
            httpCode == 401 || httpCode == 403 ||
                lower.contains("api key") || lower.contains("unauthorized") ||
                lower.contains("permission_denied") || lower.contains("api_key_invalid") -> {
                PlainErrorMapping(
                    userMessage = "API key rejected or invalid. Check your key in Engines & Voices.",
                    httpCode = httpCode,
                    isAuthFailure = true,
                )
            }
            httpCode == 400 || lower.contains("invalid_argument") || lower.contains("bad request") -> {
                PlainErrorMapping(
                    userMessage = "App request mismatch (tap Report to send this).",
                    httpCode = httpCode ?: 400,
                )
            }
            isNetwork -> {
                PlainErrorMapping(
                    userMessage = "Weak or no internet. Using Offline mode.",
                    httpCode = httpCode,
                    isNetworkOrTimeout = true,
                )
            }
            msg.isNotBlank() && !lower.startsWith("java.") && !lower.startsWith("kotlinx.") && msg.length <= 140 -> {
                PlainErrorMapping(
                    userMessage = msg,
                    httpCode = httpCode,
                )
            }
            else -> {
                PlainErrorMapping(
                    userMessage = if (httpCode != null) {
                        "Something went wrong (code $httpCode). Try Offline mode or tap Report."
                    } else {
                        "Something went wrong. Try Offline mode or tap Report."
                    },
                    httpCode = httpCode,
                )
            }
        }
    }

    /**
     * Records a sanitized entry into the persistent 15-item ring buffer and returns
     * its plain-English mapping.
     */
    fun recordAndMap(
        context: Context,
        throwable: Throwable? = null,
        rawMessage: String? = null,
        explicitHttpCode: Int? = null,
        bookFormat: String = "Unknown",
        modelCalled: String = "none",
    ): PlainErrorMapping {
        val mapping = mapError(throwable, rawMessage, explicitHttpCode)
        val rawDetail = buildString {
            if (throwable != null) {
                append(throwable::class.java.simpleName)
                if (!throwable.message.isNullOrBlank()) {
                    append(": ").append(throwable.message)
                }
            } else if (!rawMessage.isNullOrBlank()) {
                append(rawMessage)
            } else {
                append("Unspecified error")
            }
        }
        recordRaw(
            context = context,
            bookFormat = bookFormat,
            modelCalled = modelCalled,
            httpCode = mapping.httpCode,
            rawError = rawDetail,
        )
        return mapping
    }

    fun recordRaw(
        context: Context,
        bookFormat: String = "Unknown",
        modelCalled: String = "none",
        httpCode: Int? = null,
        rawError: String,
    ) {
        val appContext = context.applicationContext
        val dm = appContext.resources.displayMetrics
        val cfg = appContext.resources.configuration
        val entry = ErrorReportEntry(
            timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()),
            buildInfo = "${BuildConfig.VERSION_NAME} (${BuildConfig.PASS_TAG}, v${BuildConfig.VERSION_CODE})",
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})",
            displayScale = "density=${String.format(Locale.US, "%.2f", dm.density)}, fontScale=${String.format(Locale.US, "%.2f", cfg.fontScale)}",
            bookFormat = bookFormat.ifBlank { "Unknown" },
            modelCalled = modelCalled.ifBlank { "none" },
            httpCode = httpCode,
            rawError = sanitizeSecrets(rawError).ifBlank { "Unknown error" },
        )
        synchronized(lock) {
            val current = readEntriesLocked(appContext).toMutableList()
            current.add(entry)
            while (current.size > MAX_ENTRIES) {
                current.removeAt(0)
            }
            writeEntriesLocked(appContext, current)
        }
    }

    fun getEntries(context: Context): List<ErrorReportEntry> {
        val appContext = context.applicationContext
        synchronized(lock) {
            return readEntriesLocked(appContext)
        }
    }

    fun formatWhatsAppReport(
        context: Context,
        contextHint: String? = null,
        activeBookFormat: String? = null,
        activeModel: String? = null,
    ): String {
        val appContext = context.applicationContext
        val dm = appContext.resources.displayMetrics
        val cfg = appContext.resources.configuration
        val entries = getEntries(appContext)

        return buildString {
            appendLine("*HandyReader Bug Report*")
            appendLine("Build: ${BuildConfig.VERSION_NAME} (${BuildConfig.PASS_TAG}, code ${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})")
            appendLine("Display: density=${String.format(Locale.US, "%.2f", dm.density)}, fontScale=${String.format(Locale.US, "%.2f", cfg.fontScale)}")
            if (!activeBookFormat.isNullOrBlank()) {
                appendLine("Book format: $activeBookFormat")
            }
            if (!activeModel.isNullOrBlank()) {
                appendLine("Model: $activeModel")
            }
            if (!contextHint.isNullOrBlank()) {
                appendLine("Note: ${sanitizeSecrets(contextHint)}")
            }
            appendLine()
            if (entries.isEmpty()) {
                appendLine("Log: No error banner recorded (silent/UI issue).")
            } else {
                val recent = entries.takeLast(5).reversed()
                appendLine("Recent errors (${recent.size}/${entries.size}):")
                recent.forEachIndexed { idx, e ->
                    val codePart = e.httpCode?.let { " HTTP $it" }.orEmpty()
                    appendLine("${idx + 1}. [${e.timestamp}] ${e.bookFormat} | ${e.modelCalled}$codePart")
                    appendLine("   ${sanitizeSecrets(e.rawError)}")
                }
            }
        }.trim()
    }

    fun copyAndShareWhatsAppReport(
        context: Context,
        contextHint: String? = null,
        activeBookFormat: String? = null,
        activeModel: String? = null,
    ) {
        val report = formatWhatsAppReport(
            context = context,
            contextHint = contextHint,
            activeBookFormat = activeBookFormat,
            activeModel = activeModel,
        )
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("HandyReader Bug Report", report))
        }
        Toast.makeText(context, "Bug report copied — opening Share", Toast.LENGTH_SHORT).show()

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "HandyReader Bug Report (${BuildConfig.PASS_TAG})")
            putExtra(Intent.EXTRA_TEXT, report)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val whatsAppIntent = Intent(shareIntent).apply {
            setPackage("com.whatsapp")
        }
        val canOpenWhatsApp = context.packageManager.resolveActivity(whatsAppIntent, 0) != null
        val targetIntent = if (canOpenWhatsApp) {
            Intent.createChooser(shareIntent, "Send bug report").apply {
                putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(whatsAppIntent))
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent.createChooser(shareIntent, "Send bug report").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching { context.startActivity(targetIntent) }
    }

    private fun readEntriesLocked(context: Context): List<ErrorReportEntry> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        ErrorReportEntry(
                            timestamp = obj.optString("ts"),
                            buildInfo = obj.optString("build"),
                            deviceModel = obj.optString("device"),
                            displayScale = obj.optString("scale"),
                            bookFormat = obj.optString("format", "Unknown"),
                            modelCalled = obj.optString("model", "none"),
                            httpCode = if (obj.has("code") && !obj.isNull("code")) obj.optInt("code") else null,
                            rawError = sanitizeSecrets(obj.optString("err")),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeEntriesLocked(context: Context, entries: List<ErrorReportEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("ts", e.timestamp)
                    put("build", e.buildInfo)
                    put("device", e.deviceModel)
                    put("scale", e.displayScale)
                    put("format", e.bookFormat)
                    put("model", e.modelCalled)
                    if (e.httpCode != null) put("code", e.httpCode)
                    put("err", sanitizeSecrets(e.rawError))
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ENTRIES, arr.toString())
            .apply()
    }
}
