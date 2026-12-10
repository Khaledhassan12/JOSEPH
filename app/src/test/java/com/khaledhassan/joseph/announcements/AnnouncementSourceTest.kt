package com.khaledhassan.joseph.announcements

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/**
 * One look at the database's answer: which rows are messages this app can
 * show, and what it reads out of them.
 *
 * Read against recorded answers, not the network: what the table says today is
 * not a fact a test can hold. The request itself is held to its shape - the
 * project, the columns, and the public key - because those are the three
 * things a typo in this file would silently break.
 *
 * Robolectric, for org.json: the platform's own parser is a stub in a plain
 * unit test, and a stub answers every row with nothing.
 */
@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36])
class AnnouncementSourceTest {

    private fun row(
        slug: String = "1-18-is-out",
        severity: String = "notice",
        minVersion: Int = 0,
        expires: String? = null,
        updated: String = "2026-12-10T10:00:00.123456+00:00",
        titleEn: String = "Joseph 1.18 is out",
        bodyEn: String = "One small thing changed.",
        titleAr: String = "نسخة 1.18 نزلت",
        bodyAr: String = "حاجة صغيرة اتغيرت.",
    ): String {
        val expiry = if (expires == null) "null" else "\"$expires\""
        return """{"slug":"$slug","severity":"$severity","title_en":"$titleEn",""" +
            """"body_en":"$bodyEn","title_ar":"$titleAr","body_ar":"$bodyAr",""" +
            """"min_version_code":$minVersion,"expires_at":$expiry,"updated_at":"$updated"}"""
    }

    private fun answer(vararg rows: String): String = rows.joinToString(",", prefix = "[", postfix = "]")

    @Test
    fun aRowIsReadWholeInBothLanguages() {
        val one = AnnouncementSource.parse(answer(row())).single()
        assertEquals("1-18-is-out", one.slug)
        assertEquals(Announcement.Severity.NOTICE, one.severity)
        assertEquals("Joseph 1.18 is out", one.titleEn)
        assertEquals("One small thing changed.", one.bodyEn)
        assertEquals("نسخة 1.18 نزلت", one.titleAr)
        assertEquals("حاجة صغيرة اتغيرت.", one.bodyAr)
        assertEquals(0, one.minVersionCode)
        assertNull(one.expiresAt)
        // The date the table wrote, to the millisecond: it is half of what the
        // phone knows a message by (Announcement.key).
        assertEquals(1_796_896_800_123L, one.updatedAt)
    }

    @Test
    fun theRequestAsksForTheProjectAndTheColumnsItNeeds() {
        val url = AnnouncementSource.url()
        assertTrue(url, url.startsWith("https://wrxgrwwvficokwfegzgc.supabase.co/rest/v1/announcements?"))
        assertTrue(url, "select=slug,severity,title_en,body_en,title_ar,body_ar,min_version_code,expires_at,updated_at" in url)
        assertTrue(url, "limit=20" in url)
        // The public key, which may read and nothing else: the table's policy
        // is the guard (supabase/announcements.sql).
        assertTrue(AnnouncementSource.publishable(), AnnouncementSource.publishable().startsWith("sb_publishable_"))
    }

    /** A value the table gained after this release must not hide the message
     *  from a phone that has not updated: it is read as a note. */
    @Test
    fun aSeverityThisBuildDoesNotKnowIsANote() {
        val one = AnnouncementSource.parse(answer(row(severity = "maintenance"))).single()
        assertEquals(Announcement.Severity.INFO, one.severity)
    }

    @Test
    fun bothLanguagesAreRequired() {
        assertTrue(AnnouncementSource.parse(answer(row(titleAr = ""))).isEmpty())
        assertTrue(AnnouncementSource.parse(answer(row(bodyAr = "   "))).isEmpty())
        assertTrue(AnnouncementSource.parse(answer(row(titleEn = ""))).isEmpty())
    }

    @Test
    fun aRowWithoutAUsableSlugIsNotAMessage() {
        assertTrue(AnnouncementSource.parse(answer(row(slug = ""))).isEmpty())
        assertTrue(AnnouncementSource.parse(answer(row(slug = "Not A Slug"))).isEmpty())
        assertTrue(AnnouncementSource.parse(answer(row(slug = "a".repeat(65)))).isEmpty())
    }

    /** A date it cannot read is a message it cannot decide about: shown for
     *  ever and hidden by a guess are both wrong. */
    @Test
    fun aRowWithADateThatCannotBeReadIsLeftOut() {
        assertTrue(AnnouncementSource.parse(answer(row(expires = "soon"))).isEmpty())
    }

    @Test
    fun oneBadRowDoesNotLoseTheGoodOnes() {
        val rows = AnnouncementSource.parse(answer(row(slug = "good-1"), row(slug = ""), row(slug = "good-2")))
        assertEquals(listOf("good-1", "good-2"), rows.map { it.slug })
    }

    /** Not a list of rows - a paused project's error page, a change of the
     *  API's shape - is a failure, and a failure keeps what the phone has. */
    @Test
    fun anAnswerThatIsNotAListOfRowsIsAFailure() {
        assertTrue(runCatching { AnnouncementSource.parse("{\"message\":\"nope\"}") }.isFailure)
        assertTrue(runCatching { AnnouncementSource.parse("<html>") }.isFailure)
    }

    @Test
    fun aMessageEndsWhenItSaysItDoes() {
        val one = AnnouncementSource.parse(answer(row(expires = "2026-12-31T00:00:00Z"))).single()
        assertEquals(1_798_675_200_000L, one.expiresAt)
        // Due, and not expired.
        assertTrue(one.showsOn(installedCode = 11706, now = 1_798_000_000_000L))
        // The minute it ends, it is gone.
        assertTrue(!one.showsOn(installedCode = 11706, now = 1_798_675_200_000L))
    }

    @Test
    fun aMessageForANewerVersionIsNotShownToAnOlderOne() {
        val one = AnnouncementSource.parse(answer(row(minVersion = 11800))).single()
        assertTrue(!one.showsOn(installedCode = 11706, now = 1_798_000_000_000L))
        assertTrue(one.showsOn(installedCode = 11800, now = 1_798_000_000_000L))
        assertTrue(one.showsOn(installedCode = 11900, now = 1_798_000_000_000L))
    }
}
