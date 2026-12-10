package com.khaledhassan.joseph.capture

import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.recorder.RecorderHealth
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The standing notice's two lines, state by state.
 *
 * The first line is the app's own state; the second is the recorder's, which is
 * the daemon being up and not the switch being on - the one thing Khaled asked
 * to be sure of (2026-12-10). These are the states, held to their words; that
 * the words are the right ones in Arabic is the strings' own business, and the
 * sentences for each cause are RecorderHealth's, so the notice and the alert
 * cannot say different things about the same phone.
 */
class StandingTest {

    @Test fun switchedOffSaysSoOnBothLines() {
        val said = ReadyService.standing(on = false, cause = null)
        assertEquals(R.string.readyservice_title_off, said.title)
        assertEquals(R.string.readyservice_text_off, said.text)
    }

    /** Switched off is off even if a cause is still kept: the user's choice,
     *  not a fault to report. */
    @Test fun switchedOffIsNotAPlaceForACause() {
        val said = ReadyService.standing(on = false, cause = RecorderHealth.Problem.NEEDS_WIFI)
        assertEquals(R.string.readyservice_title_off, said.title)
        assertEquals(R.string.readyservice_text_off, said.text)
    }

    /** Switched on and the daemon is up: the one state that promises anything. */
    @Test fun onAndUpSaysReady() {
        val said = ReadyService.standing(on = true, cause = null)
        assertEquals(R.string.readyservice_title, said.title)
        assertEquals(R.string.readyservice_text, said.text)
    }

    /** Switched on and the daemon is down: the switch is not the answer, the
     *  cause is, and each cause has its own short line - the alert's full
     *  sentence is three lines of a card that shows one and a half. */
    @Test fun onAndDownSaysTheCause() {
        val expected = mapOf(
            RecorderHealth.Problem.NEEDS_WIFI to R.string.readyservice_down_wifi,
            RecorderHealth.Problem.NETWORK_NOT_ALLOWED to R.string.readyservice_down_not_allowed,
            RecorderHealth.Problem.CANNOT_CONNECT to R.string.readyservice_down_pairing,
            RecorderHealth.Problem.CANNOT_START to R.string.readyservice_down_start,
        )
        for ((cause, text) in expected) {
            val said = ReadyService.standing(on = true, cause = cause)
            assertEquals("the first line is the app's state, whatever the cause", R.string.readyservice_title, said.title)
            assertEquals("$cause should say its own sentence", text, said.text)
        }
    }
}
