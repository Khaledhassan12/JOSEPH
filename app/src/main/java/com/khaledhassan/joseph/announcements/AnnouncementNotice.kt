package com.khaledhassan.joseph.announcements

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import com.khaledhassan.joseph.DeepLink
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings

/**
 * The notice a message arrives with: its own words, in the language the app is
 * set to, as everything else in Joseph is.
 *
 * ONE PER MESSAGE, AND ONE ONLY WHEN IT IS NEW. The id is made from the
 * message's slug, so a look every fifteen minutes replaces the notice it
 * posted before instead of stacking another; [AnnouncementCheck] posts it only
 * for a message this phone was never told about.
 *
 * TWO CHANNELS. A note goes to Messages, which Android lets the user quieten
 * like any other; a warning or a critical message goes to Important messages,
 * which is allowed to make a sound and to come up on the screen. One switch
 * for each, so a person who wants the notes but not the noise can have it.
 *
 * A TAP OPENS THE MESSAGE. The shade holds a line of it and, expanded, its
 * picture; the sheet that opens on the tap holds all of it, in the app, with
 * the picture at the size it was drawn for (MessageSheet).
 */
internal object AnnouncementNotice {

    private const val CHANNEL = "jemrec.announcements.v1"
    private const val CHANNEL_IMPORTANT = "jemrec.announcements.important.v1"

    /** Where a message's notice id starts: above the update notices (3600),
     *  below nothing in particular, and clear of the recorder's own. */
    private const val FIRST_ID = 4100

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        runCatching {
            manager.createNotificationChannels(
                listOf(
                    NotificationChannel(
                        CHANNEL,
                        Strings.get(R.string.answer_messages_title),
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ).apply {
                        description = Strings.get(R.string.announcement_channel_description)
                    },
                    NotificationChannel(
                        CHANNEL_IMPORTANT,
                        Strings.get(R.string.announcement_channel_important),
                        NotificationManager.IMPORTANCE_HIGH,
                    ).apply {
                        description = Strings.get(R.string.announcement_channel_important_description)
                    },
                ),
            )
        }
    }

    fun show(context: Context, announcement: Announcement, picture: Bitmap? = null) {
        ensureChannels(context)
        val arabic = Strings.isArabic()
        val title = announcement.title(arabic)
        val text = announcement.body(arabic)
        val channel = if (announcement.important) CHANNEL_IMPORTANT else CHANNEL
        val builder = Notification.Builder(context, channel)
            .setSmallIcon(if (announcement.important) R.drawable.ic_notify_warning else R.drawable.ic_notify_message)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(
                if (picture == null) {
                    Notification.BigTextStyle().bigText(text)
                } else {
                    // Expanded, the picture is the message: the same shape the
                    // sheet draws it in.
                    Notification.BigPictureStyle()
                        .bigPicture(picture)
                        .setSummaryText(title)
                },
            )
            .setContentIntent(open(context, announcement.slug))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            // What the message says is for whoever unlocked the phone; the
            // shade on a locked one says only that Joseph has something.
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(
                Notification.Builder(context, channel)
                    .setSmallIcon(R.drawable.ic_notify_message)
                    .setContentTitle(Strings.get(R.string.announcement_notification_public))
                    .build(),
            )
            .setCategory(
                if (announcement.important) Notification.CATEGORY_RECOMMENDATION else Notification.CATEGORY_STATUS,
            )
        // The message's own picture where it has one, the app's icon where it
        // has not: the shade is the one place a picture reaches someone who
        // never opens Joseph. Set apart from the chain above because the two
        // overloads (a Bitmap and an Icon) do not meet in one expression.
        if (picture == null) {
            builder.setLargeIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
        } else {
            builder.setLargeIcon(picture)
        }
        runCatching { context.getSystemService(NotificationManager::class.java).notify(idOf(announcement.slug), builder.build()) }
            .onFailure { android.util.Log.w("JemRec", "messages: the notice was refused - ${it.javaClass.simpleName}") }
    }

    /** The message is gone - expired, unpublished, or not for this version any
     *  more - so its notice goes too. */
    fun cancel(context: Context, slug: String) {
        runCatching { context.getSystemService(NotificationManager::class.java).cancel(idOf(slug)) }
    }

    /** A message's own place in the shade, from its slug: the same number on
     *  every look and after every restart. */
    internal fun idOf(slug: String): Int = FIRST_ID + (slug.hashCode() and 0x7FFFFFFF) % 1_000_000

    private fun open(context: Context, slug: String): PendingIntent =
        PendingIntent.getActivity(
            context,
            idOf(slug),
            DeepLink.message(context, slug),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
