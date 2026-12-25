package io.github.halilozel1903.automedia.core

/** Marks the media tree DSL, so an inner block can't call an outer block's functions by accident. */
@DslMarker
public annotation class MediaTreeDslMarker

/**
 * Builds a [MediaTree] for Android Auto: root tabs, browsable folders, playable items, content style hints, group
 * titles, completion status, badges and search.
 *
 * ```kotlin
 * val tree = mediaTree {
 *     style(browsable = ContentStyle.Grid, playable = ContentStyle.List)
 *     tab("podcasts", "Podcasts") {
 *         browsable("show/harbor", "Harbor Hours") {
 *             kind = MediaKind.Podcast
 *             artworkUri = "content://com.example.art/show/harbor"
 *             playable("ep/harbor-3", "The night ferry") {
 *                 kind = MediaKind.PodcastEpisode
 *                 mediaUri = "content://com.example.audio/harbor-3"
 *                 progress(0.4)
 *             }
 *         }
 *     }
 * }
 * ```
 *
 * The tree is validated with [limits]; errors (more than four tabs, duplicate ids, a node that is neither browsable
 * nor playable, invalid progress) throw a [MediaTreeException]. Warnings are left for [MediaTree.validate].
 *
 * @param rootId the media id of the library root.
 */
public fun mediaTree(
    rootId: String = "root",
    rootTitle: String = "Root",
    limits: MediaTreeLimits = MediaTreeLimits(),
    block: MediaTreeBuilder.() -> Unit,
): MediaTree {
    val builder = MediaTreeBuilder(rootId, rootTitle)
    builder.block()
    val tree = try {
        builder.build()
    } catch (e: IllegalArgumentException) {
        throw MediaTreeException(listOf(TreeIssue.DuplicateIds(e.message.orEmpty())))
    }
    val errors = tree.validate(limits).filter { it.severity == TreeIssue.Severity.Error }
    if (errors.isNotEmpty()) throw MediaTreeException(errors)
    return tree
}

/** The root of the DSL: tabs, default content styles and search. */
@MediaTreeDslMarker
public class MediaTreeBuilder internal constructor(private val rootId: String, private val rootTitle: String) {
    private val tabs = mutableListOf<MediaNode>()
    private var browsableStyle: ContentStyle? = null
    private var playableStyle: ContentStyle? = null
    private var search: MediaSearch = MediaSearch.Default

    /** Whether the car offers search. On by default. */
    public var searchable: Boolean = true

    /**
     * The default content styles of the whole tree, sent with the library root. Folders can override them with their
     * own `style(...)`.
     */
    public fun style(browsable: ContentStyle? = null, playable: ContentStyle? = null) {
        browsableStyle = browsable
        playableStyle = playable
    }

    /** A root tab: a browsable folder shown in the car's tab bar. Android Auto shows at most four. */
    public fun tab(id: String, title: String, block: FolderBuilder.() -> Unit) {
        tabs += FolderBuilder(id, title, MediaKind.Folder).apply(block).build(groupTitle = null)
    }

    /** Adds a ready-made tab, for trees built in pieces. */
    public fun tab(node: MediaNode) {
        tabs += node
    }

    /** Replaces the default search ([TextSearch]). */
    public fun search(search: MediaSearch) {
        this.search = search
        searchable = true
    }

    internal fun build(): MediaTree = MediaTree(
        root = MediaNode(
            id = rootId,
            title = rootTitle,
            isBrowsable = true,
            browsableStyle = browsableStyle,
            playableStyle = playableStyle,
            children = tabs.toList(),
        ),
        search = search,
        isSearchable = searchable,
    )
}

/** Metadata every node has. */
@MediaTreeDslMarker
public abstract class NodeBuilder internal constructor(
    public val id: String,
    public var title: String,
    public var kind: MediaKind,
) {
    public var subtitle: String? = null
    public var description: String? = null
    public var artist: String? = null
    public var albumTitle: String? = null

    /** A `content://` or `android.resource://` uri; Android Auto loads no other artwork. */
    public var artworkUri: String? = null

    /** Shows the explicit badge. */
    public var explicit: Boolean = false

    /** Shows the downloaded badge. */
    public var downloaded: Boolean = false

    /** The id of the underlying content, when the same item is listed in several places. */
    public var contentId: String? = null

    /** Lays out this node differently from its siblings. */
    public var singleItemStyle: ContentStyle? = null

    internal val extras = LinkedHashMap<String, Any>()

    /** Adds an extra to the node's media item: a `String`, `Int`, `Long`, `Double`, `Float` or `Boolean`. */
    public fun extra(key: String, value: Any) {
        require(value is String || value is Int || value is Long || value is Double || value is Float || value is Boolean) {
            "Extras must be String, Int, Long, Double, Float or Boolean; \"$key\" is ${value::class.simpleName}"
        }
        extras[key] = value
    }
}

/** A browsable node: its children, their content styles and their groups. */
public class FolderBuilder internal constructor(id: String, title: String, kind: MediaKind) : NodeBuilder(id, title, kind) {
    private val children = mutableListOf<MediaNode>()
    private var browsableStyle: ContentStyle? = null
    private var playableStyle: ContentStyle? = null
    private var currentGroup: String? = null
    private var chunkSize: Int? = null
    private var chunkTitle: (Int, Int) -> String = { first, last -> "$first–$last" }

    /**
     * Makes the folder itself playable too (an album or a playlist the driver can play from the top). Give it a
     * [mediaUri] when it plays something of its own; otherwise playing it queues its playable children.
     */
    public var playable: Boolean = false

    /** What the player plays for a playable folder without playable children. */
    public var mediaUri: String? = null

    /** The MIME type of [mediaUri]. */
    public var mimeType: String? = null

    /** How this folder's browsable and playable children are shown. `null` keeps the parent's (or root's) style. */
    public fun style(browsable: ContentStyle? = null, playable: ContentStyle? = null) {
        browsableStyle = browsable
        playableStyle = playable
    }

    /** Children added in [block] are shown under the section header [title]. */
    public fun group(title: String, block: FolderBuilder.() -> Unit) {
        val previous = currentGroup
        currentGroup = title
        try {
            block()
        } finally {
            currentGroup = previous
        }
    }

    /** A browsable child. */
    public fun browsable(id: String, title: String, kind: MediaKind = MediaKind.Folder, block: FolderBuilder.() -> Unit) {
        children += FolderBuilder(id, title, kind).apply(block).build(currentGroup)
    }

    /** A playable child. */
    public fun playable(id: String, title: String, kind: MediaKind = MediaKind.Music, block: ItemBuilder.() -> Unit = {}) {
        children += ItemBuilder(id, title, kind).apply(block).build(currentGroup)
    }

    /**
     * Adds a child that shows an existing node somewhere else, such as an episode in "Continue listening". The copy
     * gets the media id [id] and shares the node's [MediaNode.contentKey], so progress and search treat both as one.
     */
    public fun shortcut(id: String, node: MediaNode, block: (MediaNode) -> MediaNode = { it }) {
        children += block(node.copy(id = id, contentId = node.contentKey, groupTitle = currentGroup, children = if (node.isBrowsable) node.children.map { prefixIds(it, "$id/") } else emptyList()))
    }

    /** Adds a ready-made child, for trees built in pieces. It joins the current group. */
    public fun add(node: MediaNode) {
        children += if (currentGroup != null) node.copy(groupTitle = currentGroup) else node
    }

    /**
     * When this folder ends up with more than [size] children, splits them into sub-folders of [size] such as
     * "Episodes 1–25" (see [MediaPaging.chunkIntoFolders]).
     */
    public fun paginate(size: Int, title: (first: Int, last: Int) -> String = { first, last -> "$first–$last" }) {
        require(size >= 1) { "size must be at least 1, was $size" }
        chunkSize = size
        chunkTitle = title
    }

    internal fun build(groupTitle: String?): MediaNode {
        val node = MediaNode(
            id = id,
            title = title,
            subtitle = subtitle,
            description = description,
            artist = artist,
            albumTitle = albumTitle,
            artworkUri = artworkUri,
            kind = kind,
            isBrowsable = true,
            isPlayable = playable,
            browsableStyle = browsableStyle,
            playableStyle = playableStyle,
            singleItemStyle = singleItemStyle,
            groupTitle = groupTitle,
            isExplicit = explicit,
            isDownloaded = downloaded,
            mediaUri = mediaUri,
            mimeType = mimeType,
            contentId = contentId,
            extras = extras.toMap(),
            children = children.toList(),
        )
        return chunkSize?.let { MediaPaging.chunkIntoFolders(node, it, chunkTitle) } ?: node
    }

    private companion object {
        fun prefixIds(node: MediaNode, prefix: String): MediaNode =
            node.copy(id = prefix + node.id, contentId = node.contentKey, children = node.children.map { prefixIds(it, prefix) })
    }
}

/** A playable node: what to play, how long it is, and how much of it was heard. */
public class ItemBuilder internal constructor(id: String, title: String, kind: MediaKind) : NodeBuilder(id, title, kind) {

    /** What the player plays. */
    public var mediaUri: String? = null

    /** The MIME type of [mediaUri], when the player can't tell from the uri. */
    public var mimeType: String? = null

    public var durationMs: Long? = null

    private var completion: CompletionStatus? = null
    private var progress: Double? = null

    /** Marks the item as not played yet (Android Auto shows a "new" dot). */
    public fun notPlayed() {
        completion = CompletionStatus.NotPlayed
        progress = null
    }

    /** Marks the item as partially played, [fraction] (0..1) of the way through. */
    public fun progress(fraction: Double) {
        require(fraction in 0.0..1.0) { "progress must be within 0..1, was $fraction" }
        completion = CompletionStatus.PartiallyPlayed
        progress = fraction
    }

    /** Marks the item as fully played. */
    public fun played() {
        completion = CompletionStatus.FullyPlayed
        progress = null
    }

    internal fun build(groupTitle: String?): MediaNode = MediaNode(
        id = id,
        title = title,
        subtitle = subtitle,
        description = description,
        artist = artist,
        albumTitle = albumTitle,
        artworkUri = artworkUri,
        kind = kind,
        isPlayable = true,
        singleItemStyle = singleItemStyle,
        groupTitle = groupTitle,
        completion = completion,
        progress = progress,
        isExplicit = explicit,
        isDownloaded = downloaded,
        durationMs = durationMs,
        mediaUri = mediaUri,
        mimeType = mimeType,
        contentId = contentId,
        extras = extras.toMap(),
    )
}
