package com.khaledhassan.joseph.capture

import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.ConscryptMode

/**
 * Whether the service is on, asked the way the phone answers it (2026-12-23).
 *
 * The row said Off on a phone where Android's own screen said "Use Joseph" ON.
 * The cause was the question, not the refresh: a service that declares no
 * accessibilityFeedbackType supports no feedback types, and
 * getEnabledAccessibilityServiceList(FEEDBACK_ALL_MASK) returns only the
 * services that support one - so Joseph's own service was never in that list,
 * however many times it was asked. Android's settings screen writes the
 * component into Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, and that is
 * the answer that does not depend on feedback types.
 *
 * Both answers count, so a service that does declare a feedback type still
 * reads as on from the manager alone.
 */
@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class AccessibilityKeepAliveOnTest {

    private val app get() = RuntimeEnvironment.getApplication()
    private val component get() = "${app.packageName}/${AccessibilityKeepAlive::class.java.name}"
    private val realListing = AccessibilityKeepAlive.listed

    @After fun restore() {
        AccessibilityKeepAlive.listed = realListing
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, null)
    }

    private fun listedInAndroid(value: String?) =
        Settings.Secure.putString(app.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, value)

    /** The phone that reported it: enabled in Android's settings, and the
     *  manager's feedback-type list empty because the service declares none. */
    @Test fun aServiceWithNoFeedbackTypeIsOn() {
        listedInAndroid(component)
        AccessibilityKeepAlive.listed = { emptyList() }
        assertTrue("enabled in Android's own list, so the row says on", AccessibilityKeepAlive.isOn(app))
    }

    /** Listed beside another service, as a phone with more than one enabled
     *  service writes it. */
    @Test fun listedBesideAnotherServiceIsOn() {
        listedInAndroid("com.example.talkback/.Service:$component")
        AccessibilityKeepAlive.listed = { emptyList() }
        assertTrue(AccessibilityKeepAlive.isOn(app))
    }

    /** Another app's service is not Joseph's. */
    @Test fun anotherAppsServiceIsNotOn() {
        listedInAndroid("com.example.talkback/.Service")
        AccessibilityKeepAlive.listed = { emptyList() }
        assertFalse(AccessibilityKeepAlive.isOn(app))
    }

    /** And the manager's own answer still counts, for a service that does
     *  declare a feedback type. */
    @Test fun theManagersListStillCounts() {
        listedInAndroid(null)
        // Android's accessibility switch itself on, as it is on a phone where
        // any service is enabled.
        shadowOf(app.getSystemService(AccessibilityManager::class.java)).setEnabled(true)
        AccessibilityKeepAlive.listed = { listOf(component) }
        assertTrue(AccessibilityKeepAlive.isOn(app))
    }
}
