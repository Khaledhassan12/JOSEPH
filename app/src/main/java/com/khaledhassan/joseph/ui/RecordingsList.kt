package com.khaledhassan.joseph.ui

import android.app.Application
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.recordings.Recording
import com.khaledhassan.joseph.recordings.CallMerge
import com.khaledhassan.joseph.recordings.Favourites
import com.khaledhassan.joseph.recordings.MergeCandidates
import com.khaledhassan.joseph.recordings.MergePlan
import com.khaledhassan.joseph.recordings.RecordingMarks
import com.khaledhassan.joseph.recordings.RecordingTags
import com.khaledhassan.joseph.recordings.RecordingLibrary
import com.khaledhassan.joseph.recordings.Trash
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The home screen's lists: the chips and search of both tabs, the
 * Recordings tab's paging, keep marks, and selection with its keep and
 * delete.
 */
internal class RecordingsList(
    private val app: Application,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<UiState>,
    private val log: ActionLog,
    private val actions: Actions,
    private val reading: Reading,
    private val playback: Playback,
    private val trash: TrashActions,
) {
    fun setQuery(query: String) = state.update { current ->
        // Searching stays live during selection now, so a query can narrow the
        // list out from under picked rows. Any selection that no longer matches
        // has left the visible list, and must leave the selection with it - a
        // later delete acts on names, and would otherwise take a row the user
        // can no longer see. Widening the query keeps everything, as it should.
        val next = current.copy(recordingsNarrowing = current.recordingsNarrowing.copy(query = query))
        next.copy(selected = stillShown(next))
    }

    /** A chip of the Recordings tab tapped. Leaves a selection to the rows
     *  still shown, as a search does: the chips are hidden while selecting,
     *  but whichever way the list narrows, a delete must not take a row it
     *  has stopped showing - only the sources' chip made sure of that. */
    fun tapRecordingsChip(chip: ListChip) = state.update { current ->
        val next = current.copy(recordingsNarrowing = current.recordingsNarrowing.tapped(chip))
        next.copy(selected = stillShown(next))
    }

    /** The narrowing line's Show all: every chip off, the search folded away
     *  with what was typed. Widening, so the selection stays as it is. */
    fun showAllRecordings() = state.update { it.copy(recordingsNarrowing = RecordingsNarrowing()) }

    fun showAllCalls() = state.update { it.copy(callsNarrowing = CallsNarrowing()) }

    /** Details' "All calls with ...": the tab it was opened on narrowed to
     *  [person], whatever narrowed it before - all of theirs, as it says -
     *  with the row of [recording], which may be playing, in view. */
    fun showCallsWith(person: Person, recording: Recording) = state.update { current ->
        when (current.homeTab) {
            HomeTab.RECORDINGS -> {
                val next = current.copy(recordingsNarrowing = RecordingsNarrowing(person = person))
                next.copy(selected = stillShown(next)).bringing(recording.name)
            }
            HomeTab.CALLS -> current.copy(callsNarrowing = CallsNarrowing(person = person), reveal = recording.name)
        }
    }

    /** A chip of the Calls tab tapped. */
    fun tapCallsChip(chip: ListChip) = state.update { it.copy(callsNarrowing = it.callsNarrowing.tapped(chip)) }

    fun setCallsQuery(query: String) = state.update { it.copy(callsNarrowing = it.callsNarrowing.copy(query = query)) }

    /** Mark one recording to keep, or take the mark off. Kept recordings are
     *  never auto-deleted. */
    fun toggleKept(recording: Recording) {
        RecordingMarks.Keep.set(app, listOf(recording.name), !recording.kept)
        reading.refresh()
        keepInFiles(listOf(recording))
    }

    /**
     * The star on a row tapped: Joseph's own answer for that number - or that
     * caller's name, where there is no number - and every row with it shows the
     * same at once.
     *
     * The list is not read again. A star is not worth a scan of every file, and
     * the reading would put the rows back under the finger that tapped it, so
     * the row would lose the bounce the tap just started.
     */
    fun toggleFavourite(recording: Recording) {
        val key = recording.favouriteKey ?: return
        val marked = !recording.callerFavorite
        Favourites.mark(app, key, marked)
        state.update { current ->
            val next = current.copy(
                recordings = current.recordings.map { if (it.favouriteKey == key) it.copy(callerFavorite = marked) else it },
                trashed = current.trashed.map { if (it.favouriteKey == key) it.copy(callerFavorite = marked) else it },
                calls = current.calls.map { if (Favourites.key(it.number, it.label) == key) it.copy(favorite = marked) else it },
            )
            // With the Favourites chip on, a star taken off takes its row out
            // of the list: a picked row that is no longer shown must leave the
            // selection with it, or a later delete would take a row the user
            // can no longer see.
            next.copy(selected = stillShown(next))
        }
    }

    /** The mark into the files too, so a reinstall finds it (RecordingTags):
     *  as the preferences have it when the write runs, which is after the
     *  list has it - the preferences say it at once, the files take a write
     *  each. */
    private fun keepInFiles(recordings: List<Recording>) {
        scope.launch(Dispatchers.IO) { RecordingTags.writeKept(app, recordings) }
    }

    /** The selection toolbar's keep: marks every picked recording, or - when
     *  all of them are kept already - takes the mark off them all. */
    fun keepSelected() {
        val current = state.value
        val picked = current.recordings.filter { it.name in current.selected }
        if (picked.isEmpty()) return
        val kept = !picked.all { it.kept }
        RecordingMarks.Keep.set(app, picked.map { it.name }, kept = kept)
        state.update { it.copy(selecting = false, selected = emptySet()) }
        reading.refresh()
        keepInFiles(picked.filter { it.kept != kept })
    }

    /**
     * Show the next batch of older recordings.
     */
    fun showMore() = state.update { it.copy(visibleCount = it.visibleCount + PAGE) }

    /** [name]'s row brought into view (UiState.reveal). */
    fun onRevealed(name: String) = state.update { if (it.reveal == name) it.copy(reveal = null) else it }

    /**
     * Enter selection mode from the header, with nothing chosen yet.
     *
     * Long-press is the documented way into selection on Android and it is
     * supported below, but it is an invisible affordance: nothing on screen
     * says it is there. This is the visible way in, for the majority who will
     * never think to try holding a row down.
     */
    fun startSelecting() {
        // Selecting stops playback. The scrubber is hidden while selecting,
        // so a recording left playing under it was playing invisibly, with no
        // control on screen that could stop it.
        playback.stopPlayback()
        rememberSelectHintSeen()
        state.update { it.copy(selecting = true, selected = emptySet(), selectHintSeen = true) }
    }

    /** Long-press, or a tap on a row's photo: enter selection with this one chosen. */
    fun startSelecting(recording: Recording) {
        playback.stopPlayback()
        rememberSelectHintSeen()
        state.update { it.copy(selecting = true, selected = setOf(recording.name), selectHintSeen = true) }
    }

    /** The tip's x: it is not shown again. */
    fun dismissSelectHint() {
        rememberSelectHintSeen()
        state.update { it.copy(selectHintSeen = true) }
    }

    /** The tap-a-photo hint has done its job once selection has been used. */
    private fun rememberSelectHintSeen() {
        SelectHint.markSeen(app)
    }

    fun toggleSelected(recording: Recording) = state.update { current ->
        val next = if (recording.name in current.selected) {
            current.selected - recording.name
        } else {
            current.selected + recording.name
        }
        // Unpicking the last one leaves selection mode, as Gmail does: an empty
        // selection toolbar is a mode hanging around with nothing to act on, and
        // the photo that dropped you in is the natural way back out.
        if (next.isEmpty()) current.copy(selecting = false, selected = emptySet())
        else current.copy(selected = next)
    }

    /** Everything currently listed, which is not necessarily everything there
     *  is - the list pages, and selecting rows the user cannot see would be a
     *  quiet way to delete more than they meant to. */
    fun selectAllVisible() = state.update { current ->
        // "All visible" means all that pass the search and preset - the same
        // rows the list is showing - not every recording on disk.
        val visible = filterRecordings(current.recordings, current.recordingsNarrowing).take(current.visibleCount)
        current.copy(selected = visible.map { it.name }.toSet())
    }

    fun clearSelection() = state.update { it.copy(selecting = false, selected = emptySet()) }

    /** Unpick everything but stay in selection mode: the user is still
     *  choosing, they have just changed their mind about all of it. */
    fun deselectAll() = state.update { it.copy(selected = emptySet()) }

    /**
     * The selection toolbar's merge: the picked recordings on the sheet that
     * puts them in order (MergeSheets).
     *
     * Oldest first, because the order a call's parts were recorded in is the
     * order they were said in, and it is the order wanted almost every time;
     * the arrows are for the rest. A part whose start nothing knows goes last
     * rather than at 1970.
     */
    fun askMergeSelected() {
        val current = state.value
        val picked = current.recordings.filter { it.name in current.selected }
        if (picked.size < 2) return
        val order = picked.sortedBy { it.matchedStart ?: it.startedAtMillis ?: Long.MAX_VALUE }
        state.update { it.copy(merging = Merging(MergePlan(order.map { recording -> recording.name }))) }
    }

    /**
     * Auto Merge: everything the list already knows is one conversation, joined
     * without a sheet.
     *
     * The icon is only shown when [MergeCandidates] has found something, so
     * pressing it never opens an empty question. It runs the groups one after
     * another, counting them into [UiState.autoMerging] so the toolbar can say
     * how far it has got, and says one line at the end: a long call is a lot of
     * bytes, and five messages about five joins is noise.
     */
    fun autoMerge() {
        val current = state.value
        if (current.autoMerging != null) return
        val groups = current.mergeGroups
        if (groups.isEmpty()) return
        state.update { it.copy(autoMerging = AutoMerging(0, groups.size)) }
        scope.launch {
            val byName = state.value.recordings.associateBy { it.name }
            var merged = 0
            var couldNot = 0
            var moved = 0
            for ((index, group) in groups.withIndex()) {
                val parts = group.names.mapNotNull { byName[it] }
                if (parts.size >= 2) {
                    when (val outcome = CallMerge.merge(app, parts)) {
                        is CallMerge.Outcome.Merged -> {
                            merged++
                            moved += outcome.absorbed
                        }
                        is CallMerge.Outcome.Failed -> couldNot++
                    }
                }
                state.update { it.copy(autoMerging = AutoMerging(index + 1, groups.size)) }
            }
            state.update { it.copy(autoMerging = null, selecting = false, selected = emptySet()) }
            log.tell(
                when {
                    couldNot > 0 -> Strings.get(R.string.automerge_some_could_not, merged, couldNot)
                    else -> Strings.plural(R.plurals.automerge_joined, merged, merged)
                },
            )
            reading.refresh()
        }
    }

    /** One part of the merge moved a place: an arrow beside it in the sheet. */
    fun moveMerging(from: Int, to: Int) = state.update { current ->
        val merging = current.merging ?: return@update current
        if (merging.busy) current else current.copy(merging = merging.copy(plan = merging.plan.moved(from, to)))
    }

    /** The name the user gave the joined recording, as they type it. */
    fun nameMerging(text: String) = state.update { current ->
        val merging = current.merging ?: return@update current
        if (merging.busy) current else current.copy(merging = merging.copy(plan = merging.plan.named(text)))
    }

    /** A part taken out of the merge, or put back where it was. */
    fun toggleMergingPart(name: String) = state.update { current ->
        val merging = current.merging ?: return@update current
        if (merging.busy) current
        else current.copy(merging = merging.copy(plan = merging.plan.without(name, out = !merging.plan.isExcluded(name))))
    }

    /** What happens to the parts once the joined file is whole. */
    fun setMergingOriginals(policy: MergePlan.Originals) = state.update { current ->
        val merging = current.merging ?: return@update current
        if (merging.busy) current else current.copy(merging = merging.copy(plan = merging.plan.keeping(policy)))
    }

    /** The parts added to one of the recordings picked instead of a new file,
     *  or - with null - a new file again. */
    fun setMergingTarget(name: String?) = state.update { current ->
        val merging = current.merging ?: return@update current
        if (merging.busy) current else current.copy(merging = merging.copy(plan = merging.plan.onto(name)))
    }

    /**
     * Every recording of the same conversation as the first part, in the merge:
     * "Merge everything with this number", from inside the sheet.
     *
     * The same answer Auto Merge gives for one group ([MergeCandidates]): the
     * number the call log gave, or the caller where it gave none, and the same
     * direction. Parts left out stay left out, because the user said so.
     */
    fun mergeEverythingWithThisNumber() {
        val current = state.value
        val merging = current.merging ?: return
        if (merging.busy) return
        val byName = current.recordings.associateBy { it.name }
        val from = merging.plan.order.firstNotNullOfOrNull { byName[it] } ?: return
        val same = MergeCandidates.sameConversation(current.recordings, from).map { it.name }
        if (same.size < 2) return
        state.update { it.copy(merging = it.merging?.copy(plan = it.merging.plan.copy(order = same))) }
    }

    /** A part played inside the sheet, to hear it before joining it. The same
     *  player as everywhere else: a second one would talk over this one. */
    fun playMergingPart(recording: Recording) {
        if (state.value.playingName == recording.name) playback.stopPlayback() else playback.play(recording)
    }

    /** The sheet closed without joining anything: the selection stays. */
    fun cancelMerge() = state.update { it.copy(merging = null) }

    /** The name dialog closed without an answer: the sheet stays, nothing is
     *  joined. */
    fun dismissMergeName() = state.update { current ->
        val merging = current.merging ?: return@update current
        if (merging.busy) current else current.copy(merging = merging.copy(askingName = false))
    }

    /** "Type a name" in the dialog: it closes, and the box takes the focus. */
    fun writeMergeName() = state.update { current ->
        val merging = current.merging ?: return@update current
        current.copy(merging = merging.copy(askingName = false, nameFocused = true))
    }

    /** The box has the focus it was asked for: the sheet says so, once. */
    fun mergeNameFocusTaken() = state.update { current ->
        val merging = current.merging ?: return@update current
        if (!merging.nameFocused) current else current.copy(merging = merging.copy(nameFocused = false))
    }

    /** "Keep the call's name" in the dialog: the merge it was holding back.
     *
     * The question is answered here, not by clearing the flag and asking
     * [confirmMerge] again: that read the empty name box as a fresh press of
     * Merge and put the question straight back, so the button did nothing at
     * all (found on 1.17.2, 2026-12-08). */
    fun useAutomaticName() {
        state.update { current ->
            val merging = current.merging ?: return@update current
            current.copy(merging = merging.copy(askingName = false))
        }
        confirmMerge(named = true)
    }

    /** "Advanced settings" opened or shut: it holds what the merge does to the
     *  user's other files, and the ordinary merge never needs it. */
    fun toggleMergeAdvanced() = state.update { current ->
        val merging = current.merging ?: return@update current
        if (merging.busy) current else current.copy(merging = merging.copy(advanced = !merging.advanced))
    }

    /**
     * Join what the sheet shows, in the order it shows it.
     *
     * [named] says the name question has been answered - the dialog's "keep
     * the call's name" - so an empty box is the app's own name for the call
     * rather than a merge to ask about again.
     *
     * The sheet stays up while it runs - a long call is a lot of bytes - and
     * the selection stays picked, so a failure leaves the user where they were
     * with the order they chose. It closes only when there is something to
     * say, either way.
     */
    fun confirmMerge(named: Boolean = false) {
        val current = state.value
        val merging = current.merging ?: return
        if (merging.busy) return
        val plan = merging.plan
        // No name, no merge. The sheet asks first - with the shape the
        // automatic name takes - rather than joining a call the user meant to
        // name; nothing is written and no part moves while that question
        // stands (MergeSheets.MergeNameQuestion, useAutomaticName).
        if (plan.name.isBlank() && !named) {
            state.update { it.copy(merging = merging.copy(askingName = true)) }
            return
        }
        val byName = current.recordings.associateBy { it.name }
        val parts = plan.parts.mapNotNull { byName[it] }
        val onto = plan.target?.let { byName[it] }
        if (!plan.canMerge || parts.isEmpty()) {
            state.update { it.copy(merging = null) }
            return
        }
        state.update { it.copy(merging = merging.copy(busy = true)) }
        scope.launch {
            when (val outcome = CallMerge.merge(app, parts, plan.name, plan.originals, onto)) {
                is CallMerge.Outcome.Merged -> {
                    state.update { it.copy(merging = null, selecting = false, selected = emptySet()) }
                    log.tell(
                        if (outcome.absorbed > 0) Strings.plural(R.plurals.callmerge_moved_parts, outcome.absorbed, outcome.absorbed)
                        else Strings.get(R.string.callmerge_merged),
                    )
                    reading.refresh()
                }
                is CallMerge.Outcome.Failed -> {
                    log.tell(outcome.reason)
                    state.update { it.copy(merging = it.merging?.copy(busy = false)) }
                }
            }
        }
    }

    fun askDeleteSelected() = state.update { it.copy(confirmingDeleteSelected = true) }

    fun cancelDeleteSelected() = state.update { it.copy(confirmingDeleteSelected = false) }

    /**
     * Delete what is selected - to Recently deleted, where it can be restored
     * for 30 days (see Trash).
     *
     * Selection mode ends whether or not every deletion succeeded. Leaving the
     * user in a toolbar showing a count that no longer means anything is worse
     * than making them tap Select again.
     */
    fun confirmDeleteSelected() {
        state.update { it.copy(confirmingDeleteSelected = false) }
        // What the question counted, read as it is answered, as Delete all
        // for good does: read after the wait for busy, a row picked meanwhile
        // went to Recently deleted unasked.
        val current = state.value
        // Less what a yes still waiting its turn has: said yes to again
        // while busy, the rows were moved twice (Claims).
        val doomed = claims.take(current.recordings.filter { it.name in current.selected })
        if (doomed.isEmpty()) return
        actions.run(Action.DELETE_SELECTED) {
            try {
                // Those still listed once its turn comes: one gone meanwhile -
                // from its notification, or auto-delete - said "could not
                // move 1" after a delete that worked.
                val listed = state.value.recordings.associateBy { it.uri }
                val still = doomed.mapNotNull { listed[it.uri] }
                if (still.any { it.name == state.value.playingName }) playback.stopPlayback()

                val result = withContext(Dispatchers.IO) {
                    Trash.trashAll(app, still)
                }
                // Any list open reads it again, as for a call saved: run past
                // its screen, a delete left a screen opened meanwhile listing
                // what had moved.
                if (result.deleted > 0) RecordingLibrary.announce("trash")
                // Whatever Android wants confirmed is not moved yet - its own
                // dialog comes next - so it is counted as asked, not as failed.
                trash.report(
                    result,
                    done = { Strings.get(R.string.trash_moved, it) },
                    couldNot = { Strings.get(R.string.recordingslist_could_not_move, it) },
                    leaving = true,
                )
                state.update { it.copy(selecting = false, selected = emptySet()) }
                reading.refresh()
            } finally {
                claims.letGo(doomed)
            }
        }
    }

    private val claims = Claims()
}
