package com.khaledhassan.joseph.update

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.graphics.drawable.Icon
import com.khaledhassan.joseph.DeepLink
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings

/**
 * The notification a new release arrives with: the app's icon, Joseph's name
 * with the new version number, and the first of what the release says - in the
 * language the app is set to, as everything else is.
 *
 * ONE PER VERSION. [UpdateCheck] posts it only for a version it has not posted
 * before, so a background look every fifteen minutes does not put the same notice in
 * the shade again; the tap opens Settings with the update sheet up
 * (DeepLink.Kind.UPDATE), which is where the install happens.
 *
 * A CHANNEL OF ITS OWN, so Android's settings can turn these off without
 * turning off the after-call notices, and so the app can say what they are.
 */
internal object UpdateNotice {

    private const val CHANNEL = "jemrec.updates.v1"
    private const val NOTIFICATION_ID = 3600
    private const val REQUEST = 3600

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        runCatching {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    Strings.get(R.string.update_channel),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = Strings.get(R.string.update_channel_description)
                },
            )
        }
    }

    fun show(context: Context, release: Release) {
        ensureChannel(context)
        val title = Strings.get(R.string.update_notification_title, release.versionName)
        val text = release.noticeText(Strings.isArabic()).ifBlank { Strings.get(R.string.update_notification_text) }
        val builder = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify_download_done)
            // The app's own icon, as the feature asks: the picture in the shade
            // is Joseph's.
            .setLargeIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open(context))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            // What the version is is not a secret; what the release says is
            // for whoever unlocked the phone.
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(
                Notification.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_notify_download_done)
                    .setContentTitle(title)
                    .setContentText(Strings.get(R.string.update_notification_public))
                    .build(),
            )
            .setCategory(Notification.CATEGORY_RECOMMENDATION)
        runCatching { context.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, builder.build()) }
            .onFailure { android.util.Log.w("JemRec", "update: the notice was refused - ${it.javaClass.simpleName}") }
    }

    /**
     * The notice again, after it was swiped away, with a line of its own.
     *
     * The same notification id as the first one, so the shade holds one
     * Joseph update and not a stack of them; posting it again after a swipe
     * puts it back. The title stays the version - what is on offer does not
     * change - and the line under it is picked from [NUDGE_LINES], never the
     * one the last notice used, so the second notice is not the first one
     * read twice.
     *
     * IT ALERTS AGAIN. The first notice alerts once and is not repeated
     * (`setOnlyAlertOnce`), because a check every fifteen minutes must not
     * make a sound each time. This one exists to be noticed after it was
     * dismissed, so it is allowed its sound and its vibration - on the same
     * channel, which is the one switch that turns all of them off.
     */
    fun showNudge(context: Context, release: Release) {
        ensureChannel(context)
        val title = Strings.get(R.string.update_notification_title, release.versionName)
        val text = nextLine(context)
        val builder = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify_download_done)
            .setLargeIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open(context))
            .setAutoCancel(true)
            .setOnlyAlertOnce(false)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(
                Notification.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_notify_download_done)
                    .setContentTitle(title)
                    .setContentText(Strings.get(R.string.update_notification_public))
                    .build(),
            )
            .setCategory(Notification.CATEGORY_RECOMMENDATION)
        runCatching { context.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, builder.build()) }
            .onFailure { android.util.Log.w("JemRec", "update: the notice was refused - ${it.javaClass.simpleName}") }
    }

    /** The many lines a returning notice can wear, in the app's language. */
    private val NUDGE_LINES = intArrayOf(
        R.string.update_nudge_1, R.string.update_nudge_2, R.string.update_nudge_3,
        R.string.update_nudge_4, R.string.update_nudge_5, R.string.update_nudge_6,
        R.string.update_nudge_7, R.string.update_nudge_8, R.string.update_nudge_9,
        R.string.update_nudge_10,
    )

    /** A line that is not the one the last notice used. */
    private fun nextLine(context: Context): String {
        val last = UpdateStore.nudgeMessage(context)
        var pick = kotlin.random.Random.nextInt(NUDGE_LINES.size)
        while (NUDGE_LINES.size > 1 && pick == last) pick = kotlin.random.Random.nextInt(NUDGE_LINES.size)
        UpdateStore.nudgeMessage(context, pick)
        return Strings.get(NUDGE_LINES[pick])
    }

    fun cancel(context: Context) {
        runCatching { context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID) }
    }

    private fun open(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            REQUEST,
            DeepLink.intent(context, DeepLink.Kind.UPDATE).setIdentifier("update"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
