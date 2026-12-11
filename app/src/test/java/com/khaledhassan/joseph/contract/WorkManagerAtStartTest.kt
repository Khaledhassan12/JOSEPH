package com.khaledhassan.joseph.contract

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * WorkManager is not started with the process, and the configuration it is
 * started with is the app's own, carrying a handler for the one case that
 * matters: a start while the phone is still locked.
 *
 * On 2.12.0 ForceStopRunnable, WorkManager's own housekeeping, throws an
 * IllegalStateException when the credential-encrypted storage is not
 * accessible, and a default configuration has nothing to hand it to. On the
 * Android 14 AVD, 2026-12-11 18:54:08, that throw landed on WorkManager's
 * executor a second after Android restarted CallMonitorService following a
 * framework restart, and killed the process; the emulator check that was
 * running failed on the crash alone, with every assert of its own passed.
 *
 * These three are the source-level half of the guard; StartWhileLockedTest
 * is the behaviour.
 */
class WorkManagerAtStartTest {

    private val manifest = Repo.text("app/src/main/AndroidManifest.xml")

    @Test
    fun workManagerDoesNotInitializeItselfAtProcessStart() {
        assertTrue(
            "the manifest keeps androidx.work.WorkManagerInitializer, so WorkManager initializes itself " +
                "at every process start with a default configuration of its own",
            Regex("""<meta-data\s+android:name="androidx\.work\.WorkManagerInitializer"[\s\S]*?tools:node="remove"""")
                .containsMatchIn(manifest),
        )
    }

    @Test
    fun theAppSuppliesTheConfiguration() {
        assertTrue(
            "JemRecApp does not implement Configuration.Provider, so removing the initializer would " +
                "leave WorkManager uninitialised instead of configured",
            Regex("""class JemRecApp\s*:\s*Application\(\)\s*,\s*Configuration\.Provider""")
                .containsMatchIn(Repo.app),
        )
    }

    @Test
    fun theConfigurationHandsALockedStartToAHandler() {
        assertTrue(
            "JemRecApp's WorkManager configuration sets no initialization exception handler, so a start " +
                "while the phone is locked kills the process again",
            Repo.app.contains(".setInitializationExceptionHandler"),
        )
    }
}
