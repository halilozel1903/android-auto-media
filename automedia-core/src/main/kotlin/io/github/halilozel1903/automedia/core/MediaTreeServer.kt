package io.github.halilozel1903.automedia.core

/**
 * What a browser said about itself when it asked for the library root.
 *
 * @property childrenLimit how many root children (tabs) it shows; Android Auto sends 4.
 * @property browsableOnly it only supports browsable root children.
 */
public data class RootHints(
    val childrenLimit: Int? = null,
    val browsableOnly: Boolean = false,
) {
    public companion object {
        /** No hints. */
        public val None: RootHints = RootHints()

        /**
         * Reads the hints from root extras: [AutoExtras.ROOT_CHILDREN_LIMIT] and
         * [AutoExtras.ROOT_CHILDREN_SUPPORTED_FLAGS]. [get] returns the extra for a key, or `null`.
         */
        public fun fromExtras(get: (String) -> Any?): RootHints {
            val limit = (get(AutoExtras.ROOT_CHILDREN_LIMIT) as? Number)?.toInt()?.takeIf { it > 0 }
            val flags = (get(AutoExtras.ROOT_CHILDREN_SUPPORTED_FLAGS) as? Number)?.toInt()
            return RootHints(
                childrenLimit = limit,
                browsableOnly = flags != null && (flags and AutoExtras.FLAG_PLAYABLE) == 0 && (flags and AutoExtras.FLAG_BROWSABLE) != 0,
            )
        }
    }
}

/** How playing one item fills the queue. */
public enum class QueuePolicy {
    /** Only what was asked for (a folder still expands to its playable children). */
    Single,

    /** The playable siblings of the item, starting at it: play an episode and the next one follows. */
    Siblings,
}

/**
 * What to play after a playback request.
 *
 * @property startIndex the index in [items] to start at.
 * @property startPositionMs where to start in that item.
 */
public data class PlaybackQueue(
    val items: List<MediaNode>,
    val startIndex: Int,
    val startPositionMs: Long,
) {
    public companion object {
        public val Empty: PlaybackQueue = PlaybackQueue(emptyList(), 0, 0L)
    }
}

/** The answer to a children request. */
public sealed interface ChildrenResult {
    public data class Found(val page: MediaPage<MediaNode>) : ChildrenResult

    /** No node with that id. */
    public data object NotFound : ChildrenResult

    /** The node exists but can't be browsed. */
    public data object NotBrowsable : ChildrenResult
}

/**
 * The platform independent logic of a media library session: the library root, items, children page by page
 * (with the root limited to the browser's tab count), search with cached results, and playback requests turned
 * into queues that resume where the listener stopped.
 *
 * The Android `MediaTreeCallback` translates Media3 calls to these functions, so all of it is tested on the JVM.
 *
 * The served tree is [baseTree] with the progress from [progressStore] applied. Call [refresh] after the store
 * changed and [setBaseTree] when the content changed; both return the parents to notify.
 */
public class MediaTreeServer(
    baseTree: MediaTree,
    public val progressStore: ProgressStore? = null,
    public val queuePolicy: QueuePolicy = QueuePolicy.Siblings,
    private val maxCachedSearches: Int = 20,
) {
    private val lock = Any()
    private var base: MediaTree = baseTree
    private var served: MediaTree = apply(baseTree)
    private val searches = LinkedHashMap<String, List<MediaNode>>()

    /** The tree browsers see: the base tree with stored progress. */
    public val tree: MediaTree get() = synchronized(lock) { served }

    /** The tree without stored progress. */
    public val baseTree: MediaTree get() = synchronized(lock) { base }

    /** Replaces the content. Returns the ids of the parents whose children changed. */
    public fun setBaseTree(newTree: MediaTree): Set<String> = synchronized(lock) {
        base = newTree
        swap(apply(newTree))
    }

    /** Applies the progress store again (after playback progressed). Returns the parents whose children changed. */
    public fun refresh(): Set<String> = synchronized(lock) { swap(apply(base)) }

    /** The library root. */
    public fun root(): MediaNode = tree.root

    /** The extras of the library root. */
    public fun rootExtras(): Map<String, Any> = AutoExtras.root(tree)

    /** The node with [id], or `null`. */
    public fun item(id: String): MediaNode? = tree.node(id)

    /**
     * A page of the children of [parentId]. The root's children are cut to the browser's [RootHints.childrenLimit]
     * (and to browsable nodes when it asks for that).
     */
    public fun children(parentId: String, page: Int, pageSize: Int, hints: RootHints = RootHints.None): ChildrenResult {
        val current = tree
        val node = current.node(parentId) ?: return ChildrenResult.NotFound
        if (!node.isBrowsable) return ChildrenResult.NotBrowsable
        var children = node.children
        if (parentId == current.root.id) {
            if (hints.browsableOnly) children = children.filter { it.isBrowsable }
            hints.childrenLimit?.let { children = children.take(it) }
        }
        return ChildrenResult.Found(MediaPaging.slice(children, page, pageSize))
    }

    /** Runs a search and caches its results for [searchResults]. Returns the number of results. */
    public fun search(query: String): Int {
        val results = tree.search(query)
        synchronized(lock) {
            searches.remove(query)
            searches[query] = results
            while (searches.size > maxCachedSearches) searches.remove(searches.keys.first())
        }
        return results.size
    }

    /** A page of the results for [query], from the cache when [search] ran it. */
    public fun searchResults(query: String, page: Int, pageSize: Int): MediaPage<MediaNode> {
        val results = synchronized(lock) { searches[query] } ?: tree.search(query)
        return MediaPaging.slice(results, page, pageSize)
    }

    /**
     * Turns a playback request into a queue.
     *
     * - A browsable node expands to its playable children (an album plays its tracks).
     * - A single playable item with [QueuePolicy.Siblings] queues its playable siblings, starting at it.
     * - Unknown ids are dropped.
     * - With no [startPositionMs] (`null`), playback resumes where the listener stopped a partially played item: the
 *   stored progress, or else the node's own progress times its duration.
     *
     * @param mediaIds the requested ids, in order.
     * @param startIndex the index in [mediaIds] to start at.
     */
    public fun playbackQueue(mediaIds: List<String>, startIndex: Int = 0, startPositionMs: Long? = null): PlaybackQueue {
        val current = tree
        val requested = mediaIds.mapNotNull { id -> current.node(id) }
        if (requested.isEmpty()) return PlaybackQueue.Empty
        val startNode = current.node(mediaIds.getOrNull(startIndex) ?: mediaIds.first()) ?: requested.first()

        val items: List<MediaNode>
        val start: Int
        if (requested.size == 1 && startNode.isPlayable && startNode.children.isEmpty() && queuePolicy == QueuePolicy.Siblings) {
            items = current.playableSiblings(startNode.id).ifEmpty { listOf(startNode) }
            start = items.indexOfFirst { it.id == startNode.id }.coerceAtLeast(0)
        } else {
            val expanded = mutableListOf<MediaNode>()
            var expandedStart = 0
            for (node in requested) {
                if (node.id == startNode.id) expandedStart = expanded.size
                expanded += if (node.children.isEmpty()) listOfNotNull(node.takeIf { it.isPlayable }) else current.playableDescendants(node.id)
            }
            items = expanded
            start = expandedStart.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        }
        if (items.isEmpty()) return PlaybackQueue.Empty

        val first = items[start]
        val position = when {
            startPositionMs != null && startPositionMs > 0L -> startPositionMs
            startPositionMs == null -> progressStore?.get(first.contentKey)?.resumePositionMs ?: treeResumePosition(first)
            else -> 0L
        }
        return PlaybackQueue(items, start, position)
    }

    /**
     * The queue to resume the most recently played item with, from the progress store; `null` when nothing was
     * played or the item is gone.
     */
    public fun resumptionQueue(): PlaybackQueue? {
        val key = progressStore?.lastPlayed() ?: return null
        val node = tree.nodesWithContent(key).firstOrNull { it.isPlayable } ?: return null
        return playbackQueue(listOf(node.id)).takeIf { it.items.isNotEmpty() }
    }

    /** Saves the progress of the item with [contentKey]. Call [refresh] afterwards to serve it. */
    public fun saveProgress(contentKey: String, progress: PlaybackProgress) {
        progressStore?.set(contentKey, progress)
    }

    /** The position a partially played node's own progress points at, when it has a duration. */
    private fun treeResumePosition(node: MediaNode): Long {
        val progress = node.progress ?: return 0L
        val duration = node.durationMs ?: return 0L
        return if (node.completion == CompletionStatus.PartiallyPlayed) (progress * duration).toLong() else 0L
    }

    private fun apply(tree: MediaTree): MediaTree = progressStore?.all()?.let(tree::withProgress) ?: tree

    private fun swap(newTree: MediaTree): Set<String> {
        val changed = served.changedParents(newTree)
        served = newTree
        if (changed.isNotEmpty()) searches.clear()
        return changed
    }
}
