package io.github.halilozel1903.automedia.sample

import io.github.halilozel1903.automedia.core.CompletionStatus
import io.github.halilozel1903.automedia.core.ContentStyle
import org.junit.Test
import kotlin.test.assertEquals

class BrowseLayoutTest {

    private fun folder(id: String, group: String? = null) = BrowseEntry(id, id, isBrowsable = true, groupTitle = group)

    private fun item(id: String, group: String? = null) = BrowseEntry(id, id, isPlayable = true, groupTitle = group)

    @Test
    fun stylesFollowTheHints() {
        val hints = StyleHints(browsable = ContentStyle.Grid, playable = ContentStyle.List)
        assertEquals(ContentStyle.Grid, BrowseLayout.styleOf(folder("a"), hints))
        assertEquals(ContentStyle.List, BrowseLayout.styleOf(item("b"), hints))
        assertEquals(ContentStyle.CategoryList, BrowseLayout.styleOf(item("c").copy(singleItemStyle = ContentStyle.CategoryList), hints))
        assertEquals(ContentStyle.List, BrowseLayout.styleOf(folder("d"), StyleHints()))
    }

    @Test
    fun folderHintsFallBackToTheRoot() {
        val merged = StyleHints(playable = ContentStyle.Grid).orElse(StyleHints(ContentStyle.CategoryGrid, ContentStyle.List))
        assertEquals(StyleHints(ContentStyle.CategoryGrid, ContentStyle.Grid), merged)
    }

    @Test
    fun sectionsSplitByGroupAndLayout() {
        val hints = StyleHints(browsable = ContentStyle.Grid, playable = ContentStyle.List)
        val sections = BrowseLayout.sections(
            listOf(item("1", "New"), item("2", "New"), folder("3", "New"), folder("4", "Albums"), item("5")),
            hints,
        )
        assertEquals(listOf("New", "New", "Albums", null), sections.map { it.groupTitle })
        assertEquals(listOf(ContentStyle.List, ContentStyle.Grid, ContentStyle.Grid, ContentStyle.List), sections.map { it.style })
        assertEquals(listOf(true, false, true, false), sections.map { it.showHeader })
        assertEquals(listOf(2, 1, 1, 1), sections.map { it.entries.size })
    }

    @Test
    fun timesAndTimeLeft() {
        assertEquals("0:42", BrowseLayout.time(42_000))
        assertEquals("1:02:05", BrowseLayout.time(3_725_000))
        val partly = item("x").copy(completion = CompletionStatus.PartiallyPlayed, progress = 0.5, durationMs = 40_000)
        assertEquals("20 s left", BrowseLayout.timeLeft(partly))
        assertEquals("1 min left", BrowseLayout.timeLeft(partly.copy(durationMs = 150_000)))
        assertEquals(null, BrowseLayout.timeLeft(item("y")))
    }
}
