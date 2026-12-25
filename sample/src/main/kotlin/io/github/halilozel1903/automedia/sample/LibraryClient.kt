package io.github.halilozel1903.automedia.sample

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaBrowser
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import io.github.halilozel1903.automedia.core.AutoExtras
import io.github.halilozel1903.automedia.core.CompletionStatus
import io.github.halilozel1903.automedia.core.ContentStyle
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The phone screen's connection to [PlaybackService]: a Media3 [MediaBrowser], the same kind of client Android Auto
 * is. Everything the phone shows comes through it, as the service serves it to the car: root tabs, children with
 * their content style hints, group titles, completion status and badges, search results, and the player.
 */
@Stable
class LibraryClient(private val context: Context) {

    var nowPlaying: MediaItem? by mutableStateOf(null)
        private set
    var isPlaying: Boolean by mutableStateOf(false)
        private set
    var playbackState: Int by mutableStateOf(Player.STATE_IDLE)
        private set
    var positionMs: Long by mutableLongStateOf(0L)
        private set
    var durationMs: Long by mutableLongStateOf(0L)
        private set

    private val changedParents = MutableSharedFlow<String>(extraBufferCapacity = 32)

    /** Parent ids whose children the service says changed (progress moved on, for example). */
    val changes: SharedFlow<String> get() = changedParents

    private var browser: MediaBrowser? = null
    private var pending: ListenableFuture<MediaBrowser>? = null
    private val lock = Mutex()

    private val browserListener = object : MediaBrowser.Listener {
        override fun onChildrenChanged(browser: MediaBrowser, parentId: String, itemCount: Int, params: LibraryParams?) {
            changedParents.tryEmit(parentId)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync(player)
    }

    private suspend fun browser(): MediaBrowser = lock.withLock {
        browser?.let { return@withLock it }
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaBrowser.Builder(context, token).setListener(browserListener).buildAsync().also { pending = it }
        future.await().also {
            it.addListener(playerListener)
            browser = it
            sync(it)
        }
    }

    /** The library root and the content style hints it sets for the whole tree. */
    suspend fun root(): Pair<MediaItem, StyleHints> {
        val result = browser().getLibraryRoot(null).await()
        val root = result.valueOrThrow("library root")
        return root to hintsOf(result.params?.extras)
    }

    /** The root's children: the tabs. */
    suspend fun tabs(): List<MediaItem> = children(root().first.mediaId)

    suspend fun item(id: String): MediaItem = browser().getItem(id).await().valueOrThrow(id)

    /** The children of [parentId], all on one page. */
    suspend fun children(parentId: String): List<MediaItem> =
        browser().getChildren(parentId, 0, PAGE_SIZE, null).await().valueOrThrow(parentId)

    /** Asks the service to tell [changes] when the children of [parentId] change. */
    suspend fun subscribe(parentId: String) {
        runCatching { browser().subscribe(parentId, null).await() }
    }

    suspend fun search(query: String): List<MediaItem> {
        val browser = browser()
        browser.search(query, null).await()
        return browser.getSearchResult(query, 0, PAGE_SIZE, null).await().valueOrThrow("search $query")
    }

    /** Plays [id]; the service builds the queue (siblings, resume position). */
    suspend fun play(id: String) {
        val browser = browser()
        browser.setMediaItem(MediaItem.Builder().setMediaId(id).build())
        browser.prepare()
        browser.play()
    }

    /** Loads [id] without playing, for the now playing scene. */
    suspend fun load(id: String) {
        val browser = browser()
        browser.setMediaItem(MediaItem.Builder().setMediaId(id).build())
        browser.prepare()
    }

    /** Connects now, to show what is already playing. */
    suspend fun connect() {
        browser()
    }

    fun toggle() {
        val player = browser ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun next() {
        browser?.seekToNextMediaItem()
    }

    fun previous() {
        browser?.seekToPrevious()
    }

    /** Reads the position again; the screen calls it while playing. */
    fun tick() {
        browser?.let(::sync)
    }

    fun release() {
        browser?.removeListener(playerListener)
        pending?.let { MediaBrowser.releaseFuture(it) }
        pending = null
        browser = null
    }

    private fun sync(player: Player) {
        nowPlaying = player.currentMediaItem
        isPlaying = player.isPlaying
        playbackState = player.playbackState
        positionMs = player.currentPosition.coerceAtLeast(0L)
        durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: (player.currentMediaItem?.mediaMetadata?.durationMs ?: 0L)
    }

    private fun <T : Any> LibraryResult<T>.valueOrThrow(what: String): T {
        val value = this.value
        if (resultCode != LibraryResult.RESULT_SUCCESS || value == null) {
            throw IllegalStateException("The service could not load $what (result $resultCode)")
        }
        return value
    }

    companion object {
        private const val PAGE_SIZE = 200

        /** The content style hints in [extras]. */
        fun hintsOf(extras: Bundle?): StyleHints = StyleHints(
            browsable = extras?.styleOf(AutoExtras.CONTENT_STYLE_BROWSABLE),
            playable = extras?.styleOf(AutoExtras.CONTENT_STYLE_PLAYABLE),
        )

        private fun Bundle.styleOf(key: String): ContentStyle? = if (containsKey(key)) ContentStyle.fromValue(getInt(key)) else null

        /** [item] as the phone draws it, from its metadata and extras. */
        fun entryOf(item: MediaItem): BrowseEntry {
            val metadata = item.mediaMetadata
            val extras = metadata.extras
            return BrowseEntry(
                id = item.mediaId,
                title = metadata.title?.toString().orEmpty(),
                subtitle = metadata.subtitle?.toString(),
                artworkUri = metadata.artworkUri?.toString(),
                isBrowsable = metadata.isBrowsable == true,
                isPlayable = metadata.isPlayable == true,
                groupTitle = extras?.getString(AutoExtras.CONTENT_STYLE_GROUP_TITLE),
                singleItemStyle = extras?.styleOf(AutoExtras.CONTENT_STYLE_SINGLE_ITEM),
                completion = extras?.takeIf { it.containsKey(AutoExtras.COMPLETION_STATUS) }
                    ?.let { CompletionStatus.fromValue(it.getInt(AutoExtras.COMPLETION_STATUS)) },
                progress = extras?.takeIf { it.containsKey(AutoExtras.COMPLETION_PERCENTAGE) }?.getDouble(AutoExtras.COMPLETION_PERCENTAGE),
                isExplicit = extras?.getLong(AutoExtras.IS_EXPLICIT, 0L) == AutoExtras.ATTRIBUTE_PRESENT,
                isDownloaded = extras?.getLong(AutoExtras.DOWNLOAD_STATUS, 0L) == AutoExtras.DOWNLOAD_STATUS_DOWNLOADED,
                durationMs = metadata.durationMs,
            )
        }
    }
}
