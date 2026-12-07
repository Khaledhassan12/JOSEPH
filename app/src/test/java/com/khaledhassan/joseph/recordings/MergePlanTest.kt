package com.khaledhassan.joseph.recordings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

/** What the merge sheet arranges, held as a value (MergePlan). */
class MergePlanTest {

    private val plan = MergePlan(order = listOf("a", "b", "c"))

    @Test fun aPartMovedGoesWhereItWasPut() {
        assertEquals(listOf("b", "a", "c"), plan.moved(0, 1).order)
    }

    /** A part left out stays in the order, so putting it back returns it to
     *  the place it was in rather than to the end. */
    @Test fun aPartLeftOutKeepsItsPlace() {
        val out = plan.without("b", out = true)
        assertEquals(listOf("a", "b", "c"), out.order)
        assertEquals(listOf("a", "c"), out.parts)
        assertEquals(listOf("a", "b", "c"), out.without("b", out = false).parts)
    }

    @Test fun twoPartsCanBeJoinedAndOneCannot() {
        assertTrue(plan.canMerge)
        assertFalse(plan.without("b", out = true).without("c", out = true).canMerge)
        assertEquals(MergePlan.Block.ONE_LEFT, plan.without("b", out = true).without("c", out = true).blockedBy)
        assertEquals(MergePlan.Block.NOTHING_LEFT, MergePlan(listOf("a", "b")).without("a", out = true).without("b", out = true).blockedBy)
    }

    /** The recording the parts are added to is the first stream, not one of
     *  the parts: joining it to itself would double it. */
    @Test fun theRecordingTheyAreAddedToIsNotOneOfThem() {
        val onto = plan.onto("a")
        assertEquals("a", onto.target)
        assertEquals(listOf("b", "c"), onto.parts)
        assertEquals(3, onto.sources)
    }

    /** One part onto a recording already there is a join of two streams, and
     *  the sheet says so rather than refusing. */
    @Test fun onePartOntoARecordingIsAJoin() {
        val two = MergePlan(listOf("a", "b"))
        val one = two.onto("a")
        assertTrue(one.canMerge)
        assertEquals(listOf("b"), one.parts)
        // Take the part out and there is only the recording left: nothing to add.
        assertEquals(MergePlan.Block.NOTHING_TO_ADD, two.onto("a").without("b", out = true).blockedBy)
    }

    /** Taking out the recording the parts were added to takes the target with
     *  it: the sheet cannot point at a recording that is not in the merge. */
    @Test fun leavingOutTheTargetClearsIt() {
        assertNull(plan.onto("a").without("a", out = true).target)
    }

    /** Only a recording already in the merge can be the one they are added
     *  to. */
    @Test fun aStrangerCannotBeTheTarget() {
        assertNull(plan.onto("elsewhere").target)
    }

    /** The typed name is what the joined file is called, after the time and
     *  direction the app puts there so the row still knows when the call was. */
    @Test fun aTypedNameGoesAfterTheTime() {
        val at = Date(1_795_000_000_000L)
        val plain = CallMerge.fileName(at, incoming = false, typed = "")
        assertEquals(RecordingStore.nameFor(at, incoming = false), plain)
        val named = CallMerge.fileName(at, incoming = false, typed = "Hany about the flat")
        assertTrue(named.endsWith("_out_Hany about the flat.ogg"))
        assertEquals(15, named.indexOf("_out_"))
    }

    /** A name a file cannot hold is cleaned rather than refused, and a typed
     *  extension is not doubled. */
    @Test fun anImpossibleNameIsCleaned() {
        val at = Date(1_795_000_000_000L)
        val cleaned = CallMerge.fileName(at, incoming = true, typed = "  rent/keys: 12?  .ogg ")
        assertTrue(cleaned.endsWith("_in_rent keys 12.ogg"))
        assertEquals(1, Regex("\\\\.ogg").findAll(cleaned).count())
    }

    /** A name that is only spaces is no name at all. */
    @Test fun aBlankNameIsTheAppsOwn() {
        val at = Date(1_795_000_000_000L)
        assertEquals(RecordingStore.nameFor(at, incoming = true), CallMerge.fileName(at, incoming = true, typed = "   "))
    }
}
