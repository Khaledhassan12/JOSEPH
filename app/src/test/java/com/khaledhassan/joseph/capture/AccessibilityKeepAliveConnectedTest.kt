package com.khaledhassan.joseph.capture

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.ConscryptMode

/**
 * The service's own answer that the system has it bound here (2026-12-23).
 *
 * Android's enabled list says the user turned the service on; it does not say
 * the service is running. This flag is the service saying it is: set where
 * Android binds it, cleared where Android lets go or ends it. The row shows
 * both, so "on in Android, not started yet" and "running" are two different
 * things on the screen.
 */
@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class AccessibilityKeepAliveConnectedTest {

    private fun service() = Robolectric.buildService(AccessibilityKeepAlive::class.java).create().get()

    @Test fun boundMeansBoundAndLetGoMeansLetGo() {
        val service = service()
        assertFalse("a fresh process has nothing bound", AccessibilityKeepAlive.connected)

        service.onServiceConnected()
        assertTrue("Android bound it: the service says so", AccessibilityKeepAlive.connected)

        service.onUnbind(Intent())
        assertFalse("Android let go of it", AccessibilityKeepAlive.connected)

        service.onServiceConnected()
        assertTrue(AccessibilityKeepAlive.connected)
        service.onDestroy()
        assertFalse("ended, so nothing is bound", AccessibilityKeepAlive.connected)
    }
}
