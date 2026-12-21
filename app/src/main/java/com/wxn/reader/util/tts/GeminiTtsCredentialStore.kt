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
    val cooldownUntilMs: Long = 0L,
) {
    val remainingFuelFraction: Float
        get() = when (status) {
            GeminiKeyStatus.CAP_HIT -> 0f
            else -> ((DAILY_BUCKET_BUDGET - callsToday).toFloat() / DAILY_BUCKET_BUDGET.toFloat())
                .coerceIn(0.05f, 1f)
        }

    companion object {
        const val DAILY_BUCKET_BUDGET = 15
    }
}

data class GeminiModelCapacity(
    val modelId: String,
    val readyKeyCount: Int,
    val totalKeyCount: Int,
    val totalCallsToday: Int,
    val remainingFuelFraction: Float,
    val isCooling: Boolean,
    val isCapHit: Boolean,
)

/**
 * Stores up to 5 Gemini API keys locally using EncryptedSharedPreferences
 * (with safe fallback if AndroidKeyStore is unavailable) and tracks quota health per
 * `(apiKey, model)` bucket so a single key provides 2 independent buckets
 * (`gemini-3.8-flash-lite-tts` + `gemini-3.8-flash-tts`) and N keys provide N x 2 buckets
 * (e.g. 6 buckets for 3 keys).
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

    private val _bucketHealthFlow = MutableStateFlow<Map<Pair<String, String>, GeminiKeyHealth>>(emptyMap())
    val bucketHealthFlow: StateFlow<Map<Pair<String, String>, GeminiKeyHealth>> = _bucketHealthFlow.asStateFlow()

    private val _modelCapacityFlow = MutableStateFlow<Map<String, GeminiModelCapacity>>(emptyMap())
    val modelCapacityFlow: StateFlow<Map<String, GeminiModelCapacity>> = _modelCapacityFlow.asStateFlow()

    private val _activeLiveModelFlow = MutableStateFlow(GeminiTtsClient.MODEL_FLASH_LITE)
    val activeLiveModelFlow: StateFlow<String> = _activeLiveModelFlow.asStateFlow()

    init {
        refreshKeyHealth()
        GeminiTtsClient.quotaListener = object : GeminiTtsClient.QuotaListener {
            override fun onKeyCalled(apiKey: String, model: String) = recordBucketCall(apiKey, model)
            override fun onKeySuccess(apiKey: String, model: String) {
                clearBucketCooldown(apiKey, model)
                _activeLiveModelFlow.value = model
            }
            override fun onKeyRateLimited(
                apiKey: String,
                model: String,
                cooldownUntilMs: Long,
                isDailyCap: Boolean,
            ) = recordBucketRateLimit(apiKey, model, cooldownUntilMs, isDailyCap)
        }
    }

    fun getApiKeys(): List<String> = _apiKeysFlow.value

    fun getApiKey(): String = _apiKeysFlow.value.firstOrNull().orEmpty()

    fun hasApiKey(): Boolean = _apiKeysFlow.value.any { it.isNotBlank() }

    fun setActiveLiveModel(model: String) {
        if (model.isNotBlank()) {
            _activeLiveModelFlow.value = model
        }
    }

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

    fun recordBucketCall(apiKey: String, model: String) {
        val id = bucketFingerprint(apiKey, model)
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

    fun clearBucketCooldown(apiKey: String, model: String) {
        val id = bucketFingerprint(apiKey, model)
        prefs.edit().remove("${KEY_COOLDOWN_UNTIL_PREFIX}$id").apply()
        refreshKeyHealth()
    }

    fun recordBucketRateLimit(
        apiKey: String,
        model: String,
        cooldownUntilMs: Long,
        isDailyCap: Boolean,
    ) {
        val id = bucketFingerprint(apiKey, model)
        val window = currentQuotaWindowId()
        val editor = prefs.edit()
            .putLong("${KEY_COOLDOWN_UNTIL_PREFIX}$id", cooldownUntilMs)
        if (isDailyCap) {
            editor.putString("${KEY_CAP_HIT_WINDOW_PREFIX}$id", window)
        }
        editor.apply()
        refreshKeyHealth()
    }

    fun getBucketHealth(apiKey: String, model: String, nowMs: Long = System.currentTimeMillis()): GeminiKeyHealth {
        val id = bucketFingerprint(apiKey, model)
        val window = currentQuotaWindowId(nowMs)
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
            cooldownUntil > nowMs -> GeminiKeyStatus.COOLING
            else -> GeminiKeyStatus.READY
        }
        return GeminiKeyHealth(
            callsToday = calls,
            status = status,
            cooldownUntilMs = if (status == GeminiKeyStatus.COOLING) cooldownUntil else 0L,
        )
    }

    fun refreshKeyHealth() {
        val now = System.currentTimeMillis()
        val keys = _apiKeysFlow.value
        val bucketMap = LinkedHashMap<Pair<String, String>, GeminiKeyHealth>()
        val keyMap = LinkedHashMap<String, GeminiKeyHealth>()

        for (key in keys) {
            val liteHealth = getBucketHealth(key, GeminiTtsClient.MODEL_FLASH_LITE, now)
            val flashHealth = getBucketHealth(key, GeminiTtsClient.MODEL_FLASH, now)
            bucketMap[key to GeminiTtsClient.MODEL_FLASH_LITE] = liteHealth
            bucketMap[key to GeminiTtsClient.MODEL_FLASH] = flashHealth

            val combinedStatus = when {
                liteHealth.status == GeminiKeyStatus.READY || flashHealth.status == GeminiKeyStatus.READY -> GeminiKeyStatus.READY
                liteHealth.status == GeminiKeyStatus.COOLING || flashHealth.status == GeminiKeyStatus.COOLING -> GeminiKeyStatus.COOLING
                else -> GeminiKeyStatus.CAP_HIT
            }
            keyMap[key] = GeminiKeyHealth(
                callsToday = liteHealth.callsToday + flashHealth.callsToday,
                status = combinedStatus,
                cooldownUntilMs = maxOf(liteHealth.cooldownUntilMs, flashHealth.cooldownUntilMs),
            )
        }

        val modelMap = LinkedHashMap<String, GeminiModelCapacity>()
        for (modelId in listOf(GeminiTtsClient.MODEL_FLASH_LITE, GeminiTtsClient.MODEL_FLASH)) {
            val buckets = keys.map { k -> bucketMap[k to modelId] ?: GeminiKeyHealth() }
            val readyCount = buckets.count { it.status == GeminiKeyStatus.READY }
            val coolingCount = buckets.count { it.status == GeminiKeyStatus.COOLING }
            val capCount = buckets.count { it.status == GeminiKeyStatus.CAP_HIT }
            val totalCalls = buckets.sumOf { it.callsToday }
            val avgFuel = if (buckets.isEmpty()) {
                0f
            } else {
                buckets.map { it.remainingFuelFraction }.average().toFloat().coerceIn(0f, 1f)
            }
            modelMap[modelId] = GeminiModelCapacity(
                modelId = modelId,
                readyKeyCount = readyCount,
                totalKeyCount = keys.size,
                totalCallsToday = totalCalls,
                remainingFuelFraction = avgFuel,
                isCooling = keys.isNotEmpty() && readyCount == 0 && coolingCount > 0,
                isCapHit = keys.isNotEmpty() && capCount == keys.size,
            )
        }

        _bucketHealthFlow.value = bucketMap
        _keyHealthFlow.value = keyMap
        _modelCapacityFlow.value = modelMap
    }

    private fun bucketFingerprint(apiKey: String, model: String): String {
        val raw = "${apiKey.trim()}|${model.trim()}"
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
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
