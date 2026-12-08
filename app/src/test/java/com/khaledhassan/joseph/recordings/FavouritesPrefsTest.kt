package com.khaledhassan.joseph.recordings

import android.content.Context
import androidx.core.content.edit
import com.khaledhassan.joseph.Prefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/**
 * The star in the file, and the star read back out of it.
 *
 * WHY THIS CLASS EXISTS. FavouritesTest checks the key a star is kept by and
 * the rule that draws it, and never touches preferences - so nothing asked
 * whether a mark was still there when the app read the file again. It was not:
 * mark() wrote "1:" and the key as two elements, so answers() read the bare
 * "1:" as the key "" and skipped the bare key, and every star was gone on the
 * next start (found by Khaled on 1.17.0, shipped that way since 1.16.1).
 *
 * The read here goes through answers(), the same call Reading makes when the
 * app starts, and the stored set is held to the shape answers() reads - one
 * entry, "1:" or "0:" and the key, not two strings.
 */
@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36])
class FavouritesPrefsTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val number = "n:201119523317"
    private val other = "n:447700900461"

    /** The key Favourites keeps its answers under (PreferencesInventoryTest
     *  holds the name itself). */
    private val key = "favourite_keys"

    @Before
    fun startWithNoStars() {
        Prefs.of(context).edit { clear() }
    }

    private fun saved(): Set<String> = Prefs.of(context).getStringSet(key, emptySet()) ?: emptySet()

    /** The mark is one entry in the file, and the next read finds it. */
    @Test
    fun aMarkIsInTheFileAsTheReaderWantsIt() {
        Favourites.mark(context, number, true)
        assertEquals(setOf("1:$number"), saved())
        assertEquals(mapOf(number to true), Favourites.answers(context))
    }

    /** Taking it off is an answer too: off, not absent - a contact starred in
     *  the phone stays off here. */
    @Test
    fun takingTheMarkOffReadsBackAsOff() {
        Favourites.mark(context, number, true)
        Favourites.mark(context, number, false)
        assertEquals(setOf("0:$number"), saved())
        assertEquals(mapOf(number to false), Favourites.answers(context))
    }

    /** One answer per person, however many times the star is tapped, and
     *  nobody else's answer disturbed. */
    @Test
    fun eachPersonKeepsOneAnswer() {
        Favourites.mark(context, number, true)
        Favourites.mark(context, other, true)
        Favourites.mark(context, number, false)
        assertEquals(setOf("0:$number", "1:$other"), saved())
        assertEquals(mapOf(number to false, other to true), Favourites.answers(context))
    }

    /** The shape the old write produced - a set handed "1:" and the key, one
     *  at a time - is what he saw as "the star is gone after a restart": it is
     *  in the file, and answers() can match neither element to a person. This
     *  is the expression mark() used until this fix, run here so the failure
     *  it caused is in the record and not only in a report. */
    @Test
    fun theShapeTheOldWriteProducedMatchesNobody() {
        val old = emptySet<String>() + "1:" + number
        assertEquals(setOf("1:", number), old)
        Prefs.of(context).edit { putStringSet(key, old) }
        val answers = Favourites.answers(context)
        // What it yields is an answer for the empty key - a key no row has -
        // and nothing at all for the person he starred.
        assertEquals(mapOf("" to true), answers)
        assertFalse(answers.containsKey(number))
    }

    /** What that write left in the file is not carried forward: the next tap
     *  leaves the file with one entry in it. */
    @Test
    fun whatTheOldWriteLeftIsDropped() {
        Prefs.of(context).edit { putStringSet(key, setOf("1:", number)) }
        Favourites.mark(context, number, true)
        assertEquals(setOf("1:$number"), saved())
        assertEquals(mapOf(number to true), Favourites.answers(context))
    }
}
