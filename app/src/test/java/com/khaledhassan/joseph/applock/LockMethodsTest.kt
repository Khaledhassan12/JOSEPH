package com.khaledhassan.joseph.applock

import com.khaledhassan.joseph.R
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * What the sheet offers, for each kind of phone - the decision itself, with the
 * answers the platform gives passed in (LockMethods.offers), so no phone is
 * needed to ask what a phone would see.
 *
 * The cases are the ones the sheet's own rules turn on: hardware without an
 * enrolled biometric is not offered, two biometrics come back as the one row he
 * chose, and a phone with nothing but a screen lock still gets a way to lock
 * Joseph.
 */
class LockMethodsTest {

    private fun offers(
        finger: Boolean = false,
        face: Boolean = false,
        iris: Boolean = false,
        enrolled: Boolean = false,
        screenLock: Boolean = false,
    ) = LockMethods.offers(finger, face, iris, enrolled, screenLock)

    private fun methods(
        finger: Boolean = false,
        face: Boolean = false,
        iris: Boolean = false,
        enrolled: Boolean = false,
        screenLock: Boolean = false,
    ) = offers(finger, face, iris, enrolled, screenLock).map { it.method }

    /** A fingerprint and nothing else: one way in, and the row says which. */
    @Test
    fun aFingerprintPhone() {
        assertEquals(listOf(LockMethod.FINGERPRINT), methods(finger = true, enrolled = true))
        assertEquals(R.string.applock_fingerprint, offers(finger = true, enrolled = true).single().title)
    }

    /** A finger and a face, both set up: ONE row, because the phone picks
     *  which of them answers and Joseph cannot (his choice, 2026-12-08). */
    @Test
    fun aPhoneWithBothIsOneRow() {
        assertEquals(listOf(LockMethod.BIOMETRIC), methods(finger = true, face = true, enrolled = true))
        assertEquals(
            R.string.applock_biometric_fingerprint_face,
            offers(finger = true, face = true, enrolled = true).single().title,
        )
    }

    /** A Samsung with an iris as well: still one row, and the words name what
     *  is actually there. */
    @Test
    fun aPhoneWithAnIris() {
        assertEquals(
            listOf(LockMethod.BIOMETRIC),
            methods(finger = true, face = true, iris = true, enrolled = true),
        )
        assertEquals(
            R.string.applock_biometric_all,
            offers(finger = true, face = true, iris = true, enrolled = true).single().title,
        )
    }

    /** The camera is there and nothing is enrolled: no row at all. This is the
     *  mistake he named - a row offered for something the phone cannot do. */
    @Test
    fun aCameraWithNothingSetUp() {
        assertEquals(emptyList<LockMethod>(), methods(finger = true, face = true, enrolled = false))
    }

    /** No biometric hardware, and a screen lock: one row, the screen lock. */
    @Test
    fun aPhoneWithOnlyAScreenLock() {
        assertEquals(listOf(LockMethod.CREDENTIAL), methods(screenLock = true))
    }

    /** The way most phones arrive: the one biometric row, then the screen
     *  lock, which is also the way out when a finger is wet. */
    @Test
    fun everything() {
        assertEquals(
            listOf(LockMethod.BIOMETRIC, LockMethod.CREDENTIAL),
            methods(finger = true, face = true, enrolled = true, screenLock = true),
        )
    }

    /** Nothing at all - a phone with no lock of any kind. The sheet says so
     *  rather than offering a row that cannot work (AppLockSheetBody). */
    @Test
    fun nothing() {
        assertEquals(emptyList<LockMethod>(), methods())
    }
}
