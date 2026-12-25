package io.github.halilozel1903.automedia.core

/**
 * How Android Auto (and other media browsers) lay out items: the values of the content style hints.
 *
 * [value] is the integer the hint carries in the item's extras (see [AutoExtras]).
 */
public enum class ContentStyle(public val value: Int) {
    /** Rows with a small image, title and subtitle. */
    List(1),

    /** Tiles with a large image. */
    Grid(2),

    /** Rows with a small, tinted icon instead of artwork (categories such as genres). */
    CategoryList(3),

    /** Tiles with a small, tinted icon instead of artwork. */
    CategoryGrid(4),
    ;

    public companion object {
        /** The style with this hint value, or `null` for an unknown value. */
        public fun fromValue(value: Int): ContentStyle? = entries.firstOrNull { it.value == value }
    }
}

/** How much of a playable item the listener has heard, shown by Android Auto as a badge or progress bar. */
public enum class CompletionStatus(public val value: Int) {
    NotPlayed(0),
    PartiallyPlayed(1),
    FullyPlayed(2),
    ;

    public companion object {
        /** The status with this extras value, or `null` for an unknown value. */
        public fun fromValue(value: Int): CompletionStatus? = entries.firstOrNull { it.value == value }
    }
}

/**
 * What a node is. The Android module maps it to Media3's `MediaMetadata.MEDIA_TYPE_*`, which media browsers use
 * for icons, voice commands and search.
 */
public enum class MediaKind {
    Folder,
    Music,
    Album,
    Artist,
    Playlist,
    Genre,
    Podcast,
    PodcastEpisode,
    AudioBook,
    AudioBookChapter,
    RadioStation,
}

/**
 * One node of a media browse tree: a folder the driver can open ([isBrowsable]), an item they can play
 * ([isPlayable]), or both (an album that plays from the start).
 *
 * Build nodes with the [mediaTree] DSL rather than by hand; the DSL checks the rules Android Auto relies on.
 *
 * @property id the media id; unique in the tree.
 * @property contentId the id of the underlying content. Two nodes that show the same episode in different places
 * (in "Continue listening" and under its show) share it, so progress and search treat them as one. Defaults to [id];
 * read [contentKey].
 * @property artworkUri the image uri. Android Auto only loads `content://` and `android.resource://` uris; see
 * `ArtworkProvider` in the Android module.
 * @property browsableStyle how this node's browsable children are shown.
 * @property playableStyle how this node's playable children are shown.
 * @property singleItemStyle overrides the parent's hint for this node alone.
 * @property groupTitle the section header this node is listed under. Nodes with the same title must be next to
 * each other.
 * @property completion the completion badge of a playable node.
 * @property progress how much of a partially played node was heard, from 0 to 1.
 * @property isExplicit shows the explicit badge.
 * @property isDownloaded shows the downloaded badge.
 * @property mediaUri what the player plays; only sent with playback requests, never with browse results.
 * @property extras more extras for this node's media item: `String`, `Int`, `Long`, `Double`, `Float` or `Boolean`
 * values.
 */
public data class MediaNode(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val description: String? = null,
    val artist: String? = null,
    val albumTitle: String? = null,
    val artworkUri: String? = null,
    val kind: MediaKind = MediaKind.Folder,
    val isBrowsable: Boolean = false,
    val isPlayable: Boolean = false,
    val browsableStyle: ContentStyle? = null,
    val playableStyle: ContentStyle? = null,
    val singleItemStyle: ContentStyle? = null,
    val groupTitle: String? = null,
    val completion: CompletionStatus? = null,
    val progress: Double? = null,
    val isExplicit: Boolean = false,
    val isDownloaded: Boolean = false,
    val durationMs: Long? = null,
    val mediaUri: String? = null,
    val mimeType: String? = null,
    val contentId: String? = null,
    val extras: Map<String, Any> = emptyMap(),
    val children: List<MediaNode> = emptyList(),
) {
    /** [contentId], or [id] when it is not set. Progress is stored under this key. */
    public val contentKey: String get() = contentId ?: id

    /** This node without its children, for comparing what a browser sees of it. */
    public fun shallow(): MediaNode = if (children.isEmpty()) this else copy(children = emptyList())

    override fun toString(): String = "MediaNode($id, \"$title\", ${children.size} children)"
}
