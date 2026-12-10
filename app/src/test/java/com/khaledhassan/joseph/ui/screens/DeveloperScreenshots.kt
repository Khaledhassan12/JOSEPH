package com.khaledhassan.joseph.ui.screens

import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.khaledhassan.joseph.recordings.Recording
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.DEVELOPER_PORTRAIT
import com.khaledhassan.joseph.ui.Screen
import com.khaledhassan.joseph.ui.UiState
import com.khaledhassan.joseph.ui.WEEK_CHART
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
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

    private fun page(state: UiState, settle: Boolean = true) {
        val vm = viewModel(state)
        show(settle = settle) { AppScaffold(state, vm) }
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
    /** The marks in the dark look: the brand marks keep the brands' own
     *  colours and are not tinted to the theme, so they have to read on a
     *  dark page as well as a light one. */
    @Config(qualifiers = "+night")
    @Test fun theMarksInTheDark() {
        page(developer())
        waitForHistory()
        compose.onNodeWithText("Find him").performScrollTo()
        snap("developer-marks-dark")
    }

    @Test fun theBottom() {
        page(developer())
        waitForHistory()
        compose.onNodeWithText("TAJ AI ASSISTANT", substring = true).performScrollTo()
        snap("developer-bottom")
    }

    /**
     * A finger on a chart plays its growth again, and the chart comes to rest
     * on the same numbers it drew before: the tallest bar stands lower a
     * moment after the press than it did before it, and back where it was once
     * the growth has finished.
     */
    @Test fun aPressGrowsAChartAgain() {
        page(developer())
        val settled = chartPixels()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag(WEEK_CHART).performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(150)
        val under = chartPixels()
        compose.onNodeWithTag(WEEK_CHART).performTouchInput { up() }
        compose.mainClock.advanceTimeBy(2_000)
        val after = chartPixels()
        assertFalse("the chart did not move under the finger", settled.contentEquals(under))
        assertArrayEquals("the chart came to rest off its real numbers", settled, after)
    }

    /**
     * A phone with its animations turned off is given the chart at its real
     * numbers at once, with nothing growing: the same setting [pulsing] keeps
     * still for.
     */
    @Test fun aPhoneWithNoAnimationsGetsTheRealNumbersAtOnce() {
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        val scale = android.provider.Settings.Global.ANIMATOR_DURATION_SCALE
        android.provider.Settings.Global.putFloat(resolver, scale, 0f)
        try {
            compose.mainClock.autoAdvance = false
            page(developer())
            compose.mainClock.advanceTimeBy(60)
            val early = chartPixels()
            compose.mainClock.advanceTimeBy(2_000)
            assertArrayEquals("the chart grew on a phone with its animations off", early, chartPixels())
        } finally {
            android.provider.Settings.Global.putFloat(resolver, scale, 1f)
        }
    }

    /**
     * Coming back to the page grows its charts again. The page is one branch
     * of the app's screen switch, so leaving it takes the charts out of the
     * composition with it: opening it is a first composition every time, not
     * only the first time in a session.
     */
    @Test fun openingThePageAgainGrowsTheChartsAgain() {
        val vm = viewModel(developer())
        showApp(vm)
        val settled = chartPixels()
        compose.mainClock.autoAdvance = false
        vm.back()
        compose.mainClock.advanceTimeBy(500)
        vm.showScreen(Screen.DEVELOPER)
        compose.mainClock.advanceTimeBy(60)
        val again = chartPixels()
        assertFalse("the page came back with its chart already at the numbers", settled.contentEquals(again))
    }

    /** The chart's own pixels, as drawn: what the tests compare to see it
     *  move, and to see it come back to the same picture. */
    private fun chartPixels(): IntArray =
        compose.onNodeWithTag(WEEK_CHART).captureToImage().toPixelMap().buffer

    /**
     * The portrait turns as the page opens, slowly, and comes to rest: a
     * moment into it the head is a different picture from the one it settles
     * on, and once it has turned the whole way round nothing moves again.
     */
    @Test fun thePortraitTurnsAsThePageOpens() {
        compose.mainClock.autoAdvance = false
        page(developer(), settle = false)
        compose.mainClock.advanceTimeBy(60)
        val opening = portraitPixels()
        compose.mainClock.advanceTimeBy(700)
        val turning = portraitPixels()
        assertFalse("the portrait did not turn as the page opened", opening.contentEquals(turning))
        compose.mainClock.advanceTimeBy(2_500)
        val settled = portraitPixels()
        compose.mainClock.advanceTimeBy(500)
        assertArrayEquals("the portrait was still turning after the page had settled", settled, portraitPixels())
    }

    /**
     * A finger on the portrait turns it again, and only a finger does: the
     * opening turn is first run out to its end, and the head is then held to
     * be still before the tap, so anything that moves afterwards can only be
     * the tap. A test that samples the head
     * after a tap without that is answered by the opening turn still going,
     * and passes with the finger wired to nothing.
     */
    @Test fun aFingerOnThePortraitTurnsItAgain() {
        // Opened and left to settle, the way a finger finds it: the opening's
        // own turn is run out by the harness, which is the only way it has been
        // seen to end with the clock back in the test's hand.
        page(developer())
        compose.mainClock.autoAdvance = false
        val rest = portraitPixels()
        compose.mainClock.advanceTimeBy(500)
        assertArrayEquals("the page was still moving before the finger", rest, portraitPixels())
        compose.onNodeWithTag(DEVELOPER_PORTRAIT).performTouchInput { click(center) }
        // The turn the tap starts begins on the frame after it, so it is
        // watched frame by frame rather than read in one jump: a jump past the
        // tap read the head before the turn had begun, and failed on a turn
        // that does happen.
        compose.mainClock.advanceTimeByFrame()
        val turning = (1..5).map {
            compose.mainClock.advanceTimeBy(250)
            portraitPixels()
        }
        val moved = turning.count { !it.contentEquals(rest) }
        assertTrue("the portrait did not turn under the finger ($moved of ${turning.size} frames moved)", moved > 0)
    }

    /**
     * Coming back to the page turns the portrait again. The page is one branch
     * of the app's screen switch, so leaving it takes the head out of the
     * composition with it: opening it is a first composition every time, not
     * only the first time in a session.
     */
    @Test fun openingThePageAgainTurnsThePortraitAgain() {
        val vm = viewModel(developer())
        showApp(vm)
        val rest = portraitPixels()
        compose.mainClock.autoAdvance = false
        vm.back()
        compose.mainClock.advanceTimeBy(500)
        vm.showScreen(Screen.DEVELOPER)
        compose.mainClock.advanceTimeBy(700)
        assertFalse("the page came back with its portrait already at rest", rest.contentEquals(portraitPixels()))
    }

    /** The head's own pixels, the portrait included. */
    private fun portraitPixels(): IntArray =
        compose.onNodeWithTag(DEVELOPER_PORTRAIT).captureToImage().toPixelMap().buffer

    private fun waitForHistory() {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Version history").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
