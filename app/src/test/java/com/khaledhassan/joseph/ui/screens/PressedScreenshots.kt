package com.khaledhassan.joseph.ui.screens

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performTouchInput
import com.khaledhassan.joseph.recordings.Waveforms
import com.khaledhassan.joseph.ui.AnswerUi
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.HomeTab
import com.khaledhassan.joseph.ui.theme.LightDark
import com.khaledhassan.joseph.ui.theme.Look
import com.khaledhassan.joseph.ui.theme.LookChoice
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * A row under a finger, in every look and on both tabs.
 *
 * The press is the one state a resting screen never shows, and the one Khaled
 * judges on his phone: a shadow under something with no face to cast it, a
 * highlight that is a rectangle where the row is not (2026-12-07, three rounds
 * of it). A still of it is the only way to check the shapes without his phone
 * in hand - the clock is held with the finger down, so the picture is the row
 * mid-press and not the row let go.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36], qualifiers = ScreenTest.PHONE)
class PressedScreenshots : ScreenTest() {

    // Each row's waveform, as the cache would hand it over - the same every run.
    @Before fun rowWaveforms() {
        Waveforms.override = { name -> Fixtures.waveform(name.hashCode().toLong()) }
    }

    @After fun noRowWaveforms() {
        Waveforms.override = null
    }

    /** [row]'s row held down in [look] on [tab], and the screen as it stands. */
    private fun pressed(name: String, look: LookChoice, tab: HomeTab, row: String) {
        val state = Fixtures.ready().copy(homeTab = tab)
        val vm = viewModel(state, AnswerUi(enabled = true))
        show(1f, look) { AppScaffold(state, vm) }
        compose.mainClock.autoAdvance = false
        val node = compose.onAllNodesWithText(row)[0]
        node.performTouchInput { down(center) }
        // Past the 120ms the lift takes, so the row is where a finger leaves it.
        repeat(14) { compose.mainClock.advanceTimeByFrame() }
        snap(name)
        // Cancelled, not lifted: a lifted finger would play the recording.
        node.performTouchInput { cancel() }
        compose.mainClock.autoAdvance = true
    }

    @Test fun recordingsMemo() = pressed("pressed-memo", LookChoice(), HomeTab.RECORDINGS, "Marcus Chen")

    @Test fun recordingsDeck() = pressed("pressed-deck", LookChoice(Look.DECK), HomeTab.RECORDINGS, "Marcus Chen")

    @Test fun recordingsMultitrack() =
        pressed("pressed-multitrack", LookChoice(Look.MULTITRACK), HomeTab.RECORDINGS, "Marcus Chen")

    @Test fun callsMemo() = pressed("pressed-calls-memo", LookChoice(), HomeTab.CALLS, "+44 20 7946 0321")

    @Test fun callsDeck() = pressed("pressed-calls-deck", LookChoice(Look.DECK), HomeTab.CALLS, "+44 20 7946 0321")

    @Test fun callsMultitrack() =
        pressed("pressed-calls-multitrack", LookChoice(Look.MULTITRACK), HomeTab.CALLS, "+44 20 7946 0321")

    // The same rows on the dark looks, where a shadow cannot be seen on black
    // and the press has to be the row's own face - and where every avatar wore
    // a pale halo that read as a ring (Khaled, 2026-12-07).

    @Test fun recordingsMemoDark() =
        pressed("pressed-memo-dark", LookChoice(lightDark = LightDark.DARK), HomeTab.RECORDINGS, "Marcus Chen")

    @Test fun recordingsDeckDark() =
        pressed("pressed-deck-dark", LookChoice(Look.DECK, LightDark.DARK), HomeTab.RECORDINGS, "Marcus Chen")

    @Test fun recordingsMultitrackDark() =
        pressed("pressed-multitrack-dark", LookChoice(Look.MULTITRACK, LightDark.DARK), HomeTab.RECORDINGS, "Marcus Chen")

    @Test fun callsMemoDark() =
        pressed("pressed-calls-memo-dark", LookChoice(lightDark = LightDark.DARK), HomeTab.CALLS, "+44 20 7946 0321")

    @Test fun callsDeckDark() =
        pressed("pressed-calls-deck-dark", LookChoice(Look.DECK, LightDark.DARK), HomeTab.CALLS, "+44 20 7946 0321")

    @Test fun callsMultitrackDark() =
        pressed("pressed-calls-multitrack-dark", LookChoice(Look.MULTITRACK, LightDark.DARK), HomeTab.CALLS, "+44 20 7946 0321")
}
