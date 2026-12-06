package com.khaledhassan.joseph.calls

import org.junit.Assert.assertEquals
import org.junit.Test

class SimCheckTest {

    @Test fun listedAndLoggedIdsSideBySide() {
        val text = SimCheck.line(
            listed = listOf("89200101234567890125"),
            kept = mapOf("89200101234567890125" to "Orange"),
            logged = listOf("89200101234567890125", null, "other-9999"),
        )
        assertEquals(
            "SIM check: recorder lists 1 (...0125); kept 1; call log ids of the last 3 calls: " +
                "...0125, none, ...9999; named 1 of 3",
            text,
        )
    }

    @Test fun aRecorderThatDoesNotAnswerSaysSo() {
        assertEquals(
            "SIM check: recorder did not answer; kept 0; call log: no calls read",
            SimCheck.line(null, emptyMap(), emptyList()),
        )
    }
}
