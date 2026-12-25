package io.github.halilozel1903.automedia.core

/**
 * Limits a tree is checked against.
 *
 * @property maxTabs the most root children shown as tabs. Android Auto shows up to four.
 * @property artworkSchemes uri schemes Android Auto loads artwork from; other schemes give a warning.
 */
public data class MediaTreeLimits(
    val maxTabs: Int = 4,
    val artworkSchemes: Set<String> = setOf("content", "android.resource"),
) {
    init {
        require(maxTabs >= 1) { "maxTabs must be at least 1, was $maxTabs" }
    }
}

/** A problem [MediaTree.validate] found. [Severity.Error]s make [mediaTree] throw. */
public sealed class TreeIssue(public val severity: Severity, public val message: String) {

    public enum class Severity { Error, Warning }

    /** More root children than the car shows as tabs. */
    public data class TooManyTabs(val count: Int, val max: Int) :
        TreeIssue(Severity.Error, "The root has $count tabs; Android Auto shows at most $max")

    /** A root child is not browsable, so Android Auto can't show the root as tabs. */
    public data class TabNotBrowsable(val id: String) :
        TreeIssue(Severity.Error, "Tab \"$id\" is not browsable; every root child must be browsable to show as a tab")

    /** Media ids used by more than one node (reported by [mediaTree]; a [MediaTree] can't be built with them). */
    public data class DuplicateIds(val detail: String) : TreeIssue(Severity.Error, detail)

    /** A node with an empty media id. */
    public data class BlankId(val parentId: String?) :
        TreeIssue(Severity.Error, "A child of \"${parentId ?: "the root"}\" has a blank media id")

    /** A node without a title. */
    public data class BlankTitle(val id: String) : TreeIssue(Severity.Error, "\"$id\" has a blank title")

    /** A node that is neither browsable nor playable: browsers can't do anything with it. */
    public data class NotActionable(val id: String) :
        TreeIssue(Severity.Error, "\"$id\" is neither browsable nor playable")

    /** A playable, not browsable node with children that no browser will ever ask for. */
    public data class ChildrenOfPlayable(val id: String) :
        TreeIssue(Severity.Error, "\"$id\" has children but is not browsable")

    /** Progress outside 0..1, or progress without the partially played status. */
    public data class InvalidProgress(val id: String, val progress: Double) :
        TreeIssue(Severity.Error, "\"$id\" has progress $progress; it must be within 0..1 and the node partially played")

    /** A completion status on a node that can't be played. */
    public data class CompletionOnFolder(val id: String) :
        TreeIssue(Severity.Error, "\"$id\" has a completion status but is not playable")

    /** Nodes with the same group title that are not next to each other; the car would show the header twice. */
    public data class SplitGroup(val parentId: String, val groupTitle: String) :
        TreeIssue(Severity.Warning, "Group \"$groupTitle\" under \"$parentId\" is split; keep its items together")

    /** Artwork with a uri scheme Android Auto doesn't load. */
    public data class UnsupportedArtwork(val id: String, val uri: String) :
        TreeIssue(Severity.Warning, "\"$id\" has artwork $uri; Android Auto only loads content:// and android.resource:// uris")

    /** A browsable node without children: the car shows an empty screen. */
    public data class EmptyFolder(val id: String) : TreeIssue(Severity.Warning, "\"$id\" has no children")

    override fun toString(): String = "${severity.name}: $message"
}

/** Thrown by [mediaTree] when the tree has [TreeIssue.Severity.Error]s. */
public class MediaTreeException(public val issues: List<TreeIssue>) :
    IllegalArgumentException("Invalid media tree:\n" + issues.joinToString("\n") { "- ${it.message}" })

internal object TreeValidation {

    fun validate(tree: MediaTree, limits: MediaTreeLimits): List<TreeIssue> {
        val issues = mutableListOf<TreeIssue>()
        val tabs = tree.tabs
        if (tabs.size > limits.maxTabs) issues += TreeIssue.TooManyTabs(tabs.size, limits.maxTabs)
        tabs.filterNot { it.isBrowsable }.forEach { issues += TreeIssue.TabNotBrowsable(it.id) }

        fun visit(node: MediaNode, parent: MediaNode?) {
            if (node.id.isBlank()) issues += TreeIssue.BlankId(parent?.id)
            if (parent != null) {
                if (node.title.isBlank()) issues += TreeIssue.BlankTitle(node.id)
                if (!node.isBrowsable && !node.isPlayable) issues += TreeIssue.NotActionable(node.id)
            }
            if (!node.isBrowsable && node.children.isNotEmpty()) issues += TreeIssue.ChildrenOfPlayable(node.id)
            if (node.isBrowsable && node.children.isEmpty() && parent != null) issues += TreeIssue.EmptyFolder(node.id)
            node.progress?.let { progress ->
                if (progress !in 0.0..1.0 || progress.isNaN() || node.completion != CompletionStatus.PartiallyPlayed) {
                    issues += TreeIssue.InvalidProgress(node.id, progress)
                }
            }
            if (node.completion != null && !node.isPlayable) issues += TreeIssue.CompletionOnFolder(node.id)
            node.artworkUri?.let { uri ->
                val scheme = uri.substringBefore(':', missingDelimiterValue = "").lowercase()
                if (scheme !in limits.artworkSchemes) issues += TreeIssue.UnsupportedArtwork(node.id, uri)
            }
            splitGroups(node.children).forEach { issues += TreeIssue.SplitGroup(node.id, it) }
            node.children.forEach { visit(it, node) }
        }
        visit(tree.root, null)
        return issues
    }

    /** Group titles that appear in more than one run of consecutive children. */
    fun splitGroups(children: List<MediaNode>): List<String> {
        val seen = mutableSetOf<String>()
        val split = linkedSetOf<String>()
        var previous: String? = null
        for (child in children) {
            val title = child.groupTitle
            if (title != null && title != previous) {
                if (!seen.add(title)) split += title
            }
            previous = title
        }
        return split.toList()
    }
}
