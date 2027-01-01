package com.wxn.reader.data.source.local

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.view.FrameMetrics
import android.view.Window
import android.widget.Toast
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.wxn.reader.BookApplication
import com.wxn.reader.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object PerfColorTelemetry {
    private val lock = Any()
    private val ioPersistLock = Any()
    private const val MAX_EVENTS = 600
    private val events = ArrayDeque<String>(MAX_EVENTS)

    private const val HISTORY_DIR_NAME = "telemetry"
    private const val HISTORY_FILE_NAME = "speed_log_history.txt"
    private const val SHARE_CACHE_DIR = "shared_cards"
    private const val MAX_HISTORY_SESSIONS = 5
    private const val MAX_HISTORY_BYTES = 120 * 1024
    private const val SESSION_START_PREFIX = "<<<SESSION "
    private const val SESSION_END_MARKER = "<<<END_SESSION>>>"

    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var debouncedFlushJob: Job? = null
    private val lifecycleHookRegistered = AtomicBoolean(false)

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var currentSessionId: String = UUID.randomUUID().toString().take(8)

    @Volatile
    private var currentSessionStartedAt: String =
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

    private const val DEFAULT_DEADLINE_NS = 16_666_667L
    private const val DOUBLE_JANK_MS = 33.4
    private const val FROZEN_FRAME_MS = 700.0
    private const val TAB_SWITCH_WINDOW_MS = 260L
    private const val MAX_WORST_STALLS = 8
    // Fixed-bucket latency histogram (zero per-frame allocations):
    //   [0..99]   : 0.0..50.0ms   (0.5ms step)
    //   [100..149]: 50.0..100.0ms (1.0ms step)
    //   [150..179]: 100.0..250.0ms (5.0ms step)
    //   [180..209]: 250.0..1000.0ms (25.0ms step)
    //   [210]     : >=1000.0ms overflow
    private const val HISTOGRAM_BUCKETS = 211

    private val KNOWN_SURFACES = arrayOf(
        "Home_Idle",
        "Home_Scroll",
        "Library_Idle",
        "Library_Scroll",
        "Mine_Idle",
        "Mine_Scroll",
        "Tab_Switch",
        "Reader_Idle",
        "Reader_Scroll",
        "Pdf_Idle",
        "Pdf_Scroll",
        "Anim_Open",
        "Anim_Close",
    )

    private class SurfaceBucket {
        var frames: Long = 0L
        var jank: Long = 0L
        var doubleJank: Long = 0L
        var maxMs: Double = 0.0

        // Slow-frame (>deadline) phase sums for dominant-phase attribution
        var slowWaitSum: Double = 0.0
        var slowLayoutSum: Double = 0.0
        var slowDrawSum: Double = 0.0
        var slowSyncSum: Double = 0.0
        var slowGpuSum: Double = 0.0

        // All-frame phase sums fallback when jank == 0
        var allWaitSum: Double = 0.0
        var allLayoutSum: Double = 0.0
        var allDrawSum: Double = 0.0
        var allSyncSum: Double = 0.0
        var allGpuSum: Double = 0.0

        fun reset() {
            frames = 0L
            jank = 0L
            doubleJank = 0L
            maxMs = 0.0
            slowWaitSum = 0.0
            slowLayoutSum = 0.0
            slowDrawSum = 0.0
            slowSyncSum = 0.0
            slowGpuSum = 0.0
            allWaitSum = 0.0
            allLayoutSum = 0.0
            allDrawSum = 0.0
            allSyncSum = 0.0
            allGpuSum = 0.0
        }

        fun record(
            totalMs: Double,
            isJank: Boolean,
            isDoubleJank: Boolean,
            waitMs: Double,
            layoutMs: Double,
            drawMs: Double,
            syncMs: Double,
            gpuMs: Double,
        ) {
            frames++
            if (isJank) jank++
            if (isDoubleJank) doubleJank++
            if (totalMs > maxMs) maxMs = totalMs
            val safeGpu = if (gpuMs >= 0.0) gpuMs else 0.0
            allWaitSum += waitMs
            allLayoutSum += layoutMs
            allDrawSum += drawMs
            allSyncSum += syncMs
            allGpuSum += safeGpu
            if (isJank) {
                slowWaitSum += waitMs
                slowLayoutSum += layoutMs
                slowDrawSum += drawMs
                slowSyncSum += syncMs
                slowGpuSum += safeGpu
            }
        }

        fun dominantPhase(): String {
            if (frames == 0L) return "NONE"
            val w: Double
            val l: Double
            val d: Double
            val s: Double
            val g: Double
            if (jank > 0L) {
                w = slowWaitSum; l = slowLayoutSum; d = slowDrawSum; s = slowSyncSum; g = slowGpuSum
            } else {
                w = allWaitSum; l = allLayoutSum; d = allDrawSum; s = allSyncSum; g = allGpuSum
            }
            var bestName = "UNKNOWN_DELAY"
            var bestVal = w
            if (l > bestVal) { bestVal = l; bestName = "LAYOUT" }
            if (d > bestVal) { bestVal = d; bestName = "DRAW" }
            if (s > bestVal) { bestVal = s; bestName = "SYNC" }
            if (g > bestVal) { bestVal = g; bestName = "GPU" }
            return if (bestVal > 0.0) bestName else "NONE"
        }
    }

    private class WorstStall {
        var wallTimeMs: Long = 0L
        var surfaceId: Int = 0
        var totalMs: Double = 0.0
        var waitMs: Double = 0.0
        var inMs: Double = 0.0
        var animMs: Double = 0.0
        var layoutMs: Double = 0.0
        var drawMs: Double = 0.0
        var syncMs: Double = 0.0
        var cmdMs: Double = 0.0
        var gpuMs: Double = -1.0

        fun set(
            wallTimeMs: Long,
            surfaceId: Int,
            totalMs: Double,
            waitMs: Double,
            inMs: Double,
            animMs: Double,
            layoutMs: Double,
            drawMs: Double,
            syncMs: Double,
            cmdMs: Double,
            gpuMs: Double,
        ) {
            this.wallTimeMs = wallTimeMs
            this.surfaceId = surfaceId
            this.totalMs = totalMs
            this.waitMs = waitMs
            this.inMs = inMs
            this.animMs = animMs
            this.layoutMs = layoutMs
            this.drawMs = drawMs
            this.syncMs = syncMs
            this.cmdMs = cmdMs
            this.gpuMs = gpuMs
        }
    }

    private const val TAB_SWITCH_SURFACE_ID = 6

    private var coldStartMs: Long = 0L

    // Active surface tag (read on FrameMetrics callback thread with zero allocations)
    @Volatile
    var activeSurface: String = "Home_Idle"
        private set

    @Volatile
    private var activeSurfaceId: Int = 0

    @Volatile
    var lastHomeSurface: String = "Home_Idle"
        private set

    @Volatile
    var isReaderLoadingOverlayActive: Boolean = false
        private set

    private var tabSwitchUntilMs: Long = 0L
    private var pendingTabIdleSurface: String = "Home_Idle"
    private var pendingTabIdleSurfaceId: Int = 0

    // Frame smoothness (API 24+ hardware FrameMetrics, steady-state non-first-draw frames)
    private var firstDrawFrames: Long = 0L
    private var totalFrames: Long = 0L
    private var slowFrames: Long = 0L
    private var jankFrames: Long = 0L
    private var frozenFrames: Long = 0L
    private var maxFrameMs: Double = 0.0
    private var lastDeadlineMs: Double = DEFAULT_DEADLINE_NS / 1_000_000.0
    private val frameHistogram = IntArray(HISTOGRAM_BUCKETS)

    // Slow-frame (>deadline) pipeline phase sums
    private var slowWaitSum: Double = 0.0
    private var slowInSum: Double = 0.0
    private var slowAnimSum: Double = 0.0
    private var slowLayoutSum: Double = 0.0
    private var slowDrawSum: Double = 0.0
    private var slowSyncSum: Double = 0.0
    private var slowCmdSum: Double = 0.0
    private var slowSwapSum: Double = 0.0
    private var slowGpuSum: Double = 0.0
    private var slowGpuCount: Long = 0L

    // Per-screen & state jank buckets (pre-allocated array for zero-alloc FrameMetrics hot path)
    private val surfaceBucketsArray = Array(KNOWN_SURFACES.size) { SurfaceBucket() }
    private val surfaceNameToId = HashMap<String, Int>(KNOWN_SURFACES.size * 2).apply {
        for (i in KNOWN_SURFACES.indices) {
            put(KNOWN_SURFACES[i], i)
        }
    }

    // Top 8 worst stalls ledger (pre-allocated mutable slots, sorted descending by totalMs)
    private val worstStalls = Array(MAX_WORST_STALLS) { WorstStall() }
    private var worstStallsCount: Int = 0

    // ART GC baseline counters (snapshotted at init & resetSession)
    private var baseGcCount: Long = 0L
    private var baseGcTimeMs: Long = 0L
    private var baseBlockingGcCount: Long = 0L
    private var baseBlockingGcTimeMs: Long = 0L
    private var baseBytesAllocated: Long = 0L
    private var baseBytesFreed: Long = 0L

    init {
        snapshotGcBaselineLocked()
    }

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
    @Volatile
    private var paintStateBookId: Long = -1L
    private val _activeBookFirstPainted = MutableStateFlow(false)
    val activeBookFirstPainted: StateFlow<Boolean> = _activeBookFirstPainted.asStateFlow()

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

    private fun formatStamp(wallTimeMs: Long): String =
        SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(wallTimeMs))

    private fun readRuntimeStatLong(key: String): Long =
        runCatching { Debug.getRuntimeStat(key)?.toLongOrNull() ?: 0L }.getOrDefault(0L)

    private fun snapshotGcBaselineLocked() {
        baseGcCount = readRuntimeStatLong("art.gc.gc-count")
        baseGcTimeMs = readRuntimeStatLong("art.gc.gc-time")
        baseBlockingGcCount = readRuntimeStatLong("art.gc.blocking-gc-count")
        baseBlockingGcTimeMs = readRuntimeStatLong("art.gc.blocking-gc-time")
        baseBytesAllocated = readRuntimeStatLong("art.gc.bytes-allocated")
        baseBytesFreed = readRuntimeStatLong("art.gc.bytes-freed")
    }

    private fun frameMsToBucket(ms: Double): Int = when {
        ms < 50.0 -> (ms * 2.0).toInt().coerceIn(0, 99)
        ms < 100.0 -> 100 + (ms - 50.0).toInt().coerceIn(0, 49)
        ms < 250.0 -> 150 + ((ms - 100.0) / 5.0).toInt().coerceIn(0, 29)
        ms < 1000.0 -> 180 + ((ms - 250.0) / 25.0).toInt().coerceIn(0, 29)
        else -> 210
    }

    private fun bucketUpperMs(idx: Int): Double = when {
        idx < 100 -> (idx + 1) * 0.5
        idx < 150 -> 50.0 + (idx - 99) * 1.0
        idx < 180 -> 100.0 + (idx - 149) * 5.0
        idx < 210 -> 250.0 + (idx - 179) * 25.0
        else -> maxFrameMs
    }

    private fun percentileLocked(p: Double): Double {
        if (totalFrames <= 0L) return 0.0
        val target = kotlin.math.ceil(totalFrames * p).toLong().coerceAtLeast(1L)
        var cumulative = 0L
        for (i in 0 until HISTOGRAM_BUCKETS) {
            cumulative += frameHistogram[i]
            if (cumulative >= target) {
                return bucketUpperMs(i).coerceAtMost(maxFrameMs)
            }
        }
        return maxFrameMs
    }

    private fun recordWorstStallLocked(
        surfaceId: Int,
        totalMs: Double,
        waitMs: Double,
        inMs: Double,
        animMs: Double,
        layoutMs: Double,
        drawMs: Double,
        syncMs: Double,
        cmdMs: Double,
        gpuMs: Double,
    ) {
        if (worstStallsCount == MAX_WORST_STALLS && totalMs <= worstStalls[MAX_WORST_STALLS - 1].totalMs) {
            return
        }
        var insertPos = 0
        while (insertPos < worstStallsCount && worstStalls[insertPos].totalMs >= totalMs) {
            insertPos++
        }
        if (insertPos >= MAX_WORST_STALLS) return
        val recycled: WorstStall
        if (worstStallsCount < MAX_WORST_STALLS) {
            recycled = worstStalls[worstStallsCount]
            for (i in worstStallsCount downTo insertPos + 1) {
                worstStalls[i] = worstStalls[i - 1]
            }
            worstStallsCount++
        } else {
            recycled = worstStalls[MAX_WORST_STALLS - 1]
            for (i in MAX_WORST_STALLS - 1 downTo insertPos + 1) {
                worstStalls[i] = worstStalls[i - 1]
            }
        }
        recycled.set(
            wallTimeMs = System.currentTimeMillis(),
            surfaceId = surfaceId,
            totalMs = totalMs,
            waitMs = waitMs,
            inMs = inMs,
            animMs = animMs,
            layoutMs = layoutMs,
            drawMs = drawMs,
            syncMs = syncMs,
            cmdMs = cmdMs,
            gpuMs = gpuMs,
        )
        worstStalls[insertPos] = recycled
    }

    private fun tabIdleSurface(idx: Int): String = when (idx) {
        0 -> "Home_Idle"
        1 -> "Library_Idle"
        2 -> "Mine_Idle"
        else -> "Home_Idle"
    }

    private fun tabIdleSurfaceId(idx: Int): Int = when (idx) {
        0 -> 0
        1 -> 2
        2 -> 4
        else -> 0
    }

    fun setReaderLoadingOverlayActive(active: Boolean) {
        isReaderLoadingOverlayActive = active
    }

    fun setActiveSurface(name: String) {
        if (!BuildConfig.ENABLE_UI_LAB || name.isBlank()) return
        when {
            name.startsWith("Home_") -> lastHomeSurface = "Home_Idle"
            name.startsWith("Library_") -> lastHomeSurface = "Library_Idle"
            name.startsWith("Mine_") -> lastHomeSurface = "Mine_Idle"
        }
        if (name != "Tab_Switch" && tabSwitchUntilMs != 0L) {
            synchronized(lock) {
                tabSwitchUntilMs = 0L
            }
        }
        activeSurface = name
        activeSurfaceId = surfaceNameToId[name] ?: 0
    }

    private fun resolveActiveSurfaceIdLocked(nowElapsedMs: Long): Int {
        val until = tabSwitchUntilMs
        if (until > 0L) {
            if (nowElapsedMs <= until) {
                return TAB_SWITCH_SURFACE_ID
            }
            tabSwitchUntilMs = 0L
            if (activeSurfaceId == TAB_SWITCH_SURFACE_ID) {
                activeSurface = pendingTabIdleSurface
                activeSurfaceId = pendingTabIdleSurfaceId
            }
        }
        return activeSurfaceId
    }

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
        scheduleDebouncedFlush(600L)
    }

    fun recordTabTap(fromTab: Int, toTab: Int) {
        if (!BuildConfig.ENABLE_UI_LAB || fromTab == toTab) return
        val now = SystemClock.elapsedRealtime()
        val destIdle = tabIdleSurface(toTab)
        val destIdleId = tabIdleSurfaceId(toTab)
        synchronized(lock) {
            pendingTabFrom = fromTab
            pendingTabTo = toTab
            pendingTabTapMs = now
            pendingTabIdleSurface = destIdle
            pendingTabIdleSurfaceId = destIdleId
            tabSwitchUntilMs = now + TAB_SWITCH_WINDOW_MS
        }
        lastHomeSurface = destIdle
        activeSurface = "Tab_Switch"
        activeSurfaceId = TAB_SWITCH_SURFACE_ID
    }

    fun recordTabSettled(tabIndex: Int, frameMs: Long) {
        if (!BuildConfig.ENABLE_UI_LAB || tabIndex < 0) return
        val now = SystemClock.elapsedRealtime()
        var recorded = false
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
            recorded = true
        }
        if (recorded) scheduleDebouncedFlush()
    }

    fun beginBookOpen(bookId: Long, title: String, fileType: String, source: String) {
        paintStateBookId = bookId
        _activeBookFirstPainted.value = false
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
        if (paintStateBookId != bookId) {
            paintStateBookId = bookId
            _activeBookFirstPainted.value = false
        }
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
        if (bookId <= 0L) return 0L
        if (isReaderLoadingOverlayActive) return 0L
        if (paintStateBookId <= 0L || paintStateBookId == bookId) {
            paintStateBookId = bookId
            _activeBookFirstPainted.value = true
        }
        if (!BuildConfig.ENABLE_UI_LAB) return 0L
        val now = SystemClock.elapsedRealtime()
        val totalVisibleMs: Long = synchronized(lock) {
            if (!activeOpenFinished && activeBookId > 0L && activeBookId != bookId) {
                return 0L
            }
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
        scheduleDebouncedFlush(1000L)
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
        paintStateBookId = -1L
        _activeBookFirstPainted.value = false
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
        scheduleDebouncedFlush(400L)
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
        if (activity == null) return {}
        captureContext(activity)
        registerLifecycleFlushIfNeeded(activity.application)
        if (!BuildConfig.ENABLE_UI_LAB) return {}
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return {}
        val window = activity.window ?: return {}
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            val isFirstDraw = metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L
            if (isFirstDraw) {
                synchronized(lock) {
                    firstDrawFrames++
                }
                return@OnFrameMetricsAvailableListener
            }
            val totalNs = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            if (totalNs <= 0L) return@OnFrameMetricsAvailableListener

            val deadlineNs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val raw = metrics.getMetric(FrameMetrics.DEADLINE)
                if (raw > 0L) raw else DEFAULT_DEADLINE_NS
            } else {
                DEFAULT_DEADLINE_NS
            }

            val totalMs = totalNs / 1_000_000.0
            val deadlineMs = deadlineNs / 1_000_000.0
            val waitMs = metrics.getMetric(FrameMetrics.UNKNOWN_DELAY_DURATION).coerceAtLeast(0L) / 1_000_000.0
            val inMs = metrics.getMetric(FrameMetrics.INPUT_HANDLING_DURATION).coerceAtLeast(0L) / 1_000_000.0
            val animMs = metrics.getMetric(FrameMetrics.ANIMATION_DURATION).coerceAtLeast(0L) / 1_000_000.0
            val layoutMs = metrics.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION).coerceAtLeast(0L) / 1_000_000.0
            val drawMs = metrics.getMetric(FrameMetrics.DRAW_DURATION).coerceAtLeast(0L) / 1_000_000.0
            val syncMs = metrics.getMetric(FrameMetrics.SYNC_DURATION).coerceAtLeast(0L) / 1_000_000.0
            val cmdMs = metrics.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION).coerceAtLeast(0L) / 1_000_000.0
            val swapMs = metrics.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION).coerceAtLeast(0L) / 1_000_000.0
            val gpuMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val g = metrics.getMetric(FrameMetrics.GPU_DURATION)
                if (g >= 0L) g / 1_000_000.0 else -1.0
            } else {
                -1.0
            }

            val isJank = totalNs > deadlineNs
            val isDoubleJank = totalMs > DOUBLE_JANK_MS
            val isFrozen = totalMs > FROZEN_FRAME_MS
            val nowElapsed = SystemClock.elapsedRealtime()
            val bucketIdx = frameMsToBucket(totalMs)

            synchronized(lock) {
                totalFrames++
                lastDeadlineMs = deadlineMs
                frameHistogram[bucketIdx]++
                if (isJank) {
                    slowFrames++
                    slowWaitSum += waitMs
                    slowInSum += inMs
                    slowAnimSum += animMs
                    slowLayoutSum += layoutMs
                    slowDrawSum += drawMs
                    slowSyncSum += syncMs
                    slowCmdSum += cmdMs
                    slowSwapSum += swapMs
                    if (gpuMs >= 0.0) {
                        slowGpuSum += gpuMs
                        slowGpuCount++
                    }
                }
                if (isDoubleJank) jankFrames++
                if (isFrozen) frozenFrames++
                if (totalMs > maxFrameMs) maxFrameMs = totalMs

                val surfaceId = resolveActiveSurfaceIdLocked(nowElapsed)
                val bucket = surfaceBucketsArray[surfaceId]
                bucket.record(
                    totalMs = totalMs,
                    isJank = isJank,
                    isDoubleJank = isDoubleJank,
                    waitMs = waitMs,
                    layoutMs = layoutMs,
                    drawMs = drawMs,
                    syncMs = syncMs,
                    gpuMs = gpuMs,
                )

                recordWorstStallLocked(
                    surfaceId = surfaceId,
                    totalMs = totalMs,
                    waitMs = waitMs,
                    inMs = inMs,
                    animMs = animMs,
                    layoutMs = layoutMs,
                    drawMs = drawMs,
                    syncMs = syncMs,
                    cmdMs = cmdMs,
                    gpuMs = gpuMs,
                )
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
        scheduleDebouncedFlush()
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
        scheduleDebouncedFlush()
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
        scheduleDebouncedFlush()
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
        scheduleDebouncedFlush()
    }

    fun resetSession(context: Context) {
        captureContext(context)
        val prevId = currentSessionId
        val prevStarted = currentSessionStartedAt
        val prevReport = buildReport(context)
        persistScope.launch {
            flushHistoryWithReportSync(context.applicationContext, prevId, prevStarted, prevReport)
        }
        synchronized(lock) {
            currentSessionId = UUID.randomUUID().toString().take(8)
            currentSessionStartedAt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            events.clear()
            animationEntries.clear()
            firstDrawFrames = 0L
            totalFrames = 0L
            slowFrames = 0L
            jankFrames = 0L
            frozenFrames = 0L
            maxFrameMs = 0.0
            lastDeadlineMs = DEFAULT_DEADLINE_NS / 1_000_000.0
            frameHistogram.fill(0)
            slowWaitSum = 0.0
            slowInSum = 0.0
            slowAnimSum = 0.0
            slowLayoutSum = 0.0
            slowDrawSum = 0.0
            slowSyncSum = 0.0
            slowCmdSum = 0.0
            slowSwapSum = 0.0
            slowGpuSum = 0.0
            slowGpuCount = 0L
            for (i in surfaceBucketsArray.indices) {
                surfaceBucketsArray[i].reset()
            }
            worstStallsCount = 0
            tabSwitchUntilMs = 0L
            isReaderLoadingOverlayActive = false
            snapshotGcBaselineLocked()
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
        captureContext(context)
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val availMb = memInfo.availMem / (1024L * 1024L)
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val buildKind = if (BuildConfig.DEBUG) "DEBUG" else "R8_RELTEST"
        val lab = UiLabPreferences.state.value

        val rt = Runtime.getRuntime()
        val javaUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024.0 * 1024.0)
        val javaMaxMb = rt.maxMemory() / (1024.0 * 1024.0)
        val nativeUsedMb = runCatching { Debug.getNativeHeapAllocatedSize() / (1024.0 * 1024.0) }.getOrDefault(0.0)
        val curGcCount = readRuntimeStatLong("art.gc.gc-count")
        val curGcTimeMs = readRuntimeStatLong("art.gc.gc-time")
        val curBlockingGcCount = readRuntimeStatLong("art.gc.blocking-gc-count")
        val curBlockingGcTimeMs = readRuntimeStatLong("art.gc.blocking-gc-time")
        val curBytesAllocated = readRuntimeStatLong("art.gc.bytes-allocated")
        val curBytesFreed = readRuntimeStatLong("art.gc.bytes-freed")

        return synchronized(lock) {
            val slowPct = if (totalFrames > 0L) (slowFrames * 100.0 / totalFrames) else 0.0
            val jankPct = if (totalFrames > 0L) (jankFrames * 100.0 / totalFrames) else 0.0
            val twoVoiceSummary = if (twoVoiceCounts.isEmpty()) {
                "none"
            } else {
                twoVoiceCounts.entries.joinToString(", ") { "${it.key}=${it.value}" }
            }
            val p50 = percentileLocked(0.50)
            val p90 = percentileLocked(0.90)
            val p95 = percentileLocked(0.95)
            val p99 = percentileLocked(0.99)
            val dGcCount = (curGcCount - baseGcCount).coerceAtLeast(0L)
            val dGcTimeMs = (curGcTimeMs - baseGcTimeMs).coerceAtLeast(0L)
            val dBlockingGcCount = (curBlockingGcCount - baseBlockingGcCount).coerceAtLeast(0L)
            val dBlockingGcTimeMs = (curBlockingGcTimeMs - baseBlockingGcTimeMs).coerceAtLeast(0L)
            val dAllocMb = (curBytesAllocated - baseBytesAllocated).coerceAtLeast(0L) / (1024.0 * 1024.0)
            val dFreedMb = (curBytesFreed - baseBytesFreed).coerceAtLeast(0L) / (1024.0 * 1024.0)

            buildString {
                appendLine("=== HANDYREADER STAGE-1.5 SPEED & COLOR LOG ===")
                appendLine("Session: id=$currentSessionId | started=$currentSessionStartedAt")
                appendLine("Build: $buildKind | Tag=${BuildConfig.PASS_LABEL} | Ver=${BuildConfig.VERSION_NAME} | Pkg=${BuildConfig.APPLICATION_ID}")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} | Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) | RAM=${availMb}MB/${totalMb}MB free")
                appendLine("UI Lab: unlocked=${lab.unlocked}, style=${lab.playerStyle.name}, height=${lab.playerHeight.name}, scroll=${lab.scrollPhysics.name}, coverSeed=${lab.coverSeedMode.name}, hud=${lab.debugTimingHud}, inAccent=${lab.forceIndianEnglishAccent}")
                appendLine("Cold Start: ${if (coldStartMs > 0L) "${coldStartMs}ms" else "not recorded"}")
                appendLine(
                    String.format(
                        Locale.US,
                        "Frames: total=%d (firstDraw=%d excl) | deadline=%.1fms | jank>deadline=%d (%.1f%%) | >33.4ms=%d (%.1f%%) | frozen>700ms=%d | max=%.1fms",
                        totalFrames, firstDrawFrames, lastDeadlineMs, slowFrames, slowPct, jankFrames, jankPct, frozenFrames, maxFrameMs,
                    )
                )
                appendLine()
                appendLine("--- FRAME PERCENTILES & PHASE AVERAGES (SLOW FRAMES) ---")
                appendLine(
                    String.format(
                        Locale.US,
                        "Percentiles: p50=%.1fms | p90=%.1fms | p95=%.1fms | p99=%.1fms | max=%.1fms",
                        p50, p90, p95, p99, maxFrameMs,
                    )
                )
                if (slowFrames > 0L) {
                    val n = slowFrames.toDouble()
                    val gpuAvgStr = if (slowGpuCount > 0L) {
                        String.format(Locale.US, "%.1fms", slowGpuSum / slowGpuCount)
                    } else {
                        "n/a"
                    }
                    appendLine(
                        String.format(
                            Locale.US,
                            "Slow avg (n=%d): wait=%.1fms | in=%.1fms | anim=%.1fms | layout=%.1fms | draw=%.1fms | sync=%.1fms | cmd=%.1fms | swap=%.1fms | gpu=%s",
                            slowFrames,
                            slowWaitSum / n,
                            slowInSum / n,
                            slowAnimSum / n,
                            slowLayoutSum / n,
                            slowDrawSum / n,
                            slowSyncSum / n,
                            slowCmdSum / n,
                            slowSwapSum / n,
                            gpuAvgStr,
                        )
                    )
                } else {
                    appendLine("Slow avg: (no frames exceeded deadline)")
                }
                appendLine()
                appendLine("--- PER-SCREEN JANK BUCKETS ---")
                var anyBucket = false
                for (i in KNOWN_SURFACES.indices) {
                    val b = surfaceBucketsArray[i]
                    if (b.frames == 0L) continue
                    anyBucket = true
                    val name = KNOWN_SURFACES[i]
                    val bJankPct = b.jank * 100.0 / b.frames
                    appendLine(
                        String.format(
                            Locale.US,
                            "%-15s frames=%d | jank=%d (%.1f%%) | >33.4=%d | max=%.1fms | dom=%s",
                            name, b.frames, b.jank, bJankPct, b.doubleJank, b.maxMs, b.dominantPhase(),
                        )
                    )
                }
                if (!anyBucket) appendLine("(No steady-state frames recorded yet)")
                appendLine()
                appendLine("--- TOP 8 WORST STALLS ---")
                if (worstStallsCount == 0) {
                    appendLine("(No steady-state frames recorded yet)")
                } else {
                    for (i in 0 until worstStallsCount) {
                        val s = worstStalls[i]
                        val surfaceName = KNOWN_SURFACES.getOrElse(s.surfaceId) { "Home_Idle" }
                        val gpuStr = if (s.gpuMs >= 0.0) {
                            String.format(Locale.US, "%.1f", s.gpuMs)
                        } else {
                            "n/a"
                        }
                        appendLine(
                            String.format(
                                Locale.US,
                                "#%d [%s] %-14s total=%.1fms (wait=%.1f in=%.1f anim=%.1f layout=%.1f draw=%.1f sync=%.1f cmd=%.1f gpu=%s)",
                                i + 1,
                                formatStamp(s.wallTimeMs),
                                surfaceName,
                                s.totalMs,
                                s.waitMs,
                                s.inMs,
                                s.animMs,
                                s.layoutMs,
                                s.drawMs,
                                s.syncMs,
                                s.cmdMs,
                                gpuStr,
                            )
                        )
                    }
                }
                appendLine()
                appendLine("--- MEMORY & ART GC SNAPSHOT ---")
                appendLine(
                    String.format(
                        Locale.US,
                        "Heap: Java=%.1fMB/%.1fMB | Native=%.1fMB",
                        javaUsedMb, javaMaxMb, nativeUsedMb,
                    )
                )
                appendLine(
                    String.format(
                        Locale.US,
                        "ART GC delta: gcCount=%d (%dms) | blockingGc=%d (%dms) | alloc=%.1fMB | freed=%.1fMB",
                        dGcCount, dGcTimeMs, dBlockingGcCount, dBlockingGcTimeMs, dAllocMb, dFreedMb,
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

    private fun buildExportSpeedLogContent(appCtx: Context): Pair<String, String> {
        val curId = currentSessionId
        val curStarted = currentSessionStartedAt
        val currentReport = buildReport(appCtx).trimEnd()

        val previousBlocks: List<HistorySessionBlock> = synchronized(ioPersistLock) {
            flushHistoryWithReportSync(appCtx, curId, curStarted, currentReport)
            readHistoryBlocksLocked(appCtx)
                .filter { it.sessionId != curId }
                .asReversed()
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "HandyReader_SpeedLog_${timestamp}.txt"
        val fullText = buildString {
            appendLine("========================================================================")
            appendLine("CURRENT SESSION (id=$curId | started=$curStarted)")
            appendLine("========================================================================")
            appendLine(currentReport)
            appendLine()
            appendLine("========================================================================")
            appendLine("PREVIOUS SESSIONS HISTORY (${previousBlocks.size} prior session(s), capped at last $MAX_HISTORY_SESSIONS)")
            appendLine("========================================================================")
            if (previousBlocks.isEmpty()) {
                appendLine("(No previous sessions recorded yet)")
            } else {
                previousBlocks.forEachIndexed { idx, block ->
                    appendLine()
                    appendLine("--- PREVIOUS SESSION #${idx + 1} (id=${block.sessionId} | started=${block.startedAt}) ---")
                    appendLine(block.body.trimEnd())
                }
            }
        }
        return fileName to fullText
    }

    /**
     * Builds a timestamped .txt report inside FileProvider's exposed cache/shared_cards/ directory,
     * with Current Session at the top followed by rolling Previous Sessions History.
     * Safe to invoke from Dispatchers.IO.
     */
    fun exportSpeedLogFile(context: Context): File {
        val appCtx = context.applicationContext
        captureContext(appCtx)
        val (fileName, fullText) = buildExportSpeedLogContent(appCtx)

        val shareDir = File(appCtx.cacheDir, SHARE_CACHE_DIR).apply { mkdirs() }
        val cutoffMs = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
        shareDir.listFiles { file ->
            file.isFile &&
                file.name.startsWith("HandyReader_SpeedLog_") &&
                file.name.endsWith(".txt") &&
                file.lastModified() < cutoffMs
        }?.forEach { stale -> runCatching { stale.delete() } }

        val outFile = File(shareDir, fileName)
        outFile.writeText(fullText, Charsets.UTF_8)
        return outFile
    }

    /**
     * Saves a timestamped Speed & Color Log `.txt` directly into the public Downloads directory
     * (using [MediaStore.Downloads] on Android 10+ with zero extra permissions, or a safe fallback
     * on older APIs). Safe to invoke from Dispatchers.IO.
     *
     * @return the saved filename (`HandyReader_SpeedLog_yyyyMMdd_HHmmss.txt`) or null on failure.
     */
    fun saveSpeedLogToDownloads(context: Context): String? {
        val appCtx = context.applicationContext
        captureContext(appCtx)
        val (fileName, fullText) = buildExportSpeedLogContent(appCtx)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = appCtx.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = runCatching {
                resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            }.getOrNull() ?: return null

            val wrote = runCatching {
                resolver.openOutputStream(uri)?.use { stream ->
                    stream.write(fullText.toByteArray(Charsets.UTF_8))
                    stream.flush()
                } ?: error("Null output stream for $uri")
                val doneValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
            }.isSuccess

            if (!wrote) {
                runCatching { resolver.delete(uri, null, null) }
                null
            } else {
                fileName
            }
        } else {
            runCatching {
                @Suppress("DEPRECATION")
                val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val targetDir = when {
                    publicDownloads != null && (publicDownloads.exists() || publicDownloads.mkdirs()) && publicDownloads.canWrite() -> {
                        publicDownloads
                    }
                    else -> appCtx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.apply { mkdirs() }
                } ?: return@runCatching null
                val outFile = File(targetDir, fileName)
                outFile.writeText(fullText, Charsets.UTF_8)
                outFile.name
            }.getOrNull()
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

    private data class HistorySessionBlock(
        val sessionId: String,
        val startedAt: String,
        val body: String,
    )

    private fun captureContext(context: Context?) {
        if (appContext == null && context != null) {
            appContext = context.applicationContext
        }
    }

    private fun resolveContext(): Context? {
        appContext?.let { return it }
        val fallback = runCatching { BookApplication.app.applicationContext }.getOrNull()
        if (fallback != null) {
            appContext = fallback
        }
        return fallback
    }

    private fun registerLifecycleFlushIfNeeded(application: Application?) {
        if (application == null || !lifecycleHookRegistered.compareAndSet(false, true)) return
        application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) {
                captureContext(activity)
                scheduleDebouncedFlush(300L)
            }
            override fun onActivityStopped(activity: Activity) {
                captureContext(activity)
                flushHistoryNowAsync()
            }
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    private fun scheduleDebouncedFlush(delayMs: Long = 1500L) {
        val ctx = resolveContext() ?: return
        debouncedFlushJob?.cancel()
        debouncedFlushJob = persistScope.launch {
            delay(delayMs)
            flushHistoryToDiskSync(ctx)
        }
    }

    private fun flushHistoryNowAsync() {
        val ctx = resolveContext() ?: return
        debouncedFlushJob?.cancel()
        persistScope.launch {
            flushHistoryToDiskSync(ctx)
        }
    }

    private fun flushHistoryToDiskSync(context: Context) {
        val curId = currentSessionId
        val curStarted = currentSessionStartedAt
        val report = runCatching { buildReport(context) }.getOrNull() ?: return
        synchronized(ioPersistLock) {
            flushHistoryWithReportSync(context, curId, curStarted, report)
        }
    }

    private fun historyFile(context: Context): File {
        val dir = File(context.filesDir, HISTORY_DIR_NAME).apply { mkdirs() }
        return File(dir, HISTORY_FILE_NAME)
    }

    private fun flushHistoryWithReportSync(
        context: Context,
        sessionId: String,
        startedAt: String,
        reportText: String,
    ) {
        runCatching {
            val blocks = readHistoryBlocksLocked(context)
                .filter { it.sessionId != sessionId }
                .toMutableList()
            blocks.add(
                HistorySessionBlock(
                    sessionId = sessionId,
                    startedAt = startedAt,
                    body = reportText.trimEnd(),
                )
            )
            while (blocks.size > MAX_HISTORY_SESSIONS) {
                blocks.removeAt(0)
            }

            fun serializeBlocks(list: List<HistorySessionBlock>): String = buildString {
                list.forEachIndexed { idx, block ->
                    if (idx > 0) appendLine()
                    appendLine("${SESSION_START_PREFIX}id=${block.sessionId} started=${block.startedAt}>>>")
                    appendLine(block.body.trimEnd())
                    appendLine(SESSION_END_MARKER)
                }
            }

            var serialized = serializeBlocks(blocks)
            while (blocks.size > 1 && serialized.toByteArray(Charsets.UTF_8).size > MAX_HISTORY_BYTES) {
                blocks.removeAt(0)
                serialized = serializeBlocks(blocks)
            }
            if (serialized.toByteArray(Charsets.UTF_8).size > MAX_HISTORY_BYTES && blocks.isNotEmpty()) {
                val single = blocks.last()
                val header = "${SESSION_START_PREFIX}id=${single.sessionId} started=${single.startedAt}>>>\n"
                val footer = "\n$SESSION_END_MARKER\n"
                val maxBodyBytes = (MAX_HISTORY_BYTES - header.length - footer.length).coerceAtLeast(2048)
                val bodyBytes = single.body.toByteArray(Charsets.UTF_8)
                val trimmedBody = if (bodyBytes.size > maxBodyBytes) {
                    String(bodyBytes, 0, maxBodyBytes, Charsets.UTF_8)
                } else {
                    single.body
                }
                serialized = header + trimmedBody.trimEnd() + footer
            }

            val target = historyFile(context)
            val tmp = File(target.parentFile, "$HISTORY_FILE_NAME.tmp")
            tmp.writeText(serialized, Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(serialized, Charsets.UTF_8)
                runCatching { tmp.delete() }
            }
        }
    }

    private fun readHistoryBlocksLocked(context: Context): List<HistorySessionBlock> {
        val file = historyFile(context)
        if (!file.exists() || !file.isFile) return emptyList()
        val lines = runCatching { file.readLines(Charsets.UTF_8) }.getOrNull().orEmpty()
        if (lines.isEmpty()) return emptyList()
        val result = mutableListOf<HistorySessionBlock>()
        var activeId: String? = null
        var activeStarted = "unknown"
        val bodyBuilder = StringBuilder()

        for (line in lines) {
            when {
                line.startsWith(SESSION_START_PREFIX) && line.endsWith(">>>") -> {
                    activeId = null
                    bodyBuilder.clear()
                    val meta = line.removePrefix(SESSION_START_PREFIX).removeSuffix(">>>").trim()
                    val idStart = meta.indexOf("id=")
                    val startedIdx = meta.indexOf("started=")
                    if (idStart >= 0) {
                        val idValEnd = if (startedIdx > idStart) startedIdx else meta.length
                        activeId = meta.substring(idStart + 3, idValEnd).trim().takeIf { it.isNotEmpty() }
                    }
                    activeStarted = if (startedIdx >= 0) {
                        meta.substring(startedIdx + 8).trim().ifBlank { "unknown" }
                    } else {
                        "unknown"
                    }
                }
                line == SESSION_END_MARKER -> {
                    val id = activeId
                    if (!id.isNullOrBlank()) {
                        result.add(
                            HistorySessionBlock(
                                sessionId = id,
                                startedAt = activeStarted,
                                body = bodyBuilder.toString().trimEnd(),
                            )
                        )
                    }
                    activeId = null
                    bodyBuilder.clear()
                }
                activeId != null -> {
                    if (bodyBuilder.isNotEmpty()) bodyBuilder.append('\n')
                    bodyBuilder.append(line)
                }
            }
        }
        return result
    }
}
