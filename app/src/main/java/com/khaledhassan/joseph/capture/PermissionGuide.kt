package com.khaledhassan.joseph.capture

import android.app.KeyguardManager
import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import com.khaledhassan.joseph.applock.AppLock
import com.khaledhassan.joseph.calls.CallButton
import com.khaledhassan.joseph.ui.EarWatch
import java.lang.ref.WeakReference

/**
 * THE CARD THAT TAKES THE USER TO ANDROID'S ACCESSIBILITY SCREEN AND CLOSES
 * ITSELF WHEN THE SERVICE IS ON.
 *
 * Why it exists: the keep-alive (AccessibilityKeepAlive) is the one thing that
 * keeps Joseph's process up between calls, and only the user can turn it on.
 * Until now the row in Settings opened Android's list and left him there, with
 * nothing to say which app to pick or that the warning Android shows is
 * Joseph's own. This draws one card over Android's screen, says the whole
 * thing in one step, and gets out of the way.
 *
 * WHAT IT MAY WATCH, and nothing else: Android's answer about the service
 * (AccessibilityManager, through AccessibilityKeepAlive.isOn), Joseph's own
 * window coming back to the front (MainActivity.onResume -> [cameBack]), and
 * the phone's audio mode for "a call is up" (EarWatch.inCall, the rule Joseph
 * already keeps). It reads no screen, no window content and no events: there
 * is nothing of an accessibility client in this file or the card's, and
 * PermissionGuideGuardTest holds it that way.
 *
 * WHAT IT CANNOT DO, and does not try: hold the card over Android's grant
 * dialog. Android hides an app's overlays over that dialog on purpose
 * (tapjacking; setup/PairingNotification.kt measured the same over Settings),
 * so the card is up over the list, gone while the dialog asks, and back with
 * the service on when he returns. Nothing depends on it being visible there.
 *
 * No button, and nothing to tap to advance: the card moves on its own from
 * those three signals, and its only control is its close, which leaves the
 * service exactly as it was. At most [GuideFlow.MOST_SHOWS] showings per ask.
 *
 * Off the clock: the card's watch runs only while the card is up.
 */
internal object PermissionGuide {

    private const val TAG = "JemRec"

    /** How often the card looks at Android while it is up: often enough to
     *  feel immediate, rarely enough to cost nothing. */
    private const val POLL_MS = 600L

    /** How long the switch takes to show on before the card closes itself:
     *  long enough to be seen, short enough not to be waited for. */
    private const val BEAT_MS = 1600L

    private val main = Handler(Looper.getMainLooper())
    private val flow = GuideFlow()

    /**
     * The application context, held WEAKLY, and that is the point: this object
     * lives as long as the process, so a Context in a field of it is a static
     * Context, which lint refuses and is right to (StaticFieldLeak). An
     * application is alive for the process's whole life, so this never comes
     * back null in practice, and a later change that hands in something
     * shorter-lived than an application cannot leak through it either.
     */
    private var app: WeakReference<Context>? = null

    private fun appContext(): Context? = app?.get()

    private var card: PermissionGuideWindow? = null

    /** The flow wants the card up, whatever the phone is doing: set by its own
     *  moves, and separate from whether the card may be drawn right now. */
    private var wanted = false

    /**
     * Joseph's own window is in front. The one thing that tells the phone's
     * lock screen apart from Android's accessibility list: over the list
     * Joseph is behind, and the card is the whole point there.
     */
    private var inFront = false

    /** Android's last answer about the service, read once per look. */
    private var serviceOn = false

    /** The closing beat is running. */
    private var beat = false

    /** The row or the card's switch, tapped. */
    fun start(context: Context) {
        val application = context.applicationContext
        app = WeakReference(application)
        serviceOn = AccessibilityKeepAlive.isOn(application)
        act(flow.tapped(serviceOn, Settings.canDrawOverlays(application)))
    }

    /**
     * Joseph's own window is in front again (MainActivity.onResume): the one
     * moment the guide can tell he came back. A no-op unless an ask is open,
     * so a normal resume costs nothing.
     */
    fun cameBack(context: Context) {
        inFront = true
        if (flow.stage != GuideFlow.Stage.ASKING && flow.stage != GuideFlow.Stage.WAITING_FOR_OVERLAY) return
        val application = context.applicationContext
        app = WeakReference(application)
        serviceOn = AccessibilityKeepAlive.isOn(application)
        act(flow.back(serviceOn, Settings.canDrawOverlays(application)))
    }

    /**
     * Joseph's window left the front (MainActivity.onPause). Not a leaving of
     * the ask: the user is on his way to Android's list, which is where the
     * card belongs, so it stays up over it (mayShow).
     */
    fun left() {
        inFront = false
        sync()
    }

    private fun switchTapped() {
        // The card's switch is the row's: Android's own list, where the user
        // decides. Nothing about the card depends on this tap.
        appContext()?.let { AccessibilityKeepAlive.open(it) }
    }

    private fun close() = act(flow.closed())

    private fun act(moves: List<GuideFlow.Move>) {
        val context = appContext() ?: return
        for (move in moves) when (move) {
            GuideFlow.Move.OPEN_OVERLAY_PAGE -> CallButton.openSettings(context)
            GuideFlow.Move.OPEN_LIST -> AccessibilityKeepAlive.open(context)
            GuideFlow.Move.SHOW_CARD -> wanted = true
            GuideFlow.Move.HIDE_CARD -> wanted = false
        }
        sync()
        render()
        watch()
    }

    /**
     * The card up or down as it may be now: wanted by the flow AND drawable
     * here. Run on every move and on every look while an ask is open, so the
     * card is off the phone's lock screen the moment that comes up, off
     * Joseph's own lock screen the moment the app locks, and back when both
     * are gone - without the ask ending.
     */
    private fun sync() {
        if (wanted && mayDrawNow()) show() else hide()
    }

    /**
     * Whether the card may be drawn at all (the pure rule, so a test can say
     * it without a phone):
     *
     * - never over the phone's own lock screen: the card is Joseph's UI, and
     *   a locked phone is not the moment to ask for anything (a screenshot
     *   showed it over "Joseph is locked", 2026-12-23);
     * - never over Joseph's own lock screen either - in front and locked is
     *   the gate, and the gate covers what Joseph draws, this window included;
     * - over Android's accessibility list it stays: Joseph is behind there,
     *   and that list is why the card exists.
     */
    internal fun mayShow(phoneLocked: Boolean, josephInFront: Boolean, josephLocked: Boolean): Boolean =
        !phoneLocked && !(josephInFront && josephLocked)

    private fun mayDrawNow(): Boolean {
        val context = appContext() ?: return false
        return mayShow(phoneLocked(context), inFront, josephLocked(context))
    }

    /** The phone's own lock, up or the device locked behind a profile. */
    private fun phoneLocked(context: Context): Boolean = runCatching {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        keyguard != null && (keyguard.isKeyguardLocked || keyguard.isDeviceLocked)
    }.getOrDefault(false)

    /** Joseph's own lock, asked as LockGate asks it: a method saved, and this
     *  run of the process not unlocked yet. */
    private fun josephLocked(context: Context): Boolean =
        AppLock.method(context) != null && !AppLock.open

    private fun show() {
        if (card != null) return
        val context = appContext() ?: return
        card = runCatching {
            PermissionGuideWindow(onSwitch = ::switchTapped, onClose = ::close).also { it.add(context) }
        }.onFailure { Log.w(TAG, "guide: Android would not show the card", it) }.getOrNull()
    }

    private fun hide() {
        card?.remove()
        card = null
    }

    private fun render() = card?.render(on = serviceOn, done = flow.celebrating)

    /** The card's watch, and the beat it closes itself on. */
    private fun watch() {
        main.removeCallbacks(ticker)
        if (flow.stage == GuideFlow.Stage.ASKING) main.postDelayed(ticker, POLL_MS)
        if (flow.celebrating && !beat) {
            beat = true
            main.postDelayed({
                beat = false
                act(flow.finished())
            }, BEAT_MS)
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            val context = appContext() ?: return
            if (flow.stage != GuideFlow.Stage.ASKING) return
            serviceOn = AccessibilityKeepAlive.isOn(context)
            act(flow.tick(serviceOn, callUp(context)))
            // Every look, not only on a move: the phone locking, or the app
            // locking itself, changes whether the card may be up at all.
            sync()
        }
    }

    /** A call is up: a phone call answered or made, or a messenger call
     *  (EarWatch's rule, the same one the recorder follows). */
    private fun callUp(context: Context): Boolean =
        context.getSystemService(AudioManager::class.java)?.let { EarWatch.inCall(it.mode) } == true
}
