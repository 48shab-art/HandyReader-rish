package com.wxn.reader.service

import android.os.Handler
import android.os.Looper
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import java.util.concurrent.CopyOnWriteArraySet

@UnstableApi
class TtsForwardingPlayer(
    player: Player,
    private val onSeekToPositionMs: (Long) -> Unit = {},
    private val onSkipToNext: () -> Unit = {},
    private val onSkipToPrevious: () -> Unit = {},
) : ForwardingPlayer(player) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val forwardingListeners = CopyOnWriteArraySet<Player.Listener>()

    @Volatile
    private var ttsPositionMs: Long = 0L

    @Volatile
    private var ttsDurationMs: Long = DEFAULT_DURATION_MS

    @Volatile
    private var ttsBufferedMs: Long = 0L

    @Volatile
    private var ttsSpeed: Float = 1.0f

    @Volatile
    private var isBuffering: Boolean = false

    override fun addListener(listener: Player.Listener) {
        forwardingListeners.add(listener)
        super.addListener(listener)
    }

    override fun removeListener(listener: Player.Listener) {
        forwardingListeners.remove(listener)
        super.removeListener(listener)
    }

    fun setBuffering(buffering: Boolean) {
        if (isBuffering == buffering) return
        isBuffering = buffering
        val notify = Runnable {
            val state = playbackState
            for (l in forwardingListeners) {
                l.onPlaybackStateChanged(state)
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            notify.run()
        } else {
            mainHandler.post(notify)
        }
    }

    override fun getPlaybackState(): Int {
        return if (isBuffering) Player.STATE_BUFFERING else super.getPlaybackState()
    }

    fun updatePlaybackTiming(
        positionMs: Long,
        durationMs: Long,
        bufferedMs: Long = durationMs,
        speed: Float = 1.0f,
    ) {
        val validDuration = durationMs.coerceAtLeast(1000L)
        val clampedPos = positionMs.coerceIn(0L, validDuration)
        ttsDurationMs = validDuration
        ttsPositionMs = clampedPos
        ttsBufferedMs = bufferedMs.coerceIn(clampedPos, validDuration)
        ttsSpeed = speed.coerceIn(0.25f, 3.0f)
    }

    override fun getDuration(): Long = ttsDurationMs

    override fun getCurrentPosition(): Long = ttsPositionMs

    override fun getContentPosition(): Long = ttsPositionMs

    override fun getBufferedPosition(): Long = ttsBufferedMs

    override fun getTotalBufferedDuration(): Long = (ttsBufferedMs - ttsPositionMs).coerceAtLeast(0L)

    override fun isCurrentMediaItemSeekable(): Boolean = true

    override fun getPlaybackParameters(): PlaybackParameters {
        return PlaybackParameters(ttsSpeed)
    }

    override fun isCommandAvailable(command: Int): Boolean {
        return when (command) {
            Player.COMMAND_PLAY_PAUSE,
            Player.COMMAND_STOP,
            Player.COMMAND_SEEK_TO_NEXT,
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_SEEK_BACK,
            Player.COMMAND_SEEK_FORWARD,
            Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_TIMELINE -> true
            else -> super.isCommandAvailable(command)
        }
    }

    override fun getAvailableCommands(): Player.Commands {
        return super.getAvailableCommands().buildUpon()
            .add(Player.COMMAND_PLAY_PAUSE)
            .add(Player.COMMAND_STOP)
            .add(Player.COMMAND_SEEK_TO_NEXT)
            .add(Player.COMMAND_SEEK_TO_PREVIOUS)
            .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
            .add(Player.COMMAND_SEEK_BACK)
            .add(Player.COMMAND_SEEK_FORWARD)
            .build()
    }

    override fun seekTo(positionMs: Long) {
        val target = positionMs.coerceIn(0L, ttsDurationMs)
        ttsPositionMs = target
        onSeekToPositionMs(target)
        // Nudge underlying silent player to emit position discontinuity for MediaSession consumers
        val nudge = Runnable {
            val superDur = super.getDuration()
            if (superDur > 0L) {
                super.seekTo(target.coerceIn(0L, superDur))
            }
        }
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            nudge.run()
        } else {
            android.os.Handler(android.os.Looper.getMainLooper()).post(nudge)
        }
    }

    override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
        seekTo(positionMs)
    }

    override fun seekBack() {
        seekTo((ttsPositionMs - 15_000L).coerceAtLeast(0L))
    }

    override fun seekForward() {
        seekTo((ttsPositionMs + 15_000L).coerceAtMost(ttsDurationMs))
    }

    override fun seekToNext() {
        onSkipToNext()
    }

    override fun seekToPrevious() {
        onSkipToPrevious()
    }

    companion object {
        private const val DEFAULT_DURATION_MS = 60_000L
    }
}
