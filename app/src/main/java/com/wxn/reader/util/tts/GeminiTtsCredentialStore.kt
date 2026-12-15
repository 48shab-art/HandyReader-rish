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
 * Stores the user's Gemini API key locally using EncryptedSharedPreferences
 * (with safe fallback if AndroidKeyStore is unavailable).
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

    private val _apiKeyFlow = MutableStateFlow(readStoredKey())
    val apiKeyFlow: StateFlow<String> = _apiKeyFlow.asStateFlow()

    fun getApiKey(): String = _apiKeyFlow.value

    fun hasApiKey(): Boolean = _apiKeyFlow.value.isNotBlank()

    fun saveApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        prefs.edit().putString(KEY_GEMINI_API_KEY, trimmed).apply()
        _apiKeyFlow.value = trimmed
    }

    private fun readStoredKey(): String {
        return try {
            prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty()
        } catch (t: Throwable) {
            Logger.w("GeminiTtsCredentialStore: failed reading key: ${t.message}")
            ""
        }
    }

    companion object {
        private const val PREFS_NAME = "gemini_tts_credentials"
        private const val PREFS_NAME_FALLBACK = "gemini_tts_credentials_fallback"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
    }
}
