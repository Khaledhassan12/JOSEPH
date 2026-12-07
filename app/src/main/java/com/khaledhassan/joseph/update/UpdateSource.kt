package com.khaledhassan.joseph.update

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

/**
 * Where a newer Joseph comes from: the project's own GitHub releases, and
 * nowhere else.
 *
 * RELEASES, NOT BUILDS. The answer is GitHub's list of published releases,
 * which excludes what the Actions tab calls artifacts and what the workflow
 * calls a debug build - a release exists only where its author published one,
 * with the APK the release workflow signed. A draft is not published and a
 * pre-release is not what "the newest Joseph" means, so neither is offered.
 *
 * THE ONLY REQUEST THE APP MAKES OFF THE PHONE. Everything else Joseph talks
 * to is 127.0.0.1 - see the manifest's note on INTERNET. This one is a plain
 * GET to api.github.com with no account, no cookie and nothing about the
 * phone in it beyond what any HTTPS request carries; README and the privacy
 * policy say so, and Settings says it beside the switch that turns the
 * automatic check off. Nothing is uploaded: the app asks what the newest
 * release is and reads the answer.
 *
 * NO LIBRARY. A JSON parser is on the platform (org.json) and an HTTP client
 * is in the JDK (HttpURLConnection); Retrofit, OkHttp or a serialisation
 * plugin would each be a dependency the APK carries, an F-Droid rebuild has
 * to reproduce, and a release notes field does not need.
 */
internal object UpdateSource {

    const val REPO = "Khaledhassan12/JOE"

    /** Where the sheet's "Open on GitHub" goes, and the browser's before it. */
    const val PAGE = "https://github.com/$REPO/releases"

    /** Newest first, which is the order GitHub answers in anyway. Twenty is
     *  far more than the one needed: the newest release is not always the one
     *  to install - an old one may still be the newest with an APK. */
    private const val RELEASES = "https://api.github.com/repos/$REPO/releases?per_page=20"

    private const val TIMEOUT_MS = 15_000

    /** How many releases the compact list keeps: the newest few, enough for a
     *  phone that has been away for a while, and short enough to read. */
    private const val RECENT = 5

    /**
     * The newest published release newer than [installedCode], or null when
     * there is none - the phone is up to date, or nothing has been released
     * yet.
     *
     * Blocking: called from a worker's thread or from IO, never from the
     * main thread. A failure - no network, GitHub down, an answer that is not
     * JSON - is returned as one, never as "up to date": the two mean different
     * things to the person reading the sheet.
     */
    fun newest(installedCode: Int): Result<Answer> = runCatching {
        parse(get(RELEASES), installedCode)
    }.onFailure { Log.w("JemRec", "update: no answer from GitHub - ${it.javaClass.simpleName}") }

    /**
     * Everything one look found, for the three things the app does with it:
     * the release to offer, the versions a phone on [installedCode] skipped on
     * the way to it, and the newest few releases whatever the phone runs -
     * what Settings can be opened to read later.
     */
    data class Answer(
        val newest: Release?,
        val skipped: List<Release>,
        val recent: List<Release>,
    )

    /**
     * What the answer in [json] says about a phone on [installedCode]: the
     * newest release to offer (or null), the ones it skipped getting there,
     * and the newest few releases. Split out from the request so it can be
     * read against a recorded answer (UpdateSourceTest).
     */
    internal fun parse(json: String, installedCode: Int): Answer {
        val array = JSONArray(json)
        val published = ArrayList<Release>()
        for (index in 0 until array.length()) {
            published += one(array.optJSONObject(index) ?: continue) ?: continue
        }
        // GitHub answers newest first, but the order is not the promise the
        // code compares: versionCode is.
        val newestFirst = published.sortedByDescending { it.versionCode }
        val newer = newestFirst.filter { Versions.isNewer(it.versionCode, installedCode) }
        return Answer(
            newest = newer.firstOrNull(),
            skipped = newer.drop(1),
            recent = newestFirst.take(RECENT),
        )
    }

    private fun one(release: JSONObject): Release? {
        if (release.optBoolean("draft")) return null
        if (release.optBoolean("prerelease")) return null
        val tag = release.optString("tag_name")
        val code = Versions.codeOf(tag) ?: return null

        val apk = asset(release.optJSONArray("assets"))
        val sha = shaAsset(release.optJSONArray("assets"))
        return Release(
            versionName = tag.trim().removePrefix("v").removePrefix("V"),
            versionCode = code,
            title = release.optString("name").ifBlank { "Joseph ${tag.trim().removePrefix("v")}" },
            notes = release.optString("body"),
            publishedAt = publishedAt(release.optString("published_at")),
            pageUrl = release.optString("html_url").ifBlank { PAGE },
            apkUrl = apk?.first,
            apkSize = apk?.second ?: 0L,
            apkShaUrl = sha,
        )
    }

    /** The `.apk.sha256` beside the APK, or null when the release has none. */
    private fun shaAsset(assets: JSONArray?): String? {
        if (assets == null) return null
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            if (!asset.optString("name").endsWith(".apk.sha256", ignoreCase = true)) continue
            val url = asset.optString("browser_download_url")
            if (url.isNotEmpty()) return url
        }
        return null
    }

    /** The APK among a release's assets - its download URL and size - or null
     *  when it has none. The release workflow names it joseph-<version>.apk;
     *  the name is not relied on, only the extension, so a hand-made release
     *  with an APK of its own still installs. */
    private fun asset(assets: JSONArray?): Pair<String, Long>? {
        if (assets == null) return null
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            if (!asset.optString("name").endsWith(".apk", ignoreCase = true)) continue
            val url = asset.optString("browser_download_url")
            if (url.isBlank()) continue
            return url to asset.optLong("size")
        }
        return null
    }

    private fun publishedAt(text: String): Long =
        runCatching { Instant.parse(text).toEpochMilli() }.getOrDefault(0L)

    private fun get(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            // GitHub asks for one, and names the app that asked: it is what
            // their own logs show, and nothing else about this phone.
            setRequestProperty("User-Agent", "Joseph-Android")
            instanceFollowRedirects = true
        }
        try {
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) {
                // 404 (no releases), 403 (rate limited), 5xx: each is a
                // failure to answer, and the sheet says so rather than
                // claiming the phone is up to date.
                throw IOException("GitHub answered $status")
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
