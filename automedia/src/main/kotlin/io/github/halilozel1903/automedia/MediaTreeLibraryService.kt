package io.github.halilozel1903.automedia

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import io.github.halilozel1903.automedia.core.MediaTree
import io.github.halilozel1903.automedia.core.MediaTreeServer
import io.github.halilozel1903.automedia.core.ProgressStore
import io.github.halilozel1903.automedia.core.QueuePolicy

/**
 * A [MediaLibraryService] that serves a [MediaTree] to Android Auto: implement [createTree] and declare the service.
 *
 * ```xml
 * <service
 *     android:name=".PlaybackService"
 *     android:exported="true"
 *     android:foregroundServiceType="mediaPlayback">
 *     <intent-filter>
 *         <action android:name="androidx.media3.session.MediaLibraryService" />
 *         <action android:name="android.media.browse.MediaBrowserService" />
 *     </intent-filter>
 * </service>
 * ```
 *
 * It plays with ExoPlayer, stores progress in [PreferencesProgressStore] and refreshes the tree as playback moves
 * on, so the car shows completion status and progress. Override the `create` functions to change any part.
 */
public abstract class MediaTreeLibraryService : MediaLibraryService() {

    private var session: MediaLibrarySession? = null
    private var tracker: ProgressTracker? = null

    /** The server behind the session. Available from [onCreate] on. */
    protected lateinit var server: MediaTreeServer
        private set

    /** The session callback. Available from [onCreate] on. */
    protected lateinit var callback: MediaTreeCallback
        private set

    /** The tree to serve. Called once, in [onCreate]; later changes go through [updateTree]. */
    protected abstract fun createTree(): MediaTree

    /** Where progress is kept; `null` turns progress tracking off. */
    protected open fun createProgressStore(): ProgressStore? = PreferencesProgressStore(this)

    /** How playing one item fills the queue. */
    protected open val queuePolicy: QueuePolicy = QueuePolicy.Siblings

    /** Maps a node's artwork string to the uri browsers load. */
    protected open fun artworkUri(artwork: String): Uri? = Uri.parse(artwork)

    /** ExoPlayer with media audio attributes, audio focus and pausing when headphones are unplugged. */
    protected open fun createPlayer(): Player = ExoPlayer.Builder(this)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true,
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    /** The session callback; a [MediaTreeCallback] by default. */
    protected open fun createCallback(server: MediaTreeServer): MediaTreeCallback = MediaTreeCallback(server, ::artworkUri)

    /** Opened from the notification or the car: the app's launcher activity. */
    protected open fun createSessionActivity(): PendingIntent? =
        packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
            PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

    override fun onCreate() {
        super.onCreate()
        val store = createProgressStore()
        server = MediaTreeServer(createTree(), store, queuePolicy)
        callback = createCallback(server)
        val player = createPlayer()
        val builder = MediaLibrarySession.Builder(this, player, callback)
        createSessionActivity()?.let { builder.setSessionActivity(it) }
        val built = builder.build()
        session = built
        if (store != null) {
            tracker = ProgressTracker(player, server) { callback.refresh(built) }.also { it.start() }
        }
    }

    /** Serves [tree] from now on and tells connected browsers which folders changed. */
    public fun updateTree(tree: MediaTree) {
        val current = session
        if (current == null) server.setBaseTree(tree) else callback.setTree(current, tree)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    /** Stops the service when the app is swiped away while nothing plays. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        tracker?.stop()
        tracker = null
        session?.let {
            it.player.release()
            it.release()
        }
        session = null
        super.onDestroy()
    }
}
