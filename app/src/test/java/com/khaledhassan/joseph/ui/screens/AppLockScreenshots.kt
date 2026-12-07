package com.khaledhassan.joseph.ui.screens

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.applock.AppLockSheetBody
import com.khaledhassan.joseph.applock.AppLockSheetFrame
import com.khaledhassan.joseph.applock.LOCK_SEGMENTS
import com.khaledhassan.joseph.applock.LockMethod
import com.khaledhassan.joseph.applock.LockOffer
import com.khaledhassan.joseph.applock.LockMethods
import com.khaledhassan.joseph.applock.LockScreen
import com.khaledhassan.joseph.ui.AppScaffold
import com.khaledhassan.joseph.ui.Screen
import com.khaledhassan.joseph.ui.theme.LightDark
import com.khaledhassan.joseph.ui.theme.Look
import com.khaledhassan.joseph.ui.theme.LookChoice
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode

/**
 * The app lock, as drawn, against the PNGs in app/src/test/screenshots: the
 * sheet's list on a phone with a biometric and a screen lock, the fingerprint
 * flow before a touch, part-way with a touch the sensor did not recognise, and
 * the end of it; the one row a phone with a finger and a face gets; the screen
 * lock; and the screen the lock puts over Joseph.
 *
 * The sensor is not here, and cannot be: what is drawn is the state the sheet
 * is in, and every one of them is reached on a phone only by the phone's own
 * answer (AppLockSheet). The numbers below are answers, not time passing.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36], qualifiers = ScreenTest.PHONE)
class AppLockScreenshots : ScreenTest() {

    private companion object {
        /** A phone with a finger, a face and a screen lock: the one biometric
         *  row, then the screen lock. */
        val BIOMETRIC_AND_PIN: List<LockOffer> = LockMethods.offers(
            hasFingerprint = true, hasFace = true, hasIris = false,
            biometricEnrolled = true, screenLock = true,
        )

        val FINGERPRINT_ONLY: List<LockOffer> = LockMethods.offers(
            hasFingerprint = true, hasFace = false, hasIris = false,
            biometricEnrolled = true, screenLock = false,
        )

        val PIN_ONLY: List<LockOffer> = LockMethods.offers(
            hasFingerprint = false, hasFace = false, hasIris = false,
            biometricEnrolled = false, screenLock = true,
        )
    }

    /** The sheet over Settings, at one state of its own. */
    private fun sheet(
        offers: List<LockOffer>,
        chosen: LockOffer?,
        filled: Int = 0,
        done: Boolean = false,
        asking: Boolean = false,
        note: Int = 0,
        look: LookChoice = LookChoice(),
    ) {
        val state = Fixtures.ready().copy(screen = Screen.SETTINGS)
        show(look = look) {
            AppScaffold(state, viewModel(state))
            AppLockSheetFrame(onDismiss = {}) {
                AppLockSheetBody(
                    offers = offers,
                    chosen = chosen,
                    filled = filled,
                    done = done,
                    asking = asking,
                    note = note,
                    onPick = {},
                    onTouch = {},
                    onGotIt = {},
                )
            }
        }
        compose.waitForIdle()
    }

    /** Two rows: the one biometric row the phone gets, and the screen lock
     *  under it. Nothing offered that the phone does not have. */
    @Test fun theRowsAPhoneHas() {
        sheet(BIOMETRIC_AND_PIN, chosen = null)
        snapWithDialog("applock-choose")
    }

    @Config(qualifiers = "ar-rEG-w360dp-h800dp-hdpi")
    @Test fun theRowsAPhoneHasInArabic() {
        sheet(BIOMETRIC_AND_PIN, chosen = null)
        snapWithDialog("applock-choose-arabic")
    }

    /** A fingerprint and nothing else goes straight in: the mark, the ring,
     *  and the one thing to do. */
    @Test fun theFingerprintBeforeATouch() {
        sheet(FINGERPRINT_ONLY, chosen = FINGERPRINT_ONLY.single())
        snapWithDialog("applock-fingerprint-start")
    }

    /** Two touches the sensor did not recognise: two thirds of the ring, the
     *  fingerprint lit that far, and the line that says try again. */
    @Test fun theFingerprintPartWay() {
        sheet(
            FINGERPRINT_ONLY,
            chosen = FINGERPRINT_ONLY.single(),
            filled = 2,
            asking = true,
            note = R.string.applock_try_again,
        )
        snapWithDialog("applock-fingerprint-part-way")
    }

    /** The end he described: the ring whole, the check where the mark was, the
     *  sentence about what changed, and one button. */
    @Test fun theFingerprintAccepted() {
        sheet(FINGERPRINT_ONLY, chosen = FINGERPRINT_ONLY.single(), filled = LOCK_SEGMENTS, done = true)
        snapWithDialog("applock-fingerprint-done")
    }

    @Config(qualifiers = "ar-rEG-w360dp-h800dp-hdpi")
    @Test fun theFingerprintAcceptedInArabic() {
        sheet(FINGERPRINT_ONLY, chosen = FINGERPRINT_ONLY.single(), filled = LOCK_SEGMENTS, done = true)
        snapWithDialog("applock-fingerprint-done-arabic")
    }

    @Config(qualifiers = "+night")
    @Test fun theFingerprintAcceptedInTheDark() {
        sheet(
            FINGERPRINT_ONLY,
            chosen = FINGERPRINT_ONLY.single(),
            filled = LOCK_SEGMENTS,
            done = true,
            look = LookChoice(Look.MEMO, LightDark.DARK),
        )
        snapWithDialog("applock-fingerprint-done-dark")
    }

    /** The one row on a phone with a finger and a face: "Fingerprint or face",
     *  the phone choosing - and the same ending. */
    @Test fun theOneRowForBoth() {
        sheet(BIOMETRIC_AND_PIN, chosen = BIOMETRIC_AND_PIN.first(), filled = LOCK_SEGMENTS, done = true)
        snapWithDialog("applock-biometric-done")
    }

    /** A phone with no biometric at all: the screen lock it already has. */
    @Test fun theScreenLockAccepted() {
        sheet(PIN_ONLY, chosen = PIN_ONLY.single(), filled = LOCK_SEGMENTS, done = true)
        snapWithDialog("applock-pin-done")
    }

    /** The lock itself, over the app: what the user meets on opening Joseph. */
    @Test fun theLockScreen() {
        show { LockScreen(offer = FINGERPRINT_ONLY.single(), asking = false, note = 0, onUnlock = {}) }
        snap("applock-locked")
    }

    @Config(qualifiers = "+night")
    @Test fun theLockScreenInTheDark() {
        show(look = LookChoice(Look.MEMO, LightDark.DARK)) {
            LockScreen(offer = BIOMETRIC_AND_PIN.first(), asking = false, note = 0, onUnlock = {})
        }
        snap("applock-locked-dark")
    }

    /** The switch, where it sits in Settings: off, and on with the method it
     *  was locked with. */
    @Test fun theSwitchOff() {
        val state = Fixtures.ready().copy(screen = Screen.SETTINGS)
        show { AppScaffold(state, viewModel(state)) }
        compose.onNodeWithText("Lock Joseph").performScrollTo()
        snap("settings-lock-off")
    }

    @Test fun theSwitchOn() {
        val state = Fixtures.ready().copy(screen = Screen.SETTINGS, appLock = LockMethod.FINGERPRINT)
        show { AppScaffold(state, viewModel(state)) }
        compose.onNodeWithText("Lock Joseph").performScrollTo()
        snap("settings-lock-on")
    }
}
