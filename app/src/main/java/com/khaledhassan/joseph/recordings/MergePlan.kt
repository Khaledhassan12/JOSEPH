package com.khaledhassan.joseph.recordings

/**
 * What the merge sheet is arranging, as data: which recordings, in what
 * order, which of them the user has left out, what the joined file is called,
 * what happens to the originals, and whether the parts go onto a recording
 * that is already there.
 *
 * It is a value, not a screen's memory: the sheet draws it, the ViewModel
 * changes it, and a unit test can hold one without Android. Every change
 * returns a new plan rather than writing to this one, so a screen that is
 * recomposed mid-change cannot see half of one.
 *
 * WHY THE ORDER IS A LIST OF NAMES
 *
 * The recordings themselves are read from the list, which pages, and a part
 * scrolled out of the page is still a part of the merge. Names are what the
 * rest of the app keys recordings by - the selection, the marks, the trash -
 * so the plan says names and the caller resolves them once, when it runs.
 */
data class MergePlan(
    /** Every recording in the merge, in the order it will play. */
    val order: List<String>,
    /** The ones the user took out. They stay in [order], so putting one back
     *  returns it to the place it was in rather than to the end. */
    val excluded: Set<String> = emptySet(),
    /** What the user called the joined recording; empty for the app's own
     *  name for the call. */
    val name: String = "",
    /** What happens to the parts once the joined file is whole. */
    val originals: Originals = Originals.KEEP,
    /** A recording to add the parts to, instead of writing a new one: its name
     *  in the list. */
    val target: String? = null,
) {

    enum class Originals { KEEP, REMOVE }

    /** The recordings that will actually be joined, in order. The recording
     *  the parts are added to is not one of them: it is the first stream, and
     *  joining it to itself would double it. */
    val parts: List<String> get() = order.filter { it !in excluded && it != target }

    /** How many streams the join has: the parts, and the recording they are
     *  added to when there is one. */
    val sources: Int get() = parts.size + if (target != null) 1 else 0

    /** Two streams make a join; one does not, however it got there. */
    val canMerge: Boolean get() = sources >= 2

    /** Nothing is joined under the app's own name until the user says so: the
     *  sheet asks for a name first (RecordingsList.confirmMerge). */
    val nameNeeded: Boolean get() = name.isBlank()

    /** Why the button cannot be pressed, in the sheet's own words. */
    val blockedBy: Block? get() = when {
        canMerge -> null
        target != null -> Block.NOTHING_TO_ADD
        parts.isEmpty() -> Block.NOTHING_LEFT
        else -> Block.ONE_LEFT
    }

    enum class Block { ONE_LEFT, NOTHING_LEFT, NOTHING_TO_ADD }

    fun isExcluded(name: String): Boolean = name in excluded

    /** [name] taken out of the merge, or put back where it was. */
    fun without(name: String, out: Boolean): MergePlan {
        if (name !in order) return this
        val next = if (out) excluded + name else excluded - name
        // A recording taken out cannot be the one the parts are added to: the
        // sheet would show a target that is not in the merge.
        val stillTarget = if (out && name == target) null else target
        return if (next == excluded && stillTarget == target) this else copy(excluded = next, target = stillTarget)
    }

    /** One part moved to another place in the order: the arrows. */
    fun moved(from: Int, to: Int): MergePlan {
        if (from !in order.indices || to !in order.indices || from == to) return this
        val next = order.toMutableList()
        next.add(to, next.removeAt(from))
        return copy(order = next)
    }

    fun named(text: String): MergePlan = copy(name = text)

    fun keeping(policy: Originals): MergePlan = copy(originals = policy)

    /** The parts added to [target] instead of a new recording, or - with null -
     *  a new recording again. */
    fun onto(target: String?): MergePlan =
        if (target == this.target || (target != null && target !in order)) this else copy(target = target)
}
