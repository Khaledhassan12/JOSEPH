package com.khaledhassan.joseph

import org.junit.Assert.assertEquals
import org.junit.Test

/** The small formats the app prints in several places (Formats.kt); what
 *  the four places print with m:ss, and hex's two fixed outputs, are held by
 *  SmallFormatsTest. */
class FormatsTest {

    @Test fun hexIsTwoLowerCaseDigitsAByte() {
        assertEquals("", hex(ByteArray(0)))
        // A negative byte is its unsigned value: -1 is ff, not -1.
        assertEquals("000f10ff7f80", hex(byteArrayOf(0, 15, 16, -1, 127, -128)))
        assertEquals("000f10ff7f80", hex(listOf<Byte>(0, 15, 16, -1, 127, -128)))
    }

    /** SHA-256's own test values (FIPS 180-2: "abc", and nothing at all),
     *  their first eight digits, as the recorder's ChecksTest has them. */
    @Test fun aSumIsTheStartOfTheSha256() {
        assertEquals("ba7816bf", sumOf("abc".byteInputStream()))
        assertEquals("e3b0c442", sumOf(ByteArray(0).inputStream()))
    }

    @Test fun minutesThenTwoDigitsOfSeconds() {
        assertEquals("0:00", minutesSeconds(0))
        assertEquals("0:07", minutesSeconds(7))
        assertEquals("0:59", minutesSeconds(59))
        assertEquals("1:00", minutesSeconds(60))
        assertEquals("59:59", minutesSeconds(3599))
        // No hours: a long call is many minutes.
        assertEquals("60:00", minutesSeconds(3600))
        assertEquals("125:07", minutesSeconds(7507))
    }

    @Test fun hoursThenTwoDigitsEach() {
        assertEquals("00:00:00", hoursMinutesSeconds(0))
        assertEquals("00:00:07", hoursMinutesSeconds(7))
        assertEquals("00:01:43", hoursMinutesSeconds(103))
        assertEquals("01:00:00", hoursMinutesSeconds(3600))
        assertEquals("59:59:59", hoursMinutesSeconds(215999))
        assertEquals("99:59:59", hoursMinutesSeconds(359999))
        // Past a hundred hours the hours take the room they need, as %02d did.
        assertEquals("100:00:00", hoursMinutesSeconds(360000))
    }

    /** Latin digits whatever the phone's language: Arabic's own are not in
     *  the looks' fonts. */
    @Test fun latinDigitsInAnyLanguage() {
        val before = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("ar-EG"))
            assertEquals("3:21", minutesSeconds(201))
            assertEquals("00:01:43", hoursMinutesSeconds(103))
            assertEquals("0aff", hex(byteArrayOf(10, -1)))
        } finally {
            java.util.Locale.setDefault(before)
        }
    }
}
