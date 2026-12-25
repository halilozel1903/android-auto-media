package io.github.halilozel1903.automedia

import android.os.Handler
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import io.github.halilozel1903.automedia.core.MediaTreeServer
import io.github.halilozel1903.automedia.core.PlaybackProgress

/**
 * Saves how far the listener got in each item into the [server]'s progress store: every [intervalMs] while playing,
 * on pause, and when an item ends or is skipped. After each save it calls [onSaved], where the service refreshes the
 * tree so Android Auto shows the new completion status and progress.
 *
 * Progress is stored under the node's content key, so an episode listed in several places shares it.
 */
public class ProgressTracker(
    private val player: Player,
    private val server: MediaTreeServer,
    private val intervalMs: Long = DEFAULT_INTERVAL_MS,
    private val clock: () -> Long = System::currentTimeMillis,
    private val onSaved: () -> Unit = {},
) : Player.Listener {

    private val handler = Handler(player.applicationLooper)
    private var started = false

    private val tick = object : Runnable {
        override fun run() {
            saveCurrent()
            if (player.isPlaying) handler.postDelayed(this, intervalMs)
        }
    }

    /** Starts listening to the player. */
    public fun start() {
        if (started) return
        started = true
        player.addListener(this)
        if (player.isPlaying) handler.postDelayed(tick, intervalMs)
    }

    /** Saves the current position and stops listening. */
    public fun stop() {
        if (!started) return
        started = false
        handler.removeCallbacks(tick)
        player.removeListener(this)
        saveCurrent()
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        handler.removeCallbacks(tick)
        if (isPlaying) handler.postDelayed(tick, intervalMs) else saveCurrent()
    }

    override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
        val old = oldPosition.mediaItem ?: return
        val sameItem = old.mediaId == newPosition.mediaItem?.mediaId
        when {
            reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION -> {
                save(old, PlaybackProgress.finished(durationOf(old, C.TIME_UNSET), clock()))
                onSaved()
            }
            !sameItem && reason == Player.DISCONTINUITY_REASON_SEEK -> {
                save(old, PlaybackProgress(oldPosition.positionMs, durationOf(old, C.TIME_UNSET), clock()))
                onSaved()
            }
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) {
            player.currentMediaItem?.let { item ->
                save(item, PlaybackProgress.finished(durationOf(item, player.duration), clock()))
                onSaved()
            }
        }
    }

    /** Saves the position of the current item now. */
    public fun saveCurrent() {
        val item = player.currentMediaItem ?: return
        if (player.playbackState == Player.STATE_IDLE) return
        save(item, PlaybackProgress(player.currentPosition.coerceAtLeast(0L), durationOf(item, player.duration), clock()))
        onSaved()
    }

    private fun save(item: MediaItem, progress: PlaybackProgress) {
        val key = server.tree.node(item.mediaId)?.contentKey ?: item.mediaId
        if (key.isEmpty()) return
        server.saveProgress(key, progress)
    }

    private fun durationOf(item: MediaItem, playerDuration: Long): Long = when {
        playerDuration != C.TIME_UNSET && playerDuration > 0L -> playerDuration
        else -> item.mediaMetadata.durationMs ?: server.tree.node(item.mediaId)?.durationMs ?: 0L
    }

    public companion object {
        /** How often progress is saved while playing. */
        public const val DEFAULT_INTERVAL_MS: Long = 15_000L
    }
}
