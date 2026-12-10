package com.khaledhassan.joseph.announcements

import android.app.Notification
import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/**
 * What one look does with an answer: the notice a new message posts, the
 * second look that posts nothing, the edit that is announced again, the
 * message that has gone and takes its notice with it, and the look that failed
 * and changed nothing.
 *
 * The look is given its answer rather than asking the network
 * (AnnouncementCheck.run's fetch), so what is read here is this app's
 * decisions and not today's table.
 */
@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36])
class AnnouncementCheckTest {

    private val context = RuntimeEnvironment.getApplication()
    private val manager = context.getSystemService(NotificationManager::class.java)

    /** A version this app is not: the checks below say which phone they mean. */
    private val INSTALLED = 11706

    private fun row(
        slug: String = "1-18-is-out",
        severity: String = "notice",
        minVersion: Int = 0,
        expires: String? = null,
        updated: String = "2026-12-10T10:00:00Z",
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

    private fun answer(vararg rows: String): AnnouncementSource.Fetched {
        val raw = rows.joinToString(",", prefix = "[", postfix = "]")
        return AnnouncementSource.Fetched(raw, AnnouncementSource.parse(raw))
    }

    private fun look(fetched: AnnouncementSource.Fetched, installedCode: Int = INSTALLED) =
        AnnouncementCheck.run(context, notify = true, installedCode = installedCode) { Result.success(fetched) }

    private fun posted(): List<Notification> = shadowOf(manager).allNotifications

    private fun title(notification: Notification): String =
        notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()

    private fun text(notification: Notification): String =
        notification.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()

    @Test
    fun aNewMessageIsAnnouncedOnceWithItsOwnWords() {
        val found = look(answer(row()))
        assertEquals(listOf("1-18-is-out"), found.getOrThrow().map { it.slug })
        val notice = posted().single()
        assertEquals("Joseph 1.18 is out", title(notice))
        assertEquals("One small thing changed.", text(notice))
        // A note, in the channel a person can quieten on its own.
        assertEquals("jemrec.announcements.v1", notice.channelId)
        // And kept as the last good copy, for the look that fails next.
        assertTrue(AnnouncementStore.cached(context).orEmpty().contains("1-18-is-out"))
    }

    /** The same answer again, fifteen minutes later: nothing new, and nothing
     *  in the shade. */
    @Test
    fun theSameMessageIsNotAnnouncedTwice() {
        look(answer(row()))
        manager.cancelAll()
        look(answer(row()))
        assertTrue(posted().isEmpty())
    }

    /** An edited message is one this phone was never told: same slug, a later
     *  moment on the row. */
    @Test
    fun anEditedMessageIsAnnouncedAgain() {
        look(answer(row(bodyEn = "The first words.")))
        manager.cancelAll()
        look(answer(row(bodyEn = "The words, corrected.", updated = "2026-12-10T12:00:00Z")))
        assertEquals("The words, corrected.", text(posted().single()))
    }

    @Test
    fun aMessageForAnotherVersionIsNotAnnounced() {
        look(answer(row(minVersion = 11800)))
        assertTrue(posted().isEmpty())
    }

    @Test
    fun anExpiredMessageIsNotAnnounced() {
        look(answer(row(expires = "2020-01-01T00:00:00Z")))
        assertTrue(posted().isEmpty())
    }

    /** It was in the shade, and it has ended: the notice goes with it. */
    @Test
    fun aNoticeComesDownWhenItsMessageIsGone() {
        look(answer(row(expires = "2030-01-01T00:00:00Z")))
        assertEquals(1, posted().size)
        look(answer(row(expires = "2020-01-01T00:00:00Z")))
        assertTrue(posted().isEmpty())
    }

    /** A warning goes to the channel allowed to make a sound; a note does
     *  not. */
    @Test
    fun aWarningTakesTheLoudChannel() {
        look(answer(row(severity = "warning")))
        assertEquals("jemrec.announcements.important.v1", posted().single().channelId)
    }

    /** More at once than the shade should take: the loudest are posted, and
     *  the rest wait for the next look rather than being lost. */
    @Test
    fun aBurstIsPostedLoudestFirstAndFinishedLater() {
        val burst = arrayOf(row(slug = "note-a"), row(slug = "note-b"), row(slug = "note-c"),
                            row(slug = "note-d", severity = "critical"), row(slug = "note-e"))
        look(answer(*burst))
        val first = posted()
        assertEquals(3, first.size)
        // The loud one is one of the three the shade took, in the channel
        // allowed to make a sound: the rest is the note's quiet channel. (The
        // shade hands its notices back in no order of its own, so the sort is
        // read from which four of the five were posted.)
        assertEquals(listOf("jemrec.announcements.important.v1"),
                     first.map { it.channelId }.filter { it.endsWith(".important.v1") })
        manager.cancelAll()
        // And the two that did not fit are the next look's, not lost.
        look(answer(*burst))
        assertEquals(2, posted().size)
    }

    /** A look that failed keeps the copy it had, tells nobody, and does not
     *  lose what it already knew. */
    @Test
    fun aFailedLookChangesNothing() {
        look(answer(row()))
        val cached = AnnouncementStore.cached(context)
        val told = AnnouncementStore.told(context)
        manager.cancelAll()
        val failed = AnnouncementCheck.run(context, notify = true, installedCode = INSTALLED) {
            Result.failure(java.io.IOException("offline"))
        }
        assertTrue(failed.isFailure)
        assertTrue(posted().isEmpty())
        assertEquals(cached, AnnouncementStore.cached(context))
        assertEquals(told, AnnouncementStore.told(context))
    }

    /** Nothing kept and nothing to read: a look that failed says so, and the
     *  copy is still empty rather than made up. */
    @Test
    fun aFirstLookThatFailedKeepsNothing() {
        AnnouncementCheck.run(context, notify = true, installedCode = INSTALLED) {
            Result.failure(java.io.IOException("offline"))
        }
        assertNull(AnnouncementStore.cached(context))
        assertTrue(AnnouncementStore.told(context).isEmpty())
    }

    /** The message is written in both languages, and the app picks the one it
     *  is set to. */
    @Config(qualifiers = "ar-rEG")
    @Test
    fun anArabicPhoneReadsTheArabicWords() {
        look(answer(row()))
        val notice = posted().single()
        assertEquals("نسخة 1.18 نزلت", title(notice))
        assertEquals("حاجة صغيرة اتغيرت.", text(notice))
    }
}
