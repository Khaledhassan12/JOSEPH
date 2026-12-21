package com.khaledhassan.joseph.capture

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.Looper
import android.provider.Settings
import com.khaledhassan.joseph.recorder.RecorderSwitch
import com.khaledhassan.joseph.system.GlobalSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Joseph's standing notification (ReadyService): when it is wanted, what it
 *  says, and that it stays when the switch goes off. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@ConscryptMode(ConscryptMode.Mode.OFF)
class ReadyServiceTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    /** Set up is the whole of it: the notice stays when recording is off and
     *  says so, which is what Khaled asked for (2026-12-10) - the phone always
     *  says what Joseph is doing rather than going quiet. */
    @Test fun wantedWheneverSetUpSwitchedOnOrOff() {
        assertFalse(ReadyService.wanted(context))
        TestPhone.setUp(context)
        assertTrue(ReadyService.wanted(context))
        RecorderSwitch.set(context, false)
        assertTrue(ReadyService.wanted(context))
    }

    @Test fun startsTheServiceWhereWanted() {
        TestPhone.setUp(context)
        ReadyService.start(context)
        val started = shadowOf(RuntimeEnvironment.getApplication()).nextStartedService
        assertNotNull(started)
        assertEquals(ReadyService::class.java.name, started.component?.className)
    }

    /** Android refuses a foreground service started from the background, and
     *  the notice must still come back: the recorder is asked, and it runs as
     *  shell, which may start one (Khaled, 2026-12-11). */
    @Test fun aRefusedStartAsksTheRecorderToPostIt() {
        TestPhone.setUp(context)
        var asked = 0
        ReadyService.start(
            context,
            starter = { throw IllegalStateException("refused") },
            ask = { asked++ },
        )
        assertEquals("a refused start asks the recorder", 1, asked)
    }

    @Test fun aStartThatWorksAsksNobody() {
        TestPhone.setUp(context)
        var asked = 0
        ReadyService.start(context, starter = { }, ask = { asked++ })
        assertEquals("a start that worked asks nobody", 0, asked)
    }

    /**
     * WI-FI COMING BACK IS ACTED ON WHERE THE PHONE CANNOT HOLD IT BACK.
     *
     * The way back to the recorder after Wi-Fi goes and returns used to be a
     * WorkManager run and nothing else (NetworkRevive's PendingIntent queues
     * one), and a maker's power manager holds background jobs while the phone
     * is in use: measured on the Honor, the recorder came back only when
     * Joseph was opened, which is what the user reported on 2026-12-21 ("on
     * some phones, after connecting Wi-Fi, I have to open Joseph once, even
     * for a second"). This service is running whenever Joseph is set up, and
     * a foreground service is not a job, so the watch is held here.
     */
    @Test fun theWiFiTheServiceStartsOnIsNoReturn() {
        var lost = 0
        var back = 0
        val watch = ReadyService.Companion.WifiWatch(context, onLost = { lost++ }, onBack = { back++ })
        // The Wi-Fi the phone is already on is told to the callback as it
        // registers: no return, and nothing to revive.
        watch.available()
        assertEquals("the Wi-Fi already up is no return", 0, back)
        assertEquals(0, lost)
        watch.lost()
        assertEquals("a loss is seen", 1, lost)
        watch.available()
        assertEquals("a Wi-Fi that went and came back is acted on here", 1, back)
        // And once: the second word of an arrival is no new arrival.
        watch.available()
        assertEquals(1, back)
    }

    /** A loss also arms the watch the system keeps, which outlives this
     *  process: without it, a phone that ends Joseph's process before Wi-Fi
     *  comes back has nothing watching at all (the system releases a
     *  PendingIntent registration five seconds after firing it). */
    @Test fun aWiFiLossArmsTheWatchTheSystemKeeps() {
        TestPhone.setUp(context)
        TestPhone.offWifi(context)
        ReadyService.wifiGone(context)
        assertEquals("a loss arms the system-held watch", 1, TestPhone.wifiWatches(context).size)
    }

    /** Both watches held for as long as the service runs, and let go when it
     *  ends: the Wi-Fi one for a return, the USB-debugging one for the switch
     *  the phone's own Settings app turns off. */
    @Test fun theServiceHoldsItsWatchesWhileItRuns() {
        TestPhone.setUp(context)
        val controller = Robolectric.buildService(ReadyService::class.java).create()
        val service = controller.get()
        assertNotNull("the service watches Wi-Fi while it runs", service.wifiWatch)
        assertNotNull("and USB debugging", service.usbWatch)
        controller.destroy()
        assertNull("and lets the Wi-Fi watch go when it ends", service.wifiWatch)
        assertNull("and the USB-debugging watch", service.usbWatch)
    }

    /**
     * THE OTHER DEATH THE PHONE CAUSES, ANSWERED WHERE IT CANNOT BE HELD BACK.
     *
     * The phone's own Settings app writes USB debugging off by itself when
     * Developer options is shown (measured on the Honor, four of four), which
     * stops adbd and the recorder with it; a cable's Default USB configuration
     * can too. The job that watches that setting is held on such a phone - its
     * own notes say the watch waits until Joseph is opened - so the setting is
     * watched here as well, in the process this service keeps running. A write
     * of it has to reach the service's observer.
     */
    @Test fun aUsbDebuggingChangeReachesTheService() {
        TestPhone.setUp(context)
        var changes = 0
        val observer = ReadyService.holdUsbDebugging(context) { changes++ }
        assertNotNull("the service watches USB debugging", observer)
        // The three switches on first: a write of the value already there
        // reaches no observer, and this holds the change after it.
        TestPhone.switchesOn(context)
        shadowOf(Looper.getMainLooper()).idle()
        changes = 0
        Settings.Global.putInt(context.contentResolver, GlobalSettings.ADB_ENABLED, 0)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("a write of USB debugging is answered here", 1, changes)
        context.contentResolver.unregisterContentObserver(observer!!)
    }

    @Test fun startsNothingBeforeSetup() {
        ReadyService.start(context)
        assertNull(shadowOf(RuntimeEnvironment.getApplication()).nextStartedService)
        TestPhone.setUp(context)
        RecorderSwitch.set(context, false)
        // Off is a state to say, not a reason to stay out of the shade.
        ReadyService.start(context)
        assertNotNull(shadowOf(RuntimeEnvironment.getApplication()).nextStartedService)
    }

    @Test fun theNotificationIsQuietPermanentAndOnItsOwnChannel() {
        TestPhone.setUp(context)
        val service = Robolectric.buildService(ReadyService::class.java).create().get()
        val notification = shadowOf(service).lastForegroundNotification
        assertNotNull(notification)
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertEquals(ReadyService.CHANNEL_ID, notification.channelId)
        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = manager.getNotificationChannel(ReadyService.CHANNEL_ID)
        assertEquals(NotificationManager.IMPORTANCE_LOW, channel.importance)
        assertFalse(channel.canShowBadge())
        assertEquals("Joseph is running", notification.extras.getString(Notification.EXTRA_TITLE))
        // The app's own icon: the tile's monochrome mark small, the launcher icon large.
        assertEquals(com.khaledhassan.joseph.R.drawable.ic_tile, notification.smallIcon.resId)
        assertNotNull(notification.getLargeIcon())
    }

    /** Off is said on the notice, and the notice stays: no swiping it away and
     *  no button to stop Joseph (Khaled, 2026-12-10). */
    @Test fun anOffSwitchIsSaidAndTheNoticeStays() {
        TestPhone.setUp(context)
        RecorderSwitch.set(context, false)
        val controller = Robolectric.buildService(ReadyService::class.java).create()
        controller.startCommand(0, 1)
        val service = controller.get()
        assertFalse(shadowOf(service).isStoppedBySelf)
        val notification = shadowOf(service).lastForegroundNotification
        assertNotNull(notification)
        assertEquals("Joseph is off", notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("Nothing is being recorded. Open Joseph to turn it on.",
                     notification.extras.getString(Notification.EXTRA_TEXT))
        // And nothing to press: the only action is the tap that opens Joseph.
        assertNull(notification.actions)
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
    }
}
