package com.khaledhassan.joseph.applock

import android.app.Activity
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings

/**
 * The phone's own authentication, asked for Joseph.
 *
 * WHY THE PLATFORM PROMPT AND NOT A LIBRARY. BiometricPrompt has been in
 * Android since 28, and everything this needs - the allowed authenticators,
 * the device-credential fallback, the cancellation - is in the platform's own
 * since 30. minSdk is 31. androidx.biometric would add a dependency to reach
 * the same system dialog.
 *
 * WHAT IT IS ASKED FOR. A biometric method asks for BIOMETRIC_WEAK or
 * DEVICE_CREDENTIAL: weak, because Class-2 face unlock (what most phones with a
 * face and no iris have) is weak, and a lock that refused it would leave those
 * phones unable to use the face the sheet just offered them; and the
 * credential, because the prompt's own "Use PIN" is the way out when a finger
 * is wet, and a lock with no way out is a lock people remove. PIN, pattern or
 * password alone asks for DEVICE_CREDENTIAL only.
 *
 * setNegativeButton is never called: with DEVICE_CREDENTIAL among the
 * authenticators it is an error (BiometricPrompt.Builder), and the credential
 * fallback replaces it.
 *
 * ONE ATTEMPT IS ONE CALL. The prompt stays up across a finger that does not
 * match - Android reports that through onAuthenticationFailed and waits for
 * the next touch - and only a success, a cancel or an error ends it. Each of
 * those callbacks is a real result from the sensor, which is what the sheet's
 * fill counts; nothing here invents progress.
 */
internal object LockPrompt {

    /**
     * How many of Joseph's own prompts are up in this process.
     *
     * The lock gate locks the app when it leaves the foreground, and the
     * system's credential screen - the PIN or pattern half of a prompt - is a
     * screen of its own: the activity behind it is stopped, which would read
     * as the user walking away and lock what they are in the middle of
     * unlocking. Counted here, where every prompt starts, so both the gate and
     * the sheet see the same number.
     */
    @Volatile
    var running: Int = 0
        private set

    sealed interface Outcome {
        /** The phone checked the user and it was them. */
        data object Verified : Outcome

        /** The user backed out, or the system closed the prompt. */
        data object Cancelled : Outcome

        /** A real touch the sensor did not recognise. The prompt is still up. */
        data object Mismatch : Outcome

        /** Too many tries; Android is holding the sensor for a while. */
        data object TooMany : Outcome

        /** No sensor to ask, or the phone could not check just now. */
        data object Unavailable : Outcome
    }

    /**
     * Opens the system prompt for [method], and reports every result to
     * [onOutcome] on the main thread. The returned signal cancels it - the
     * sheet closing must take the prompt with it.
     */
    fun start(activity: Activity?, method: LockMethod, onOutcome: (Outcome) -> Unit): CancellationSignal? {
        if (activity == null) return null
        val signal = CancellationSignal()
        running++
        // Every ending comes through here once, so the count goes back down
        // however the prompt finishes - a check, a cancel, a sensor that gave
        // up, or a phone that could not start one at all.
        val once: (Outcome) -> Unit = { outcome ->
            running = (running - 1).coerceAtLeast(0)
            onOutcome(outcome)
        }
        return runCatching {
            val builder = BiometricPrompt.Builder(activity)
                .setTitle(Strings.get(R.string.applock_locked_title))
                .setSubtitle(Strings.get(R.string.applock_locked_body))
                .setAllowedAuthenticators(authenticators(method))
            // Face unlock on most phones asks for a second confirmation - a
            // swipe - which here would read as "it worked, then asked again".
            // Only a hint, and only about weak biometrics: Android refuses it
            // alongside the device credential.
            if (method.biometric) builder.setConfirmationRequired(false)
            builder.build().authenticate(
                signal,
                ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        once(Outcome.Verified)
                    }

                    override fun onAuthenticationFailed() {
                        // Not an ending: the prompt is still up, so the count
                        // stays as it is.
                        onOutcome(Outcome.Mismatch)
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        once(
                            when (errorCode) {
                                BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED,
                                BiometricPrompt.BIOMETRIC_ERROR_CANCELED,
                                BiometricPrompt.BIOMETRIC_ERROR_NEGATIVE_BUTTON,
                                -> Outcome.Cancelled

                                BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT,
                                BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT,
                                -> Outcome.TooMany

                                else -> Outcome.Unavailable
                            },
                        )
                    }
                },
            )
            signal
        }.getOrElse {
            // A phone whose sensor cannot be reached at all: the sheet says so
            // and stays where it is, rather than locking the app behind
            // something that has never answered.
            once(Outcome.Unavailable)
            null
        }
    }

    private fun authenticators(method: LockMethod): Int =
        if (method.biometric) {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
}
