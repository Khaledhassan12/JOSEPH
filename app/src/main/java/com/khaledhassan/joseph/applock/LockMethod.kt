package com.khaledhassan.joseph.applock

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import com.khaledhassan.joseph.R

/**
 * One of the ways this phone can prove it is in its owner's hands.
 *
 * WHAT JOSEPH REMEMBERS, NOT WHAT IT CAN ASK FOR. Android's prompt accepts
 * three kinds of authenticator - BIOMETRIC_STRONG, BIOMETRIC_WEAK and
 * DEVICE_CREDENTIAL - and no modality is among them
 * (BiometricPrompt.Builder.setAllowedAuthenticators). An app cannot say "the
 * finger, not the face": the sensor that answers is whichever the phone has
 * enrolled. So [BIOMETRIC] is the row a phone with two of them gets, and the
 * phone chooses - which is the shape he chose on 2026-12-08 over two rows that
 * could only have promised what the app cannot do.
 *
 * [FINGERPRINT], [FACE] and [IRIS] are then the phones with exactly one, where
 * the row can name it and be telling the truth.
 *
 * [CREDENTIAL] IS THE ODD ONE. PIN, pattern and password are one thing to
 * Android: KeyguardManager says the phone has a screen lock, never which kind
 * (isDeviceSecure). One row rather than three that would have to lie about
 * what they can tell apart.
 */
internal enum class LockMethod(@StringRes val label: Int) {
    FINGERPRINT(R.string.applock_fingerprint),
    FACE(R.string.applock_face),
    IRIS(R.string.applock_iris),

    /** Two or more biometrics on the phone, offered as one row. */
    BIOMETRIC(R.string.applock_biometric),
    CREDENTIAL(R.string.applock_credential),
    ;

    /** Whether the phone's own biometric prompt answers this one. */
    val biometric: Boolean get() = this != CREDENTIAL
}

/**
 * One row of the sheet: the method behind it, the words it uses, and the mark
 * it draws.
 *
 * The words are here rather than on [LockMethod] because [LockMethod.BIOMETRIC]
 * has more than one of them: "Fingerprint or face" is right for a phone with
 * both and wrong for a phone with a finger and an iris, and the row is what the
 * user reads.
 */
@Immutable
internal data class LockOffer(
    val method: LockMethod,
    @StringRes val title: Int,
    @StringRes val detail: Int,
    val glyph: ImageVector,
)

/**
 * What this phone can be locked with, and in what order to offer it.
 *
 * TWO DIFFERENT QUESTIONS, KEPT APART ON PURPOSE. The package manager knows
 * which biometric hardware exists - FEATURE_FINGERPRINT, FEATURE_FACE,
 * FEATURE_IRIS - and BiometricManager.canAuthenticate knows whether one of
 * them is set up. Neither says *which* one is set up: the call that does,
 * getBiometricSensorStrengths, is restricted to apps holding the wallet or
 * device-policy role. So a phone with a fingerprint reader and no enrolled
 * finger must not be offered "Fingerprint", and a phone with both, one of them
 * enrolled, cannot be told which - it gets the one row that says so.
 *
 * [offers] is the decision itself, with the answers passed in, so it can be
 * read and tested without a phone (LockMethodsTest).
 */
internal object LockMethods {

    fun offers(
        hasFingerprint: Boolean,
        hasFace: Boolean,
        hasIris: Boolean,
        biometricEnrolled: Boolean,
        screenLock: Boolean,
    ): List<LockOffer> {
        val present = buildList {
            if (biometricEnrolled) {
                if (hasFingerprint) add(LockMethod.FINGERPRINT)
                if (hasFace) add(LockMethod.FACE)
                if (hasIris) add(LockMethod.IRIS)
            }
        }
        return buildList {
            if (present.isNotEmpty()) {
                add(offer(if (present.size == 1) present.single() else LockMethod.BIOMETRIC, present))
            }
            if (screenLock) add(offer(LockMethod.CREDENTIAL, present))
        }
    }

    /** What this phone offers, read from Android. Binder calls, so not on a
     *  frame: the sheet and the gate read it once, when they open. */
    fun of(context: Context): List<LockOffer> {
        val features = context.packageManager
        val enrolled = runCatching {
            context.getSystemService(BiometricManager::class.java)
                ?.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS
        }.getOrDefault(false)
        val screenLock = runCatching {
            context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
        }.getOrDefault(false)
        return offers(
            hasFingerprint = features.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT),
            hasFace = features.hasSystemFeature(PackageManager.FEATURE_FACE),
            hasIris = features.hasSystemFeature(PackageManager.FEATURE_IRIS),
            biometricEnrolled = enrolled,
            screenLock = screenLock,
        )
    }

    private fun offer(method: LockMethod, present: List<LockMethod>): LockOffer = when (method) {
        LockMethod.FINGERPRINT -> LockOffer(
            method, R.string.applock_fingerprint, R.string.applock_fingerprint_detail, LockMarks.Fingerprint,
        )
        LockMethod.FACE -> LockOffer(
            method, R.string.applock_face, R.string.applock_face_detail, LockMarks.Face,
        )
        LockMethod.IRIS -> LockOffer(
            method, R.string.applock_iris, R.string.applock_iris_detail, LockMarks.Iris,
        )
        LockMethod.BIOMETRIC -> LockOffer(
            method = method,
            title = when {
                present.containsAll(listOf(LockMethod.FINGERPRINT, LockMethod.FACE, LockMethod.IRIS)) ->
                    R.string.applock_biometric_all
                LockMethod.FINGERPRINT in present && LockMethod.FACE in present ->
                    R.string.applock_biometric_fingerprint_face
                LockMethod.FINGERPRINT in present -> R.string.applock_biometric_fingerprint_iris
                else -> R.string.applock_biometric_face_iris
            },
            detail = R.string.applock_biometric_detail,
            // The first one the phone has, in the order above: the mark a
            // phone with a finger and a face shows is the finger.
            glyph = glyph(present.first()),
        )
        LockMethod.CREDENTIAL -> LockOffer(
            method, R.string.applock_credential, R.string.applock_credential_detail, LockMarks.Credential,
        )
    }

    fun glyph(method: LockMethod): ImageVector = when (method) {
        LockMethod.FINGERPRINT -> LockMarks.Fingerprint
        LockMethod.FACE -> LockMarks.Face
        LockMethod.IRIS -> LockMarks.Iris
        LockMethod.BIOMETRIC -> LockMarks.Fingerprint
        LockMethod.CREDENTIAL -> LockMarks.Credential
    }
}

/** The activity behind a composition, for the platform prompt, which is opened
 *  from one. */
internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
