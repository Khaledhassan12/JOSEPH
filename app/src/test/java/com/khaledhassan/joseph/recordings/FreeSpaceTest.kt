package com.khaledhassan.joseph.recordings

import android.app.NotificationManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** The one notice a full phone gets before it costs a call: said when a call
 *  starts on a phone with no room, and never otherwise. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@ConscryptMode(ConscryptMode.Mode.OFF)
class FreeSpaceTest {

    private val context = RuntimeEnvironment.getApplication()
    private val room = FreeSpace.room

    private fun posted() =
        shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications

    @After fun putItBack() = run { FreeSpace.room = room }

    @Test fun aPhoneWithRoomIsNotTold() {
        FreeSpace.room = { 5L * 1024 * 1024 * 1024 }
        assertFalse(FreeSpace.low(context))
        FreeSpace.warnIfLow(context)
        assertTrue("a phone with room was told", posted().isEmpty())
    }

    @Test fun aPhoneWithNoRoomIsToldWhenACallStarts() {
        FreeSpace.room = { 100L * 1024 * 1024 }
        assertTrue(FreeSpace.low(context))
        FreeSpace.warnIfLow(context)
        assertEquals(1, posted().size)
        // A second call on the same phone says it again as the same notice,
        // not a pile of them.
        FreeSpace.warnIfLow(context)
        assertEquals(1, posted().size)
    }

    @Test fun aPhoneThatCannotSayIsNotTold() {
        FreeSpace.room = { throw java.io.IOException("no such volume") }
        assertFalse(FreeSpace.low(context))
        FreeSpace.warnIfLow(context)
        assertTrue(posted().isEmpty())
    }
}
