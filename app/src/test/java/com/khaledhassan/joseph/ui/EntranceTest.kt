package com.khaledhassan.joseph.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The list's entrance: which rows play it, and that nothing plays it twice.
 *
 * The rule it holds to is Khaled's: the entrance plays once when the tab
 * opens, and never again while scrolling. What went wrong in 1.16.0 was not
 * the rule but where its animation was remembered - in the LazyColumn's item
 * slot rather than on the row - so a row arriving in a slot whose last
 * occupant had been interrupted came back invisible (Motion.entrance).
 */
class EntranceTest {

    @Test fun onlyTheFirstRowsOfAListOpenWithIt() {
        val keys = (1..20).map { "row-$it" }
        assertEquals((1..ENTRANCE_ROWS).map { "row-$it" }.toSet(), openingRows(keys))
    }

    @Test fun aShortListOpensWithAllOfIt() {
        assertEquals(setOf("a", "b"), openingRows(listOf("a", "b")))
    }

    @Test fun aRowThatOpenedWithTheListPlaysOnce() {
        val opening = openingRows(listOf("a", "b"))
        assertTrue(playsEntrance("a", entering = true, entered = emptySet()))
        // And not again, once it has had its turn.
        assertFalse(playsEntrance("a", entering = true, entered = setOf("a")))
    }

    /** A row scrolled into view later is simply there: no fade, no rise. */
    @Test fun aRowThatWasNotThereAtTheStartNeverPlays() {
        assertFalse(playsEntrance("later", entering = false, entered = emptySet()))
    }

    /** A row whose entrance was cut short is marked as having had its turn
     *  before it starts, so coming back it is at full strength rather than
     *  waiting for an effect that will not run again. */
    @Test fun anInterruptedEntranceIsNotReplayed() {
        val entered = mutableSetOf<Any>("a")
        assertFalse(playsEntrance("a", entering = true, entered = entered))
    }
}
