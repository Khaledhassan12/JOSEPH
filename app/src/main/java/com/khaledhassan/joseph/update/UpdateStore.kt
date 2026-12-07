package com.khaledhassan.joseph.update

import android.content.Context
import androidx.core.content.edit
import com.khaledhassan.joseph.Prefs
import org.json.JSONArray
import org.json.JSONObject

/**
 * What the app remembers about updates between one look and the next: the
 * release it last found, whether it already told the user about it, and where
 * a download got to.
 *
 * IN THE ONE PREFERENCES FILE (Prefs), as every setting is, and under names of
 * its own - PreferencesInventoryTest holds them, because a renamed key loses
 * what it stored on every phone that updates.
 *
 * THE RELEASE IS STORED, NOT JUST ITS NUMBER. The sheet has to draw the notes,
 * the size and the date on a phone with no network, and a check that failed
 * must not empty a sheet that was filled a minute ago.
 */
internal object UpdateStore {

    /** Automatic checks are on unless switched off: the point of the feature
     *  is that the user hears about a new version without asking. */
    private const val KEY_AUTO = "update_check_auto"

    /** When a check last got an answer, for the once-an-hour app-open check. */
    private const val KEY_CHECKED_AT = "update_checked_at"

    private const val KEY_VERSION = "update_version"
    private const val KEY_CODE = "update_code"
    private const val KEY_TITLE = "update_title"
    private const val KEY_NOTES = "update_notes"
    private const val KEY_PAGE = "update_page"
    private const val KEY_APK = "update_apk"
    private const val KEY_SIZE = "update_size"
    private const val KEY_PUBLISHED = "update_published"

    /** The APK's SHA-256 as the release published it, kept with the release so
     *  the check needs no second look at GitHub. */
    private const val KEY_SHA = "update_sha"

    /** The versions a phone skipped on the way to the one offered, and the
     *  newest few releases whatever it runs - one line each, so the sheet can
     *  say what changed without the whole changelog. */
    private const val KEY_SKIPPED = "update_skipped"
    private const val KEY_RECENT = "update_recent"

    /** The version the notification was posted for, so one release is not
     *  announced twice. */
    private const val KEY_TOLD = "update_told"

    /** Which of the returning notice's lines was used last, and how long the
     *  last one waited - so the next notice reads differently and comes after
     *  a different wait (UpdateNudge). */
    private const val KEY_NUDGE_MESSAGE = "update_nudge_message"
    private const val KEY_NUDGE_WAITED = "update_nudge_waited"

    /** When the next returning notice should arrive, so a chain that a force
     *  stop cleared can be seen to be missing (UpdateNudge). */
    private const val KEY_NUDGE_AT = "update_nudge_at"

    /** The download in flight or finished (its id is the version code), and the version it
     *  is for. */
    private const val KEY_DOWNLOAD = "update_download"
    private const val KEY_DOWNLOAD_CODE = "update_download_code"

    fun automatic(context: Context): Boolean = Prefs.of(context).getBoolean(KEY_AUTO, true)

    fun setAutomatic(context: Context, on: Boolean) = Prefs.of(context).edit { putBoolean(KEY_AUTO, on) }

    fun checkedAt(context: Context): Long = Prefs.of(context).getLong(KEY_CHECKED_AT, 0L)

    fun checked(context: Context, at: Long) = Prefs.of(context).edit { putLong(KEY_CHECKED_AT, at) }

    /**
     * The release last found, or null when there is none to offer - either
     * nothing was found, or what was found is installed by now.
     *
     * Read against [installedCode] every time rather than trusted: a phone
     * that has just installed the update still has the old release in
     * preferences, and a sheet offering to install what is already running
     * would be wrong in the one way that matters.
     */
    fun saved(context: Context, installedCode: Int): Release? {
        val prefs = Prefs.of(context)
        val code = prefs.getInt(KEY_CODE, 0)
        if (code == 0 || !Versions.isNewer(code, installedCode)) return null
        val version = prefs.getString(KEY_VERSION, null) ?: return null
        return Release(
            versionName = version,
            versionCode = code,
            title = prefs.getString(KEY_TITLE, null) ?: "Joseph $version",
            notes = prefs.getString(KEY_NOTES, null).orEmpty(),
            publishedAt = prefs.getLong(KEY_PUBLISHED, 0L),
            pageUrl = prefs.getString(KEY_PAGE, null) ?: UpdateSource.PAGE,
            apkUrl = prefs.getString(KEY_APK, null),
            apkSize = prefs.getLong(KEY_SIZE, 0L),
            apkSha256 = prefs.getString(KEY_SHA, null)?.takeIf { it.isNotBlank() },
        )
    }

    fun save(context: Context, release: Release) = Prefs.of(context).edit {
        putString(KEY_VERSION, release.versionName)
        putInt(KEY_CODE, release.versionCode)
        putString(KEY_TITLE, release.title)
        putString(KEY_NOTES, release.notes)
        putString(KEY_PAGE, release.pageUrl)
        putString(KEY_APK, release.apkUrl)
        putLong(KEY_SIZE, release.apkSize)
        putLong(KEY_PUBLISHED, release.publishedAt)
        putString(KEY_SHA, release.apkSha256)
    }

    /** Nothing newer to offer any more: the version was installed, or GitHub
     *  says this phone is up to date. The download's own record is left to
     *  [forgetDownload], because an install in flight outlives this - and so
     *  is the recent list, which is what Settings reads when there is nothing
     *  to install. */
    fun forget(context: Context) = Prefs.of(context).edit {
        remove(KEY_VERSION)
        remove(KEY_CODE)
        remove(KEY_TITLE)
        remove(KEY_NOTES)
        remove(KEY_PAGE)
        remove(KEY_APK)
        remove(KEY_SIZE)
        remove(KEY_PUBLISHED)
        remove(KEY_SHA)
        remove(KEY_SKIPPED)
    }

    fun skipped(context: Context): List<ReleaseLine> = lines(context, KEY_SKIPPED)

    fun skipped(context: Context, lines: List<ReleaseLine>) = putLines(context, KEY_SKIPPED, lines)

    fun recent(context: Context): List<ReleaseLine> = lines(context, KEY_RECENT)

    fun recent(context: Context, lines: List<ReleaseLine>) = putLines(context, KEY_RECENT, lines)

    private fun lines(context: Context, key: String): List<ReleaseLine> {
        val stored = Prefs.of(context).getString(key, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(stored)
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val version = item.optString("v")
                if (version.isBlank()) return@mapNotNull null
                ReleaseLine(
                    versionName = version,
                    english = item.optString("e"),
                    arabic = item.optString("a"),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun putLines(context: Context, key: String, lines: List<ReleaseLine>) {
        val array = JSONArray()
        for (line in lines) {
            array.put(
                JSONObject()
                    .put("v", line.versionName)
                    .put("e", line.english)
                    .put("a", line.arabic),
            )
        }
        Prefs.of(context).edit { putString(key, array.toString()) }
    }

    fun told(context: Context): Int = Prefs.of(context).getInt(KEY_TOLD, 0)

    fun told(context: Context, code: Int) = Prefs.of(context).edit { putInt(KEY_TOLD, code) }

    fun nudgeMessage(context: Context): Int = Prefs.of(context).getInt(KEY_NUDGE_MESSAGE, -1)

    fun nudgeMessage(context: Context, index: Int) = Prefs.of(context).edit { putInt(KEY_NUDGE_MESSAGE, index) }

    fun nudgeWaited(context: Context): Int = Prefs.of(context).getInt(KEY_NUDGE_WAITED, -1)

    fun nudgeWaited(context: Context, minutes: Int) = Prefs.of(context).edit { putInt(KEY_NUDGE_WAITED, minutes) }

    fun nudgeAt(context: Context): Long = Prefs.of(context).getLong(KEY_NUDGE_AT, 0L)

    fun nudgeAt(context: Context, at: Long) = Prefs.of(context).edit { putLong(KEY_NUDGE_AT, at) }

    fun forgetNudge(context: Context) = Prefs.of(context).edit {
        remove(KEY_NUDGE_MESSAGE)
        remove(KEY_NUDGE_WAITED)
        remove(KEY_NUDGE_AT)
    }

    fun downloadId(context: Context): Long = Prefs.of(context).getLong(KEY_DOWNLOAD, 0L)

    fun downloadCode(context: Context): Int = Prefs.of(context).getInt(KEY_DOWNLOAD_CODE, 0)

    fun download(context: Context, id: Long, code: Int) = Prefs.of(context).edit {
        putLong(KEY_DOWNLOAD, id)
        putInt(KEY_DOWNLOAD_CODE, code)
    }

    fun forgetDownload(context: Context) = Prefs.of(context).edit {
        remove(KEY_DOWNLOAD)
        remove(KEY_DOWNLOAD_CODE)
    }
}
