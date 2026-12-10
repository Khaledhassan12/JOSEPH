package com.khaledhassan.joseph.ui.screens

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.khaledhassan.joseph.recordings.Recording
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.DEVELOPER_HEAD
import com.khaledhassan.joseph.ui.Screen
import com.khaledhassan.joseph.ui.TALK_CHART
import com.khaledhassan.joseph.ui.UiState
import com.khaledhassan.joseph.ui.WEEK_CHART
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * The Developer page's two animations as runs of pictures rather than one: the
 * charts growing, and the portrait turning. A still cannot show either, so this
 * writes a frame every 40 ms of the page's own clock - taken from the screen
 * the app draws - into src/test/screenshots/motion/. The recording run uploads
 * that folder with the screenshots, and the clips Khaled is sent are made from
 * those frames.
 *
 * Nothing here runs on an ordinary push: the frames are only written with
 * -PrecordScreens=true (the same roborazzi record flag the screenshots use), so
 * a build that is not recording pays nothing for them, and no baseline is
 * expected of a file these write.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36], qualifiers = ScreenTest.PHONE)
class DeveloperMotionFrames : ScreenTest() {

    @Before fun onlyWhileTheScreensAreBeingRecorded() {
        assumeTrue(
            "the motion frames are written only with -PrecordScreens=true",
            System.getProperty("roborazzi.test.record") == "true",
        )
    }

    /** One frame in twenty-five a second, the rate the clips are played at. */
    private val stepMillis = 40L

    /** The chart growth, start to rest: the stagger of eight weeks plus the
     *  settle of the last of them. */
    private val growthMillis = 2_400L

    /** The portrait's turn, and the little after it that shows it has come to
     *  rest. */
    private val turnMillis = 1_800L

    /**
     * Both charts as they come up, from the moment the page is composed: the
     * bars from the floor and the talk time's line pulled into place behind
     * them. The phone this draws on is tall enough to hold the charts without
     * scrolling, so a frame is the chart and nothing else.
     */
    @Config(sdk = [36], qualifiers = "w360dp-h1200dp-hdpi")
    @Test fun theChartsGrowing() {
        compose.mainClock.autoAdvance = false
        page(developer(), settle = false)
        compose.mainClock.advanceTimeBy(60)
        write("charts-bars", WEEK_CHART, growthMillis)
    }

    /** The talk time's line on its own, in the same run of frames: the two
     *  charts grow together, and the clip is the pair of them. */
    @Config(sdk = [36], qualifiers = "w360dp-h1200dp-hdpi")
    @Test fun theTalkLineGrowing() {
        compose.mainClock.autoAdvance = false
        page(developer(), settle = false)
        compose.mainClock.advanceTimeBy(60)
        write("charts-line", TALK_CHART, growthMillis)
    }

    /** The head as the page opens: the portrait turning the whole way round,
     *  slowly, with the name beside it standing still. */
    @Test fun thePortraitTurning() {
        compose.mainClock.autoAdvance = false
        page(developer(), settle = false)
        compose.mainClock.advanceTimeBy(60)
        write("portrait", DEVELOPER_HEAD, turnMillis)
    }

    /** The page at rest, the same frame the screenshots keep, for a look at the
     *  layout that the clips cannot give. */
    @Test fun thePageAtRest() {
        page(developer())
        compose.onRoot().captureRoboImage("src/test/screenshots/motion/developer-still.png", roborazziOptions = OPTIONS)
    }

    /** [tag]'s pixels every [millis], written as `motion/<name>-000.png` and
     *  on. The clock is only stepped here, never left to run, so each file is
     *  the frame that moment of the animation draws. */
    private fun write(name: String, tag: String, millis: Long) {
        var at = 0L
        var index = 0
        while (at <= millis) {
            val node: SemanticsNodeInteraction = compose.onNodeWithTag(tag)
            node.captureRoboImage(frame(name, index), roborazziOptions = OPTIONS)
            compose.mainClock.advanceTimeBy(stepMillis)
            at += stepMillis
            index++
        }
    }

    private fun frame(name: String, index: Int) = "src/test/screenshots/motion/%s-%03d.png".format(name, index)

    private fun page(state: UiState, settle: Boolean = true) {
        val vm = viewModel(state)
        show(settle = settle) { AppScaffold(state, vm) }
    }

    /** [Fixtures.recordings] with the milliseconds their labels describe, as
     *  the screenshot tests give them: the page adds up milliseconds, and a
     *  list carrying only the label would draw a talk time of "--:--". */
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

    private fun developer() = Fixtures.ready().copy(
        screen = Screen.DEVELOPER,
        appVersion = "1.18.0",
        recordings = withLengths(),
    )
}
