package com.khaledhassan.joseph.contract

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The recorder's watch for Android's framework ending, and the loop that
 * lives through it (1.16.1's FrameworkWatch and FrameworkRestart): both are
 * written in the recorder, and both have to be started from Main.
 *
 * 1.16.1's port brought the two classes and their tests and never touched
 * Main - so the recorder went on reading its settings from constants of its
 * own and blocking in a plain Looper.loop(), died on the first
 * DeadSystemException with the framework gone, and never started a fresh
 * copy of itself. The checks framework_restart_reads and
 * framework_restart_message read "the recorder ended while Android's
 * framework was down, before a fresh one was started" on all five images
 * (2026-12-11). Nothing failed at the port because the classes' own tests
 * passed without ever being called.
 */
class RecorderRestartWiringTest {

    private val main = Repo.code(Repo.text("shellserver/src/com/jemcik/jemrec/shell/Main.java"), kotlin = false)

    @Test
    fun theRecorderWatchesForTheFrameworksEnd() {
        assertTrue("Main does not start the framework watch, so nothing notices the framework ending",
            main.contains("FrameworkWatch.start();"))
    }

    @Test
    fun theMainThreadLivesThroughTheFrameworksEnd() {
        assertTrue("Main does not loop through the framework's end, so the first throw with it gone ends the recorder",
            main.contains("FrameworkRestart.loopThrough(Looper::loop, FrameworkWatch::frameworkGone, Shell.LOG);"))
        assertFalse("Main still blocks in a plain loop, which ends with the framework",
            Regex("""(?m)^\s*Looper\.loop\(\);""").containsMatchIn(main))
    }

    @Test
    fun theSettingsAreReadAsLaunchWritesThem() {
        // Launch writes the environment a fresh recorder is started with
        // (Launch.environment, handed over by FrameworkWatch). Read through
        // constants of Main's own, the two sides' names could drift apart
        // with nothing to see; and the message a recorder hands over is
        // never the app's, so only Launch reads it.
        assertTrue("Main reads the token without Launch", main.contains("System.getenv(Launch.TOKEN_ENV)"))
        assertTrue("Main does not take a message handed over from a recorder before it",
            main.contains("Answering.handedOver(Launch.messageCut(System.getenv(Launch.MESSAGE_CUT)))"))
    }
}
