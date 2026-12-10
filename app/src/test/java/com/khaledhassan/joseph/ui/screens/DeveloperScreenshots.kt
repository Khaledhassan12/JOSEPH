package com.khaledhassan.joseph.ui.screens

import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.khaledhassan.joseph.recordings.Recording
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.Screen
import com.khaledhassan.joseph.ui.UiState
import com.khaledhassan.joseph.ui.WEEK_CHART
import org.junit.Assert.assertEquals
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

    /**
     * A finger on a chart plays its growth again, and the chart comes to rest
     * on the same numbers it drew before: the tallest bar stands lower a
     * moment after the press than it did before it, and back where it was once
     * the growth has finished.
     */
    @Test fun aPressGrowsAChartAgain() {
        page(developer())
        compose.onNodeWithTag(WEEK_CHART).performScrollTo()
        val settled = tallestBarTop()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag(WEEK_CHART).performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(150)
        val under = tallestBarTop()
        compose.onNodeWithTag(WEEK_CHART).performTouchInput { up() }
        compose.mainClock.advanceTimeBy(2_000)
        val after = tallestBarTop()
        assertTrue("the chart did not move under the finger: $settled then $under", under > settled)
        assertEquals("the chart came to rest off its real numbers: $settled then $after", settled, after)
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
            compose.onNodeWithTag(WEEK_CHART).performScrollTo()
            compose.mainClock.advanceTimeBy(60)
            val early = tallestBarTop()
            compose.mainClock.advanceTimeBy(2_000)
            assertEquals("the chart grew on a phone with its animations off", tallestBarTop(), early)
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
        compose.onNodeWithTag(WEEK_CHART).performScrollTo()
        val settled = tallestBarTop()
        compose.mainClock.autoAdvance = false
        vm.back()
        compose.mainClock.advanceTimeBy(500)
        vm.showScreen(Screen.DEVELOPER)
        compose.onNodeWithTag(WEEK_CHART).performScrollTo()
        compose.mainClock.advanceTimeBy(60)
        val again = tallestBarTop()
        assertTrue("the page came back with its chart already at the numbers: $settled then $again", again > settled)
    }

    /**
     * The top of the tallest bar drawn, in the chart's own pixels. The bars
     * share one colour and every bar stands on the floor, so the colour is
     * read at the floor of the first one - the one that sets off first - and
     * the highest pixel of that colour anywhere in the chart is the tallest
     * bar's top.
     */
    private fun tallestBarTop(): Int {
        val bitmap = compose.onNodeWithTag(WEEK_CHART).captureToImage().asAndroidBitmap()
        val bar = bitmap.getPixel(4, bitmap.height - 2)
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) if (bitmap.getPixel(x, y) == bar) return y
        }
        return -1
    }

    private fun waitForHistory() {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Version history").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
