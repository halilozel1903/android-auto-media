package io.github.halilozel1903.automedia.core

/**
 * Answers a search from the car (voice or keyboard). Set one with `search { query, tree -> ... }` in [mediaTree].
 *
 * Results are shown as a list; give them [MediaNode.groupTitle]s to show them in sections (keep each section's
 * results together).
 */
public fun interface MediaSearch {

    /** The results for [query] (trimmed, never blank) in [tree]. */
    public fun search(query: String, tree: MediaTree): List<MediaNode>

    public companion object {
        /** The default search: see [TextSearch]. */
        public val Default: MediaSearch = TextSearch()
    }
}

/**
 * A text search over the tree. Every word of the query must appear (ignoring case and accents) in the node's title,
 * subtitle, artist or album. Results are ranked: title starts with the query, then a title word starts with it, then
 * the title contains it, then any other match.
 *
 * Results are grouped under the title of the tab they come from ("Podcasts", "Music"), in tab order. A node that
 * appears in several places (same [MediaNode.contentKey]) is listed once. Tabs and the root are never results.
 *
 * @param includeBrowsable also return browsable nodes (shows, albums) whose title matches.
 * @param groupByTab set each result's group title to its tab's title.
 * @param limit the most results to return.
 */
public class TextSearch(
    private val includeBrowsable: Boolean = true,
    private val groupByTab: Boolean = true,
    private val limit: Int = 50,
) : MediaSearch {

    override fun search(query: String, tree: MediaTree): List<MediaNode> {
        val needle = normalize(query)
        val words = needle.split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val tabIds = tree.tabs.map { it.id }.toSet()

        data class Hit(val node: MediaNode, val tabIndex: Int, val rank: Int, val order: Int)

        // One hit per content key; the node whose id is the content key wins over shortcuts to it.
        val hits = LinkedHashMap<String, Hit>()
        tree.flatten().forEachIndexed { order, node ->
            if (node.id == tree.root.id || node.id in tabIds) return@forEachIndexed
            if (!node.isPlayable && !(includeBrowsable && node.isBrowsable)) return@forEachIndexed
            val title = normalize(node.title)
            val haystack = if (node.isPlayable) {
                listOfNotNull(node.title, node.subtitle, node.artist, node.albumTitle).joinToString(" ") { normalize(it) }
            } else {
                title
            }
            if (!words.all { it in haystack }) return@forEachIndexed
            val existing = hits[node.contentKey]
            if (existing != null && (existing.node.id == node.contentKey || node.id != node.contentKey)) return@forEachIndexed
            val rank = when {
                title.startsWith(needle) -> 0
                title.split(' ').any { it.startsWith(needle) } -> 1
                needle in title -> 2
                else -> 3
            }
            val tab = tree.tabOf(node.id)
            hits[node.contentKey] = Hit(node, tree.tabs.indexOf(tab).coerceAtLeast(0), rank, order)
        }
        return hits.values
            .sortedWith(compareBy<Hit>({ if (groupByTab) it.tabIndex else 0 }, { it.rank }, { it.order }))
            .take(limit)
            .map { hit ->
                val group = if (groupByTab) tree.tabOf(hit.node.id)?.title else hit.node.groupTitle
                hit.node.copy(groupTitle = group, children = emptyList())
            }
    }

    internal companion object {
        private val marks = Regex("\\p{Mn}+")
        private val separators = Regex("[^\\p{L}\\p{N}]+")

        fun normalize(text: String): String =
            java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
                .replace(marks, "")
                .lowercase()
                .replace(separators, " ")
                .trim()
    }
}
