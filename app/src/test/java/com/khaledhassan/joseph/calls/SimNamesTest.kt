package com.khaledhassan.joseph.calls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which SIM a call went through, and when a row may say so. */
class SimNamesTest {

    private val two = mapOf("8944-A" to "Vodafone", "8944-B" to "Orange")

    @Test fun aKnownSimIsNamedOnAPhoneWithTwo() {
        assertEquals("Vodafone", SimNames.nameOf(two, "8944-A"))
        assertEquals("Orange", SimNames.nameOf(two, "8944-B"))
    }

    @Test fun aCallWithNoAccountOrAnUnknownOneSaysNothing() {
        assertNull(SimNames.nameOf(two, null))
        assertNull(SimNames.nameOf(two, "somebody-else"))
    }

    @Test fun withOneSimKnownItIsStillNamed() {
        assertEquals("Vodafone", SimNames.nameOf(mapOf("8944-A" to "Vodafone"), "8944-A"))
        assertNull(SimNames.nameOf(emptyMap(), "8944-A"))
    }

    @Test fun anIdWrittenWithOtherCaseOrSeparatorsIsTheSame() {
        val one = mapOf("89 20-01AB" to "Orange")
        assertEquals("Orange", SimNames.nameOf(one, "892001ab"))
    }

    @Test fun aLongIdWithAnExtraCheckDigitIsTheSame() {
        val one = mapOf("8920010123456789012" to "WE")
        assertEquals("WE", SimNames.nameOf(one, "89200101234567890125"))
    }

    @Test fun shortIdsOnlyMatchWhole() {
        assertNull(SimNames.nameOf(mapOf("1" to "A"), "12"))
    }

    @Test fun twoNamesMatchingOneIdSayNothing() {
        val two = mapOf("8920010123456789012" to "A", "89200101234567890129" to "B")
        assertNull(SimNames.nameOf(two, "89200101234567890125123"))
    }

    @Test fun theKeptNamesReadBackAsTheyWereWritten() {
        val names = listOf("8944-A" to "Vodafone", "8944-B" to "My second line")
        assertEquals(names, SimNames.parse(SimNames.format(names)))
        assertEquals(emptyList<Pair<String, String>>(), SimNames.parse(null))
        assertEquals(emptyList<Pair<String, String>>(), SimNames.parse(""))
    }

    @Test fun aLineWithoutBothPartsIsLeftOut() {
        assertEquals(listOf("a" to "A"), SimNames.parse("a\tA\n\tNoId\nNoName\t\nnotab"))
    }

    @Test fun aSimOutOfThePhoneKeepsItsName() {
        val known = listOf("8944-A" to "Vodafone", "8944-B" to "Orange")
        // Only the first is in the phone now.
        assertEquals(known, SimNames.merged(known, listOf("8944-A" to "Vodafone")).sortedBy { it.first })
    }

    @Test fun aNewerNameReplacesTheOlderAndComesLast() {
        val known = listOf("8944-A" to "SIM 1", "8944-B" to "Orange")
        assertEquals(
            listOf("8944-B" to "Orange", "8944-A" to "Vodafone"),
            SimNames.merged(known, listOf("8944-A" to "Vodafone")),
        )
    }

    @Test fun blankIdsAndNamesAreNotKeptAndTabsAndNewlinesAreFlattened() {
        assertEquals(
            listOf("x" to "One Two"),
            SimNames.merged(emptyList(), listOf(" " to "No id", "y" to "  ", "x" to "One\tTwo")),
        )
    }

    @Test fun theOldestGoWhenTooManyAreKept() {
        val many = (1..20).map { "id$it" to "SIM $it" }
        val kept = SimNames.merged(emptyList(), many)
        assertEquals(12, kept.size)
        assertEquals("id9", kept.first().first)
        assertEquals("id20", kept.last().first)
    }
}
