package io.github.halilozel1903.automedia

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import io.github.halilozel1903.automedia.core.ChildrenResult
import io.github.halilozel1903.automedia.core.MediaNode
import io.github.halilozel1903.automedia.core.MediaTree
import io.github.halilozel1903.automedia.core.MediaTreeServer
import io.github.halilozel1903.automedia.core.PlaybackQueue
import io.github.halilozel1903.automedia.core.RootHints
import java.util.concurrent.ConcurrentHashMap

/**
 * A [MediaLibrarySession.Callback] that serves a [MediaTreeServer]'s tree to Android Auto and every other media
 * browser:
 *
 * - the library root with search support and the tree's default content styles;
 * - children page by page, the root cut to the browser's tab limit;
 * - items by id;
 * - search, with results paged from a cache;
 * - playback requests: media ids are resolved to playable items with their uris, an episode queues its siblings,
 *   an album its tracks, a voice "play ..." runs a search, and playback resumes where the listener stopped.
 *
 * Call [refresh] after the progress store changed and [setTree] when the content changed; both notify subscribed
 * browsers of the folders that changed.
 *
 * @param artworkUri maps a node's artwork string to the uri browsers load.
 */
public open class MediaTreeCallback(
    public val server: MediaTreeServer,
    private val artworkUri: (String) -> Uri? = { Uri.parse(it) },
) : MediaLibrarySession.Callback {

    private val hints = ConcurrentHashMap<String, RootHints>()

    /** [node] as a browse result. */
    protected open fun browseItem(node: MediaNode): MediaItem = MediaNodeItems.toMediaItem(node, artworkUri, withPlayback = false)

    /** [node] as a queue item, with its media uri; `null` when it has nothing to play. */
    protected open fun playbackItem(node: MediaNode): MediaItem? =
        if (node.mediaUri == null) null else MediaNodeItems.toMediaItem(node, artworkUri, withPlayback = true)

    override fun onGetLibraryRoot(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<MediaItem>> {
        hints[browser.packageName] = MediaNodeItems.rootHints(params)
        val root = browseItem(server.root())
        return Futures.immediateFuture(LibraryResult.ofItem(root, MediaNodeItems.rootParams(server.rootExtras())))
    }

    override fun onGetItem(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        mediaId: String,
    ): ListenableFuture<LibraryResult<MediaItem>> {
        val node = server.item(mediaId)
            ?: return Futures.immediateFuture(LibraryResult.ofError<MediaItem>(LibraryResult.RESULT_ERROR_BAD_VALUE))
        return Futures.immediateFuture(LibraryResult.ofItem(browseItem(node), null))
    }

    override fun onGetChildren(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        parentId: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
        val browserHints = hints[browser.packageName] ?: RootHints.None
        val result = when (val children = server.children(parentId, page, pageSize, browserHints)) {
            is ChildrenResult.Found -> LibraryResult.ofItemList(ImmutableList.copyOf(children.page.items.map(::browseItem)), params)
            ChildrenResult.NotFound, ChildrenResult.NotBrowsable -> LibraryResult.ofError<ImmutableList<MediaItem>>(LibraryResult.RESULT_ERROR_BAD_VALUE)
        }
        return Futures.immediateFuture(result)
    }

    override fun onSearch(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<Void>> {
        val count = server.search(query)
        session.notifySearchResultChanged(browser, query, count, params)
        return Futures.immediateFuture(LibraryResult.ofVoid())
    }

    override fun onGetSearchResult(
        session: MediaLibrarySession,
        browser: MediaSession.ControllerInfo,
        query: String,
        page: Int,
        pageSize: Int,
        params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
        val results = server.searchResults(query, page, pageSize).items.map(::browseItem)
        return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(results), params))
    }

    /** Resolves media ids to playable items; folders expand to their playable children. */
    override fun onAddMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: MutableList<MediaItem>,
    ): ListenableFuture<MutableList<MediaItem>> {
        val resolved = mediaItems.flatMap { item ->
            val ids = requestedIds(item)
            if (ids.isEmpty() && item.localConfiguration != null) {
                listOf(item)
            } else {
                // Adding to a queue never pulls in siblings, only folders' children.
                ids.flatMap { id -> server.tree.playableDescendants(id) }.mapNotNull(::playbackItem)
            }
        }
        return Futures.immediateFuture(resolved.toMutableList())
    }

    /** Builds the queue for a playback request (see [MediaTreeServer.playbackQueue]). */
    override fun onSetMediaItems(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
        mediaItems: MutableList<MediaItem>,
        startIndex: Int,
        startPositionMs: Long,
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
        val ids = mutableListOf<String>()
        var start = 0
        mediaItems.forEachIndexed { index, item ->
            if (index == startIndex) start = ids.size
            ids += requestedIds(item)
        }
        val position = if (startPositionMs == C.TIME_UNSET) null else startPositionMs
        val queue = server.playbackQueue(ids, start, position)
        return toResult(queue)
            ?: Futures.immediateFailedFuture(UnsupportedOperationException("Nothing playable in ${mediaItems.map { it.mediaId }}"))
    }

    /** Resumes the most recently played item (from the media button, the notification or the car). */
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onPlaybackResumption(
        mediaSession: MediaSession,
        controller: MediaSession.ControllerInfo,
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
        val queue = server.resumptionQueue()
        return queue?.let(::toResult) ?: Futures.immediateFailedFuture(UnsupportedOperationException("Nothing to resume"))
    }

    /** Serves the progress store again and notifies browsers of the folders that changed. */
    public fun refresh(session: MediaLibrarySession) {
        notifyChanged(session, server.refresh())
    }

    /** Serves [tree] and notifies browsers of the folders that changed. */
    public fun setTree(session: MediaLibrarySession, tree: MediaTree) {
        notifyChanged(session, server.setBaseTree(tree))
    }

    /** Notifies subscribed browsers that the children of [parentIds] changed. */
    public fun notifyChanged(session: MediaLibrarySession, parentIds: Collection<String>) {
        val tree = server.tree
        for (id in parentIds) {
            session.notifyChildrenChanged(id, tree.children(id)?.size ?: 0, null)
        }
    }

    /**
     * The tree ids a requested item stands for: its media id, or for a voice request ("play harbor hours") the first
     * playable search result. An empty voice query plays the last played item, or the first playable one.
     */
    protected open fun requestedIds(item: MediaItem): List<String> {
        if (item.mediaId.isNotEmpty() && item.mediaId != MediaItem.DEFAULT_MEDIA_ID) return listOf(item.mediaId)
        val query = item.requestMetadata.searchQuery ?: return emptyList()
        val tree = server.tree
        if (query.isBlank()) {
            server.resumptionQueue()?.let { queue -> return listOf(queue.items[queue.startIndex].id) }
            return listOfNotNull(tree.flatten().firstOrNull { it.isPlayable && it.children.isEmpty() }?.id)
        }
        val hit = tree.search(query).firstOrNull { it.isPlayable } ?: return emptyList()
        return listOf(hit.id)
    }

    private fun toResult(queue: PlaybackQueue): ListenableFuture<MediaSession.MediaItemsWithStartPosition>? {
        val items = mutableListOf<MediaItem>()
        var start = 0
        queue.items.forEachIndexed { index, node ->
            if (index == queue.startIndex) start = items.size
            playbackItem(node)?.let(items::add)
        }
        if (items.isEmpty()) return null
        val position = if (queue.items.getOrNull(queue.startIndex)?.let(::playbackItem) != null) queue.startPositionMs else 0L
        return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(items, start.coerceIn(0, items.lastIndex), position))
    }
}
