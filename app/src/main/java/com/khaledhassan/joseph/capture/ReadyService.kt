package com.khaledhassan.joseph.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.annotation.StringRes
import androidx.core.graphics.createBitmap
import com.khaledhassan.joseph.DeepLink
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.recorder.DaemonClient
import com.khaledhassan.joseph.recorder.RecorderHealth
import com.khaledhassan.joseph.recorder.RecorderSwitch
import com.khaledhassan.joseph.setup.Setup
import com.khaledhassan.joseph.ui.OUTLIVING
import kotlinx.coroutines.launch

/**
 * Joseph's standing presence: a foreground service with one quiet, permanent
 * notification, for as long as Joseph is set up - switched on or off.
 *
 * WHY. A foreground service keeps the app's process at a high priority, which
 * is what keeps Android's idle clean-up and Doze from ending it between calls,
 * and the notification is the user's proof that Joseph is running (the user's
 * own request, 2026-11-28). It does the app side of the work no differently
 * from before: the recorder is still the shell-side daemon, and the
 * keep-alive jobs still revive it (RecorderKeepAlive). This service only keeps
 * the app warm and the notification up; it holds no wake lock and runs no loop.
 *
 * WHAT IT DOES NOT PROMISE. It does not beat a maker's app killer that
 * force-stops Joseph, the user's Battery setting Restricted, or the user
 * stopping the app from Android's Active apps list; a force-stopped app gets
 * no broadcast and starts nothing until it is opened.
 *
 * WHAT IT SAYS. Two lines, and they are not the same claim. The first is the
 * app's own state - running, or off because the user turned it off. The second
 * is the recorder's: the daemon being up, not the switch being on, and when it
 * is not up the cause and the way back (RecorderHealth's own sentences, so the
 * two never disagree). Khaled asked for exactly that (2026-12-10), and for the
 * notice to stay when recording is switched off, so the phone always says what
 * Joseph is doing rather than going quiet.
 *
 * NO WAY OUT OF IT. There is no button that dismisses the notice or stops the
 * app, and it is ongoing, so it cannot be swiped away either (Khaled,
 * 2026-12-10). A tap opens Joseph and nothing else.
 *
 * STARTED where the recorder's keepers are armed - boot, an update, the
 * setup check, opening the app, On (RecorderLifecycle, Keeper.READY_SERVICE) -
 * and Android lets a boot or an update (BOOT_COMPLETED, MY_PACKAGE_REPLACED)
 * start a foreground service from the background (developer.android.com,
 * Android 12 behavior changes). Where Android refuses (a start from the
 * background that is not one of those), the start is only logged: the next
 * keeper tries again. START_STICKY, so Android brings it back after it ends
 * the process. It is refreshed rather than stopped when the switch goes Off,
 * and again whenever a revive has judged the recorder (RecorderHealth.onRevive),
 * so the second line follows the daemon.
 *
 * The type is specialUse, as the call service's, which needs no permission the
 * app does not hold; the permission is declared already.
 */
class ReadyService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        showNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // startForegroundService owes a startForeground within seconds even
        // when the answer is "not wanted": it was given in onCreate, and is
        // taken away here.
        if (!wanted(this)) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        showNotification()
        return START_STICKY
    }

    private fun showNotification() {
        val notification = build(this)
        // The type exists from Android 14; before it a foreground service has
        // none to give (as CallMonitorService does).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val TAG = "JemRec"
        internal const val CHANNEL_ID = "jemrec.ready.v1"
        internal const val NOTIFICATION_ID = 7

        /** Set up: the only time Joseph stands in the shade. Not the switch -
         *  the notice stays when recording is off, and says so (Khaled,
         *  2026-12-10). */
        internal fun wanted(context: Context): Boolean = Setup.isComplete(context)

        /** Say the standing notice again, with the state as it is now. Cheap
         *  and quiet: the same notification, updated in place. */
        fun refresh(context: Context) = start(context)

        /** The notice's two lines, by resource: the app's own state first, the
         *  recorder's - the daemon's, not the switch - second. Pure, so a test
         *  can hold every state to its words without a service.
         *
         *  One cause, one line, and short: the card shows a line and a half
         *  before it is opened, and a cause's full sentence (RecorderHealth's,
         *  for the alert) is three of them - a sentence cut off mid-way in the
         *  shade reads as a bug, and says less than "the phone forgot the
         *  pairing. Open Joseph." The cause is the same one either way, so the
         *  notice and the alert cannot disagree about which it is; the alert is
         *  the one with room to say it all. */
        internal data class Standing(@StringRes val title: Int, @StringRes val text: Int)

        internal fun standing(on: Boolean, cause: RecorderHealth.Problem?): Standing = when {
            !on -> Standing(R.string.readyservice_title_off, R.string.readyservice_text_off)
            cause == null -> Standing(R.string.readyservice_title, R.string.readyservice_text)
            else -> Standing(R.string.readyservice_title, when (cause) {
                RecorderHealth.Problem.NEEDS_WIFI -> R.string.readyservice_down_wifi
                RecorderHealth.Problem.NETWORK_NOT_ALLOWED -> R.string.readyservice_down_not_allowed
                RecorderHealth.Problem.CANNOT_CONNECT -> R.string.readyservice_down_pairing
                RecorderHealth.Problem.CANNOT_START -> R.string.readyservice_down_start
            })
        }

        /** Start it, where it is wanted. Android refuses a start from the
         *  background, and then the recorder starts it instead (askTheRecorder). */
        fun start(context: Context) = start(
            context,
            starter = { app -> app.startForegroundService(Intent(app, ReadyService::class.java)) },
            ask = ::askTheRecorder,
        )

        /** [start] with its two steps open to a test: the start itself, and the
         *  ask that follows Android's refusal of one. */
        internal fun start(context: Context, starter: (Context) -> Unit, ask: (Context) -> Unit) {
            val app = context.applicationContext
            if (!wanted(app)) return
            runCatching { starter(app) }
                .onFailure {
                    Log.w(TAG, "ready service: Android would not start it (${it.javaClass.simpleName}): asking the recorder")
                    ask(app)
                }
        }

        /** The recorder starts it where the app may not: shell may start a
         *  foreground service from the background, and the recorder runs as
         *  shell - the same `cmd activity start-foreground-service` a call's
         *  service is woken with (the recorder's Wakes). Off the caller's
         *  thread, since the ask is a socket round trip, and nothing waits on
         *  it: a phone with no recorder answers nothing, and the next keeper,
         *  call or app open starts the notice the ordinary way. */
        private fun askTheRecorder(context: Context) {
            OUTLIVING.launch { DaemonClient.postNotice(context) }
        }

        fun stop(context: Context) {
            val app = context.applicationContext
            runCatching { app.stopService(Intent(app, ReadyService::class.java)) }
        }

        internal fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                Strings.get(R.string.readyservice_channel),
                // LOW: permanently there, so it never makes a sound.
                NotificationManager.IMPORTANCE_LOW,
            ).apply { setShowBadge(false) }
            manager.createNotificationChannel(channel)
        }

        /** The launcher icon as a bitmap for the card; null if it cannot be drawn. */
        private fun appIcon(context: Context): android.graphics.Bitmap? = runCatching {
            val drawable = context.getDrawable(R.mipmap.ic_launcher) ?: return null
            val size = (128 * context.resources.displayMetrics.density).toInt().coerceIn(96, 256)
            val bitmap = createBitmap(size, size)
            val canvas = android.graphics.Canvas(bitmap)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            bitmap
        }.getOrNull()

        internal fun build(context: Context): Notification {
            val tap = PendingIntent.getActivity(context, 0, DeepLink.home(context), PendingIntent.FLAG_IMMUTABLE)
            val said = standing(RecorderSwitch.isOn(context), RecorderHealth.cause(context))
            return Notification.Builder(context, CHANNEL_ID)
                .setContentTitle(Strings.get(said.title))
                .setContentText(Strings.get(said.text))
                // The app's own icon: its monochrome disc and half-mic in the
                // status bar, as Android requires of a small icon, and the
                // launcher icon in the card.
                .setSmallIcon(R.drawable.ic_tile)
                .apply { appIcon(context)?.let { setLargeIcon(it) } }
                .setContentIntent(tap)
                .setOngoing(true)
                .setShowWhen(false)
                .setCategory(Notification.CATEGORY_SERVICE)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                .build()
        }
    }
}
