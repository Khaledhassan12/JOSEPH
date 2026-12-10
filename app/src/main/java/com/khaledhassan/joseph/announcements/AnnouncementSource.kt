package com.khaledhassan.joseph.announcements

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

/**
 * Where the messages come from: the project's own table in Supabase, and
 * nowhere else.
 *
 * ONE TABLE, READ ONLY. The app asks for the rows the database is willing to
 * show anybody - published, due, and not expired - with the public key that
 * belongs in a shipped APK. What that key may do is decided in the database,
 * not here: the table's only policy is SELECT (supabase/announcements.sql),
 * so a key taken out of the APK can read the messages and cannot write one.
 * Nothing about the phone goes the other way: no account, no identifier, no
 * version - the request is a GET of the same URL from every phone.
 *
 * THE SECOND REQUEST THE APP MAKES OFF THE PHONE, beside the update check
 * (UpdateSource). It is made in the same background look, on the same switch,
 * and it says so in the README and the privacy policy.
 *
 * NO LIBRARY, for the same reason UpdateSource has none: org.json is on the
 * platform and HttpURLConnection is in the JDK, and a message does not need
 * Retrofit, OkHttp or a serialisation plugin in the APK that F-Droid has to
 * rebuild.
 */
internal object AnnouncementSource {

    /** The project the messages live in (Supabase, free plan). The ref is in
     *  the URL, and the publishable key is public by design: it can read what
     *  the policies allow an anonymous reader, and nothing else. */
    private const val PROJECT = "wrxgrwwvficokwfegzgc"
    private const val PUBLISHABLE = "sb_publishable_RtzpH8B32UW1FbmCX1P_pA_cHvuXJaE"

    /** What the app asks for, column by column: everything a message needs to
     *  be shown, and nothing else - no id, no timestamps of the table's own. */
    private const val COLUMNS =
        "slug,severity,title_en,body_en,title_ar,body_ar,min_version_code,expires_at,updated_at,image_path"

    /** Newest first, and few: a phone that has been away does not need the
     *  whole history, and the newest few are what it can be shown. */
    private const val LIMIT = 20

    private const val TIMEOUT_MS = 15_000

    /** The longest a slug may be: it is the app's name for the message, and a
     *  notice's identity in the shade (AnnouncementNotice). */
    private const val SLUG_LONGEST = 64

    /** The longest a picture's path may be, and the characters one may use:
     *  the bucket's object names, which are the developer's to choose. */
    private const val PATH_LONGEST = 200

    private val PATH = Regex("^[A-Za-z0-9][A-Za-z0-9._/-]{0,${PATH_LONGEST - 1}}$")

    /** The longest either language's words may be: the table's own limits,
     *  repeated here so a row that came from anywhere else is held to them. */
    private const val TITLE_LONGEST = 120
    private const val BODY_LONGEST = 2000

    private val SLUG = Regex("^[a-z0-9][a-z0-9-]{0,${SLUG_LONGEST - 1}}$")

    /**
     * Everything one look found: the rows, and the answer they came in.
     *
     * The answer is kept as it arrived so the phone can keep it (the last good
     * copy, AnnouncementStore) without turning it back into text of its own -
     * a copy that went through the parser once can go through it again after a
     * restart, and reads the same.
     */
    data class Fetched(val raw: String, val rows: List<Announcement>)

    /**
     * The messages as the database will show them to anybody, or a failure -
     * no network, the project paused, an answer that is not JSON. Blocking:
     * called from the worker's thread, never from the main one.
     */
    fun fetch(): Result<Fetched> = runCatching {
        val raw = get(url())
        Fetched(raw, parse(raw))
    }.onFailure { Log.w("JemRec", "messages: no answer - ${it.javaClass.simpleName}") }

    /**
     * Where a message's picture is: the public object in the project's
     * storage bucket. Public means it is served to anyone who knows the
     * address, which is what a picture in a message is - and what lets the
     * shade draw it without a key.
     */
    internal fun imageUrl(path: String): String =
        "https://$PROJECT.supabase.co/storage/v1/object/public/announcements/$path"

    /** The one URL the app reads the messages at. */
    internal fun url(): String =
        "https://$PROJECT.supabase.co/rest/v1/announcements" +
            "?select=$COLUMNS&order=publish_at.desc&limit=$LIMIT"

    /** The key the request carries, for the test that holds it to the
     *  project it belongs to. */
    internal fun publishable(): String = PUBLISHABLE

    /**
     * The rows in [json], with anything this app cannot show left out: a row
     * without its slug, without both languages' words, or with a date it
     * cannot read is not a message, and a look that found one bad row among
     * good ones still shows the good ones.
     *
     * Split out from the request so it can be read against a recorded answer
     * (AnnouncementSourceTest).
     */
    internal fun parse(json: String): List<Announcement> {
        val array = JSONArray(json)
        val rows = ArrayList<Announcement>(array.length())
        for (index in 0 until array.length()) {
            val row = array.optJSONObject(index) ?: continue
            rows += one(row) ?: continue
        }
        return rows
    }

    private fun one(row: JSONObject): Announcement? {
        val slug = row.optString("slug").trim()
        if (!SLUG.matches(slug)) return null
        val titleEn = words(row, "title_en", TITLE_LONGEST) ?: return null
        val bodyEn = words(row, "body_en", BODY_LONGEST) ?: return null
        val titleAr = words(row, "title_ar", TITLE_LONGEST) ?: return null
        val bodyAr = words(row, "body_ar", BODY_LONGEST) ?: return null
        // A date the app cannot read is not a message it can decide about:
        // shown for ever (a null expiry) or hidden by a guess are both wrong,
        // so the row waits for the next look after the table is fixed.
        val expiresAt = if (row.isNull("expires_at")) null else instant(row.optString("expires_at")) ?: return null
        // A path the app cannot fetch is not worth a broken picture: the
        // message is shown without one.
        val imagePath = if (row.isNull("image_path")) null else row.optString("image_path").trim().takeIf { PATH.matches(it) }
        return Announcement(
            slug = slug,
            severity = Announcement.Severity.of(row.optString("severity")),
            titleEn = titleEn,
            bodyEn = bodyEn,
            titleAr = titleAr,
            bodyAr = bodyAr,
            minVersionCode = row.optInt("min_version_code", 0).coerceAtLeast(0),
            expiresAt = expiresAt,
            updatedAt = instant(row.optString("updated_at")) ?: 0L,
            imagePath = imagePath,
        )
    }

    /** One side's words, trimmed, or null when the row does not carry usable
     *  ones. */
    private fun words(row: JSONObject, column: String, longest: Int): String? {
        if (row.isNull(column)) return null
        val text = row.optString(column).trim()
        if (text.isEmpty() || text.length > longest) return null
        return text
    }

    private fun instant(text: String): Long? =
        runCatching { Instant.parse(text.trim()).toEpochMilli() }.getOrNull()

    private fun get(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            // The public key, and nothing else: no bearer token, no cookie, no
            // user agent naming the phone.
            setRequestProperty("apikey", PUBLISHABLE)
            instanceFollowRedirects = true
        }
        try {
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) {
                // 401 (the key was rotated), 404, 5xx, or the project paused
                // for a week of quiet: each is a failure to answer, and a
                // failure keeps what the phone already has.
                throw IOException("messages answered $status")
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
