package com.khaledhassan.joseph.ui.screens

import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.Person
import com.khaledhassan.joseph.ui.RecordingDetails
import com.khaledhassan.joseph.ui.UiState
import com.khaledhassan.joseph.ui.theme.LightDark
import com.khaledhassan.joseph.ui.theme.Look
import com.khaledhassan.joseph.text.Words
import com.khaledhassan.joseph.ui.theme.LookChoice
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * Details, open from a recording's player, against the PNGs in
 * app/src/test/screenshots: what the sheet says of one recording in English,
 * in the dark, and in Arabic.
 *
 * Taken with snapWithDialog, as the message sheet is: the sheet is a window of
 * its own, the list behind it at its edges. Olivia's recorded call is the one
 * opened - a contact with a name, a number and a photo - so the sheet shows
 * everything it can, the way to her other calls included.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36], qualifiers = ScreenTest.PHONE)
class DetailsScreenshots : ScreenTest() {

    /** The sheet says its values among its words (whole, leftToRight), and
     *  those read the app's text - which Joseph's own Application sets on the
     *  phone and no test does. */
    @Before fun textFromTheApp() {
        Words.from(RuntimeEnvironment.getApplication())
    }

    /** The sheet open over the list, as the player's ⓘ opens it. */
    private fun details(look: LookChoice = LookChoice()) {
        val ready = Fixtures.ready()
        val recording = ready.recordings.first { it.caller == "Olivia Bennett" }
        val state: UiState = ready.copy(
            details = RecordingDetails(recording, Person.of(recording.caller, recording.number, null)),
        )
        show(1f, look) { AppScaffold(state, viewModel(state)) }
        compose.waitForIdle()
    }

    @Test fun detailsOfARecording() {
        details()
        snapWithDialog("details")
    }

    @Test fun detailsInTheDark() {
        details(LookChoice(Look.DECK, LightDark.DARK))
        snapWithDialog("details-dark")
    }

    @Config(qualifiers = "ar-rEG-w360dp-h800dp-hdpi")
    @Test fun detailsInArabic() {
        details()
        snapWithDialog("details-arabic")
    }
}
