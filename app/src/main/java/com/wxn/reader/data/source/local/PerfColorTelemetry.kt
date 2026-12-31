package com.wxn.reader.data.source.local

import android.app.Activity
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import android.widget.Toast
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.wxn.reader.BuildConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PerfColorTelemetry {
    private val lock = Any()
    private const val MAX_EVENTS = 600
    private val events = ArrayDeque<String>(MAX_EVENTS)

    private var coldStartMs: Long = 0L

    // Frame smoothness (API 24+ hardware FrameMetrics)
    private var totalFrames: Long = 0L
    private var slowFrames: Long = 0L
    private var jankFrames: Long = 0L
    private var frozenFrames: Long = 0L
    private var maxFrameMs: Double = 0.0

    // Tab tracking
    private var pendingTabFrom: Int = -1
    private var pendingTabTo: Int = -1
    private var pendingTabTapMs: Long = 0L
    private var lastSettledTab: Int = -1

    // Active book-open tracking
    private var activeBookId: Long = -1L
    private var activeBookTitle: String = ""
    private var activeBookFormat: String = ""
    private var activeBookSource: String = ""
    private var activeTapMs: Long = 0L
    private var activeInitMs: Long = 0L
    private var activeLoadedMs: Long = 0L
    private var activeLoadedChapter: Int = -1
    private var activeLoadedChapterName: String = ""
    private var activeWarmHit: Boolean = false
    private var activeChaptersCount: Int = 0
    private var activeFirstPaintLogged: Boolean = false
    private var lastManualJumpMs: Long = 0L
    private var activeOpenFinished: Boolean = true

    // Live color palette snapshot
    private var paletteMeta: String = "Not captured yet"
    private var paletteRoles: String = ""

    // Audio / Quota / Download diagnostics counters
    private var geminiCallCount: Int = 0
    private var geminiOkCount: Int = 0
    private var gemini429Count: Int = 0
    private var gemini400Count: Int = 0
    private var geminiOtherErrCount: Int = 0
    private val twoVoiceCounts = LinkedHashMap<String, Int>()
    private var exoPlayerErrorCount: Int = 0
    private var lastAudioError: String = "none"
    private var downloadNotifPostedCount: Int = 0
    private var downloadNotifFailedCount: Int = 0
    private var lastDownloadNotifEvent: String = "none"

    private const val MAX_ANIM_ENTRIES = 20
    private data class AnimationDiagnosticEntry(
        val timestamp: String,
        val type: String,
        val format: String,
        val trigger: String,
        val coverMatched: Boolean,
        val animMs: Long,
        val framesDrawn: Int,
        val droppedOver16ms: Int,
        val maxFrameMs: Double,
        val swipePeakProgress: Float?,
        val outcome: String,
    )
    private val animationEntries = ArrayDeque<AnimationDiagnosticEntry>(MAX_ANIM_ENTRIES)

    private fun stamp(): String =
        SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())

    private fun tabName(idx: Int): String = when (idx) {
        0 -> "Home"
        1 -> "Library"
        2 -> "Mine"
        else -> "Tab($idx)"
    }

    private fun Color.toHex(): String =
        String.format(Locale.US, "#%06X", this.toArgb() and 0xFFFFFF)

    private fun addEventLocked(line: String) {
        if (events.size >= MAX_EVENTS) events.removeFirst()
        events.addLast("[${stamp()}] $line")
    }

    fun recordColdStart(ms: Long) {
        if (!BuildConfig.ENABLE_UI_LAB || ms <= 0L) return
        synchronized(lock) {
            if (coldStartMs == 0L) {
                coldStartMs = ms
                addEventLocked("APP_COLD_START: ${ms}ms")
            }
        }
    }

    fun recordTabTap(fromTab: Int, toTab: Int) {
        if (!BuildConfig.ENABLE_UI_LAB || fromTab == toTab) return
        synchronized(lock) {
            pendingTabFrom = fromTab
            pendingTabTo = toTab
            pendingTabTapMs = SystemClock.elapsedRealtime()
        }
    }

    fun recordTabSettled(tabIndex: Int, frameMs: Long) {
        if (!BuildConfig.ENABLE_UI_LAB || tabIndex < 0) return
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            if (tabIndex == lastSettledTab && pendingTabTo != tabIndex) return
            val from = if (pendingTabTo == tabIndex && pendingTabFrom >= 0) pendingTabFrom else lastSettledTab
            val totalMs = if (pendingTabTo == tabIndex && pendingTabTapMs > 0L) {
                (now - pendingTabTapMs).coerceAtLeast(frameMs)
            } else {
                frameMs
            }
            if (from >= 0 && from != tabIndex) {
                addEventLocked("TAB: ${tabName(from)} -> ${tabName(tabIndex)} | total=${totalMs}ms (frame=${frameMs}ms)")
            } else {
                addEventLocked("TAB_INIT: ${tabName(tabIndex)} | frame=${frameMs}ms")
            }
            lastSettledTab = tabIndex
            pendingTabFrom = -1
            pendingTabTo = -1
            pendingTabTapMs = 0L
        }
    }

    fun beginBookOpen(bookId: Long, title: String, fileType: String, source: String) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            if (activeBookId == bookId && !activeOpenFinished && (now - activeTapMs) < 500L) return
            activeBookId = bookId
            activeBookTitle = title.ifBlank { "Book#$bookId" }.take(40)
            activeBookFormat = fileType.uppercase(Locale.US).ifBlank { "UNKNOWN" }
            activeBookSource = source
            activeTapMs = now
            activeInitMs = 0L
            activeLoadedMs = 0L
            activeLoadedChapter = -1
            activeLoadedChapterName = ""
            activeWarmHit = false
            activeChaptersCount = 0
            activeFirstPaintLogged = false
            activeOpenFinished = false
        }
    }

    fun markReaderInit(bookId: Long) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            if (activeBookId != bookId || activeOpenFinished) {
                activeBookId = bookId
                activeBookTitle = "Book#$bookId"
                activeBookFormat = "UNKNOWN"
                activeBookSource = "Direct"
                activeTapMs = now
                activeLoadedMs = 0L
                activeLoadedChapter = -1
                activeLoadedChapterName = ""
                activeWarmHit = false
                activeChaptersCount = 0
                activeFirstPaintLogged = false
                activeOpenFinished = false
            }
            activeInitMs = now
        }
    }

    fun markBookLoaded(
        bookId: Long,
        title: String,
        fileType: String,
        warmHit: Boolean,
        loadMs: Long,
        chapterIndex: Int,
        chapterName: String,
        chaptersCount: Int,
    ): Long {
        if (!BuildConfig.ENABLE_UI_LAB) return loadMs.coerceAtLeast(0L)
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            val safeTitle = title.ifBlank { activeBookTitle.ifBlank { "Book#$bookId" } }.take(40)
            val safeFmt = fileType.uppercase(Locale.US).ifBlank { activeBookFormat.ifBlank { "UNKNOWN" } }
            val parseMs = when {
                loadMs >= 0L -> loadMs
                activeInitMs > 0L -> (now - activeInitMs).coerceAtLeast(0L)
                activeTapMs > 0L -> (now - activeTapMs).coerceAtLeast(0L)
                else -> 0L
            }
            val totalMs = if (activeTapMs > 0L && (now - activeTapMs) in 0L..120_000L) {
                now - activeTapMs
            } else {
                parseMs
            }
            activeBookId = bookId
            activeBookTitle = safeTitle
            activeBookFormat = safeFmt
            activeLoadedMs = now
            activeLoadedChapter = chapterIndex
            activeLoadedChapterName = chapterName.take(28)
            activeWarmHit = warmHit
            activeChaptersCount = chaptersCount
            // Do NOT mark activeOpenFinished or update UiLabPreferences.bookOpenMs yet —
            // wait for markBookFirstVisiblePaint(...) when readable content is actually rendered.
            return totalMs
        }
    }

    fun markBookFirstVisiblePaint(
        bookId: Long,
        title: String,
        fileType: String,
        warmHit: Boolean,
        chapterIndex: Int,
        chapterName: String,
        chaptersCount: Int,
    ): Long {
        if (!BuildConfig.ENABLE_UI_LAB) return 0L
        val now = SystemClock.elapsedRealtime()
        val totalVisibleMs: Long = synchronized(lock) {
            if (activeFirstPaintLogged && activeBookId == bookId && activeOpenFinished) {
                return 0L
            }
            val safeTitle = title.ifBlank { activeBookTitle.ifBlank { "Book#$bookId" } }.take(40)
            val safeFmt = fileType.uppercase(Locale.US).ifBlank { activeBookFormat.ifBlank { "UNKNOWN" } }
            val navInitMs = if (activeTapMs > 0L && activeInitMs >= activeTapMs) {
                activeInitMs - activeTapMs
            } else {
                0L
            }
            val parseLoadMs = if (activeLoadedMs > 0L) {
                val base = if (activeInitMs >= activeTapMs && activeInitMs > 0L) activeInitMs else activeTapMs
                if (base > 0L && activeLoadedMs >= base) activeLoadedMs - base else 0L
            } else {
                0L
            }
            val firstPaintMs = if (activeLoadedMs > 0L && now >= activeLoadedMs) {
                now - activeLoadedMs
            } else {
                0L
            }
            val totalMs = if (activeTapMs > 0L && (now - activeTapMs) in 0L..120_000L) {
                now - activeTapMs
            } else {
                navInitMs + parseLoadMs + firstPaintMs
            }
            val resolvedWarm = warmHit || activeWarmHit
            val cacheTag = if (resolvedWarm) "WARM_HIT" else "COLD_MISS"
            val resolvedCount = if (chaptersCount > 0) chaptersCount else activeChaptersCount
            val unit = if (safeFmt == "PDF") "pg" else "ch"
            val srcPart = activeBookSource.ifBlank { "Direct" }
            val chClean = chapterName.ifBlank { activeLoadedChapterName }.take(28)
            addEventLocked(
                "BOOK_OPEN [$cacheTag] \"$safeTitle\" ($safeFmt, $resolvedCount $unit, from=$srcPart) | " +
                    "visible=${totalMs}ms (nav_init=${navInitMs}ms, parse_load=${parseLoadMs}ms, first_paint=${firstPaintMs}ms) | " +
                    "ch=$chapterIndex \"$chClean\""
            )
            activeBookId = bookId
            activeBookTitle = safeTitle
            activeBookFormat = safeFmt
            if (activeLoadedMs <= 0L) activeLoadedMs = now
            activeLoadedChapter = chapterIndex
            activeLoadedChapterName = chClean
            activeWarmHit = resolvedWarm
            activeChaptersCount = resolvedCount
            activeFirstPaintLogged = true
            activeOpenFinished = true
            totalMs
        }
        UiLabPreferences.recordBookOpenMs(totalVisibleMs)
        return totalVisibleMs
    }

    fun markManualChapterJump() {
        if (!BuildConfig.ENABLE_UI_LAB) return
        synchronized(lock) {
            lastManualJumpMs = SystemClock.elapsedRealtime()
        }
    }

    fun onChapterDisplayed(bookId: Long, chapterIndex: Int, chapterName: String) {
        if (!BuildConfig.ENABLE_UI_LAB || bookId <= 0L) return
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            if (bookId == activeBookId &&
                activeLoadedMs > 0L &&
                activeLoadedChapter >= 0 &&
                chapterIndex != activeLoadedChapter &&
                (now - activeLoadedMs) in 1L..2500L &&
                (now - lastManualJumpMs) > 1200L
            ) {
                val delta = now - activeLoadedMs
                addEventLocked(
                    "TELEPORT \"$activeBookTitle\": ch $activeLoadedChapter (\"$activeLoadedChapterName\") -> " +
                        "ch $chapterIndex (\"${chapterName.take(28)}\") @ +${delta}ms after load"
                )
                activeLoadedChapter = chapterIndex
                activeLoadedChapterName = chapterName.take(28)
            }
        }
    }

    fun markReaderClosed(wasStillLoading: Boolean) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        val now = SystemClock.elapsedRealtime()
        synchronized(lock) {
            if (wasStillLoading || !activeOpenFinished) {
                val waitedMs = if (activeTapMs > 0L) (now - activeTapMs).coerceAtLeast(0L) else 0L
                if (waitedMs > 400L) {
                    addEventLocked(
                        "BOOK_ABORTED_STUCK \"$activeBookTitle\" ($activeBookFormat, from=$activeBookSource) | " +
                            "waited=${waitedMs}ms while still loading"
                    )
                }
                activeOpenFinished = true
            }
        }
    }

    fun updatePaletteSnapshot(
        appThemeMode: String,
        isDark: Boolean,
        isAmoled: Boolean,
        schemeOption: String,
        paletteStyle: String,
        coverSeedLabMode: String,
        coverSeedEffective: Boolean,
        coverSeedColor: Color?,
        scheme: ColorScheme,
    ) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        val seedHex = coverSeedColor?.toHex() ?: "None"
        val meta = "Mode=$appThemeMode (isDark=$isDark, amoled=$isAmoled) | Scheme=$schemeOption | " +
            "PaletteStyle=$paletteStyle | CoverSeedLab=$coverSeedLabMode (active=$coverSeedEffective, seed=$seedHex)"
        val roles = buildString {
            appendLine("  primary=${scheme.primary.toHex()}  onPrimary=${scheme.onPrimary.toHex()}")
            appendLine("  primaryContainer=${scheme.primaryContainer.toHex()}  onPrimaryContainer=${scheme.onPrimaryContainer.toHex()}")
            appendLine("  secondary=${scheme.secondary.toHex()}  secondaryContainer=${scheme.secondaryContainer.toHex()}")
            appendLine("  tertiary=${scheme.tertiary.toHex()}  onTertiary=${scheme.onTertiary.toHex()}")
            appendLine("  tertiaryContainer=${scheme.tertiaryContainer.toHex()}  onTertiaryContainer=${scheme.onTertiaryContainer.toHex()}")
            appendLine("  background=${scheme.background.toHex()}  surface=${scheme.surface.toHex()}")
            appendLine("  surfaceContainerLow=${scheme.surfaceContainerLow.toHex()}  surfaceContainer=${scheme.surfaceContainer.toHex()}  surfaceContainerHigh=${scheme.surfaceContainerHigh.toHex()}")
            append("  outline=${scheme.outline.toHex()}  outlineVariant=${scheme.outlineVariant.toHex()}")
        }
        synchronized(lock) {
            paletteMeta = meta
            paletteRoles = roles
        }
    }

    fun attachFrameMetrics(activity: Activity?): () -> Unit {
        if (activity == null || !BuildConfig.ENABLE_UI_LAB) return {}
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return {}
        val window = activity.window ?: return {}
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            val totalMs = metrics.getMetric(FrameMetrics.TOTAL_DURATION) / 1_000_000.0
            synchronized(lock) {
                totalFrames++
                if (totalMs > 16.7) slowFrames++
                if (totalMs > 33.4) jankFrames++
                if (totalMs > 700.0) frozenFrames++
                if (totalMs > maxFrameMs) maxFrameMs = totalMs
            }
        }
        return try {
            window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
            val detach: () -> Unit = {
                runCatching { window.removeOnFrameMetricsAvailableListener(listener) }
            }
            detach
        } catch (_: Throwable) {
            {}
        }
    }

    fun recordAudioEvent(event: String, isError: Boolean = false) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        val clean = event.trim().take(180)
        synchronized(lock) {
            if (isError) {
                exoPlayerErrorCount++
                lastAudioError = clean
                addEventLocked("AUDIO_ERR: $clean")
            } else {
                addEventLocked("AUDIO: $clean")
            }
        }
    }

    fun recordGeminiCall(
        model: String,
        keySlot: Int,
        httpCode: Int,
        twoVoiceState: String = "single",
    ) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        val shortModel = when {
            model.contains("flash-lite-tts", ignoreCase = true) -> "3.8-lite-tts"
            model.contains("flash-tts", ignoreCase = true) -> "3.8-flash-tts"
            model.contains("3.5-flash-lite", ignoreCase = true) -> "3.5-lite"
            model.contains("3.5-flash", ignoreCase = true) -> "3.5-flash"
            else -> model.take(20)
        }
        val safeState = twoVoiceState.trim().ifBlank { "single" }
        synchronized(lock) {
            geminiCallCount++
            when (httpCode) {
                in 200..299 -> geminiOkCount++
                429 -> gemini429Count++
                400 -> gemini400Count++
                else -> geminiOtherErrCount++
            }
            twoVoiceCounts[safeState] = (twoVoiceCounts[safeState] ?: 0) + 1
            addEventLocked("GEMINI: $shortModel key#$keySlot http=$httpCode 2v=$safeState")
        }
    }

    fun recordDownloadNotifEvent(event: String, failed: Boolean = false) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        val clean = event.trim().take(180)
        synchronized(lock) {
            if (failed) {
                downloadNotifFailedCount++
            } else {
                downloadNotifPostedCount++
            }
            lastDownloadNotifEvent = clean
            addEventLocked(if (failed) "DL_NOTIF_FAIL: $clean" else "DL_NOTIF: $clean")
        }
    }

    fun recordAnimationDiagnostic(
        type: String,
        format: String,
        trigger: String,
        coverMatched: Boolean,
        animMs: Long,
        framesDrawn: Int,
        droppedOver16ms: Int,
        maxFrameMs: Double,
        swipePeakProgress: Float? = null,
        outcome: String = "COMMITTED",
    ) {
        if (!BuildConfig.ENABLE_UI_LAB) return
        val entry = AnimationDiagnosticEntry(
            timestamp = stamp(),
            type = type.uppercase(Locale.US),
            format = format.uppercase(Locale.US).ifBlank { "UNKNOWN" },
            trigger = trigger.uppercase(Locale.US),
            coverMatched = coverMatched,
            animMs = animMs.coerceAtLeast(0L),
            framesDrawn = framesDrawn.coerceAtLeast(0),
            droppedOver16ms = droppedOver16ms.coerceAtLeast(0),
            maxFrameMs = maxFrameMs.coerceAtLeast(0.0),
            swipePeakProgress = swipePeakProgress?.coerceIn(0f, 1f),
            outcome = outcome.uppercase(Locale.US),
        )
        synchronized(lock) {
            if (animationEntries.size >= MAX_ANIM_ENTRIES) animationEntries.removeFirst()
            animationEntries.addLast(entry)
        }
    }

    fun resetSession(context: Context) {
        synchronized(lock) {
            events.clear()
            animationEntries.clear()
            totalFrames = 0L
            slowFrames = 0L
            jankFrames = 0L
            frozenFrames = 0L
            maxFrameMs = 0.0
            geminiCallCount = 0
            geminiOkCount = 0
            gemini429Count = 0
            gemini400Count = 0
            geminiOtherErrCount = 0
            twoVoiceCounts.clear()
            exoPlayerErrorCount = 0
            lastAudioError = "none"
            downloadNotifPostedCount = 0
            downloadNotifFailedCount = 0
            lastDownloadNotifEvent = "none"
            addEventLocked("SESSION_RESET (coldStart=${coldStartMs}ms preserved)")
        }
        Toast.makeText(context.applicationContext, "Speed log session cleared", Toast.LENGTH_SHORT).show()
    }

    fun buildReport(context: Context): String {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val buildKind = if (BuildConfig.DEBUG) "DEBUG" else "R8_RELTEST"
        val lab = UiLabPreferences.state.value

        return synchronized(lock) {
            val slowPct = if (totalFrames > 0L) (slowFrames * 100.0 / totalFrames) else 0.0
            val jankPct = if (totalFrames > 0L) (jankFrames * 100.0 / totalFrames) else 0.0
            val twoVoiceSummary = if (twoVoiceCounts.isEmpty()) {
                "none"
            } else {
                twoVoiceCounts.entries.joinToString(", ") { "${it.key}=${it.value}" }
            }
            buildString {
                appendLine("=== HANDYREADER STAGE-1.5 SPEED & COLOR LOG ===")
                appendLine("Build: $buildKind | Tag=${BuildConfig.PASS_LABEL} | Ver=${BuildConfig.VERSION_NAME} | Pkg=${BuildConfig.APPLICATION_ID}")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} | Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) | RAM=${availMb}MB/${totalMb}MB free")
                appendLine("UI Lab: unlocked=${lab.unlocked}, style=${lab.playerStyle.name}, height=${lab.playerHeight.name}, scroll=${lab.scrollPhysics.name}, coverSeed=${lab.coverSeedMode.name}, hud=${lab.debugTimingHud}, inAccent=${lab.forceIndianEnglishAccent}")
                appendLine("Cold Start: ${if (coldStartMs > 0L) "${coldStartMs}ms" else "not recorded"}")
                appendLine(
                    String.format(
                        Locale.US,
                        "Frames: total=%d | >16.7ms=%d (%.1f%%) | >33.4ms=%d (%.1f%%) | frozen>700ms=%d | max=%.1fms",
                        totalFrames, slowFrames, slowPct, jankFrames, jankPct, frozenFrames, maxFrameMs,
                    )
                )
                appendLine()
                appendLine("--- ANIMATION DIAGNOSTICS (last ${animationEntries.size}) ---")
                if (animationEntries.isEmpty()) {
                    appendLine("(No book open/close animations recorded yet)")
                } else {
                    animationEntries.forEach { a ->
                        val peakPart = if (a.swipePeakProgress != null) {
                            String.format(Locale.US, " | swipePeak=%.2f", a.swipePeakProgress)
                        } else {
                            ""
                        }
                        appendLine(
                            String.format(
                                Locale.US,
                                "[%s] %s | %s | %s | coverMatched=%s | %dms | frames=%d dropped>16ms=%d max=%.1fms%s | %s",
                                a.timestamp,
                                a.type,
                                a.format,
                                a.trigger,
                                a.coverMatched,
                                a.animMs,
                                a.framesDrawn,
                                a.droppedOver16ms,
                                a.maxFrameMs,
                                peakPart,
                                a.outcome,
                            )
                        )
                    }
                }
                appendLine()
                appendLine("--- AUDIO / QUOTA / DOWNLOAD DIAGNOSTICS ---")
                appendLine("Gemini calls: total=$geminiCallCount (ok=$geminiOkCount, 429=$gemini429Count, 400=$gemini400Count, other=$geminiOtherErrCount)")
                appendLine("2-Voice states: $twoVoiceSummary")
                appendLine("ExoPlayer errors: $exoPlayerErrorCount | last=$lastAudioError")
                appendLine("Download notif: posted=$downloadNotifPostedCount, failed=$downloadNotifFailedCount | last=$lastDownloadNotifEvent")
                appendLine()
                appendLine("--- LIVE COLOR PALETTE ---")
                appendLine(paletteMeta)
                if (paletteRoles.isNotBlank()) appendLine(paletteRoles)
                appendLine()
                appendLine("--- EVENT TIMELINE (${events.size} events) ---")
                if (events.isEmpty()) {
                    appendLine("(No events recorded yet)")
                } else {
                    events.forEach { appendLine(it) }
                }
            }
        }
    }

    fun copyAndShareReport(context: Context) {
        val report = buildReport(context)
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("HandyReader Speed & Color Log", report))
        Toast.makeText(context.applicationContext, "Speed & Color Log copied to clipboard", Toast.LENGTH_SHORT).show()
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "HandyReader Speed & Color Log (${BuildConfig.PASS_LABEL})")
                putExtra(Intent.EXTRA_TEXT, report)
            }
            val chooser = Intent.createChooser(sendIntent, "Share Speed & Color Log").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }
}
