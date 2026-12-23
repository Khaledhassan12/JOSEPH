package com.khaledhassan.joseph.ui

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.os.Looper
import android.view.accessibility.AccessibilityManager
import androidx.lifecycle.viewModelScope
import com.google.common.util.concurrent.SettableFuture
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.ConscryptMode

/**
 * The row that says whether the keep-alive service is on reads Android, every
 * time, both ways (2026-12-23).
 *
 * It said "Off" while Android's own screen said "Use Joseph" ON, because the
 * value was read when the screen was made and never again. What is held here:
 * with the service listed by Android the row says on, taken out of Android's
 * list it says off, put back it says on - each one after a refresh, no restart
 * and no saved flag in between.
 *
 * And the wiring that makes it happen on a phone: the screen's return to the
 * front reads Android again (MainScreen's LifecycleResumeEffect), so coming
 * back from Android's settings shows what Android says now.
 */
@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
class AccessibilityRowLiveTest {

    private val app get() = RuntimeEnvironment.getApplication()

    private fun service(): AccessibilityServiceInfo = AccessibilityServiceInfo().apply {
        resolveInfo = ResolveInfo().apply {
            serviceInfo = ServiceInfo().apply {
                packageName = app.packageName
                name = "com.khaledhassan.joseph.capture.AccessibilityKeepAlive"
            }
        }
    }

    /** Android's answer, as its own settings screen writes it. */
    private fun androidLists(on: Boolean) {
        val manager = app.getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setEnabled(true)
        shadowOf(manager).setEnabledAccessibilityServiceList(if (on) listOf(service()) else emptyList())
    }

    private fun viewModel() = MainViewModel(
        app, UiState(), null,
        connectSession = { SettableFuture.create() },
        checkForUpdates = { Result.success(null) },
    )

    /** A refresh's work let finish, the main looper turning meanwhile. */
    private fun settle(vm: MainViewModel, until: () -> Boolean) {
        val main = shadowOf(Looper.getMainLooper())
        val end = System.currentTimeMillis() + 5_000
        while (!until() && System.currentTimeMillis() < end) {
            main.idle()
            Thread.sleep(5)
        }
        vm.viewModelScope.cancel()
    }

    @Test fun theRowFollowsAndroidBothWays() {
        val vm = viewModel()

        androidLists(true)
        vm.refresh()
        settle(vm) { vm.state.value.accessibilityOn }
        assertTrue("on in Android, the row says on", vm.state.value.accessibilityOn)

        androidLists(false)
        vm.refresh()
        settle(vm) { !vm.state.value.accessibilityOn }
        assertFalse("off in Android, the row says off", vm.state.value.accessibilityOn)

        androidLists(true)
        vm.refresh()
        settle(vm) { vm.state.value.accessibilityOn }
        assertTrue("on again in Android, the row says on again", vm.state.value.accessibilityOn)
    }

    @Test fun comingBackToTheScreenReadsAndroidAgain() {
        val source = com.khaledhassan.joseph.contract.Repo
            .text("app/src/main/java/com/khaledhassan/joseph/ui/MainScreen.kt")
        val onReturn = source.substringAfter("LifecycleResumeEffect(Unit) {").substringBefore("onPauseOrDispose")
        assertTrue("the return to the screen reads Android again", onReturn.contains("vm.refresh()"))
    }
}
