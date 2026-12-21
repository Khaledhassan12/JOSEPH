package com.khaledhassan.joseph.capture

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.core.graphics.createBitmap
import com.khaledhassan.joseph.DeepLink
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.recorder.DaemonClient
import com.khaledhassan.joseph.recorder.NetworkRevive
import com.khaledhassan.joseph.recorder.RecorderHealth
import com.khaledhassan.joseph.recorder.RecorderLifecycle
import com.khaledhassan.joseph.recorder.RecorderSwitch
import com.khaledhassan.joseph.recorder.ReviveLog
import com.khaledhassan.joseph.recorder.Trigger
import com.khaledhassan.joseph.setup.Setup
import com.khaledhassan.joseph.system.GlobalSettings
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
 * keep-alive jobs still revive it (RecorderKeepAlive). This service keeps the
 * app warm and the notification up; it holds no wake lock and runs no loop.
 *
 * IT HOLDS THE TWO WATCHES THE PHONE WOULD OTHERWISE HOLD BACK, since
 * 2026-12-21. Every other way the recorder comes back on its own is a
 * WorkManager job - the heartbeat, a kick, the Wi-Fi run, the USB watch - and
 * a job is exactly what a maker's power manager holds back while the phone is
 * in use: measured on the Honor, where every background app's jobs wait
 * (HN_USER_EXPERIENCE, docs/ARCHITECTURE.md, Stopped in the background) and
 * the recorder came back only when Joseph was opened. A foreground service is
 * not a job, and its process is not the background the standby buckets take
 * the network from, so this service is where the two events that bring the
 * recorder back can be acted on at once: Wi-Fi returning (wifiGone, wifiBack)
 * and USB debugging changing (holdUsbDebugging, usbDebuggingChanged). The
 * screen already does the Wi-Fi half for itself while it is up (MainScreen's
 * own callback), which is why opening Joseph for a second was the way back on
 * those phones.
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

    /** The Wi-Fi watch this service holds while it runs ([holdWifi]); null
     *  before the service exists or after it is destroyed. Read by a test, to
     *  hold the registration to the service's life. */
    @VisibleForTesting
    internal var wifiWatch: ConnectivityManager.NetworkCallback? = null
        private set

    /** The USB-debugging watch this service holds while it runs
     *  ([holdUsbDebugging]); null before the service exists or after it is
     *  destroyed. Read by a test. */
    @VisibleForTesting
    internal var usbWatch: ContentObserver? = null
        private set

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
        showNotification()
        wifiWatch = holdWifi(this)
        usbWatch = holdUsbDebugging(this)
    }

    override fun onDestroy() {
        releaseWifi(this, wifiWatch)
        releaseUsb(this, usbWatch)
        wifiWatch = null
        usbWatch = null
        super.onDestroy()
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

        /**
         * THE WI-FI WATCH, HELD BY THE ONE COMPONENT THE PHONE DOES NOT HOLD
         * BACK.
         *
         * Losing Wi-Fi restarts adbd, and the restart kills the recorder with
         * it (Staying alive without Wi-Fi). Getting it back takes an ADB
         * session: Wireless debugging, which is Wi-Fi's, or Start without
         * Wi-Fi's port, which is not open until a revive on Wi-Fi opens it. So
         * "Wi-Fi is back" is the event that brings the recorder back, and
         * until now the only thing waiting for it with nobody looking at the
         * phone was NetworkRevive's system-held PendingIntent, which fires and
         * queues a WorkManager run - a job, which the maker's power manager may
         * hold: on the Honor, every background app's jobs wait while the phone
         * is in use and run for the app in front, and the recorder came back
         * only when Joseph was opened (measured, docs/ARCHITECTURE.md).
         *
         * The PendingIntent is one-shot besides: the system releases the
         * registration five seconds after sending it, so it is armed only by a
         * keep-alive run that ended off Wi-Fi. A Wi-Fi drop short enough that
         * no run came in it left nothing watching at all, and the recorder
         * waited for the next heartbeat (RecorderKeepAlive).
         *
         * This service is running whenever Joseph is set up, so its callback is
         * a live watch, not a one-shot: the loss is seen (wifiGone, which arms
         * the system-held watch as well, for a return after this process ends),
         * and the return is acted on here, in a foreground service's process -
         * which is not a job the phone can hold, and not the background the
         * restricted standby bucket takes the network from (its loopback with
         * it). The revive is the same one the job runs, under the recorder's
         * own lock, so the two never start two recorders.
         */
        private fun holdWifi(context: Context): ConnectivityManager.NetworkCallback? {
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
            val watch = WifiWatch(context)
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onLost(network: Network) = watch.lost()
                override fun onAvailable(network: Network) = watch.available()
            }
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .build()
            return runCatching {
                cm.registerNetworkCallback(request, callback)
                Log.i(TAG, "ready service: watching Wi-Fi; the recorder is revived here when it returns")
                callback
            }.onFailure {
                Log.w(TAG, "ready service: could not watch Wi-Fi", it)
            }.getOrNull()
        }

        /**
         * What the watch makes of Android's two words, in the order they come.
         * A class of its own so a test can say them without a phone: the
         * registration is Android's, the decision is this.
         *
         * The Wi-Fi the phone is already on is told to the callback as it
         * registers, and that is no return: reviving there would be a revive
         * on every start of this service - at boot, at every open - for a
         * recorder the boot's own kick already looks after. So only a Wi-Fi
         * that went and came back is answered.
         */
        internal class WifiWatch(
            private val context: Context,
            private val onLost: (Context) -> Unit = { ReadyService.wifiGone(it) },
            private val onBack: (Context) -> Unit = { ReadyService.wifiBack(it) },
        ) {
            private var gone = false

            fun lost() {
                gone = true
                onLost(context)
            }

            fun available() {
                if (!gone) return
                gone = false
                onBack(context)
            }
        }

        private fun releaseWifi(context: Context, callback: ConnectivityManager.NetworkCallback?) {
            if (callback == null) return
            runCatching {
                context.getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(callback)
            }
        }

        /** Wi-Fi went: the system-held one-shot watch armed as well, so a
         *  return still wakes Joseph after this process has gone. It costs
         *  nothing where the phone keeps its process: the watch fires for the
         *  Wi-Fi that comes back, the run it queues finds the recorder up and
         *  ends (NetworkRevive). */
        internal fun wifiGone(context: Context) {
            Log.i(TAG, "ready service: Wi-Fi went; arming the watch that outlives this process")
            ReviveLog.note(context, "ready: Wi-Fi went")
            NetworkRevive.arm(context)
        }

        /** Wi-Fi is back after a loss, with this service running: the revive is
         *  done here rather than queued for a job the phone may hold. [revive]
         *  is for the tests; the phone's own launches it on OUTLIVING, as the
         *  service's work outlives the callback. */
        internal fun wifiBack(context: Context, revive: (Context) -> Unit = { reviveNow(it, Trigger.WIFI_BACK) }) =
            revive(context)

        /**
         * THE USB-DEBUGGING WATCH, HELD HERE FOR WI-FI'S REASON.
         *
         * The recorder dies with adbd, and adbd stops when USB debugging goes
         * off: the phone's own Settings app writes adb_enabled=0 by itself
         * when Developer options is shown (measured on the Honor, four times of
         * four, UsbDebuggingWatch's class comment), and a cable's Default USB
         * configuration can take it too. The switch back on is what starts
         * adbd, and adbd's children with it.
         *
         * The job that watches for it is UsbDebuggingWatch: a content-URI
         * trigger, so a job, and the same job the phone holds. Its own comment
         * has the measurement: with the user still in Settings, the watch waits
         * until Joseph is opened; with the phone locked right after, it ran 30 s
         * late. A process that is not frozen can watch the same setting with a
         * ContentObserver, which is exactly what the recorder's own daemon
         * cannot do: ContentService validates a registration through
         * ActivityManager, which never started the daemon, and refuses it
         * (Shield.java has the log). Joseph's own process is a real app, and
         * this service keeps it running between calls, so the observer lives
         * here.
         *
         * The revive is the job's: it puts USB debugging back before anything
         * else (DebugSwitchesOff.switchBackOn, then Revive.armShield) and starts
         * the recorder if it went. Our own writes of the setting fire the
         * observer too, and the second revive reads the setting again and
         * writes nothing, so it ends there. The job stays armed as it is: a
         * phone that ends this process has nothing else.
         */
        private fun holdUsbDebugging(context: Context): ContentObserver? =
            holdUsbDebugging(context) { usbDebuggingChanged(it) }

        /** [holdUsbDebugging] with its answer open to a test, which writes the
         *  setting and holds the observer to it. */
        internal fun holdUsbDebugging(context: Context, onChange: (Context) -> Unit): ContentObserver? = runCatching {
            val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean, uri: Uri?) {
                    if (uri != null && uri.lastPathSegment != GlobalSettings.ADB_ENABLED) return
                    onChange(context)
                }
            }
            context.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(GlobalSettings.ADB_ENABLED),
                false,
                observer,
            )
            Log.i(TAG, "ready service: watching USB debugging; the recorder is revived here when it changes")
            observer
        }.onFailure {
            Log.w(TAG, "ready service: could not watch USB debugging", it)
        }.getOrNull()

        private fun releaseUsb(context: Context, observer: ContentObserver?) {
            if (observer == null) return
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
        }

        /** USB debugging changed, with this service running: answered here for
         *  the reason in [holdUsbDebugging]. */
        internal fun usbDebuggingChanged(
            context: Context,
            revive: (Context) -> Unit = { reviveNow(it, Trigger.USB_CHANGED) },
        ) = revive(context)

        /**
         * The revive both watches run, on OUTLIVING: the service's work
         * outlives the callback that asked for it. The recorder's lock is what
         * keeps two watchers from starting two recorders - this one, the job's
         * and the screen's queue behind each other, and the second finds the
         * recorder up and ends (RecorderLifecycle).
         */
        private fun reviveNow(context: Context, trigger: Trigger) {
            val app = context.applicationContext
            OUTLIVING.launch {
                // The gate the same trigger's job passes: set up, and not
                // standing down (Triggers.admit).
                if (!RecorderLifecycle.goes(app, trigger)) return@launch
                val why = if (trigger == Trigger.USB_CHANGED) "USB debugging changed" else "Wi-Fi is back"
                Log.i(TAG, "ready service: $why, reviving the recorder here")
                ReviveLog.note(app, "ready: $why, reviving here")
                CaptureDaemon.revive(app)
            }
        }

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
