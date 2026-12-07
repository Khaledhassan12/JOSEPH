package com.khaledhassan.joseph.recordings

/**
 * Which recordings Auto Merge would join, without being asked: the parts of
 * one call, and a call the recorder caught twice in one go.
 *
 * WHEN IT IS WORTH JOINING, AND WHEN IT IS NOT
 *
 * A call arrives as two recordings for two reasons: the recorder was lost
 * mid-call and started again (its parts, which [PartNumbers] already knows),
 * or the call came back - a second call with the same number a few minutes
 * after the first, a call waiting that split the file. Both leave a row that
 * is half a conversation, and both are the same job to fix. A call with the
 * same number three days later is not: those are two conversations, and
 * joining them would make one recording nobody asked for.
 *
 * So a group is either a call's own parts, or recordings with the same number
 * (the same caller where no number is known) that went the same way and are
 * chained while the gap between one's end and the next one's start is no more
 * than [GAP_MILLIS] - ten minutes, which is a long time to hold a line and a
 * short time to call the same person back about the same thing. Recordings
 * with neither a number nor a caller are never chained: there is nothing to
 * say they are one conversation, and a guess here writes a file.
 *
 * A MERGED CALL IS NOT OFFERED AGAIN
 *
 * A joined recording holds a whole call and starts when the call did, so it
 * overlaps the parts it was made from. Two recordings that overlap in time
 * are not one conversation recorded twice, they are one conversation and a
 * copy of it, so a chain is broken wherever one recording starts before the
 * one before it has ended. That is also what keeps a joined recording from
 * being offered for joining with its own parts, which are still in the list.
 *
 * Nothing here writes anything: it is the list, read. [groups] is pure, so the
 * icon's visibility, the order the sheet shows and what a merge writes all
 * come from one answer.
 */
object MergeCandidates {

    /** How close two calls with the same number have to be to be one
     *  conversation: ten minutes between the end of one and the start of the
     *  next. */
    const val GAP_MILLIS = 10L * 60L * 1000L

    /**
     * Recordings worth joining, each group in the order it will play, with
     * when it begins and how long it lasts.
     */
    data class Group(
        val names: List<String>,
        val startAt: Long,
        val durationMillis: Long,
    )

    /** The groups in [recordings], earliest first, each of two or more. Pure. */
    fun groups(recordings: List<Recording>): List<Group> {
        val groups = ArrayList<Group>()
        val inParts = HashSet<String>()
        for (call in PartNumbers.calls(recordings)) {
            for (part in call) inParts += part.name
            groups += groupOf(call)
        }
        // What is left, by who the call was with: the number when the call log
        // gave one, the caller's name otherwise, and never a recording that
        // knows neither.
        recordings
            .filter { it.name !in inParts && it.matchedStart != null }
            .groupBy { keyOf(it) }
            .filterKeys { it != null }
            .forEach { (_, same) ->
                for (chain in chains(same.sortedBy { it.matchedStart })) groups += groupOf(chain)
            }
        return groups.sortedBy { it.startAt }
    }

    /**
     * Who a call was with, for deciding what is one conversation: the number
     * the call log gave, or the caller's name where it gave none, and the
     * direction. Null where the recording knows neither, which is never
     * chained. Pure.
     */
    fun keyOf(recording: Recording): String? {
        val who = recording.number?.trim()?.ifEmpty { null }?.let { "n:$it" }
            ?: recording.caller?.trim()?.ifEmpty { null }?.let { "c:$it" }
            ?: return null
        return "$who/${if (recording.incoming) "in" else "out"}"
    }

    /**
     * Every recording of the same conversation as [from], in the order they
     * were recorded - [from] among them. What "merge everything with this
     * number" adds to the sheet, and the same answer the icon is shown by for
     * that group. Pure.
     */
    fun sameConversation(recordings: List<Recording>, from: Recording): List<Recording> {
        val key = keyOf(from) ?: return listOf(from)
        return recordings.filter { keyOf(it) == key && it.matchedStart != null }.sortedBy { it.matchedStart }
    }

    /** Whether anything is worth joining at all: what the icon is shown by. */
    fun any(recordings: List<Recording>): Boolean = groups(recordings).isNotEmpty()

    /**
     * [sorted] by start, cut into runs where each recording begins after the
     * one before it has ended and within [GAP_MILLIS] of it. Pure.
     */
    private fun chains(sorted: List<Recording>): List<List<Recording>> {
        val chains = ArrayList<List<Recording>>()
        var run = ArrayList<Recording>()
        for (recording in sorted) {
            val at = recording.matchedStart ?: continue
            val previous = run.lastOrNull()
            if (previous == null) {
                run += recording
                continue
            }
            val previousAt = checkNotNull(previous.matchedStart)
            val ended = previousAt + previous.durationMillis.coerceAtLeast(0)
            val gap = at - ended
            if (gap in 0..GAP_MILLIS) {
                run += recording
            } else {
                if (run.size > 1) chains += run
                run = arrayListOf(recording)
            }
        }
        if (run.size > 1) chains += run
        return chains
    }

    private fun groupOf(members: List<Recording>): Group = Group(
        names = members.map { it.name },
        startAt = members.first().matchedStart ?: 0L,
        durationMillis = members.sumOf { it.durationMillis },
    )
}
