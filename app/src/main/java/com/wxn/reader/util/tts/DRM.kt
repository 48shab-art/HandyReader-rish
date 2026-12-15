package com.wxn.reader.util.tts

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.floor

object DRM {

    const val TRUSTED_CLIENT_TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4"
    const val CHROMIUM_FULL_VERSION = "143.0.3650.75"
    const val SEC_MS_GEC_VERSION = "1-$CHROMIUM_FULL_VERSION"

    private const val WIN_EPOCH_SECONDS = 11_644_473_600L
    private const val TICKS_PER_SECOND = 10_000_000L
    private const val FIVE_MINUTES_SECONDS = 300L

    @Volatile
    private var clockSkewSeconds: Double = 0.0

    /**
     * Generates the Sec-MS-GEC token using integer 100ns Windows FILETIME ticks
     * rounded down to 5-minute intervals and zero-padded uppercase SHA-256 hex.
     */
    fun genSecMsGec(): String {
        val unixSeconds = floor(getUnixTSSec()).toLong()
        var ticks = unixSeconds + WIN_EPOCH_SECONDS
        ticks -= (ticks % FIVE_MINUTES_SECONDS)
        ticks *= TICKS_PER_SECOND
        val payload = "$ticks$TRUSTED_CLIENT_TOKEN".toByteArray(Charsets.US_ASCII)
        val digest = MessageDigest.getInstance("SHA-256").digest(payload)
        return digest.joinToString("") { "%02X".format(it) }
    }

    fun genMuid(): String = UUID.randomUUID().toString().replace("-", "").uppercase(Locale.US)

    fun adjustClockSkew(rfc2616Time: String) {
        val clientTime = getUnixTSSec()
        val serverTime = parseRfc2616Date(rfc2616Time)
        if (serverTime != null) {
            clockSkewSeconds = serverTime - clientTime
        }
    }

    private fun parseRfc2616Date(rfc2616Time: String): Double? {
        runCatching {
            val zdt = ZonedDateTime.parse(rfc2616Time.trim(), DateTimeFormatter.RFC_1123_DATE_TIME)
            return zdt.toInstant().toEpochMilli().toDouble() / 1000.0
        }
        val rfc2616Format = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("GMT")
        }
        return try {
            val date: Date = rfc2616Format.parse(rfc2616Time) ?: return null
            date.time.toDouble() / 1000.0
        } catch (_: Exception) {
            null
        }
    }

    private fun getUnixTSSec(): Double {
        return System.currentTimeMillis().toDouble() / 1000.0 + clockSkewSeconds
    }
}
