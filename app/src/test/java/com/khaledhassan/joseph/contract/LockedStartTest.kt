package com.khaledhassan.joseph.contract

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The notification listener decides nothing while the phone is locked.
 *
 * Its answer - whether the user said to hide the debugging banner - lives in
 * the app's own storage, which Android keeps out of reach until the first
 * unlock, and again for a second or two after a framework restart while
 * system_server restores that state. onNotificationPosted runs on the
 * system's binder thread, so a read there that throws is not a missed
 * notification: it is the end of the process, the same way WorkManager's own
 * housekeeping ended it on the Android 14 AVD, 2026-12-11 18:54:08.
 *
 * Read as source because that is where the order lives: the lock is asked
 * before the preference, and a later edit that reads the answer first would
 * put the crash back with every behavioural test still green (Robolectric's
 * storage answers whether the user is unlocked or not).
 */
class LockedStartTest {

    private val cleaner = Repo.code(
        Repo.text("app/src/main/java/com/khaledhassan/joseph/capture/DebugNotificationCleaner.kt"),
        kotlin = true,
    )

    @Test
    fun theNotificationCleanerAsksTheLockBeforeTheAnswer() {
        val body = Regex("""private fun hideIfDebug\(sbn: StatusBarNotification\) \{([\s\S]*?)\n    \}""")
            .find(cleaner)?.groupValues?.get(1)
        assertNotNull("hideIfDebug is gone: this guard has nothing to hold", body)
        val lock = body!!.indexOf("unlocked(")
        val answer = body.indexOf("hiding(")
        assertTrue("hideIfDebug does not ask whether the phone is unlocked at all", lock >= 0)
        assertTrue("hideIfDebug reads the answer from the app's own storage before asking whether the phone " +
            "is unlocked: a notification posted while it is locked throws on the system's binder thread " +
            "and ends the process", lock < answer)
    }

    @Test
    fun theAnswerIsAskedThroughUserManager() {
        assertTrue("DebugNotificationCleaner has no unlocked(...) of its own to ask with",
            Regex("""fun unlocked\(context: Context\): Boolean""").containsMatchIn(cleaner))
        assertTrue("the guard does not read UserManager.isUserUnlocked",
            cleaner.contains("isUserUnlocked"))
    }
}
