package com.khaledhassan.joseph.ui.screens

import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.khaledhassan.joseph.recordings.Recording
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.Screen
import com.khaledhassan.joseph.ui.UiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * The Developer, as drawn: the row in Settings that opens it, the page's head
 * and numbers, the two charts, and the bottom of it - the links, the version
 * history and the credit line.
 *
 * The numbers on it are the fixtures' own recordings, counted the way the
 * screen counts them: nothing is typed in for the picture. Each fixture
 * carries the length its label already says, since the page adds up
 * milliseconds and a list that carried only the label would draw "--:--".
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36], qualifiers = ScreenTest.PHONE)
class DeveloperScreenshots : ScreenTest() {

    private fun page(state: UiState) {
        val vm = viewModel(state)
        show { AppScaffold(state, vm) }
    }

    /** [Fixtures.recordings] with the milliseconds their labels describe. */
    private fun withLengths(): List<Recording> = Fixtures.recordings().map {
        it.copy(durationMillis = millisOf(it.durationLabel))
    }

    private fun millisOf(label: String): Long {
        val parts = label.split(":")
        if (parts.size != 2) return 0L
        val minutes = parts[0].trim().toLongOrNull() ?: return 0L
        val seconds = parts[1].trim().toLongOrNull() ?: return 0L
        return (minutes * 60L + seconds) * 1000L
    }

    private fun developer(version: String = "1.17.3", recordings: List<Recording> = withLengths()) =
        Fixtures.ready().copy(screen = Screen.DEVELOPER, appVersion = version, recordings = recordings)

    /** The row, at the bottom of Settings where it lives: under About, after
     *  the version. */
    @Test fun theRowInSettings() {
        val state = Fixtures.ready().copy(screen = Screen.SETTINGS, appVersion = "1.17.3")
        page(state)
        compose.onNodeWithText("The Developer").performScrollTo()
        snap("settings-developer")
    }

    @Config(qualifiers = "+night")
    @Test fun thePageDark() {
        page(developer())
        snap("developer-dark")
    }

    @Test fun thePageLight() {
        page(developer())
        snap("developer")
    }

    /** Arabic, where the page reads from the right - the first recording's
     *  date in the words an Arabic phone writes it in, as the app formats it
     *  there. */
    @Config(qualifiers = "ar-rEG-w360dp-h800dp-night-hdpi")
    @Test fun thePageArabic() {
        page(developer(recordings = withLengths().map {
            if (it.durationLabel == "0:15") it.copy(whenLabel = "28 سبتمبر، 09:16") else it
        }))
        snap("developer-arabic")
    }

    /** A phone with nothing recorded yet: the page says so rather than
     *  drawing empty charts. */
    @Test fun nothingRecordedYet() {
        page(developer(recordings = emptyList()))
        snap("developer-nothing-yet")
    }

    /** The two charts, drawn from those recordings: the talk time's line
     *  runs up into the card below it. */
    @Test fun theCharts() {
        page(developer())
        compose.onNodeWithText("What it is built with").performScrollTo()
        snap("developer-charts")
    }

    /** The versions' own notes, read out of the assets the build ships: the
     *  section is not drawn until they are back, so the picture waits. */
    @Test fun theHistory() {
        page(developer())
        waitForHistory()
        compose.onNodeWithText("Version history").performScrollTo()
        snap("developer-history")
    }

    /** The bottom of the page, down to the credit line the releases carry -
     *  one text, its two names on two lines. */
    @Test fun theBottom() {
        page(developer())
        waitForHistory()
        compose.onNodeWithText("TAJ AI ASSISTANT", substring = true).performScrollTo()
        snap("developer-bottom")
    }

    private fun waitForHistory() {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Version history").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
