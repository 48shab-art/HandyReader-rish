package com.wxn.reader.util.tts

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.wxn.base.util.Logger
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

enum class GeminiKeyStatus {
    READY,
    COOLING,
    CAP_HIT,
}

data class GeminiKeyHealth(
    val callsToday: Int = 0,
    val status: GeminiKeyStatus = GeminiKeyStatus.READY,
)

/**
 * Stores up to 5 Gemini API keys locally using EncryptedSharedPreferences
 * (with safe fallback if AndroidKeyStore is unavailable).
 * Preserves and migrates any legacy single key stored under [KEY_GEMINI_API_KEY].
 */
@Singleton
class GeminiTtsCredentialStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val prefs: SharedPreferences by lazy {
        try {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        } catch (t: Throwable) {
            Logger.w("GeminiTtsCredentialStore: EncryptedSharedPreferences unavailable (${t.message}), falling back to private prefs")
            context.getSharedPreferences(PREFS_NAME_FALLBACK, Context.MODE_PRIVATE)
        }
    }

    private val _apiKeysFlow = MutableStateFlow(readStoredKeys())
    val apiKeysFlow: StateFlow<List<String>> = _apiKeysFlow.asStateFlow()

    private val _apiKeyFlow = MutableStateFlow(_apiKeysFlow.value.firstOrNull().orEmpty())
    val apiKeyFlow: StateFlow<String> = _apiKeyFlow.asStateFlow()

    private val _keyHealthFlow = MutableStateFlow<Map<String, GeminiKeyHealth>>(emptyMap())
    val keyHealthFlow: StateFlow<Map<String, GeminiKeyHealth>> = _keyHealthFlow.asStateFlow()

    init {
        refreshKeyHealth()
        GeminiTtsClient.quotaListener = object : GeminiTtsClient.QuotaListener {
            override fun onKeyCalled(apiKey: String) = recordKeyCall(apiKey)
            override fun onKeySuccess(apiKey: String) = clearKeyCooldown(apiKey)
            override fun onKeyRateLimited(apiKey: String, cooldownUntilMs: Long, isDailyCap: Boolean) =
                recordKeyRateLimit(apiKey, cooldownUntilMs, isDailyCap)
        }
    }

    fun getApiKeys(): List<String> = _apiKeysFlow.value

    fun getApiKey(): String = _apiKeysFlow.value.firstOrNull().orEmpty()

    fun hasApiKey(): Boolean = _apiKeysFlow.value.any { it.isNotBlank() }

    fun saveApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            val remaining = _apiKeysFlow.value.drop(1)
            persistKeys(remaining)
        } else {
            val updated = buildList {
                add(trimmed)
                _apiKeysFlow.value.drop(1).forEach { existing ->
                    if (existing != trimmed && size < MAX_KEYS) add(existing)
                }
            }
            persistKeys(updated)
        }
    }

    fun addApiKey(apiKey: String): Boolean {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) return false
        val current = _apiKeysFlow.value
        if (current.contains(trimmed) || current.size >= MAX_KEYS) return false
        persistKeys(current + trimmed)
        return true
    }

    fun removeApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        val updated = _apiKeysFlow.value.filterNot { it == trimmed }
        persistKeys(updated)
    }

    fun saveApiKeys(keys: List<String>) {
        val cleaned = keys.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(MAX_KEYS)
        persistKeys(cleaned)
    }

    private fun persistKeys(keys: List<String>) {
        val arr = org.json.JSONArray()
        keys.forEach { arr.put(it) }
        prefs.edit()
            .putString(KEY_GEMINI_API_KEYS, arr.toString())
            .putString(KEY_GEMINI_API_KEY, keys.firstOrNull().orEmpty())
            .apply()
        _apiKeysFlow.value = keys
        _apiKeyFlow.value = keys.firstOrNull().orEmpty()
        refreshKeyHealth()
    }

    fun recordKeyCall(apiKey: String) {
        val id = keyFingerprint(apiKey)
        val window = currentQuotaWindowId()
        val storedWindow = prefs.getString("${KEY_QUOTA_WINDOW_PREFIX}$id", null)
        val prevCount = if (storedWindow == window) {
            prefs.getInt("${KEY_QUOTA_COUNT_PREFIX}$id", 0)
        } else {
            0
        }
        prefs.edit()
            .putString("${KEY_QUOTA_WINDOW_PREFIX}$id", window)
            .putInt("${KEY_QUOTA_COUNT_PREFIX}$id", prevCount + 1)
            .apply()
        refreshKeyHealth()
    }

    fun clearKeyCooldown(apiKey: String) {
        val id = keyFingerprint(apiKey)
        prefs.edit().remove("${KEY_COOLDOWN_UNTIL_PREFIX}$id").apply()
        refreshKeyHealth()
    }

    fun recordKeyRateLimit(apiKey: String, cooldownUntilMs: Long, isDailyCap: Boolean) {
        val id = keyFingerprint(apiKey)
        val window = currentQuotaWindowId()
        val editor = prefs.edit()
            .putLong("${KEY_COOLDOWN_UNTIL_PREFIX}$id", cooldownUntilMs)
        if (isDailyCap) {
            editor.putString("${KEY_CAP_HIT_WINDOW_PREFIX}$id", window)
        }
        editor.apply()
        refreshKeyHealth()
    }

    fun refreshKeyHealth() {
        val now = System.currentTimeMillis()
        val window = currentQuotaWindowId(now)
        val map = _apiKeysFlow.value.associateWith { key ->
            val id = keyFingerprint(key)
            val storedWindow = prefs.getString("${KEY_QUOTA_WINDOW_PREFIX}$id", null)
            val calls = if (storedWindow == window) {
                prefs.getInt("${KEY_QUOTA_COUNT_PREFIX}$id", 0)
            } else {
                0
            }
            val capWindow = prefs.getString("${KEY_CAP_HIT_WINDOW_PREFIX}$id", null)
            val cooldownUntil = prefs.getLong("${KEY_COOLDOWN_UNTIL_PREFIX}$id", 0L)
            val status = when {
                capWindow == window -> GeminiKeyStatus.CAP_HIT
                cooldownUntil > now -> GeminiKeyStatus.COOLING
                else -> GeminiKeyStatus.READY
            }
            GeminiKeyHealth(callsToday = calls, status = status)
        }
        _keyHealthFlow.value = map
    }

    private fun keyFingerprint(apiKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(apiKey.trim().toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    private fun readStoredKeys(): List<String> {
        return try {
            val json = prefs.getString(KEY_GEMINI_API_KEYS, null)
            if (!json.isNullOrBlank()) {
                val arr = org.json.JSONArray(json)
                val parsed = buildList {
                    for (i in 0 until arr.length()) {
                        val k = arr.optString(i).trim()
                        if (k.isNotEmpty() && !contains(k) && size < MAX_KEYS) {
                            add(k)
                        }
                    }
                }
                if (parsed.isNotEmpty()) return parsed
            }
            val legacy = prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty().trim()
            if (legacy.isNotEmpty()) listOf(legacy) else emptyList()
        } catch (t: Throwable) {
            Logger.w("GeminiTtsCredentialStore: failed reading keys: ${t.message}")
            val legacy = runCatching { prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty().trim() }.getOrDefault("")
            if (legacy.isNotEmpty()) listOf(legacy) else emptyList()
        }
    }

    companion object {
        const val MAX_KEYS = 5
        private const val PREFS_NAME = "gemini_tts_credentials"
        private const val PREFS_NAME_FALLBACK = "gemini_tts_credentials_fallback"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_GEMINI_API_KEYS = "gemini_api_keys"
        private const val KEY_QUOTA_WINDOW_PREFIX = "gemini_quota_window_"
        private const val KEY_QUOTA_COUNT_PREFIX = "gemini_quota_count_"
        private const val KEY_CAP_HIT_WINDOW_PREFIX = "gemini_cap_window_"
        private const val KEY_COOLDOWN_UNTIL_PREFIX = "gemini_cooldown_until_"

        /**
         * Daily quota window resetting at 1:30 PM IST (08:00 UTC / 00:00 PST).
         */
        fun currentQuotaWindowId(nowMs: Long = System.currentTimeMillis()): String {
            val ist = ZoneId.of("Asia/Kolkata")
            val zdt = Instant.ofEpochMilli(nowMs).atZone(ist)
            val resetToday = zdt.toLocalDate().atTime(13, 30).atZone(ist)
            val windowDate = if (zdt.isBefore(resetToday)) {
                zdt.toLocalDate().minusDays(1)
            } else {
                zdt.toLocalDate()
            }
            return windowDate.toString()
        }

        fun maskKey(key: String): String {
            val trimmed = key.trim()
            if (trimmed.length <= 10) return "••••${trimmed.takeLast(minOf(4, trimmed.length))}"
            return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
        }
    }
}
