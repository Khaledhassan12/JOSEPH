package com.khaledhassan.joseph.recordings

import com.khaledhassan.joseph.calls.CallMatch

/**
 * A call recorded in parts - the recorder lost mid-call and started again
 * during it (SavePlan.isPart) - numbered in the list: "Part 1 of 2". Until
 * 1.14 its parts were rows with nothing to tie them together: the mark was
 * kept (RecordingMarks.Parts) and never drawn (1.4's found (a)).
 *
 * A part joined mid-call carries its call's start ([Recording.callAt], in
 * its tags too); the call's first part - the one cut when the recorder was
 * lost - only its own start. So a call's parts are those joined to one call
 * start that went one way, and at most one part before them, not joined,
 * the same way: the closest to the call's start of those that began in the
 * window the list's labels go by (CallMatch.sameCall) and before the first
 * joined one, and ended after the call began - it was recording when the
 * recorder was lost during the call; an earlier call's stopped early ended
 * before (1.14's review round 1: a call 20 s after another's took that
 * one's part for its own missing first). Its length is read where the list
 * has it. A call has only one such part - every later one joined - and a
 * later call's recording stopped early, a part too, began after this call's
 * joined ones. Numbered by start, among the parts in the list - one
 * in the trash is not counted. One alone - stopped early, or joined with
 * nothing recorded before it - is not numbered: it has no other to be
 * counted against.
 */
internal object PartNumbers {

    /**
     * The calls that came in parts, each as its parts in the order they were
     * recorded, and only where there are two or more of them. Pure.
     *
     * The one place that decides what belongs to what: the list numbers the
     * parts from it, and Auto Merge offers to join them from it, so a number
     * and a merge can never disagree about which recordings are one call.
     */
    fun calls(recordings: List<Recording>): List<List<Recording>> {
        val parts = recordings.filter { it.part && it.matchedStart != null }
        if (parts.size < 2) return emptyList()
        val firsts = parts.filter { it.callAt == null }
        val taken = HashSet<String>()
        val calls = ArrayList<List<Recording>>()
        // By the call's start: a part that could be either of two calls'
        // first is the earlier call's, whatever order the list is in.
        parts.filter { it.callAt != null }
            .groupBy { checkNotNull(it.callAt) to it.incoming }
            .entries.sortedBy { it.key.first }
            .forEach { (call, joined) ->
                val (callAt, incoming) = call
                val firstJoined = joined.minOf { checkNotNull(it.matchedStart) }
                val first = firsts
                    .filter { r ->
                        val at = checkNotNull(r.matchedStart)
                        r.incoming == incoming && r.name !in taken && at < firstJoined && CallMatch.sameCall(callAt, at) &&
                            (r.durationMillis <= 0 || at + r.durationMillis > callAt)
                    }
                    .minByOrNull { kotlin.math.abs(checkNotNull(it.matchedStart) - callAt) }
                first?.let { taken += it.name }
                val all = (listOfNotNull(first) + joined).sortedBy { it.matchedStart }
                if (all.size > 1) calls += all
            }
        return calls
    }

    /** [recordings], each part of a call with two or more given its
     *  [Recording.partOf]. Pure. */
    fun numbered(recordings: List<Recording>): List<Recording> {
        val calls = calls(recordings)
        if (calls.isEmpty()) return recordings
        val places = HashMap<String, Recording.PartOf>()
        for (call in calls) {
            call.forEachIndexed { i, r -> places[r.name] = Recording.PartOf(i + 1, call.size) }
        }
        return recordings.map { r -> places[r.name]?.let { r.copy(partOf = it) } ?: r }
    }
}
