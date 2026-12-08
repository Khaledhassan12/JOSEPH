package com.khaledhassan.joseph.ui.screens

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.recordings.CallMerge
import com.khaledhassan.joseph.recordings.MergePlan
import com.khaledhassan.joseph.recordings.Waveforms
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.LocalInventedLevels
import com.khaledhassan.joseph.ui.MainViewModel
import com.khaledhassan.joseph.ui.Merging
import com.khaledhassan.joseph.ui.UiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * The two things 1.17.2 got wrong in the merge sheet, pressed the way the user
 * presses them (found on the phone, 2026-12-08):
 *
 * - «خليه باسم المكالمة», the dialog's "keep the call name", did nothing at
 *   all: it cleared the question and asked [com.khaledhassan.joseph.ui.RecordingsList.confirmMerge]
 *   again, which read the empty name box as a fresh press of Merge and put the
 *   question straight back.
 * - The part being heard drew a still picture: the list's plain strip, not the
 *   player's, so nothing moved while the sound went on.
 *
 * The merge itself is not run here - these recordings have no files - so the
 * join is caught as it begins, which is the step that was broken: the question
 * answered, the sheet busy, nothing asked again.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36], qualifiers = ScreenTest.PHONE)
class MergeNameTest : ScreenTest() {

    /** Three parts with a length each, so the sheet has something to add up and
     *  a position can fall inside the first of them. */
    private val parts = Fixtures.recordings().take(3).mapIndexed { index, recording ->
        recording.copy(durationMillis = (index + 1) * 60_000L)
    }

    private val listed = Fixtures.recordings().map { recording ->
        parts.firstOrNull { it.name == recording.name } ?: recording
    }

    private fun merging(
        asking: Boolean = false,
        heard: String? = null,
        positionMs: Int = 0,
    ): UiState = Fixtures.ready().copy(
        recordings = listed,
        mergeCalls = true,
        selecting = true,
        selected = parts.map { it.name }.toSet(),
        merging = Merging(MergePlan(parts.map { it.name }), askingName = asking),
        playingName = heard,
        playing = heard != null,
        positionMs = positionMs,
        durationMs = heard?.let { name -> listed.first { it.name == name }.durationMillis.toInt() } ?: 0,
    )

    /** The screen over [vm]'s state as it changes, with a waveform on every
     *  part: the cache holds nothing in a test, so without invented levels the
     *  sheet's strip would be drawn empty and say nothing about the player. */
    private fun showHome(vm: MainViewModel) = show {
        val state by vm.state.collectAsState()
        CompositionLocalProvider(
            LocalInventedLevels provides { name -> Waveforms.invented(name.hashCode().toLong()) },
        ) {
            AppScaffold(state, vm)
        }
    }

    /** The button that did nothing: the question is answered, and the join it
     *  was holding back begins - in Arabic, where he pressed it. */
    @Config(qualifiers = "ar-rEG-w360dp-h800dp-hdpi")
    @Test fun keepingTheCallNameJoinsTheParts() {
        val vm = viewModel(merging(asking = true))
        // Every state the view model passes through, so the join is caught as
        // it starts even if it has failed by the time the click returns.
        val seen = mutableListOf<Merging?>()
        val watching = CoroutineScope(Dispatchers.Unconfined).launch {
            vm.state.collect { seen += it.merging }
        }
        showHome(vm)
        compose.onNodeWithText(Strings.get(R.string.mergesheets_name_needed_auto)).performClick()
        compose.waitForIdle()
        watching.cancel()
        assertTrue(
            "the question was put back instead of answered: " +
                seen.map { "asked=${it?.askingName} busy=${it?.busy}" },
            seen.any { it != null && !it.askingName && it.busy },
        )
    }

    /** And the gate it answers still holds: Merge with an empty box asks, and
     *  joins nothing. */
    @Test fun mergingWithNoNameAsksFirst() {
        val vm = viewModel(merging())
        showHome(vm)
        compose.onNodeWithText(Strings.get(R.string.mergesheets_merge_n, parts.size)).performClick()
        compose.waitForIdle()
        val after = vm.state.value.merging
        assertTrue("the merge began with no name: $after", after?.busy == false)
        assertTrue("no question was asked: $after", after?.askingName == true)
    }

    /** The part being heard draws the list's player strip, which is what fills
     *  in and moves; every other part keeps the plain one. */
    @Test fun thePartBeingHeardDrawsThePlayerStrip() {
        val vm = viewModel(merging(heard = parts[0].name, positionMs = 40_000))
        showHome(vm)
        compose.onNodeWithContentDescription(Strings.get(R.string.waveformscrubber_position_in_the_recording))
            .assertExists()
    }

    @Test fun aSheetWithNothingPlayingDrawsNoPlayer() {
        val vm = viewModel(merging())
        showHome(vm)
        compose.onNodeWithContentDescription(Strings.get(R.string.waveformscrubber_position_in_the_recording))
            .assertDoesNotExist()
    }

    /** The name a join takes when the name is left to the app: the call's own
     *  name with the fixed word after it, so the joined file can never be read
     *  as the part it was made from (his words, 2026-12-08). */
    @Test fun theAutomaticNameCarriesTheWord() {
        val at = Date(Fixtures.NOW)
        val plain = CallMerge.fileName(at, incoming = true, typed = "")
        val joined = CallMerge.joinedName(at, incoming = true, typed = "")
        val word = Strings.get(R.string.mergesheets_merged_name)
        assertEquals(
            "$plain with \"$word\" after it",
            plain.substringBeforeLast('.') + "_" + word + ".ogg",
            joined,
        )
    }

    /** And in Arabic, where the word is Arabic: the same template, in the
     *  app's own language. */
    @Config(qualifiers = "ar-rEG-w360dp-h800dp-hdpi")
    @Test fun theAutomaticNameCarriesTheArabicWord() {
        val at = Date(Fixtures.NOW)
        val plain = CallMerge.fileName(at, incoming = true, typed = "")
        val joined = CallMerge.joinedName(at, incoming = true, typed = "")
        assertTrue(joined, joined != plain)
        assertTrue(joined, joined.contains("مدموج"))
    }

    /** A name the user typed is still theirs: the word is for the name left
     *  to the app, not added on top of what someone wrote. */
    @Test fun aTypedNameIsKeptAsItIs() {
        val at = Date(Fixtures.NOW)
        val typed = "Standup with the team"
        assertEquals(
            CallMerge.fileName(at, incoming = true, typed = typed),
            CallMerge.joinedName(at, incoming = true, typed = typed),
        )
    }
}
