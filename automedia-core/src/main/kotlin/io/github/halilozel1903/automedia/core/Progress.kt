package io.github.halilozel1903.automedia.core

/**
 * Where the listener stopped in one item.
 *
 * @property positionMs the playback position.
 * @property durationMs the item's length; 0 or less when unknown.
 * @property updatedAtMs when the position was saved (epoch millis), to find the most recently played item.
 */
public data class PlaybackProgress(
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long = 0L,
) {
    /** How much was heard, from 0 to 1; 0 when the duration is unknown. */
    public val fraction: Double
        get() = if (durationMs <= 0L) 0.0 else (positionMs.toDouble() / durationMs).coerceIn(0.0, 1.0)

    /**
     * The completion status: fully played from [FULLY_PLAYED] of the duration on (or within the last
     * [END_MARGIN_MS]), not played below [STARTED_MS], partially played in between.
     */
    public val status: CompletionStatus
        get() = when {
            durationMs > 0L && (fraction >= FULLY_PLAYED || durationMs - positionMs <= END_MARGIN_MS) -> CompletionStatus.FullyPlayed
            positionMs < STARTED_MS -> CompletionStatus.NotPlayed
            else -> CompletionStatus.PartiallyPlayed
        }

    /** Where to resume: the position, or 0 when the item was not started or was played to the end. */
    public val resumePositionMs: Long
        get() = if (status == CompletionStatus.PartiallyPlayed) positionMs else 0L

    public companion object {
        /** The share of the duration from which an item counts as fully played. */
        public const val FULLY_PLAYED: Double = 0.95

        /** An item stopped this close to its end counts as fully played. */
        public const val END_MARGIN_MS: Long = 3_000L

        /** An item stopped before this position counts as not played. */
        public const val STARTED_MS: Long = 1_000L

        /** A finished item. */
        public fun finished(durationMs: Long, updatedAtMs: Long = 0L): PlaybackProgress =
            PlaybackProgress(durationMs.coerceAtLeast(1L), durationMs.coerceAtLeast(1L), updatedAtMs)
    }
}

/**
 * Stores [PlaybackProgress] by [MediaNode.contentKey]. The Android module has one on `SharedPreferences`;
 * [InMemoryProgressStore] keeps it in memory.
 */
public interface ProgressStore {
    public operator fun get(contentKey: String): PlaybackProgress?

    public operator fun set(contentKey: String, progress: PlaybackProgress)

    public fun remove(contentKey: String)

    /** Every stored entry. */
    public fun all(): Map<String, PlaybackProgress>

    /** The key of the most recently updated entry, or `null` when the store is empty. */
    public fun lastPlayed(): String? = all().maxByOrNull { it.value.updatedAtMs }?.key
}

/** A thread-safe [ProgressStore] in memory, optionally seeded with [initial] entries. */
public class InMemoryProgressStore(initial: Map<String, PlaybackProgress> = emptyMap()) : ProgressStore {
    private val entries = LinkedHashMap(initial)

    @Synchronized
    override fun get(contentKey: String): PlaybackProgress? = entries[contentKey]

    @Synchronized
    override fun set(contentKey: String, progress: PlaybackProgress) {
        entries[contentKey] = progress
    }

    @Synchronized
    override fun remove(contentKey: String) {
        entries.remove(contentKey)
    }

    @Synchronized
    override fun all(): Map<String, PlaybackProgress> = LinkedHashMap(entries)
}
