package com.wxn.reader.ui.theme

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.provider.FontRequest
import androidx.core.provider.FontsContractCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

// Default fallback Material typography (used when Google Sans Flex toggle is disabled)
val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp,
    ),
)

private val targetFontWeights = listOf(
    FontWeight.Normal to 400,
    FontWeight.Medium to 500,
    FontWeight.SemiBold to 600,
    FontWeight.Bold to 700,
)

private fun resolveSystemGoogleSansFiles(): Map<Int, File> {
    val candidates = listOf(
        File("/product/fonts"),
        File("/system/fonts"),
    )
    val result = HashMap<Int, File>()
    for (dir in candidates) {
        if (!dir.exists() || !dir.isDirectory) continue
        val files = dir.listFiles().orEmpty()
        val flex = files.firstOrNull {
            it.name.contains("GoogleSansFlex", ignoreCase = true) && it.extension.equals("ttf", ignoreCase = true)
        }
        if (flex != null) {
            for ((_, weightInt) in targetFontWeights) {
                result[weightInt] = flex
            }
            return result
        }
        val regular = files.firstOrNull { it.name.equals("GoogleSans-Regular.ttf", ignoreCase = true) }
        val medium = files.firstOrNull { it.name.equals("GoogleSans-Medium.ttf", ignoreCase = true) } ?: regular
        val bold = files.firstOrNull { it.name.equals("GoogleSans-Bold.ttf", ignoreCase = true) } ?: medium ?: regular
        if (regular != null) {
            result[400] = regular
            medium?.let { result[500] = it }
            bold?.let {
                result[600] = it
                result[700] = it
            }
            return result
        }
    }
    return emptyMap()
}

private val GMS_ALLOWED_CERT_SHA256 = setOf(
    "f0fd6c5b410f25cb25c3b53346c8972fae30f8ee7411df910480ad6b2d60db83",
    "1975b2f17177bc89a5dff31f9e64a6cae281a53dc1d1d59b1d147fe1c82afa00",
)

@Suppress("DEPRECATION")
private fun resolveVerifiedGmsCertificates(context: Context): List<List<ByteArray>>? {
    return try {
        val pm = context.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo("com.google.android.gms", PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo
            if (signingInfo?.hasMultipleSigners() == true) {
                signingInfo.apkContentsSigners?.toList().orEmpty()
            } else {
                signingInfo?.signingCertificateHistory?.toList().orEmpty()
            }
        } else {
            pm.getPackageInfo("com.google.android.gms", PackageManager.GET_SIGNATURES)
                .signatures?.toList().orEmpty()
        }
        val digest = MessageDigest.getInstance("SHA-256")
        val verified = signatures.mapNotNull { sig ->
            val bytes = sig.toByteArray()
            val sha256 = digest.digest(bytes).joinToString("") { "%02x".format(it) }
            if (sha256 in GMS_ALLOWED_CERT_SHA256) bytes else null
        }
        if (verified.isEmpty()) null else listOf(verified)
    } catch (_: Throwable) {
        null
    }
}

private fun readCachedGoogleSansFiles(context: Context): Map<Int, File> {
    val systemFiles = resolveSystemGoogleSansFiles()
    if (systemFiles.isNotEmpty()) return systemFiles
    val cacheDir = File(context.filesDir, "ui_fonts")
    if (!cacheDir.exists()) return emptyMap()
    val cachedMap = HashMap<Int, File>()
    for ((_, weightInt) in targetFontWeights) {
        val f = File(cacheDir, "google_sans_flex_$weightInt.ttf")
        if (f.exists() && f.length() > 1024L) {
            cachedMap[weightInt] = f
        }
    }
    return cachedMap
}

private fun loadOrFetchGmsGoogleSansFlex(context: Context): Map<Int, File> {
    val systemFiles = resolveSystemGoogleSansFiles()
    if (systemFiles.isNotEmpty()) return systemFiles

    val cacheDir = File(context.filesDir, "ui_fonts").apply { mkdirs() }
    val cachedMap = HashMap<Int, File>()
    for ((_, weightInt) in targetFontWeights) {
        val f = File(cacheDir, "google_sans_flex_$weightInt.ttf")
        if (f.exists() && f.length() > 1024L) {
            cachedMap[weightInt] = f
        }
    }
    if (cachedMap.size == targetFontWeights.size) return cachedMap

    val verifiedCerts = resolveVerifiedGmsCertificates(context) ?: return cachedMap

    for ((_, weightInt) in targetFontWeights) {
        if (cachedMap.containsKey(weightInt)) continue
        try {
            val queries = listOf(
                "name=Google Sans Flex&weight=$weightInt",
                "name=Google Sans&weight=$weightInt",
            )
            for (query in queries) {
                val request = FontRequest(
                    "com.google.android.gms.fonts",
                    "com.google.android.gms",
                    query,
                    verifiedCerts,
                )
                val result = FontsContractCompat.fetchFonts(context, null, request)
                if (result.statusCode == FontsContractCompat.FontFamilyResult.STATUS_OK) {
                    val fontInfo = result.fonts.firstOrNull { !it.isItalic } ?: result.fonts.firstOrNull()
                    if (fontInfo != null) {
                        val outFile = File(cacheDir, "google_sans_flex_$weightInt.ttf")
                        context.contentResolver.openInputStream(fontInfo.uri)?.use { input ->
                            outFile.outputStream().use { output -> input.copyTo(output) }
                        }
                        if (outFile.exists() && outFile.length() > 1024L) {
                            cachedMap[weightInt] = outFile
                            break
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // Fall through cleanly to DeviceFontFamilyName chain if GMS Fonts is unavailable
        }
    }
    return cachedMap
}

@OptIn(ExperimentalTextApi::class)
private fun buildGoogleSansFlexFontFamily(fontFiles: Map<Int, File>): FontFamily {
    val fonts = buildList {
        for ((weight, weightInt) in targetFontWeights) {
            val file = fontFiles[weightInt] ?: fontFiles[400]
            if (file != null && file.exists()) {
                add(
                    Font(
                        file = file,
                        weight = weight,
                        style = FontStyle.Normal,
                        variationSettings = FontVariation.Settings(
                            FontVariation.weight(weightInt),
                            FontVariation.Setting("ROND", 100f),
                        ),
                    )
                )
            }
            add(Font(familyName = DeviceFontFamilyName("google-sans-flex"), weight = weight))
            add(Font(familyName = DeviceFontFamilyName("google-sans"), weight = weight))
            add(Font(familyName = DeviceFontFamilyName("sans-serif-rounded"), weight = weight))
            add(Font(familyName = DeviceFontFamilyName("sans-serif"), weight = weight))
        }
    }
    return FontFamily(fonts)
}

private fun buildExpressiveChromeTypography(fontFamily: FontFamily): Typography {
    return Typography(
        displayLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 57.sp,
            lineHeight = 64.sp,
            letterSpacing = (-0.4).sp,
        ),
        displayMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 45.sp,
            lineHeight = 52.sp,
            letterSpacing = (-0.25).sp,
        ),
        displaySmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 36.sp,
            lineHeight = 44.sp,
            letterSpacing = (-0.25).sp,
        ),
        headlineLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            lineHeight = 40.sp,
            letterSpacing = (-0.25).sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            lineHeight = 36.sp,
            letterSpacing = (-0.2).sp,
        ),
        headlineSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 32.sp,
            letterSpacing = (-0.18).sp,
        ),
        titleLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            lineHeight = 28.sp,
            letterSpacing = (-0.1).sp,
        ),
        titleMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.05.sp,
        ),
        titleSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.08.sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.15.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.15.sp,
        ),
        bodySmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.2.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp,
        ),
        labelMedium = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.25.sp,
        ),
        labelSmall = TextStyle(
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.3.sp,
        ),
    )
}

@Composable
fun rememberUiTypography(useGoogleSansFlex: Boolean): Typography {
    if (!useGoogleSansFlex) return Typography

    val context = LocalContext.current
    var fontFiles by remember(context) { mutableStateOf(readCachedGoogleSansFiles(context)) }

    LaunchedEffect(context) {
        if (fontFiles.size < targetFontWeights.size) {
            val loaded = withContext(Dispatchers.IO) {
                loadOrFetchGmsGoogleSansFlex(context)
            }
            if (loaded.isNotEmpty()) {
                fontFiles = loaded
            }
        }
    }

    val fontFamily = remember(fontFiles) {
        buildGoogleSansFlexFontFamily(fontFiles)
    }

    return remember(fontFamily) {
        buildExpressiveChromeTypography(fontFamily)
    }
}
