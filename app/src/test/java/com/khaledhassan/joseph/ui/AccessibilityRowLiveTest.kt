package com.khaledhassan.joseph.ui

import android.os.Looper
import android.view.accessibility.AccessibilityManager
import androidx.lifecycle.viewModelScope
import com.google.common.util.concurrent.SettableFuture
import com.khaledhassan.joseph.capture.AccessibilityKeepAlive
import kotlinx.coroutines.cancel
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

    /** What Android lists as on, as its own settings screen writes it: the
     *  ids are Android's own form, package then the class written out. */
    private fun androidLists(on: Boolean) {
        val manager = app.getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setEnabled(true)
        AccessibilityKeepAlive.listed = {
            if (on) {
                listOf("${app.packageName}/com.khaledhassan.joseph.capture.AccessibilityKeepAlive")
            } else {
                emptyList()
            }
        }
    }

    /** Android's own reader, back in place for whatever runs next. */
    private val realListing = AccessibilityKeepAlive.listed

    @org.junit.After fun restoreAndroid() {
        AccessibilityKeepAlive.listed = realListing
    }

    private fun viewModel() = MainViewModel(
        app, UiState(), null,
        connectSession = { SettableFuture.create() },
        checkForUpdates = { Result.success(null) },
    )

    /** A refresh's work let finish, the main looper turning meanwhile. The
     *  view model lives until the test ends: cancelling it here left the
     *  second and third refreshes launching into a scope already cancelled,
     *  so the row never changed again. */
    private fun settle(vm: MainViewModel, until: () -> Boolean) {
        val main = shadowOf(Looper.getMainLooper())
        val end = System.currentTimeMillis() + 5_000
        while (!until() && System.currentTimeMillis() < end) {
            main.idle()
            Thread.sleep(5)
        }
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

        // And the other half of the row: on in Android is not running. The
        // service says when the system has it bound, and the row follows it
        // the same way - both directions.
        assertFalse("listed but not bound, the row does not say running", vm.state.value.accessibilityConnected)
        val service = org.robolectric.Robolectric.buildService(
            com.khaledhassan.joseph.capture.AccessibilityKeepAlive::class.java,
        ).create().get()
        service.onServiceConnected()
        vm.refresh()
        settle(vm) { vm.state.value.accessibilityConnected }
        assertTrue("bound by Android, the row says running", vm.state.value.accessibilityConnected)

        service.onUnbind(android.content.Intent())
        vm.refresh()
        settle(vm) { !vm.state.value.accessibilityConnected }
        assertFalse("Android let go, the row stops saying running", vm.state.value.accessibilityConnected)

        vm.viewModelScope.cancel()
    }

    @Test fun comingBackToTheScreenReadsAndroidAgain() {
        val source = com.khaledhassan.joseph.contract.Repo
            .text("app/src/main/java/com/khaledhassan/joseph/ui/MainScreen.kt")
        val onReturn = source.substringAfter("LifecycleResumeEffect(Unit) {").substringBefore("onPauseOrDispose")
        assertTrue("the return to the screen reads Android again", onReturn.contains("vm.refresh()"))
    }
}
