package com.wxn.reader.util.tts

import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Looper
import com.wxn.base.util.Logger
import java.util.Collections
import java.util.IdentityHashMap
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.Future
import kotlin.math.PI
import kotlin.math.cos

/**
 * Shared universal soft-shutdown gate for AudioTrack and MediaPlayer.
 *
 * Always performs a smooth 25 ms cosine fade-out to 0.0f before pause -> flush/reset
 * (and optional release). Never runs Thread.sleep on the Android Main Looper: calls
 * originating on the Main thread are dispatched FIFO onto a dedicated daemon executor.
 */
object AudioSoftShutdown {

    const val FADE_OUT_MS = 25L
    private const val FADE_STEPS = 10
    private const val STEP_SLEEP_MS = 2L
    private const val STEP_SLEEP_NANOS = 500_000 // 2.5 ms x 10 = 25 ms

    private val shutdownExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "AudioSoftShutdown").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY + 1
        }
    }

    private val fadingTracksLock = Any()
    private val releasingTracks: MutableSet<AudioTrack> =
        Collections.newSetFromMap(IdentityHashMap())

    private val fadingPlayersLock = Any()
    private val activePlayersInShutdown: MutableSet<MediaPlayer> =
        Collections.newSetFromMap(IdentityHashMap())

    private fun isMainThread(): Boolean {
        return try {
            Looper.getMainLooper() != null && Looper.myLooper() == Looper.getMainLooper()
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Smoothly fades [track] down to 0.0f over 25 ms, pauses and flushes it, and optionally
     * stops and releases it. Never blocks the Main Looper.
     */
    fun shutdownTrack(
        track: AudioTrack?,
        release: Boolean,
        onComplete: ((AudioTrack) -> Unit)? = null,
    ): Future<*>? {
        if (track == null) return null
        if (release) {
            synchronized(fadingTracksLock) {
                if (!releasingTracks.add(track)) {
                    return CompletableFuture.completedFuture(Unit)
                }
            }
        }
        val task = Runnable {
            try {
                performTrackSoftShutdown(track, release)
                onComplete?.invoke(track)
            } finally {
                if (release) {
                    synchronized(fadingTracksLock) {
                        releasingTracks.remove(track)
                    }
                }
            }
        }
        return if (isMainThread()) {
            shutdownExecutor.submit(task)
        } else {
            task.run()
            CompletableFuture.completedFuture(Unit)
        }
    }

    /**
     * Smoothly fades [player] down to 0.0f over 25 ms and pauses it (without releasing),
     * suitable for transient focus loss (e.g., incoming calls). Never blocks the Main Looper.
     */
    fun pauseMediaPlayer(
        player: MediaPlayer?,
        onComplete: (() -> Unit)? = null,
    ): Future<*>? {
        if (player == null) return null
        val task = Runnable {
            try {
                val playing = runCatching { player.isPlaying }.getOrDefault(false)
                if (playing) {
                    rampMediaPlayerVolumeDown(player)
                    runCatching { player.pause() }
                } else {
                    runCatching { player.setVolume(0f, 0f) }
                }
                onComplete?.invoke()
            } catch (t: Throwable) {
                Logger.w("AudioSoftShutdown: pauseMediaPlayer error: ${t.message}")
            }
        }
        return if (isMainThread()) {
            shutdownExecutor.submit(task)
        } else {
            task.run()
            CompletableFuture.completedFuture(Unit)
        }
    }

    /**
     * Smoothly fades [player] down to 0.0f over 25 ms, then calls pause -> reset -> release.
     * Race-safe: concurrent calls for the same [MediaPlayer] instance execute only once.
     * Never blocks the Main Looper.
     */
    fun releaseMediaPlayer(
        player: MediaPlayer?,
        onComplete: (() -> Unit)? = null,
    ): Future<*>? {
        if (player == null) return null
        synchronized(fadingPlayersLock) {
            if (!activePlayersInShutdown.add(player)) {
                return CompletableFuture.completedFuture(Unit)
            }
        }
        val task = Runnable {
            try {
                val playing = runCatching { player.isPlaying }.getOrDefault(false)
                if (playing) {
                    rampMediaPlayerVolumeDown(player)
                    runCatching { player.pause() }
                } else {
                    runCatching { player.setVolume(0f, 0f) }
                }
                runCatching { player.reset() }
                runCatching { player.release() }
                onComplete?.invoke()
            } catch (t: Throwable) {
                Logger.w("AudioSoftShutdown: releaseMediaPlayer error: ${t.message}")
            } finally {
                synchronized(fadingPlayersLock) {
                    activePlayersInShutdown.remove(player)
                }
            }
        }
        return if (isMainThread()) {
            shutdownExecutor.submit(task)
        } else {
            task.run()
            CompletableFuture.completedFuture(Unit)
        }
    }

    /**
     * Smoothly ramps [player] volume back up to 1.0f over 25 ms when resuming from a pause.
     * Never blocks the Main Looper.
     */
    fun fadeInMediaPlayer(player: MediaPlayer?) {
        if (player == null) return
        val task = Runnable {
            try {
                runCatching { player.setVolume(0f, 0f) }
                runCatching { player.start() }
                for (i in 1..FADE_STEPS) {
                    val v = (0.5 * (1.0 - cos(PI * i / FADE_STEPS))).toFloat()
                    runCatching { player.setVolume(v, v) }
                    sleepStep()
                }
            } catch (t: Throwable) {
                Logger.w("AudioSoftShutdown: fadeInMediaPlayer error: ${t.message}")
            }
        }
        if (isMainThread()) {
            shutdownExecutor.submit(task)
        } else {
            task.run()
        }
    }

    private fun performTrackSoftShutdown(track: AudioTrack, release: Boolean) {
        try {
            if (track.state == AudioTrack.STATE_INITIALIZED) {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    rampAudioTrackVolumeDown(track)
                } else {
                    runCatching { track.setVolume(0f) }
                }
                runCatching { track.pause() }
                runCatching { track.flush() }
                if (release) {
                    runCatching { track.stop() }
                }
            }
        } catch (t: Throwable) {
            Logger.w("AudioSoftShutdown: track shutdown error: ${t.message}")
        } finally {
            if (release) {
                runCatching { track.release() }
            }
        }
    }

    private fun rampAudioTrackVolumeDown(track: AudioTrack) {
        for (i in 1..FADE_STEPS) {
            val v = (0.5 * (1.0 + cos(PI * i / FADE_STEPS))).toFloat()
            runCatching { track.setVolume(v) }
            sleepStep()
        }
        runCatching { track.setVolume(0f) }
    }

    private fun rampMediaPlayerVolumeDown(player: MediaPlayer) {
        for (i in 1..FADE_STEPS) {
            val v = (0.5 * (1.0 + cos(PI * i / FADE_STEPS))).toFloat()
            runCatching { player.setVolume(v, v) }
            sleepStep()
        }
        runCatching { player.setVolume(0f, 0f) }
    }

    private fun sleepStep() {
        try {
            Thread.sleep(STEP_SLEEP_MS, STEP_SLEEP_NANOS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }
}
