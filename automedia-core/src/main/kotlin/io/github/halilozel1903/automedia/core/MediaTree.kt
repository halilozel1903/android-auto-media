package io.github.halilozel1903.automedia.core

/**
 * An immutable media browse tree with lookups by media id. Build one with [mediaTree].
 *
 * The children of [root] are the tabs Android Auto shows at the top of the app (at most four, all browsable).
 *
 * @property search answers search queries; [MediaSearch.Default] matches titles, subtitles, artists and albums.
 * @property isSearchable tells browsers that the app supports search (the root's `SEARCH_SUPPORTED` extra).
 * @throws IllegalArgumentException when two nodes share a media id.
 */
public class MediaTree(
    public val root: MediaNode,
    public val search: MediaSearch = MediaSearch.Default,
    public val isSearchable: Boolean = true,
) {
    private val byId: Map<String, MediaNode>
    private val parentIds: Map<String, String>

    init {
        val nodes = HashMap<String, MediaNode>()
        val parents = HashMap<String, String>()
        val duplicates = linkedSetOf<String>()
        fun index(node: MediaNode, parent: MediaNode?) {
            if (nodes.put(node.id, node) != null) duplicates += node.id
            if (parent != null) parents[node.id] = parent.id
            node.children.forEach { index(it, node) }
        }
        index(root, null)
        require(duplicates.isEmpty()) { "Media ids must be unique; duplicated: ${duplicates.joinToString()}" }
        byId = nodes
        parentIds = parents
    }

    /** The root's children: the tabs. */
    public val tabs: List<MediaNode> get() = root.children

    /** The number of nodes, the root included. */
    public val size: Int get() = byId.size

    /** The node with [id], or `null`. */
    public fun node(id: String): MediaNode? = byId[id]

    /** `true` when the tree has a node with [id]. */
    public operator fun contains(id: String): Boolean = id in byId

    /** The parent of the node with [id]; `null` for the root and unknown ids. */
    public fun parentOf(id: String): MediaNode? = parentIds[id]?.let(byId::get)

    /** The children of a browsable node, or `null` when [id] is unknown or not browsable. */
    public fun children(id: String): List<MediaNode>? = byId[id]?.takeIf { it.isBrowsable }?.children

    /** The nodes from the root down to the node with [id], both included; empty for an unknown id. */
    public fun path(id: String): List<MediaNode> {
        val path = ArrayDeque<MediaNode>()
        var current = byId[id]
        while (current != null) {
            path.addFirst(current)
            current = parentOf(current.id)
        }
        return path.toList()
    }

    /** The tab that contains the node with [id] (the node itself for a tab); `null` for the root and unknown ids. */
    public fun tabOf(id: String): MediaNode? = path(id).getOrNull(1)

    /** Every node, depth first, the root first. */
    public fun flatten(): List<MediaNode> = buildList<MediaNode> {
        fun visit(node: MediaNode) {
            add(node)
            node.children.forEach(::visit)
        }
        visit(root)
    }

    /** Every node that has [contentKey] as its [MediaNode.contentKey]. */
    public fun nodesWithContent(contentKey: String): List<MediaNode> = flatten().filter { it.contentKey == contentKey }

    /**
     * The playable children of the parent of the node with [id], in order: what to queue when the driver plays one
     * episode of a show. A node without a parent gives just itself (when playable).
     */
    public fun playableSiblings(id: String): List<MediaNode> {
        val node = byId[id] ?: return emptyList()
        val parent = parentOf(id) ?: return listOfNotNull(node.takeIf { it.isPlayable })
        return parent.children.filter { it.isPlayable }
    }

    /**
     * The playable nodes under the node with [id], depth first: what to queue when the driver plays a browsable and
     * playable node such as an album. A playable node with no playable children gives itself.
     */
    public fun playableDescendants(id: String): List<MediaNode> {
        val node = byId[id] ?: return emptyList()
        val result = mutableListOf<MediaNode>()
        fun visit(current: MediaNode) {
            for (child in current.children) {
                if (child.isPlayable && child.children.isEmpty()) result += child
                visit(child)
            }
        }
        visit(node)
        return if (result.isEmpty() && node.isPlayable) listOf(node) else result
    }

    /** The results of [search] for [query]; empty for a blank query. */
    public fun search(query: String): List<MediaNode> = if (query.isBlank()) emptyList() else search.search(query.trim(), this)

    /** Checks the tree against Android Auto's rules; see [TreeIssue]. */
    public fun validate(limits: MediaTreeLimits = MediaTreeLimits()): List<TreeIssue> = TreeValidation.validate(this, limits)

    /** A copy with every node passed through [transform], bottom up (children are transformed first). */
    public fun map(transform: (MediaNode) -> MediaNode): MediaTree {
        fun visit(node: MediaNode): MediaNode = transform(node.copy(children = node.children.map(::visit)))
        return MediaTree(visit(root), search, isSearchable)
    }

    /**
     * A copy with the completion status and progress of every playable node taken from [progress], keyed by
     * [MediaNode.contentKey]. Nodes without an entry keep what they have.
     */
    public fun withProgress(progress: Map<String, PlaybackProgress>): MediaTree {
        if (progress.isEmpty()) return this
        return map { node ->
            val entry = progress[node.contentKey]
            if (!node.isPlayable || entry == null) {
                node
            } else {
                val status = entry.status
                node.copy(completion = status, progress = entry.fraction.takeIf { status == CompletionStatus.PartiallyPlayed })
            }
        }
    }

    /**
     * The ids of the browsable nodes whose children a browser would see differently in [newer]: changed, added,
     * removed or reordered children, or a node that is gone. Notify browsers of these parents after an update.
     */
    public fun changedParents(newer: MediaTree): Set<String> {
        val changed = linkedSetOf<String>()
        for ((id, node) in byId) {
            if (!node.isBrowsable) continue
            val other = newer.node(id)
            if (other == null || !other.isBrowsable || other.children.map { it.shallow() } != node.children.map { it.shallow() }) {
                changed += id
            }
        }
        for (node in newer.flatten()) {
            if (node.isBrowsable && (node.id !in byId || byId[node.id]?.isBrowsable != true)) changed += node.id
        }
        return changed
    }

    override fun equals(other: Any?): Boolean =
        other is MediaTree && other.root == root && other.isSearchable == isSearchable && other.search == search

    override fun hashCode(): Int = root.hashCode()

    override fun toString(): String = "MediaTree(${tabs.size} tabs, $size nodes)"
}
