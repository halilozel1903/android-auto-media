package io.github.halilozel1903.automedia.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ValidationTest {

    private fun tree(vararg tabs: MediaNode) = MediaTree(MediaNode("root", "Root", isBrowsable = true, children = tabs.toList()))

    private fun folder(id: String, vararg children: MediaNode) = MediaNode(id, id.uppercase(), isBrowsable = true, children = children.toList())

    private fun item(id: String, groupTitle: String? = null) = MediaNode(id, id.uppercase(), isPlayable = true, groupTitle = groupTitle)

    @Test
    fun theSampleTreeHasNoIssues() {
        assertEquals(emptyList(), TestTrees.podcastApp().validate())
    }

    @Test
    fun tabsMustBeBrowsable() {
        val issues = tree(folder("a", item("x")), item("b")).validate()
        assertEquals(listOf<TreeIssue>(TreeIssue.TabNotBrowsable("b")), issues)
    }

    @Test
    fun customTabLimit() {
        val issues = tree(folder("a", item("x")), folder("b", item("y")), folder("c", item("z"))).validate(MediaTreeLimits(maxTabs = 2))
        assertEquals(listOf<TreeIssue>(TreeIssue.TooManyTabs(3, 2)), issues)
    }

    @Test
    fun nodesNeedATitleAndSomethingToDo() {
        val issues = tree(folder("a", MediaNode("x", " ", isPlayable = true), MediaNode("y", "Y"))).validate()
        assertEquals(listOf<TreeIssue>(TreeIssue.BlankTitle("x"), TreeIssue.NotActionable("y")), issues)
    }

    @Test
    fun blankIdsAreReported() {
        val issues = tree(folder("a", MediaNode("", "Nameless", isPlayable = true))).validate()
        assertEquals(listOf<TreeIssue>(TreeIssue.BlankId("a")), issues)
    }

    @Test
    fun playableNodesWithChildrenAreReported() {
        val issues = tree(folder("a", MediaNode("x", "X", isPlayable = true, children = listOf(item("y"))))).validate()
        assertEquals(listOf<TreeIssue>(TreeIssue.ChildrenOfPlayable("x")), issues)
    }

    @Test
    fun progressNeedsThePartialStatusAndARange() {
        val issues = tree(
            folder(
                "a",
                MediaNode("x", "X", isPlayable = true, progress = 0.4),
                MediaNode("y", "Y", isPlayable = true, progress = 1.4, completion = CompletionStatus.PartiallyPlayed),
                MediaNode("z", "Z", isBrowsable = true, completion = CompletionStatus.FullyPlayed, children = listOf(item("w"))),
            ),
        ).validate()
        assertEquals(
            listOf<TreeIssue>(TreeIssue.InvalidProgress("x", 0.4), TreeIssue.InvalidProgress("y", 1.4), TreeIssue.CompletionOnFolder("z")),
            issues,
        )
    }

    @Test
    fun splitGroupsAreWarnings() {
        val issues = tree(folder("a", item("x", "New"), item("y", "Old"), item("z", "New"))).validate()
        assertEquals(listOf<TreeIssue>(TreeIssue.SplitGroup("a", "New")), issues)
        assertEquals(TreeIssue.Severity.Warning, issues.single().severity)
    }

    @Test
    fun artworkMustBeAContentOrResourceUri() {
        val ok = MediaNode("x", "X", isPlayable = true, artworkUri = "android.resource://pkg/drawable/art")
        val web = MediaNode("y", "Y", isPlayable = true, artworkUri = "https://example.com/art.png")
        val issues = tree(folder("a", ok, web)).validate()
        assertEquals(listOf<TreeIssue>(TreeIssue.UnsupportedArtwork("y", "https://example.com/art.png")), issues)
    }

    @Test
    fun emptyFoldersAreWarnings() {
        val issues = tree(folder("a")).validate()
        assertEquals(listOf<TreeIssue>(TreeIssue.EmptyFolder("a")), issues)
    }

    @Test
    fun warningsDoNotStopTheDsl() {
        val tree = mediaTree { tab("a", "A") { playable("x", "X") { artworkUri = "https://example.com/x.png" } } }
        assertTrue(tree.validate().all { it.severity == TreeIssue.Severity.Warning })
    }

    @Test
    fun exceptionListsEveryError() {
        val error = MediaTreeException(listOf(TreeIssue.BlankTitle("x"), TreeIssue.NotActionable("y")))
        assertTrue(error.message!!.contains("\"x\" has a blank title"))
        assertTrue(error.message!!.contains("\"y\" is neither browsable nor playable"))
    }
}
