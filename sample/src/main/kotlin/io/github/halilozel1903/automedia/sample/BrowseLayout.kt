package io.github.halilozel1903.automedia.sample

import io.github.halilozel1903.automedia.core.CompletionStatus
import io.github.halilozel1903.automedia.core.ContentStyle

/**
 * One child as the phone screen shows it, read back from the Media3 item the service sent (see [LibraryClient]),
 * so the phone shows exactly what Android Auto receives.
 */
data class BrowseEntry(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val artworkUri: String? = null,
    val isBrowsable: Boolean = false,
    val isPlayable: Boolean = false,
    val groupTitle: String? = null,
    val singleItemStyle: ContentStyle? = null,
    val completion: CompletionStatus? = null,
    val progress: Double? = null,
    val isExplicit: Boolean = false,
    val isDownloaded: Boolean = false,
    val durationMs: Long? = null,
)

/** The content style hints in effect for a folder: its own, falling back to the library root's. */
data class StyleHints(val browsable: ContentStyle? = null, val playable: ContentStyle? = null) {
    /** These hints, with [fallback]'s where these have none. */
    fun orElse(fallback: StyleHints): StyleHints = StyleHints(browsable ?: fallback.browsable, playable ?: fallback.playable)
}

/** A run of children with one group title and one layout. [showHeader] is false when it continues the group above. */
data class BrowseSection(
    val groupTitle: String?,
    val style: ContentStyle,
    val entries: List<BrowseEntry>,
    val showHeader: Boolean,
)

/**
 * How the phone lays out a folder from the content style hints, following Android Auto's rules: an item's own single
 * item hint wins; otherwise browsable children use the folder's browsable hint and playable children its playable
 * hint, each falling back to the root's, then to a list.
 */
object BrowseLayout {

    fun styleOf(entry: BrowseEntry, hints: StyleHints): ContentStyle =
        entry.singleItemStyle ?: (if (entry.isBrowsable) hints.browsable else hints.playable) ?: ContentStyle.List

    /** Consecutive children with the same group title and layout form a section. */
    fun sections(entries: List<BrowseEntry>, hints: StyleHints): List<BrowseSection> {
        val sections = mutableListOf<BrowseSection>()
        for (entry in entries) {
            val style = styleOf(entry, hints)
            val last = sections.lastOrNull()
            if (last != null && last.groupTitle == entry.groupTitle && last.style == style) {
                sections[sections.lastIndex] = last.copy(entries = last.entries + entry)
            } else {
                val continues = last != null && last.groupTitle == entry.groupTitle
                sections += BrowseSection(entry.groupTitle, style, listOf(entry), showHeader = entry.groupTitle != null && !continues)
            }
        }
        return sections
    }

    /** "0:42", or "1:02:05" for an hour or more. */
    fun time(ms: Long): String {
        val total = (ms.coerceAtLeast(0L) / 1_000L)
        val hours = total / 3_600
        val minutes = (total % 3_600) / 60
        val seconds = total % 60
        return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(minutes, seconds)
    }

    /** "12 s left" for a partially played entry with a duration, or `null`. */
    fun timeLeft(entry: BrowseEntry): String? {
        val duration = entry.durationMs ?: return null
        val progress = entry.progress ?: return null
        if (entry.completion != CompletionStatus.PartiallyPlayed) return null
        val left = ((1.0 - progress) * duration / 1_000.0).toLong().coerceAtLeast(1L)
        return if (left >= 60) "${left / 60} min left" else "$left s left"
    }
}
