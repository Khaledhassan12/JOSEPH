package com.khaledhassan.joseph.capture

import com.khaledhassan.joseph.Prefs
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.ConscryptMode

/**
 * Phone calls are recorded unless the user says otherwise (2026-12-24).
 *
 * The setting came from upstream with the default on, and on is the whole
 * point of Joseph: a phone that updates, or one whose settings were never
 * touched, must record its phone calls. This holds the default itself, and
 * that nothing is written until the user writes it - a preference that
 * existed on a fresh install could only ever be a way to lose the feature.
 */
@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class PhoneCallsSettingTest {

    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun aPhoneThatNeverTouchedItRecordsPhoneCalls() {
        assertFalse("nothing is written before the user writes it", Prefs.of(app).contains(PhoneCallsSetting.KEY))
        assertTrue("on by default", PhoneCallsSetting.of(app))
    }

    @Test fun offIsSomethingOnlyTheUserDoes() {
        PhoneCallsSetting.set(app, false)
        assertFalse(PhoneCallsSetting.of(app))
        PhoneCallsSetting.set(app, true)
        assertTrue(PhoneCallsSetting.of(app))
    }
}
