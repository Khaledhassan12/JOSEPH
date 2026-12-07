package com.khaledhassan.joseph.ui.screens

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.khaledhassan.joseph.ui.AnswerUi
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.recordings.MergeCandidates
import com.khaledhassan.joseph.recordings.MergePlan
import com.khaledhassan.joseph.ui.Merging
import com.khaledhassan.joseph.ui.Screen
import com.khaledhassan.joseph.ui.UiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * The merge as drawn: the selection toolbar with its merge button, and the
 * sheet that puts a call's parts in order - against the PNGs in
 * app/src/test/screenshots, which recordScreens writes anew.
 *
 * The recordings are three of the fixtures with lengths of their own: the
 * sheet adds them up, and a list of "--:--" would say nothing about the one
 * number that matters there.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36], qualifiers = ScreenTest.PHONE)
class MergeScreenshots : ScreenTest() {

    /** "4:12" in milliseconds. The rows show the labels and the sheet adds
     *  the parts up, so both come from one place. */
    private fun lengthOf(label: String): Long {
        val (minutes, seconds) = label.split(":")
        return (minutes.toLong() * 60 + seconds.toLong()) * 1000L
    }

    private val parts = Fixtures.recordings().take(3)
        .map { it.copy(durationMillis = lengthOf(it.durationLabel)) }

    /** The list the screen reads, with those three parts in it: the sheet finds
     *  its rows by name in the list, so their lengths have to be there and not
     *  only in [parts] - otherwise the sheet adds up three zeroes. */
    private val listed = Fixtures.recordings().map { recording ->
        parts.firstOrNull { it.name == recording.name } ?: recording
    }

    private fun home(state: UiState) {
        val vm = viewModel(state, AnswerUi(enabled = true))
        show { AppScaffold(state, vm) }
    }

    @Config(qualifiers = "+night")
    @Test fun mergeSheet() {
        home(
            Fixtures.ready().copy(
                recordings = listed,
                mergeCalls = true,
                selecting = true,
                selected = parts.map { it.name }.toSet(),
                merging = Merging(MergePlan(parts.map { it.name })),
            ),
        )
        snapWithDialog("home-merge-sheet-dark")
    }

    /** The switch itself, with its two lines, where it sits in Settings - the
     *  Recording group's last row, so brought into view. */
    @Test fun theSetting() {
        val state = Fixtures.ready().copy(screen = Screen.SETTINGS, mergeCalls = true)
        show { AppScaffold(state, viewModel(state)) }
        compose.onNodeWithText("Merge split calls").performScrollTo()
        snap("settings-merge")
    }

    @Test fun toolbarWithMerge() {
        home(
            Fixtures.ready().copy(
                mergeCalls = true,
                selecting = true,
                selected = parts.take(2).map { it.name }.toSet(),
            ),
        )
        snap("home-selecting-merge")
    }

    /** A part left out: struck through and faded, still there to be put back,
     *  and the button counting what is left. */
    @Config(qualifiers = "+night")
    @Test fun mergeSheetWithAPartLeftOut() {
        home(
            Fixtures.ready().copy(
                recordings = listed,
                mergeCalls = true,
                selecting = true,
                selected = parts.map { it.name }.toSet(),
                merging = Merging(MergePlan(parts.map { it.name }, excluded = setOf(parts[1].name))),
            ),
        )
        snapWithDialog("home-merge-sheet-left-out-dark")
    }

    /** The parts added to a recording already there: the chips pick which
     *  one, and the sheet says what happens to it. */
    @Config(qualifiers = "+night")
    @Test fun mergeSheetAddingToARecording() {
        home(
            Fixtures.ready().copy(
                recordings = listed,
                mergeCalls = true,
                selecting = true,
                selected = parts.map { it.name }.toSet(),
                merging = Merging(MergePlan(parts.map { it.name }, target = parts[0].name)),
            ),
        )
        snapWithDialog("home-merge-sheet-onto-dark")
    }

    /** Auto Merge's icon, in the chip row: shown only when the list knows of a
     *  call that came in parts. */
    @Test fun autoMergeIcon() {
        home(
            Fixtures.ready().copy(
                recordings = listed,
                mergeCalls = true,
                mergeGroups = listOf(
                    MergeCandidates.Group(parts.take(2).map { it.name }, 1_795_000_000_000L, parts.take(2).sumOf { it.durationMillis }),
                ),
            ),
        )
        snap("home-auto-merge")
    }

    /** And not there at all when there is nothing worth joining. */
    @Test fun noAutoMergeIcon() {
        home(Fixtures.ready().copy(recordings = listed, mergeCalls = true, mergeGroups = emptyList()))
        snap("home-auto-merge-none")
    }
}
