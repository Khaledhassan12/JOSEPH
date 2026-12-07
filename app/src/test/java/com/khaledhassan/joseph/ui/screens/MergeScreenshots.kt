package com.khaledhassan.joseph.ui.screens

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.khaledhassan.joseph.ui.AnswerUi
import com.khaledhassan.joseph.ui.AppScaffold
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

    private val parts = Fixtures.recordings().take(3)
        .mapIndexed { i, recording -> recording.copy(durationMillis = (47 + i * 63) * 1000L) }

    private fun home(state: UiState) {
        val vm = viewModel(state, AnswerUi(enabled = true))
        show { AppScaffold(state, vm) }
    }

    @Config(qualifiers = "+night")
    @Test fun mergeSheet() {
        home(
            Fixtures.ready().copy(
                mergeCalls = true,
                selecting = true,
                selected = parts.map { it.name }.toSet(),
                merging = Merging(parts.map { it.name }),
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
}
