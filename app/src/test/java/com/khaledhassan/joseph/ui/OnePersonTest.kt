package com.khaledhassan.joseph.ui

import android.net.Uri
import com.khaledhassan.joseph.calls.CallHistory
import com.khaledhassan.joseph.calls.CallHistory.Kind
import com.khaledhassan.joseph.calls.VoipApps
import com.khaledhassan.joseph.recordings.Recording
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Who is the same person, for "All calls with ..." (Details): the list it
 *  narrows to, from any one of their calls. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@ConscryptMode(ConscryptMode.Mode.OFF)
class OnePersonTest {

    private val uri: Uri = Uri.parse("content://test/recording.ogg")

    private fun recording(
        name: String = "20261021_101100_in.ogg",
        caller: String? = null,
        number: String? = null,
    ) = Recording(
        name = name, uri = uri, whenLabel = "", incoming = true, durationLabel = "1:00",
        sizeLabel = "1 MB", caller = caller, number = number,
    )

    private fun call(label: String, number: String? = null, recorded: Boolean = false) = CallHistory.Call(
        at = 0L, seconds = 60, kind = Kind.INCOMING, label = label, number = number,
        favorite = false,
        recording = if (recorded) recording(caller = label, number = number) else null,
        status = if (recorded) CallHistory.Status.RECORDED else CallHistory.Status.NOT_RECORDED,
    )

    @Test fun aNameOnTwoNumbersIsOnePersonFromEitherOfThem() {
        // Olivia's name on the phone and on her messenger, one number each:
        // asked from her recorded call, the list holds the one that was not
        // recorded too.
        val rows = listOf(
            call("Olivia Bennett", "+44 20 7946 0000", recorded = true),
            call("Olivia Bennett", "+44 7700 900123"),
            call("Tom", "+44 20 7946 1111", recorded = true),
        )
        val fromThePhone = Person.of("Olivia Bennett", "+44 20 7946 0000", "GB")!!
        assertEquals(listOf("Olivia Bennett", "Olivia Bennett"), callsWith(rows, fromThePhone).map { it.label })
    }

    @Test fun aRowWithNoNumberIsTheirsByName() {
        // A messenger's recording has no number at all: its caller is what its
        // notification said, and that name is all there is to go on.
        val recordings = listOf(
            recording("a.ogg", caller = "Olivia Bennett", number = "+44 20 7946 0000"),
            recording("b.ogg", caller = "Olivia Bennett"),
            recording("c.ogg", caller = "Tom"),
        )
        val person = Person.of("Olivia Bennett", null, "GB")!!
        assertEquals(listOf("a.ogg", "b.ogg"), recordingsWith(recordings, person).map { it.name })
    }

    @Test fun aNumberSpeltTwoWaysIsOneNumber() {
        val rows = listOf(
            call("+44 20 7946 0000", "+44 20 7946 0000", recorded = true),
            call("Olivia", "+442079460000"),
        )
        val person = Person.of("+44 20 7946 0000", "+44 20 7946 0000", "GB")!!
        assertEquals(2, callsWith(rows, person).size)
    }

    @Test fun aNameGetsTheNumberItsOtherRowsHave() {
        // Asked from a row that shows her name and no number - a messenger's
        // - her phone calls are hers too, by the name they share.
        val rows = listOf(
            call("Olivia", null, recorded = true),
            call("Olivia", "+44 20 7946 0000"),
            call("Tom", "+44 20 7946 1111"),
        )
        val person = Person.of("Olivia", null, "GB")!!
        assertEquals(listOf("Olivia", "Olivia"), callsWith(rows, person).map { it.label })
    }

    @Test fun aRowNamedByItsNumberIsThePersonWithThatNumber() {
        val rows = listOf(
            call("+44 20 7946 0000", "+44 20 7946 0000", recorded = true),
            call("Olivia Bennett", "+442079460000"),
        )
        val person = Person.of("Olivia Bennett", "+442079460000", "GB")!!
        assertEquals(2, callsWith(rows, person).size)
    }

    @Test fun nobodyIsNoPerson() {
        // The words Joseph writes itself for a caller nobody named are not a
        // person: "All calls with Unknown number" would be a list of everyone.
        val unknown = com.khaledhassan.joseph.calls.CallLogRows.UNKNOWN
        assertNull(Person.of(unknown, null, "GB"))
        val viber = VoipApps.KNOWN.first().label
        assertNull(Person.of(viber, null, "GB"))
        assertNull(Person.of(null, "+44 20 7946 0000", "GB"))
        assertEquals("Olivia", Person.of("Olivia", null, "GB")?.caller)
    }

    @Test fun worthNarrowingOnlyWhereItLeavesSomeOfTheList() {
        // The chips' rule: the sheet offers the way only where taking it
        // changes the list - not where every row is already theirs, and not
        // where it would leave the one row it was asked from.
        val rows = listOf(call("Olivia", "1", recorded = true), call("Olivia", "1"), call("Tom", "2"))
        val olivia = Person.of("Olivia", "1", "GB")!!
        val tom = Person.of("Tom", "2", "GB")!!
        assertTrue(worthNarrowing(rows, olivia) { it.party() })
        assertFalse(worthNarrowing(rows, tom) { it.party() })
        assertFalse(worthNarrowing(listOf(call("Olivia", "1"), call("Olivia", "1")), olivia) { it.party() })
    }

    @Test fun onlyANumberReadsWhatIsWrittenBetweenDigits() {
        assertTrue(onlyANumber("+44 20 7946 0000"))
        assertTrue(onlyANumber("(020) 7946-0000"))
        assertTrue(onlyANumber("477"))
        assertFalse(onlyANumber("Olivia 2"))
        assertFalse(onlyANumber("Olivia"))
    }
}
