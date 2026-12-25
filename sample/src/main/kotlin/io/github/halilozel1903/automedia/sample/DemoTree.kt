package io.github.halilozel1903.automedia.sample

import io.github.halilozel1903.automedia.core.ContentStyle
import io.github.halilozel1903.automedia.core.MediaKind
import io.github.halilozel1903.automedia.core.MediaNode
import io.github.halilozel1903.automedia.core.MediaTree
import io.github.halilozel1903.automedia.core.mediaTree

/**
 * The browse tree of the sample, built with the android-auto-media DSL from [DemoCatalog]. [PlaybackService] serves
 * it to Android Auto and to the app's own phone screen.
 *
 * Four tabs:
 *
 * - **Home**: "Continue listening" (partially played episodes, with progress), "New episodes" and "Fresh albums"
 *   (grid tiles), all shortcuts to nodes in the other tabs.
 * - **Podcasts**: a grid of shows; each show lists its episodes with completion status. Field Notes has 30 episodes,
 *   split into pages of 10.
 * - **Music**: genres as a category grid, albums as a grid, tracks as a list with explicit badges.
 * - **Downloads**: what is marked downloaded, with the downloaded badge.
 *
 * @param artUri the artwork uri of an art key (a show, album or genre id).
 * @param audioUri the audio uri of a playable id.
 */
object DemoTree {

    const val HOME = "home"
    const val PODCASTS = "podcasts"
    const val MUSIC = "music"
    const val DOWNLOADS = "downloads"

    fun build(artUri: (String) -> String, audioUri: (String) -> String): MediaTree {
        // The Podcasts and Music tabs first: Home and Downloads link to their nodes.
        val library = mediaTree {
            tab(PODCASTS, "Podcasts") {
                style(browsable = ContentStyle.Grid, playable = ContentStyle.List)
                for (show in DemoCatalog.shows) {
                    browsable(show.id, show.title, MediaKind.Podcast) {
                        subtitle = show.host
                        description = show.blurb
                        artworkUri = artUri(show.id)
                        style(browsable = ContentStyle.List, playable = ContentStyle.List)
                        if (show.episodes.size > EPISODES_PER_PAGE) {
                            paginate(EPISODES_PER_PAGE) { first, last -> "Episodes $first–$last" }
                        }
                        for (episode in show.episodes) {
                            playable(episode.id, episode.title, MediaKind.PodcastEpisode) {
                                subtitle = "Episode ${episode.number} · ${duration(episode.seconds)}"
                                artist = show.title
                                albumTitle = show.title
                                artworkUri = artUri(show.id)
                                durationMs = episode.seconds * 1_000L
                                mediaUri = audioUri(episode.id)
                                mimeType = DemoAudio.MIME_TYPE
                                downloaded = episode.downloaded
                                when (val listened = episode.listened) {
                                    DemoCatalog.Listened.New -> notPlayed()
                                    is DemoCatalog.Listened.Partly -> progress(listened.fraction)
                                    DemoCatalog.Listened.Done -> played()
                                }
                            }
                        }
                    }
                }
            }
            tab(MUSIC, "Music") {
                style(browsable = ContentStyle.CategoryGrid)
                for (genre in DemoCatalog.genres) {
                    browsable(genre.id, genre.title, MediaKind.Genre) {
                        artworkUri = artUri(genre.id)
                        style(browsable = ContentStyle.Grid, playable = ContentStyle.List)
                        for (album in genre.albums) {
                            browsable(album.id, album.title, MediaKind.Album) {
                                playable = true
                                subtitle = album.artist
                                artist = album.artist
                                description = "${album.year} · ${album.tracks.size} tracks"
                                artworkUri = artUri(album.id)
                                downloaded = album.downloaded
                                style(playable = ContentStyle.List)
                                for (track in album.tracks) {
                                    playable(track.id, track.title, MediaKind.Music) {
                                        subtitle = album.artist
                                        artist = album.artist
                                        albumTitle = album.title
                                        artworkUri = artUri(album.id)
                                        durationMs = track.seconds * 1_000L
                                        mediaUri = audioUri(track.id)
                                        mimeType = DemoAudio.MIME_TYPE
                                        explicit = track.explicit
                                        downloaded = album.downloaded
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        fun node(id: String): MediaNode = requireNotNull(library.node(id)) { "No node $id" }
        val episodes = DemoCatalog.shows.flatMap { it.episodes }

        return mediaTree {
            style(browsable = ContentStyle.Grid, playable = ContentStyle.List)
            tab(HOME, "Home") {
                group("Continue listening") {
                    episodes.filter { it.listened is DemoCatalog.Listened.Partly }.forEach { shortcut("home-continue-${it.id}", node(it.id)) }
                }
                group("New episodes") {
                    DemoCatalog.shows.take(3).forEach { show ->
                        show.episodes.firstOrNull { it.listened == DemoCatalog.Listened.New }?.let { shortcut("home-new-${it.id}", node(it.id)) }
                    }
                }
                group("Fresh albums") {
                    DemoCatalog.albums.sortedByDescending { it.year }.take(4).forEach { shortcut("home-album-${it.id}", node(it.id)) }
                }
            }
            tab(node(PODCASTS))
            tab(node(MUSIC))
            tab(DOWNLOADS, "Downloads") {
                style(browsable = ContentStyle.List, playable = ContentStyle.List)
                group("Episodes") {
                    episodes.filter { it.downloaded }.forEach { shortcut("downloads-${it.id}", node(it.id)) }
                }
                group("Albums") {
                    DemoCatalog.albums.filter { it.downloaded }.forEach { shortcut("downloads-${it.id}", node(it.id)) }
                }
            }
        }
    }

    /** "0:42". */
    fun duration(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

    private const val EPISODES_PER_PAGE = 10
}
