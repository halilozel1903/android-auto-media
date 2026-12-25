package io.github.halilozel1903.automedia.sample

/**
 * The sample's bundled demo content: invented podcasts, albums and tracks. None of it is real; the audio is a short
 * tone sequence the app synthesizes ([DemoAudio]) and the art is drawn by the app ([DemoArt]). Durations are the real
 * lengths of those generated clips.
 */
object DemoCatalog {

    /** Where an episode starts out, so the browse tree shows every completion state. */
    sealed interface Listened {
        data object New : Listened

        data class Partly(val fraction: Double) : Listened

        data object Done : Listened
    }

    data class Episode(
        val id: String,
        val number: Int,
        val title: String,
        val seconds: Int,
        val listened: Listened = Listened.New,
        val downloaded: Boolean = false,
    )

    data class Show(
        val id: String,
        val title: String,
        val host: String,
        val blurb: String,
        val hue: Float,
        val episodes: List<Episode>,
    )

    data class Track(val id: String, val title: String, val seconds: Int, val explicit: Boolean = false)

    data class Album(
        val id: String,
        val title: String,
        val artist: String,
        val year: Int,
        val hue: Float,
        val tracks: List<Track>,
        val downloaded: Boolean = false,
    )

    /** A music genre, shown as a category tile with a [glyph] icon. */
    data class Genre(val id: String, val title: String, val glyph: Glyph, val albums: List<Album>)

    enum class Glyph { Waves, Note, Moon, Sun }

    // Declared before [shows], which uses it while the object initializes.
    private val walks = listOf("Dune Path", "Old Quarry", "Ridge Line", "Salt Marsh", "Pine Hollow", "River Bend")

    val shows: List<Show> = listOf(
        Show(
            id = "show-harbor",
            title = "Harbor Hours",
            host = "Demo Studio",
            blurb = "Stories from a small working harbor.",
            hue = 205f,
            episodes = listOf(
                Episode("ep-harbor-1", 1, "The Night Ferry", 42, Listened.Done, downloaded = true),
                Episode("ep-harbor-2", 2, "Low Tide Market", 38, Listened.Partly(0.4), downloaded = true),
                Episode("ep-harbor-3", 3, "Fog Signals", 45),
                Episode("ep-harbor-4", 4, "Rope and Knots", 36),
                Episode("ep-harbor-5", 5, "Lighthouse Keepers", 48),
            ),
        ),
        Show(
            id = "show-engines",
            title = "Small Engines",
            host = "Demo Studio",
            blurb = "Fixing the things that hum.",
            hue = 28f,
            episodes = listOf(
                Episode("ep-engines-1", 1, "Two Strokes", 40, Listened.Partly(0.7)),
                Episode("ep-engines-2", 2, "The Carburetor Whisperer", 44),
                Episode("ep-engines-3", 3, "Spark and Timing", 37),
                Episode("ep-engines-4", 4, "Winter Storage", 33),
            ),
        ),
        Show(
            id = "show-kitchen",
            title = "Night Kitchen",
            host = "Demo Studio",
            blurb = "Cooking after the late shift.",
            hue = 330f,
            episodes = listOf(
                Episode("ep-kitchen-1", 1, "Midnight Noodles", 39, Listened.Done),
                Episode("ep-kitchen-2", 2, "Bread at Dawn", 41, Listened.Done),
                Episode("ep-kitchen-3", 3, "One Pan Suppers", 46, Listened.Partly(0.2)),
                Episode("ep-kitchen-4", 4, "Soup for Four", 35),
            ),
        ),
        Show(
            id = "show-field",
            title = "Field Notes",
            host = "Demo Studio",
            blurb = "Short walks, recorded. Thirty of them, split into pages.",
            hue = 140f,
            episodes = (1..30).map { number ->
                Episode("ep-field-$number", number, "Walk $number: ${walks[(number - 1) % walks.size]}", 20 + number % 7)
            },
        ),
    )

    val genres: List<Genre> = listOf(
        Genre(
            "genre-ambient",
            "Ambient",
            Glyph.Waves,
            listOf(
                Album(
                    "album-tidepools",
                    "Tidepools",
                    "The Quiet Coast",
                    2024,
                    190f,
                    listOf(
                        Track("track-tidepools-1", "Slow Water", 34),
                        Track("track-tidepools-2", "Salt Glass", 31),
                        Track("track-tidepools-3", "Kelp Forest", 36),
                        Track("track-tidepools-4", "Undertow", 29),
                    ),
                    downloaded = true,
                ),
                Album(
                    "album-northlight",
                    "North Light",
                    "Glasshouse Choir",
                    2025,
                    250f,
                    listOf(
                        Track("track-northlight-1", "First Snow", 33),
                        Track("track-northlight-2", "Aurora Study", 38),
                        Track("track-northlight-3", "Polar Night", 30),
                    ),
                ),
            ),
        ),
        Genre(
            "genre-jazz",
            "Jazz",
            Glyph.Note,
            listOf(
                Album(
                    "album-bluehour",
                    "Blue Hour",
                    "Harbor Street Trio",
                    2023,
                    222f,
                    listOf(
                        Track("track-bluehour-1", "Streetlights", 37),
                        Track("track-bluehour-2", "Last Tram", 35),
                        Track("track-bluehour-3", "Corner Booth", 32),
                        Track("track-bluehour-4", "Rain on Brass", 39),
                    ),
                ),
            ),
        ),
        Genre(
            "genre-lofi",
            "Lo-fi",
            Glyph.Moon,
            listOf(
                Album(
                    "album-lateshift",
                    "Late Shift",
                    "Tape Hiss Club",
                    2025,
                    285f,
                    listOf(
                        Track("track-lateshift-1", "Clocking In", 30),
                        Track("track-lateshift-2", "Up All Night", 33, explicit = true),
                        Track("track-lateshift-3", "Vending Machine Glow", 31),
                        Track("track-lateshift-4", "No Sleep Till Six", 34, explicit = true),
                        Track("track-lateshift-5", "Clocking Out", 28),
                    ),
                ),
            ),
        ),
        Genre(
            "genre-synth",
            "Synthwave",
            Glyph.Sun,
            listOf(
                Album(
                    "album-overdrive",
                    "Coastline Overdrive",
                    "Neon Pier",
                    2024,
                    315f,
                    listOf(
                        Track("track-overdrive-1", "Ignition", 32),
                        Track("track-overdrive-2", "Highway at Dusk", 37, explicit = true),
                        Track("track-overdrive-3", "Pier Lights", 35),
                    ),
                ),
            ),
        ),
    )

    val albums: List<Album> get() = genres.flatMap { it.albums }

    /** Every playable item's id with its clip length, for [DemoAudio]. */
    val clipSeconds: Map<String, Int> by lazy {
        shows.flatMap { show -> show.episodes.map { it.id to it.seconds } }.toMap() +
            albums.flatMap { album -> album.tracks.map { it.id to it.seconds } }.toMap()
    }

    /** What the artwork for an art key looks like, or `null` for an unknown key. */
    fun artSpec(key: String): ArtSpec? {
        shows.firstOrNull { it.id == key }?.let { return ArtSpec.Cover(it.title, it.hue, rings = true) }
        albums.firstOrNull { it.id == key }?.let { return ArtSpec.Cover(it.title, it.hue, rings = false) }
        genres.firstOrNull { it.id == key }?.let { return ArtSpec.Icon(it.glyph) }
        return null
    }

    /** How [DemoArt] draws an art key. */
    sealed interface ArtSpec {
        /** A colored cover with the title's initials. */
        data class Cover(val title: String, val hue: Float, val rings: Boolean) : ArtSpec

        /** A white category icon on a transparent background, tinted by the car. */
        data class Icon(val glyph: Glyph) : ArtSpec
    }
}
