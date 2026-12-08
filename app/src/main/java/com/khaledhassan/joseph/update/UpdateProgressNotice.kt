package com.khaledhassan.joseph.update

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import com.khaledhassan.joseph.DeepLink
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings

/**
 * The download, once the user has minimized the sheet: one notification with
 * the real progress and a Cancel button, then - when it ends - one that says
 * it is downloaded (tap: the sheet, with Install Joseph) or that it stopped.
 *
 * NEVER A STALE PROMISE. The progress notice carries a short timeout that the
 * progress loop keeps pushing forward. If Android ends Joseph's process while
 * the download carries on (it runs on its own thread), nothing refreshes
 * the notice and it removes itself a few seconds later, instead of freezing at
 * a number that is no longer true. The download is still there when Joseph is
 * opened again.
 *
 * A CHANNEL OF ITS OWN, low importance: a progress bar must not buzz.
 */
internal object UpdateProgressNotice {

    private const val CHANNEL = "jemrec.updates.progress.v1"
    private const val NOTIFICATION_ID = 3601
    private const val REQUEST_OPEN = 3601
    private const val REQUEST_CANCEL = 3602
    private const val REQUEST_RETRY = 3603

    /** How long a progress notice outlives the last refresh. */
    const val TIMEOUT_MS = 20_000L

    const val ACTION_CANCEL = "com.khaledhassan.joseph.update.CANCEL_DOWNLOAD"
    /** The failure notice's tap: the retry the sheet's own button makes. */
    const val ACTION_RETRY = "com.khaledhassan.joseph.update.RETRY_DOWNLOAD"

    /** Whether Android will show a notification of ours at all. When it
     *  will not, minimizing would hide the download with nothing in its
     *  place, so the sheet does not offer it. */
    fun canShow(context: Context): Boolean =
        runCatching { context.getSystemService(NotificationManager::class.java).areNotificationsEnabled() }
            .getOrDefault(false)

    fun ensureChannel(context: Context) {
        runCatching {
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    Strings.get(R.string.update_channel_progress),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply { description = Strings.get(R.string.update_channel_progress_description) },
            )
        }
    }

    /** The download is going: its progress, and Cancel. [progress] null is
     *  "started, no number yet" and draws a bar with no end. */
    fun running(context: Context, release: Release, progress: UpdateDownload.State?) {
        val known = progress != null && progress.total > 0
        val builder = base(context)
            .setSmallIcon(R.drawable.ic_notify_download)
            .setContentTitle(Strings.get(R.string.update_progress_title, release.versionName))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(TIMEOUT_MS)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setProgress(PERCENT, if (known) percent(progress) else 0, !known)
            .addAction(
                Notification.Action.Builder(
                    actionIcon(R.drawable.ic_notify_close),
                    Strings.get(R.string.update_cancel),
                    cancelIntent(context),
                ).build(),
            )
        if (known) builder.setContentText(Strings.get(R.string.update_progress_text, percent(progress).toString()))
        post(context, builder)
    }

    /** The download is whole: tap it to install. */
    fun done(context: Context, release: Release) {
        post(
            context,
            base(context)
                .setSmallIcon(R.drawable.ic_notify_download_done)
                .setContentTitle(Strings.get(R.string.update_done_title, release.versionName))
                .setContentText(Strings.get(R.string.update_done_text))
                .setAutoCancel(true),
        )
    }

    /** The download stopped on its own: tap to try again - the same retry the
     *  sheet's one button makes, not a trip to the sheet to make it there
     *  (Khaled, 2026-12-07: the retry lives in both places, and both do the
     *  same thing). */
    fun failed(context: Context, release: Release) {
        post(
            context,
            base(context)
                .setSmallIcon(R.drawable.ic_notify_warning)
                .setContentTitle(Strings.get(R.string.update_progress_title, release.versionName))
                .setContentText(Strings.get(R.string.update_failed_text))
                .setContentIntent(retry(context))
                .setAutoCancel(true),
        )
    }

    fun cancel(context: Context) {
        runCatching { context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID) }
    }

    /** An action's icon, one of the app's own: Android 7 and later do not draw
     *  it, Wear OS does (see AfterCall.actionIcon, the calls' own). */
    private fun actionIcon(id: Int): Icon = Icon.createWithResource("", id)

    /** The whole number, 0 to 100, as the bar draws it. */
    fun percent(progress: UpdateDownload.State?): Int =
        ((progress?.fraction ?: 0f) * PERCENT).toInt().coerceIn(0, PERCENT)

    private const val PERCENT = 100

    private fun base(context: Context): Notification.Builder {
        ensureChannel(context)
        return Notification.Builder(context, CHANNEL)
            .setLargeIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
            .setContentIntent(open(context))
            .setVisibility(Notification.VISIBILITY_PUBLIC)
    }

    private fun post(context: Context, builder: Notification.Builder) {
        runCatching { context.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, builder.build()) }
            .onFailure { android.util.Log.w("JemRec", "update: the progress notice was refused - ${it.javaClass.simpleName}") }
    }

    private fun open(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            DeepLink.intent(context, DeepLink.Kind.UPDATE).setIdentifier("update-progress"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun retry(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_RETRY,
            Intent(context, UpdateReceiver::class.java).setAction(ACTION_RETRY),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun cancelIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CANCEL,
            Intent(context, UpdateReceiver::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
