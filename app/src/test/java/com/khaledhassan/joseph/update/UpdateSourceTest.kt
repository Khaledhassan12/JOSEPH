package com.khaledhassan.joseph.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/**
 * One look at GitHub's answer: which release a phone is offered, which ones it
 * skipped on the way there, and the short lines the sheet reads later.
 *
 * Read against a recorded answer, not the network: what GitHub says today is
 * not a fact a test can hold.
 */
@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36])
class UpdateSourceTest {

    private fun one(tag: String, draft: Boolean = false, prerelease: Boolean = false): String {
        val notes = "## English\n- Something new in $tag.\n\n## العربية\n- حاجة جديدة في $tag."
        return """
            {"tag_name":"$tag","name":"Joseph $tag","body":"${notes.replace("\n", "\\n")}",
             "published_at":"2026-11-01T10:00:00Z","html_url":"https://example.test/$tag",
             "draft":$draft,"prerelease":$prerelease,
             "assets":[{"name":"joseph-$tag.apk","browser_download_url":"https://example.test/$tag.apk","size":123}]}
        """.trimIndent().replace("\n", "")
    }

    private fun answer(vararg tags: String, draft: String? = null, prerelease: String? = null): String {
        val parts = tags.map { one(it) }.toMutableList()
        if (draft != null) parts += one(draft, draft = true)
        if (prerelease != null) parts += one(prerelease, prerelease = true)
        return parts.joinToString(",", prefix = "[", postfix = "]")
    }

    /** The hash asset is found by its name beside the APK, so the phone has
     *  the number before it downloads a byte. */
    @Test
    fun theHashAssetIsFoundBesideTheApk() {
        val json = "[" + one("1.15.0").replace(
            "\"assets\":[",
            "\"assets\":[{\"name\":\"joseph-1.15.0.apk.sha256\",\"browser_download_url\":" +
                "\"https://example.test/1.15.0.apk.sha256\",\"size\":96},",
        ) + "]"
        val found = UpdateSource.parse(json, installedCode = 11200)
        assertEquals("https://example.test/1.15.0.apk.sha256", found.newest?.apkShaUrl)
    }

    /** A release published before the workflow wrote a hash: none to find, and
     *  the download goes as it always did. */
    @Test
    fun aReleaseWithoutAHashHasNone() {
        val found = UpdateSource.parse(answer("1.15.0"), installedCode = 11200)
        assertNull(found.newest?.apkShaUrl)
        assertNull(found.newest?.apkSha256)
    }

    /** A phone on 1.12.0 is offered 1.15.0, not 1.13.0 - and the versions in
     *  between are kept, so the sheet can say what it missed. */
    @Test
    fun theNewestIsOfferedAndTheOnesBetweenAreTheSkipped() {
        val found = UpdateSource.parse(answer("1.15.0", "1.14.1", "1.13.0", "1.12.0"), installedCode = 11200)
        assertEquals("1.15.0", found.newest?.versionName)
        assertEquals(listOf("1.14.1", "1.13.0"), found.skipped.map { it.versionName })
    }

    /** Nothing newer: nothing to offer, and nothing skipped - but the recent
     *  list is still there, which is what Settings reads when it is up to
     *  date. */
    @Test
    fun upToDateOffersNothingButKeepsTheRecentList() {
        val found = UpdateSource.parse(answer("1.15.0", "1.14.1", "1.13.0"), installedCode = 11500)
        assertNull(found.newest)
        assertTrue(found.skipped.isEmpty())
        assertEquals(listOf("1.15.0", "1.14.1", "1.13.0"), found.recent.map { it.versionName })
    }

    /** A draft is not published and a pre-release is not what "the newest
     *  Joseph" means: neither is offered, and neither is skipped. */
    @Test
    fun draftsAndPrereleasesAreNotOffered() {
        val found = UpdateSource.parse(
            answer("1.15.0", "1.13.0", draft = "1.16.0", prerelease = "1.17.0"),
            installedCode = 11200,
        )
        assertEquals("1.15.0", found.newest?.versionName)
        assertEquals(listOf("1.13.0"), found.skipped.map { it.versionName })
        assertTrue(found.recent.none { it.versionName == "1.16.0" || it.versionName == "1.17.0" })
    }

    /** The recent list is short on purpose: five, newest first. */
    @Test
    fun theRecentListIsTheNewestFive() {
        val tags = (0..8).map { "1.${10 + it}.0" }.toTypedArray()
        val found = UpdateSource.parse(answer(*tags), installedCode = 10000)
        assertEquals(5, found.recent.size)
        assertEquals("1.18.0", found.recent.first().versionName)
    }

    /** One line a version: the first thing its notes say, in the language
     *  asked for, with no heading and no section label on it. */
    @Test
    fun aLineIsTheFirstThingTheNotesSay() {
        val found = UpdateSource.parse(answer("1.15.0"), installedCode = 11200)
        val line = ReleaseLine.of(found.newest!!)
        assertEquals("1.15.0", line.versionName)
        assertTrue(line.english, line.english.startsWith("Something new in 1.15.0"))
        assertTrue(line.arabic, line.arabic.startsWith("حاجة جديدة في 1.15.0"))
        assertTrue(line.english, "##" !in line.english && "English" != line.english)
    }

    /** A long line is cut on a word, not mid-word. */
    @Test
    fun aLongLineIsCutOnAWord() {
        val notes = "## English\n- " + "word ".repeat(60) + "\n\n## العربية\n- كلام"
        val release = Release(
            versionName = "1.15.0",
            versionCode = 11500,
            title = "Joseph 1.15.0",
            notes = notes,
            publishedAt = 0L,
            pageUrl = "",
            apkUrl = null,
            apkSize = 0L,
        )
        val line = release.headline(arabic = false, max = 40)
        assertTrue(line, line.length <= 41)
        assertTrue(line, line.endsWith("…"))
        assertTrue(line, !line.removeSuffix("…").endsWith("wor"))
    }

    /** What was stored comes back, in both languages; and a phone that has
     *  nothing to install still has the recent list. */
    @Test
    fun theLinesSurviveInPreferences() {
        val context = RuntimeEnvironment.getApplication()
        val lines = listOf(
            ReleaseLine("1.14.1", "Fixed the recorder.", "صلّح المسجّل."),
            ReleaseLine("1.13.0", "New settings screen.", "شاشة إعدادات جديدة."),
        )
        try {
            UpdateStore.skipped(context, lines)
            UpdateStore.recent(context, lines)
            assertEquals(lines, UpdateStore.skipped(context))
            assertEquals(lines, UpdateStore.recent(context))

            UpdateStore.forget(context)
            assertTrue(UpdateStore.skipped(context).isEmpty())
            assertEquals(lines, UpdateStore.recent(context))
        } finally {
            UpdateStore.skipped(context, emptyList())
            UpdateStore.recent(context, emptyList())
        }
    }
}
