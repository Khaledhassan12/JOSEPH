package com.khaledhassan.joseph.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.khaledhassan.joseph.recordings.Waveforms
import com.khaledhassan.joseph.ui.AnswerUi
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.LocalInventedLevels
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
        .mapIndexed { index, recording ->
            // A time of the call's own: the fixture carries none until one is
            // given it, and a part's line should say when it was rather than
            // repeat the length its waveform line already ends with.
            recording.copy(
                durationMillis = lengthOf(recording.durationLabel),
                whenLabel = "21 Oct, 1${6 - index}:0${index + 2}",
            )
        }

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

    /** The same, with a waveform on every part: the rows read their levels
     *  from the cache, which holds nothing in a test, so the sheet's own strip
     *  would be drawn empty and the picture would say nothing about it. The
     *  levels are invented from the name, as the Theme screen's are. */
    private fun homeWithWaves(state: UiState) {
        val vm = viewModel(state, AnswerUi(enabled = true))
        show {
            CompositionLocalProvider(
                LocalInventedLevels provides { name -> Waveforms.invented(name.hashCode().toLong()) },
            ) {
                AppScaffold(state, vm)
            }
        }
    }

    @Config(qualifiers = "+night")
    @Test fun mergeSheet() {
        homeWithWaves(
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
        homeWithWaves(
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
        homeWithWaves(
            Fixtures.ready().copy(
                recordings = listed,
                mergeCalls = true,
                selecting = true,
                selected = parts.map { it.name }.toSet(),
                merging = Merging(MergePlan(parts.map { it.name }, target = parts[0].name), advanced = true),
            ),
        )
        compose.onNodeWithText("Advanced settings").performScrollTo()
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

    /** Merge pressed with the name box empty: the M3 question, with the shape
     *  the automatic name takes - the call's name and the green badge - rather
     *  than joining a call the user meant to name. */
    @Config(qualifiers = "+night")
    @Test fun theNameQuestion() {
        homeWithWaves(
            Fixtures.ready().copy(
                recordings = listed,
                mergeCalls = true,
                selecting = true,
                selected = parts.map { it.name }.toSet(),
                merging = Merging(MergePlan(parts.map { it.name }), askingName = true),
            ),
        )
        snapWithDialog("home-merge-sheet-name-question-dark")
    }

    /** Advanced settings, open in the sheet itself: what happens to the parts
     *  and adding them to a recording already there. */
    @Config(qualifiers = "+night")
    @Test fun advancedOpen() {
        homeWithWaves(
            Fixtures.ready().copy(
                recordings = listed,
                mergeCalls = true,
                selecting = true,
                selected = parts.map { it.name }.toSet(),
                merging = Merging(MergePlan(parts.map { it.name }), advanced = true),
            ),
        )
        compose.onNodeWithText("What happens to the parts").performScrollTo()
        snapWithDialog("home-merge-sheet-advanced-dark")
    }

    /** Shut, and saying what was set inside it: a switch moved in a folded
     *  section must not be invisible at the moment Merge is pressed. */
    @Config(qualifiers = "+night")
    @Test fun advancedShutSaysWhatIsSet() {
        homeWithWaves(
            Fixtures.ready().copy(
                recordings = listed,
                mergeCalls = true,
                selecting = true,
                selected = parts.map { it.name }.toSet(),
                merging = Merging(MergePlan(parts.map { it.name }, originals = MergePlan.Originals.REMOVE)),
            ),
        )
        compose.onNodeWithText("Advanced settings").performScrollTo()
        snapWithDialog("home-merge-sheet-advanced-shut-dark")
    }

    /** The sheet as he sees it, in Arabic and with a part being heard: the
     *  strip fills to where the sound is, with a line on it, instead of the
     *  still picture 1.17.2 drew (found on the phone, 2026-12-08). */
    @Config(qualifiers = "ar-rEG-w360dp-h800dp-night-hdpi")
    @Test fun mergeSheetArabicWhileAPartPlays() {
        homeWithWaves(
            Fixtures.ready().copy(
                recordings = listed,
                mergeCalls = true,
                selecting = true,
                selected = parts.map { it.name }.toSet(),
                merging = Merging(MergePlan(parts.map { it.name })),
                playingName = parts[0].name,
                playing = true,
                positionMs = 176_400,
                durationMs = parts[0].durationMillis.toInt(),
            ),
        )
        snapWithDialog("home-merge-sheet-arabic-playing")
    }

    /** The name question in Arabic, where he pressed the button that did
     *  nothing: the automatic name and the two answers. */
    @Config(qualifiers = "ar-rEG-w360dp-h800dp-night-hdpi")
    @Test fun theNameQuestionArabic() {
        homeWithWaves(
            Fixtures.ready().copy(
                recordings = listed,
                mergeCalls = true,
                selecting = true,
                selected = parts.map { it.name }.toSet(),
                merging = Merging(MergePlan(parts.map { it.name }), askingName = true),
            ),
        )
        snapWithDialog("home-merge-sheet-name-question-arabic")
    }

    /** The row a joined recording wears in the list: the green badge, beside
     *  the name of the call it holds whole. */
    @Test fun mergedRow() {
        home(
            Fixtures.ready().copy(
                recordings = listed.map { if (it.name == parts[0].name) it.copy(merged = true) else it },
                mergeCalls = true,
            ),
        )
        snap("home-merged-row")
    }
}
