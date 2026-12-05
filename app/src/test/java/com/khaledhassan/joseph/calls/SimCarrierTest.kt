package com.khaledhassan.joseph.calls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SimCarrierTest {

    @Test
    fun knownNamesFindTheirCarrier() {
        assertEquals(SimCarrier.VODAFONE, SimCarrier.of("Vodafone"))
        assertEquals(SimCarrier.VODAFONE, SimCarrier.of("vodafone EG"))
        assertEquals(SimCarrier.ORANGE, SimCarrier.of("Orange - 2"))
        assertEquals(SimCarrier.ORANGE, SimCarrier.of("Mobinil"))
        assertEquals(SimCarrier.ETISALAT, SimCarrier.of("Etisalat"))
        assertEquals(SimCarrier.ETISALAT, SimCarrier.of("e&"))
        assertEquals(SimCarrier.WE, SimCarrier.of("WE"))
        assertEquals(SimCarrier.WE, SimCarrier.of("Telecom Egypt"))
    }

    @Test
    fun otherNamesHaveNoCarrier() {
        assertNull(SimCarrier.of("SIM 1"))
        assertNull(SimCarrier.of("Owen"))
        assertNull(SimCarrier.of("Personal"))
        assertNull(SimCarrier.of(""))
    }
}
