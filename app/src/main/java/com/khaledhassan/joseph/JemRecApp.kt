package com.khaledhassan.joseph

import android.app.Application
import android.util.Log
import androidx.compose.foundation.ComposeFoundationFlags
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.work.Configuration
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.recorder.BackgroundKill

/**
 * What runs at every start of JemRec's process, whatever started it: first,
 * on the main thread, Compose's switch for its text fields (onCreate); then,
 * on a thread of its own, the notification channels NotificationHealth
 * reads, the heartbeat from before 1.2 renewed
 * (RecorderKeepAlive.renewOldHeartbeat), Share's stale copies swept
 * (ShareCopies), the Battery setting Restricted said (BatteryHealth), the
 * Default USB configuration at risk said (UsbDefault) - and first the
 * background-stop check (BackgroundKill.checkOwnRecords), because a stopped
 * JemRec is often started again with no activity at all. Measured on the
 * Honor (2026-10-25): a Force stop, and within a second Android had
 * started JemRec again for its notification listener - the start record read
 * SERVICE, COLD, wasForceStopped=true - and the stopped flag was already
 * clear when read, before the daemon's once-a-minute look could see it. The
 * process that knows it began stopped is that one, so it looks at once,
 * rather than waiting for the user to open JemRec, which could be days.
 * MainActivity looks again on each open.
 */
class JemRecApp : Application(), Configuration.Provider {

    /**
     * The configuration WorkManager starts with, which is the app's own
     * because the manifest removes its Startup node (AndroidManifest.xml).
     * Left to itself the library initializes at every process start with a
     * default configuration, and 2.12.0's default carries no initialization
     * exception handler.
     *
     * The handler is the whole point of this property. ForceStopRunnable,
     * WorkManager's own housekeeping, reads UserManager.isUserUnlocked()
     * before it touches its database and throws an IllegalStateException
     * when the phone is still locked. Android restarts Joseph's foreground
     * service a second or two after a framework restart, before
     * system_server has restored the unlocked state, so the throw lands on
     * WorkManager's own executor where nothing of ours can catch it - it
     * killed the process on the Android 14 AVD, 2026-12-11 18:54:08. Handed
     * to this handler it is one line in the log, and the keep-alive is armed
     * by the next start after the unlock.
     */
    /**
     * DELIBERATE DIVERGENCE FROM UPSTREAM 1.17.2. Upstream's answer to the
     * crash this configuration handles is WorkAfterUnlock: WorkManager's own
     * first step is kept and run once the user is unlocked, on the argument
     * that a handler hides a job database that is really broken and leaves
     * the jobs gone until the next start. That argument is sound, and a merge
     * with upstream will offer it again. It is not taken here: on 2026-12-13
     * the emulator could not settle it - framework_restart_message never ran,
     * because the harness's own `am broadcast ... .diag.SpikeReceiver` timed
     * out in setup three runs running, on the 14 and the 15 image alike - and
     * this handler is the fix measured on the crash itself (Android 14 AVD,
     * 2026-12-11 18:54:08, see the manifest). A proven fix beats an unproven
     * better one on an app whose point is not losing a call. At the next
     * merge: do not resolve this toward upstream's WorkAfterUnlock without a
     * green framework_restart_message on the Android 14 image and Khaled's
     * word. (This file is his: taking upstream's copy of it wholesale once
     * cost Strings.init and the update checks - 2026-12-13. Diff it, do not
     * replace it.)
     */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setInitializationExceptionHandler { error ->
                Log.w("JemRec", "work: WorkManager left uninitialised, the phone is still locked", error)
            }
            .build()

    @OptIn(ExperimentalFoundationApi::class)
    override fun onCreate() {
        // A text field connects to the keyboard as it takes focus, not when
        // its window does, as before Compose foundation 1.13. Android brings
        // the keyboard back to a window made anew only if a text field is
        // connected when that window's focus arrives
        // (ImeVisibilityStateComputer, SHOW_RESTORE_IME_VISIBILITY). With
        // 1.13's wait for the window the search connected after that, and
        // after a turn the keyboard was down: on the Honor after 2 turns of
        // 2, on the 17 AVD after 4 of 12 (the 12 AVD: none of 8); with
        // 1.13.5's field, none of 12 on the 17 AVD (2026-12-04). The wait
        // fixed a keyboard asked for before its window was focused. JemRec
        // asks that early as MainActivity is made anew for a turn - and,
        // inferred, for other changes that make its window anew, such as dark
        // mode or the font size: Android notes the keyboard whenever it does
        // not keep the window (ActivityRecord.relaunchActivityLocked) - where
        // Android's own restore brings back a keyboard that was up. Made anew
        // after Android ended the process, upright, it asks before the list
        // is read, while the search field is not drawn yet, and the ask is
        // lost: the search is open again (SavedPlace) but not focused, the
        // keyboard down, with 1.13.5's field as with this one (17 AVD,
        // 2026-12-04). On its side the side panel asks once the list is read,
        // the window focused by then, where the wait changes nothing
        // (TextFieldDecoratorModifier; not measured). Compose's switch back
        // (release notes 1.13.0-beta01, I4206b), set as early in the process
        // as its flags ask: in Application.onCreate, before super.onCreate()
        // (ComposeFoundationFlags). The R8 rule those flags also suggest is
        // not added: it would say the value a second time, read only by R8's
        // builds - the release and the shrunk checks, not the debug build the
        // phone runs. R8 keeps this write (the shrunk APK's dex, 2026-12-04).
        // Temporary (b/560119132): when Compose takes the switch away the
        // build fails here, and search_field's six turns, on every AVD for a
        // change here or to a library, catch, in about 15 runs of 16 on the
        // 17 AVD, a field that then connects late as this one did: every loss
        // there was a turn to the side, 3 of the 5 made with the keyboard up,
        // and search_field turns to the side three times. On 12, the probe's
        // 3 turns to the side made with the keyboard up all kept it. Should
        // it connect late, what is left is to ask for the keyboard again
        // after the window's focus, with "keyboard up" kept across the
        // relaunch.
        ComposeFoundationFlags.isTextFieldWaitWindowFocusForInputSessionEnabled = false
        super.onCreate()
        Strings.init(this)
        // The home-screen widgets redraw when a recording is saved or removed,
        // and when the theme changes (JosephWidgets.keepFresh).
        com.khaledhassan.joseph.widget.JosephWidgets.keepFresh(this)
        // Off the main thread: binder calls, and a call's wake may be what
        // started this process.
        val app = this
        Thread({
            runCatching { BackgroundKill.checkOwnRecords(app, "at process start") }
                .onFailure { Log.w("JemRec", "backgroundkill: start check failed", it) }
            // The channels NotificationHealth checks there from the start,
            // as Android's guide has it ("safe to call this code when
            // starting an app"): one made only when first used cannot be
            // found, or turned on, in Android's settings before then - nor
            // checked. The call's own, pairing's and playback's are still
            // made as they are first used.
            runCatching {
                com.khaledhassan.joseph.calls.AfterCall.ensureChannels(app)
                com.khaledhassan.joseph.calls.RecordPrompt.ensureChannel(app)
            }.onFailure { Log.w("JemRec", "notifications: channels not made at start", it) }
            // The heartbeat from before 1.2, put anew without waiting for
            // the app to be opened (RecorderKeepAlive.renewOldHeartbeat).
            runCatching { com.khaledhassan.joseph.capture.RecorderKeepAlive.renewOldHeartbeat(app) }
                .onFailure { Log.w("JemRec", "keepalive: the old heartbeat not renewed at start", it) }
            // Share's stale copies of calls, also on a phone no longer set
            // up, where no keep-alive runs (ShareCopies).
            runCatching { com.khaledhassan.joseph.recordings.ShareCopies.sweep(app) }
                .onFailure { Log.w("JemRec", "shares: stale copies not swept at start", it) }
            // The Battery setting Restricted, said once while it lasts: a
            // start of the process is then rare, and home is not seen
            // between calls (BatteryHealth).
            runCatching { com.khaledhassan.joseph.system.BatteryHealth.tellIfRestricted(app) }
                .onFailure { Log.w("JemRec", "battery: Restricted not said at start", it) }
            // The Default USB configuration that stops the recorder at every
            // lock, the same way, from the recorder's last answer (UsbDefault).
            runCatching { com.khaledhassan.joseph.system.UsbDefault.tellIfAtRisk(app) }
                .onFailure { Log.w("JemRec", "usb default: not said at start", it) }
            // Check Updates: the APK of the version now running has done its
            // job and goes (UpdateInstall.tidyUp), and the look that happens
            // without the app being opened is armed (UpdateCheckWorker). Both
            // idempotent, and the look is a no-op while the switch is off.
            runCatching { com.khaledhassan.joseph.update.UpdateInstall.tidyUp(app) }
                .onFailure { Log.w("JemRec", "update: the installed APK not cleared", it) }
            runCatching {
                com.khaledhassan.joseph.update.UpdateNotice.ensureChannel(app)
                com.khaledhassan.joseph.update.UpdateCheckWorker.arm(app)
            }.onFailure { Log.w("JemRec", "update: the check not scheduled", it) }
            // A look now, so a release published since the last one is
            // announced as Joseph starts, not at the job's next turn. Only
            // with the switch on and the last look more than a few minutes
            // old; a phone offline gets a failed look and nothing else.
            runCatching {
                if (com.khaledhassan.joseph.update.UpdateStore.automatic(app) &&
                    com.khaledhassan.joseph.update.UpdateCheck.due(app)
                ) {
                    com.khaledhassan.joseph.update.UpdateCheck.run(app, notify = true)
                }
            }.onFailure { Log.w("JemRec", "update: the look at start failed", it) }
        }, "jemrec-startcheck").start()
    }
}
