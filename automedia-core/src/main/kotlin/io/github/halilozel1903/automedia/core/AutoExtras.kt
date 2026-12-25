package io.github.halilozel1903.automedia.core

/**
 * The extras keys and values Android Auto reads from media items and from the library root, as plain constants so
 * the tree can be built and tested without Android. They are the same strings as Media3's `MediaConstants`.
 *
 * [of] gives the extras of one node and [root] those of the library root, as maps; the Android module copies them
 * into `Bundle`s.
 */
public object AutoExtras {

    /** How browsable children are shown: a [ContentStyle] value (`Int`). */
    public const val CONTENT_STYLE_BROWSABLE: String = "android.media.browse.CONTENT_STYLE_BROWSABLE_HINT"

    /** How playable children are shown: a [ContentStyle] value (`Int`). */
    public const val CONTENT_STYLE_PLAYABLE: String = "android.media.browse.CONTENT_STYLE_PLAYABLE_HINT"

    /** How this one item is shown, overriding its parent: a [ContentStyle] value (`Int`). */
    public const val CONTENT_STYLE_SINGLE_ITEM: String = "android.media.browse.CONTENT_STYLE_SINGLE_ITEM_HINT"

    /** The section header of an item (`String`). */
    public const val CONTENT_STYLE_GROUP_TITLE: String = "android.media.browse.CONTENT_STYLE_GROUP_TITLE_HINT"

    /** On the root: the app supports search (`Boolean`). */
    public const val SEARCH_SUPPORTED: String = "android.media.browse.SEARCH_SUPPORTED"

    /** The completion status: a [CompletionStatus] value (`Int`). */
    public const val COMPLETION_STATUS: String = "android.media.extra.PLAYBACK_STATUS"

    /** How much of a partially played item was heard, from 0.0 to 1.0 (`Double`). */
    public const val COMPLETION_PERCENTAGE: String = "androidx.media.MediaItem.Extras.COMPLETION_PERCENTAGE"

    /** Explicit content: [ATTRIBUTE_PRESENT] (`Long`). */
    public const val IS_EXPLICIT: String = "android.media.IS_EXPLICIT"

    /** Download state: [DOWNLOAD_STATUS_DOWNLOADED] for items stored on the device (`Long`). */
    public const val DOWNLOAD_STATUS: String = "android.media.extra.DOWNLOAD_STATUS"

    /** The value of a present attribute such as [IS_EXPLICIT]. */
    public const val ATTRIBUTE_PRESENT: Long = 1L

    /** The [DOWNLOAD_STATUS] of a downloaded item. */
    public const val DOWNLOAD_STATUS_DOWNLOADED: Long = 2L

    /** Root hint from the browser: how many root children (tabs) it shows (`Int`). */
    public const val ROOT_CHILDREN_LIMIT: String = "androidx.media.MediaBrowserCompat.Extras.KEY_ROOT_CHILDREN_LIMIT"

    /** Root hint from the browser: which kinds of root children it supports (`Int` flags). */
    public const val ROOT_CHILDREN_SUPPORTED_FLAGS: String =
        "androidx.media.MediaBrowserCompat.Extras.KEY_ROOT_CHILDREN_SUPPORTED_FLAGS"

    /** [ROOT_CHILDREN_SUPPORTED_FLAGS] flag: browsable root children. */
    public const val FLAG_BROWSABLE: Int = 1

    /** [ROOT_CHILDREN_SUPPORTED_FLAGS] flag: playable root children. */
    public const val FLAG_PLAYABLE: Int = 2

    /**
     * The extras of [node]: its content style hints, group title, completion status and progress, badges, and the
     * node's own [MediaNode.extras] (which win on a clash). The progress is only sent for partially played nodes.
     */
    public fun of(node: MediaNode): Map<String, Any> = buildMap<String, Any> {
        node.browsableStyle?.let { put(CONTENT_STYLE_BROWSABLE, it.value) }
        node.playableStyle?.let { put(CONTENT_STYLE_PLAYABLE, it.value) }
        node.singleItemStyle?.let { put(CONTENT_STYLE_SINGLE_ITEM, it.value) }
        node.groupTitle?.let { put(CONTENT_STYLE_GROUP_TITLE, it) }
        node.completion?.let { put(COMPLETION_STATUS, it.value) }
        if (node.completion == CompletionStatus.PartiallyPlayed && node.progress != null) {
            put(COMPLETION_PERCENTAGE, node.progress.coerceIn(0.0, 1.0))
        }
        if (node.isExplicit) put(IS_EXPLICIT, ATTRIBUTE_PRESENT)
        if (node.isDownloaded) put(DOWNLOAD_STATUS, DOWNLOAD_STATUS_DOWNLOADED)
        putAll(node.extras)
    }

    /** The extras of the library root of [tree]: search support and the default content styles. */
    public fun root(tree: MediaTree): Map<String, Any> = buildMap<String, Any> {
        putAll(of(tree.root))
        put(SEARCH_SUPPORTED, tree.isSearchable)
    }
}
