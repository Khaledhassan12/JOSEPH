package com.khaledhassan.joseph.capture

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent

/**
 * THE ONE THING AN ORDINARY APP CAN ASK ANDROID FOR THAT KEEPS ITS PROCESS
 * ALIVE, AND NOTHING ELSE.
 *
 * Why it is wanted: every way the recorder comes back by itself runs in
 * Joseph's own process - the standing notice's Wi-Fi and USB-debugging watches
 * (ReadyService), the screen's own callback - and a process Android has ended
 * watches nothing. An accessibility service is the highest priority the system
 * gives a normal app: the system binds it, keeps the process at
 * foreground-service importance while it is bound, and binds it again if it
 * ends the process. For a phone whose maker's power manager holds background
 * jobs (Honor's HN_USER_EXPERIENCE, docs/ARCHITECTURE.md), that is the
 * difference between the recorder coming back on its own and coming back only
 * when Joseph is opened (the user's report, 2026-12-21).
 *
 * WHAT IT DOES: nothing. [onAccessibilityEvent] is empty, [onInterrupt] is
 * empty, and the service asks Android for no events at all and no window
 * content (res/xml/accessibility_keep_alive.xml says so attribute by
 * attribute). It reads no screen, keeps nothing, writes nothing, sends
 * nothing. Joseph records calls through a shell-side process, never through
 * this, and nothing of a call ever passes here.
 *
 * WHAT IT DOES NOT DO: turn itself on. Only the user can, in Android's own
 * accessibility settings, and [open] is the only way Joseph takes them there.
 * Joseph holds WRITE_SECURE_SETTINGS and could write enabled_accessibility_
 * services itself; it must never do that, and no code here or anywhere else
 * in the app writes that setting (AccessibilityKeepAliveTest holds it to
 * that). [isOn] reads Android's answer, never a preference of Joseph's, so
 * the switch in Settings says what Android says even when the user changes it
 * behind Joseph's back.
 *
 * Off by default: an app the user never touches never has it.
 */
class AccessibilityKeepAlive : AccessibilityService() {

    /**
     * The system has bound it: the process is now the one Android will keep.
     * A line in the log, and nothing else - there is no state to restore and
     * nothing to read.
     */
    public override fun onServiceConnected() {
        connected = true
        Log.i(TAG, "accessibility: bound by Android; Joseph's process stays up between calls")
    }

    /**
     * The system let go of it: the user turned it off, or the system is about
     * to bind it again. Either way this process is no longer the one Android
     * is keeping for it, and the row says so (Reading).
     */
    override fun onUnbind(intent: Intent?): Boolean {
        connected = false
        return super.onUnbind(intent)
    }

    /** Ended: nothing of it is bound any more. */
    override fun onDestroy() {
        connected = false
        super.onDestroy()
    }

    /**
     * NOTHING, BY DESIGN. The service asks for no event types, so this is
     * never called in the field; it is here because the class requires it,
     * and it stays empty so that no later change can quietly start reading
     * the screen.
     */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    /** NOTHING, BY DESIGN, as [onAccessibilityEvent]. */
    override fun onInterrupt() = Unit

    companion object {
        private const val TAG = "JemRec"

        /** Whether Android has this service enabled for Joseph now, read from
         *  Android (AccessibilityManager), never from a preference: the
         *  switch in Settings shows this and not a stored choice, so a user
         *  who turns it off in Android's settings sees it off here. */
        fun isOn(context: Context): Boolean = runCatching {
            // TWO ANSWERS, and Android's own list is the second one for a
            // reason. A service that declares no accessibilityFeedbackType
            // supports no feedback types, and
            // getEnabledAccessibilityServiceList(FEEDBACK_ALL_MASK) returns
            // only services that support any of the types asked for - so it
            // left Joseph's own service out on a phone where the user had
            // turned it on, and the row said Off while Android's screen said
            // "Use Joseph" ON (the user's report, 2026-12-23). The setting
            // below is the one that screen writes, and it names every enabled
            // component whatever it declares.
            val raw = Settings.Secure.getString(
                context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
            val component = "${context.packageName}/${AccessibilityKeepAlive::class.java.name}"
            val fromSettings = raw?.split(':')?.any { it.trim() == component } == true
            if (fromSettings) return true
            val manager = context.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
            manager != null && manager.isEnabled && ours(listed(manager), context.packageName)
        }.getOrDefault(false)

        /**
         * The ids Android lists as enabled, read here and nowhere else, so the
         * rest of the app has one place to ask. A test may say what Android
         * lists (AccessibilityRowLiveTest): Android hands out an
         * AccessibilityServiceInfo's id read-only, so a test cannot build one
         * the way Android's own settings screen does.
         */
        internal var listed: (android.view.accessibility.AccessibilityManager) -> List<String> = { manager ->
            manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).map { it.id }
        }

        /** Whether [ids], as Android lists them, holds Joseph's own - the pure
         *  half of [isOn], so a test can say it without a phone and without
         *  building an AccessibilityServiceInfo (whose fields Android hands
         *  out read-only). Android's id is "package/class" with the class
         *  written out in full, whether the manifest declared it long or
         *  short (AccessibilityServiceInfo.getId). */
        /**
         * Whether the system has this service BOUND in this process right
         * now: set by the service's own callbacks above, cleared by them, and
         * read by the row that shows it (Reading -> UiState.accessibilityConnected).
         *
         * Two different questions, and the row needs both: [isOn] is Android's
         * answer that the user enabled it, which stays true whether or not the
         * service is running; this is the service's own answer that it is
         * bound here, which is the thing that keeps Joseph's process up. A
         * phone where Android holds the entry but has not bound the service
         * yet says "on in Android, not started yet" rather than "running".
         *
         * In the process, so it can never be a stale preference: a new process
         * begins with nothing bound, and says so until Android binds it.
         */
        @Volatile
        var connected: Boolean = false
            private set

        internal fun ours(ids: List<String>, packageName: String): Boolean =
            ids.any { it == "$packageName/${AccessibilityKeepAlive::class.java.name}" }

        /**
         * Android's own accessibility screen, where the user turns this on.
         * There is no way to open the one entry, and no wish to: the user
         * reads Android's warning there and decides. False if no such screen
         * could be opened, which the row then says nothing about.
         */
        fun open(context: Context): Boolean = runCatching {
            context.startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrDefault(false)
    }
}
