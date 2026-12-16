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
import javax.inject.Inject
import javax.inject.Singleton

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

        fun maskKey(key: String): String {
            val trimmed = key.trim()
            if (trimmed.length <= 10) return "••••${trimmed.takeLast(minOf(4, trimmed.length))}"
            return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
        }
    }
}
