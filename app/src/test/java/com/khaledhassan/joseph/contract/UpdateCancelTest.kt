package com.khaledhassan.joseph.contract

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The download's cancel has one caller, and it is the notification's own
 * Cancel button.
 *
 * Khaled, 2026-12-07: a tap that closes Android's installer is not a cancel of
 * the download. The finished APK stays on the disk, Joseph says Install ready
 * again at once, and nothing is fetched a second time. That is only true while
 * the installer's result - and every other way out of a screen - keeps its
 * hands off UpdateDownload.cancel. This test is what keeps it true: a second
 * caller fails here and is named.
 */
class UpdateCancelTest {

    @Test
    fun theOnlyCallerOfTheDownloadsCancelIsTheNotificationsButton() {
        val callers = Repo.appFiles()
            .filter { (_, code) -> Regex("""UpdateDownload\s*\.\s*cancel\s*\(""").containsMatchIn(code) }
            .map { it.first }
        assertEquals(listOf("UpdateReceiver.kt"), callers)
    }
}
