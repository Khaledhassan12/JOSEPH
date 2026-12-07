package com.khaledhassan.joseph.recordings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The favourite's key and the star it draws: Joseph's own answer where the user
 * gave one, the address book's where they have not.
 */
class FavouritesTest {

    @Test
    fun aNumberIsTheKeyHoweverItIsWritten() {
        val spaced = Favourites.key("+20 111 952 3317", null)
        val plain = Favourites.key("+201119523317", null)
        assertEquals(spaced, plain)
        assertEquals("n:201119523317", plain)
    }

    @Test
    fun aNumberBeatsTheNameItWasSavedWith() {
        // The same person renamed in the address book is the same favourite.
        val before = Favourites.key("+201119523317", "Ahmed")
        val after = Favourites.key("+201119523317", "Ahmed Hassan")
        assertEquals(before, after)
    }

    @Test
    fun aCallWithNoNumberIsKeptByItsCallersName() {
        assertEquals("c:ahmed", Favourites.key(null, " Ahmed "))
        assertEquals("c:ahmed", Favourites.key(null, "AHMED"))
        // A number written where a name would be is still the number.
        assertEquals("n:201119523317", Favourites.key(null, "+20 111 952 3317"))
    }

    @Test
    fun aCallWithNothingThatSaysWhoItWasHasNoFavourite() {
        assertNull(Favourites.key(null, null))
        assertNull(Favourites.key("", "   "))
    }

    @Test
    fun theAddressBooksStarShowsUntilTheUserAnswers() {
        assertTrue(Favourites.shown(null, addressBook = true))
        assertFalse(Favourites.shown(null, addressBook = false))
    }

    @Test
    fun theUsersOwnAnswerWinsBothWays() {
        // Starred in the phone, taken off by hand here: it stays off.
        assertFalse(Favourites.shown(false, addressBook = true))
        // Not in the phone's favourites, marked here: it shows.
        assertTrue(Favourites.shown(true, addressBook = false))
    }
}
