package io.github.halilozel1903.automedia

import android.content.Context
import android.content.SharedPreferences
import io.github.halilozel1903.automedia.core.PlaybackProgress
import io.github.halilozel1903.automedia.core.ProgressStore

/**
 * A [ProgressStore] in [SharedPreferences], so completion status and progress survive restarts. Each entry is stored
 * as `position,duration,updatedAt`.
 */
public class PreferencesProgressStore(
    private val preferences: SharedPreferences,
) : ProgressStore {

    public constructor(context: Context, name: String = DEFAULT_NAME) :
        this(context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE))

    override fun get(contentKey: String): PlaybackProgress? = decode(preferences.getString(contentKey, null))

    override fun set(contentKey: String, progress: PlaybackProgress) {
        preferences.edit().putString(contentKey, "${progress.positionMs},${progress.durationMs},${progress.updatedAtMs}").apply()
    }

    override fun remove(contentKey: String) {
        preferences.edit().remove(contentKey).apply()
    }

    override fun all(): Map<String, PlaybackProgress> =
        preferences.all.mapNotNull { (key, value) -> decode(value as? String)?.let { key to it } }.toMap()

    /** Removes every entry. */
    public fun clear() {
        preferences.edit().clear().apply()
    }

    public companion object {
        public const val DEFAULT_NAME: String = "automedia-progress"

        internal fun decode(value: String?): PlaybackProgress? {
            val parts = value?.split(',') ?: return null
            if (parts.size != 3) return null
            val numbers = parts.map { it.toLongOrNull() ?: return null }
            return PlaybackProgress(numbers[0], numbers[1], numbers[2])
        }
    }
}
