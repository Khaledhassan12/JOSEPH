package com.khaledhassan.joseph.announcements

import android.content.Context
import androidx.core.content.edit
import com.khaledhassan.joseph.Prefs
import org.json.JSONArray

/**
 * What the app remembers about the messages between one look and the next: the
 * last answer that arrived, which messages it has already told the user about,
 * which notices are in the shade, and when it last got an answer.
 *
 * IN THE ONE PREFERENCES FILE (Prefs), as every setting is, and under names of
 * its own - PreferencesInventoryTest holds them, because a renamed key loses
 * what it stored on every phone that updates.
 *
 * THE LAST GOOD COPY IS KEPT. A look that fails changes nothing, and a phone
 * that has not reached the network since it was last on still knows what was
 * said - which is what lets a notice for a message that has expired since come
 * down without a fresh answer (AnnouncementCheck).
 */
internal object AnnouncementStore {

    /** The last answer that arrived, exactly as the database sent it. */
    private const val KEY_CACHE = "announcements_cache"

    /** The messages already announced, as slug@updatedAt (Announcement.key). */
    private const val KEY_TOLD = "announcements_told"

    /** The messages whose notice is in the shade, by slug: what a look takes
     *  down when the message is gone. */
    private const val KEY_SHOWN = "announcements_shown"

    /** When a look last got an answer. */
    private const val KEY_CHECKED_AT = "announcements_checked_at"

    /** The most the last answer may take in preferences: twenty messages of
     *  the longest the table allows is about this, and a copy that grew past
     *  it would be a table that had stopped being messages. */
    private const val CACHE_LONGEST = 64 * 1024

    fun cached(context: Context): String? =
        Prefs.of(context).getString(KEY_CACHE, null)?.takeIf { it.isNotBlank() }

    fun cache(context: Context, raw: String) {
        if (raw.length > CACHE_LONGEST) return
        Prefs.of(context).edit { putString(KEY_CACHE, raw) }
    }

    fun told(context: Context): Set<String> = strings(context, KEY_TOLD)

    fun told(context: Context, keys: Set<String>) = putStrings(context, KEY_TOLD, keys)

    fun shown(context: Context): Set<String> = strings(context, KEY_SHOWN)

    fun shown(context: Context, slugs: Set<String>) = putStrings(context, KEY_SHOWN, slugs)

    fun checkedAt(context: Context): Long = Prefs.of(context).getLong(KEY_CHECKED_AT, 0L)

    fun checked(context: Context, at: Long) = Prefs.of(context).edit { putLong(KEY_CHECKED_AT, at) }

    private fun strings(context: Context, key: String): Set<String> {
        val stored = Prefs.of(context).getString(key, null) ?: return emptySet()
        return runCatching {
            val array = JSONArray(stored)
            (0 until array.length()).mapNotNull { array.optString(it).takeIf(String::isNotBlank) }.toSet()
        }.getOrDefault(emptySet())
    }

    private fun putStrings(context: Context, key: String, values: Set<String>) {
        val array = JSONArray()
        for (value in values) array.put(value)
        Prefs.of(context).edit { putString(key, array.toString()) }
    }
}
