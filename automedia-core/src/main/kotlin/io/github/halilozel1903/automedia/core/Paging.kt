package io.github.halilozel1903.automedia.core

/**
 * One page of children, as a media browser asks for them (`page` and `pageSize`).
 *
 * @property page the zero based page number that was asked for.
 * @property total how many items there are on all pages.
 */
public data class MediaPage<T>(
    val items: List<T>,
    val page: Int,
    val pageSize: Int,
    val total: Int,
) {
    /** The number of pages; at least 1. */
    public val pageCount: Int get() = MediaPaging.pageCount(total, pageSize)

    /** `true` when a later page has items. */
    public val hasMore: Boolean get() = (page + 1).toLong() * pageSize < total
}

/**
 * Paging helpers.
 *
 * Browsers ask for children page by page; [slice] answers such a request. For very long folders (a show with
 * hundreds of episodes) [chunkIntoFolders] splits the children into browsable sub-folders such as "Episodes 1–25",
 * which keeps every list short in the car.
 */
public object MediaPaging {

    /** The largest page size [slice] serves; browsers that ask for "everything" send `Int.MAX_VALUE`. */
    public const val MAX_PAGE_SIZE: Int = 500

    /**
     * The items of page [page] with [pageSize] items per page. Negative pages count as 0, page sizes below 1 as 1 and
     * above [MAX_PAGE_SIZE] as [MAX_PAGE_SIZE]. A page past the end is empty.
     */
    public fun <T> slice(items: List<T>, page: Int, pageSize: Int): MediaPage<T> {
        val size = pageSize.coerceIn(1, MAX_PAGE_SIZE)
        val index = page.coerceAtLeast(0)
        val from = (index.toLong() * size).coerceAtMost(items.size.toLong()).toInt()
        val to = (from + size).coerceAtMost(items.size)
        return MediaPage(items.subList(from, to).toList(), index, size, items.size)
    }

    /** How many pages of [pageSize] it takes to show [total] items; at least 1. */
    public fun pageCount(total: Int, pageSize: Int): Int {
        require(pageSize >= 1) { "pageSize must be at least 1, was $pageSize" }
        require(total >= 0) { "total must not be negative, was $total" }
        return if (total == 0) 1 else (total + pageSize - 1) / pageSize
    }

    /** The page that holds the item at [index]. */
    public fun pageOf(index: Int, pageSize: Int): Int {
        require(pageSize >= 1) { "pageSize must be at least 1, was $pageSize" }
        require(index >= 0) { "index must not be negative, was $index" }
        return index / pageSize
    }

    /**
     * [folder] with its children split into browsable sub-folders of at most [size] children each, when it has more
     * than [size]. Sub-folder ids are `<folder id>/page-<n>` (n from 1), and [title] names them from the one based
     * positions of their first and last child; by default "1–25". The sub-folders show their children with the
     * folder's playable style and keep the folder's artwork.
     */
    public fun chunkIntoFolders(
        folder: MediaNode,
        size: Int,
        title: (first: Int, last: Int) -> String = { first, last -> "$first–$last" },
    ): MediaNode {
        require(size >= 1) { "size must be at least 1, was $size" }
        if (folder.children.size <= size) return folder
        val pages = folder.children.chunked(size).mapIndexed { index, chunk ->
            val first = index * size + 1
            MediaNode(
                id = "${folder.id}/page-${index + 1}",
                title = title(first, first + chunk.size - 1),
                subtitle = folder.title,
                artworkUri = folder.artworkUri,
                kind = MediaKind.Folder,
                isBrowsable = true,
                browsableStyle = folder.browsableStyle,
                playableStyle = folder.playableStyle,
                children = chunk.map { it.copy(groupTitle = null) },
            )
        }
        return folder.copy(children = pages, browsableStyle = folder.browsableStyle ?: ContentStyle.List)
    }
}
