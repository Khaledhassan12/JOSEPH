package com.khaledhassan.joseph

import android.content.Context
import android.os.UserManager
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/**
 * A process started while the phone is still locked, which is what Android
 * does to Joseph a second or two after a framework restart: it restarts the
 * foreground service before system_server has restored the unlocked state.
 *
 * WorkManager 2.12.0's ForceStopRunnable throws an IllegalStateException
 * when it finds the phone locked, on WorkManager's own executor, where no
 * code of the app's can catch it. The app's configuration hands it to a
 * handler instead: the initialization below is the one a process start
 * makes, housekeeping and all, and it returns here where a default
 * configuration kills the process (the Android 14 AVD, 2026-12-11
 * 18:54:08).
 *
 * The configuration is taken from JemRecApp itself rather than from the
 * Application this sandbox starts, so what is tested is the one the manifest
 * names.
 */
@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36])
class StartWhileLockedTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val configuration = JemRecApp().workManagerConfiguration

    @Test
    fun theConfigurationHandsALockedStartToAHandler() {
        assertNotNull(
            "no initialization exception handler: a start while the phone is locked would kill the process",
            configuration.initializationExceptionHandler,
        )
    }

    @Test
    fun workManagerInitializesWhileThePhoneIsLocked() {
        shadowOf(context.getSystemService(UserManager::class.java)).setUserUnlocked(false)
        WorkManagerTestInitHelper.initializeTestWorkManager(context, configuration)
    }
}
