package com.khaledhassan.joseph.capture

import android.app.Notification
import android.os.Process
import android.os.UserManager
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/**
 * A debugging banner posted while the phone is locked, which is what Android
 * can hand this listener while system_server is still restoring the unlocked
 * state after a framework restart.
 *
 * Nothing is decided then - the answer lives in storage the process cannot
 * read - and, more to the point, nothing throws: onNotificationPosted runs on
 * the system's binder thread, where a throw is the end of the process.
 */
@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [36])
class DebugNotificationCleanerLockedTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun banner(): StatusBarNotification {
        val notification = Notification.Builder(context, "adb")
            .setContentTitle("Wireless debugging connected")
            .setContentText("Touch to turn off debugging")
            .build()
        return StatusBarNotification(
            "android", "android", 1, null, 1000, 1000, 0, notification, Process.myUserHandle(),
            System.currentTimeMillis(),
        )
    }

    @Test
    fun aBannerPostedWhileLockedDecidesNothingAndThrowsNothing() {
        shadowOf(context.getSystemService(UserManager::class.java)).setUserUnlocked(false)
        val cleaner = Robolectric.buildService(DebugNotificationCleaner::class.java).create().get()
        cleaner.onNotificationPosted(banner())
    }

    @Test
    fun aBannerPostedAfterTheUnlockIsStillRead() {
        shadowOf(context.getSystemService(UserManager::class.java)).setUserUnlocked(true)
        val cleaner = Robolectric.buildService(DebugNotificationCleaner::class.java).create().get()
        cleaner.onNotificationPosted(banner())
    }
}
