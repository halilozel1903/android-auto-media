package io.github.halilozel1903.automedia.sample

/**
 * Screenshot scenes, picked with the `scene` intent extra. Each opens a fixed place in the browse tree the service
 * serves; taps can't be timed reliably through adb.
 *
 * @property tab the root tab to select.
 * @property path folders to open below the tab, top last.
 */
enum class Scene(
    val key: String,
    val tab: String,
    val path: List<String> = emptyList(),
    val searchQuery: String? = null,
    val nowPlaying: String? = null,
) {
    Home("home", DemoTree.HOME),
    Podcasts("podcasts", DemoTree.PODCASTS),
    Show("show", DemoTree.PODCASTS, listOf("show-harbor")),
    Paging("paging", DemoTree.PODCASTS, listOf("show-field")),
    Music("music", DemoTree.MUSIC),
    Album("album", DemoTree.MUSIC, listOf("genre-lofi", "album-lateshift")),
    Search("search", DemoTree.HOME, searchQuery = "night"),
    NowPlaying("nowplaying", DemoTree.HOME, nowPlaying = "ep-harbor-2"),
    ;

    companion object {
        fun from(key: String?): Scene? = entries.firstOrNull { it.key == key }
    }
}
