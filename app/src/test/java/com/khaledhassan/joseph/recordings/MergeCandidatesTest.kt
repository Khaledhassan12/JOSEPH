package com.khaledhassan.joseph.recordings

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito

/** Which recordings Auto Merge would join, and which it would not. */
class MergeCandidatesTest {

    private val uri: Uri = Mockito.mock(Uri::class.java)
    private val call = 1_795_000_000_000L
    private val s = 1_000L
    private val minute = 60 * s

    private fun rec(
        name: String,
        at: Long,
        ms: Long = 5 * minute,
        number: String? = "+20 100 000 0001",
        caller: String? = null,
        incoming: Boolean = false,
        part: Boolean = false,
        callAt: Long? = null,
    ) = Recording(
        name = name, uri = uri, whenLabel = "", incoming = incoming, durationLabel = "", sizeLabel = "",
        durationMillis = ms, startUtc = at, callAt = callAt, part = part, number = number, caller = caller,
    )

    private fun names(list: List<Recording>) = MergeCandidates.groups(list).map { it.names }

    /** The same number, a few minutes after the first call ended: one
     *  conversation the recorder caught twice. */
    @Test fun theSameNumberSoonAfterIsOneGroup() {
        val first = rec("a", call)
        val second = rec("b", call + 5 * minute + 3 * minute)
        assertEquals(listOf(listOf("a", "b")), names(listOf(first, second)))
    }

    /** The same number three days later is a different conversation. */
    @Test fun theSameNumberDaysLaterIsNot() {
        val first = rec("a", call)
        val later = rec("b", call + 3 * 24 * 60 * minute)
        assertEquals(emptyList<List<String>>(), names(listOf(first, later)))
    }

    /** Ten minutes is the edge, and it counts as close. */
    @Test fun exactlyTenMinutesIsStillClose() {
        val first = rec("a", call)
        val second = rec("b", call + 5 * minute + MergeCandidates.GAP_MILLIS)
        assertEquals(listOf(listOf("a", "b")), names(listOf(first, second)))
    }

    @Test fun aSecondPastTenMinutesIsNot() {
        val first = rec("a", call)
        val second = rec("b", call + 5 * minute + MergeCandidates.GAP_MILLIS + s)
        assertEquals(emptyList<List<String>>(), names(listOf(first, second)))
    }

    /** A call out and the same number calling back in are two conversations. */
    @Test fun theOtherDirectionIsNotOneGroup() {
        val out = rec("a", call, incoming = false)
        val back = rec("b", call + 6 * minute, incoming = true)
        assertEquals(emptyList<List<String>>(), names(listOf(out, back)))
    }

    /** Nothing to say who the call was with: never joined on a guess. */
    @Test fun withoutANumberOrACallerNothingIsJoined() {
        val first = rec("a", call, number = null, caller = null)
        val second = rec("b", call + 6 * minute, number = null, caller = null)
        assertEquals(emptyList<List<String>>(), names(listOf(first, second)))
    }

    /** The caller's name where the call log gave no number, as the list has
     *  it: the same person calling twice in a row. */
    @Test fun theSameCallerWithoutANumberIsOneGroup() {
        val first = rec("a", call, number = null, caller = "Hana")
        val second = rec("b", call + 6 * minute, number = null, caller = "Hana")
        assertEquals(listOf(listOf("a", "b")), names(listOf(first, second)))
    }

    /** A joined recording holds a whole call and starts when the call did, so
     *  it covers the parts it was made from: not offered for joining again. */
    @Test fun aJoinedRecordingIsNotOfferedWithItsOwnParts() {
        val first = rec("a", call, ms = 5 * minute)
        val second = rec("b", call + 6 * minute, ms = 5 * minute)
        val joined = rec("joined", call, ms = 11 * minute)
        assertEquals(emptyList<List<String>>(), names(listOf(first, second, joined)))
    }

    /** A call the recorder split is one group, in the order it was recorded,
     *  whatever order the list is in - the same parts PartNumbers numbers. */
    @Test fun aCallsPartsAreOneGroupInOrder() {
        val list = listOf(
            rec("c", call + 600 * s, part = true, callAt = call),
            rec("a", call + 5 * s, part = true),
            rec("b", call + 200 * s, part = true, callAt = call),
        )
        assertEquals(listOf(listOf("a", "b", "c")), names(list))
    }

    /** A call's parts are not chained a second time by their number. */
    @Test fun aCallsPartsAreNotAlsoAChain() {
        val list = listOf(
            rec("a", call + 5 * s, part = true),
            rec("b", call + 200 * s, part = true, callAt = call),
        )
        val groups = MergeCandidates.groups(list)
        assertEquals(1, groups.size)
        assertEquals(listOf("a", "b"), groups.single().names)
    }

    /** Three recordings chained two at a time, when each is close to the one
     *  before it, are one group. */
    @Test fun aChainOfThreeIsOneGroup() {
        val list = listOf(
            rec("a", call),
            rec("b", call + 6 * minute),
            rec("c", call + 12 * minute),
        )
        assertEquals(listOf(listOf("a", "b", "c")), names(list))
    }

    /** A gap in the middle breaks the chain, and the two sides are not a
     *  group of one each. */
    @Test fun aGapInTheMiddleBreaksTheChain() {
        val list = listOf(
            rec("a", call),
            rec("b", call + 6 * minute),
            rec("c", call + 60 * minute),
        )
        assertEquals(listOf(listOf("a", "b")), names(list))
    }

    /** The icon is shown by the same answer the merge runs on. */
    @Test fun anySaysWhetherThereIsSomethingToJoin() {
        val apart = listOf(rec("a", call), rec("b", call + 3 * 24 * 60 * minute))
        val together = listOf(rec("a", call), rec("b", call + 6 * minute))
        assertTrue(!MergeCandidates.any(apart))
        assertTrue(MergeCandidates.any(together))
    }

    /** Everything with this number, in order, is what the sheet's "add every
     *  recording with this number" adds. */
    @Test fun everythingWithTheSameNumberIsFoundInOrder() {
        val first = rec("a", call)
        val second = rec("b", call + 3 * 24 * 60 * minute)
        val found = MergeCandidates.sameConversation(listOf(second, first), first)
        assertEquals(listOf("a", "b"), found.map { it.name })
    }
}
