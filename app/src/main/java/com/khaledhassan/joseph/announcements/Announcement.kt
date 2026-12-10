package com.khaledhassan.joseph.announcements

/**
 * One message from Joseph's developer to the app: something the app can say
 * without a new version being installed.
 *
 * IN BOTH LANGUAGES, ALWAYS. A row carries its English and its Arabic words,
 * and the app picks the one it is set to when it shows it - so a message is
 * written once, and read in the language the phone is in. A row missing
 * either side is not a message this app will show (AnnouncementSource drops
 * it), because half a message in the wrong language is worse than none.
 *
 * FOR SOME VERSIONS ONLY. [minVersionCode] is the oldest version that should
 * hear it: a note about a screen 1.18 added is noise on 1.16, and Joseph
 * keeps old versions for as long as their phones run them. The server filters
 * on the same numbers, and the app filters again (showsOn) - a cached copy
 * outlives the look that fetched it, and a phone that updated since must stop
 * being shown what was meant for what it was.
 *
 * UNTIL IT EXPIRES. [expiresAt] is when it stops being true; null is a
 * message with no end. The server hides an expired row, and the app hides it
 * again for the same reason.
 */
internal data class Announcement(
    val slug: String,
    val severity: Severity,
    val titleEn: String,
    val bodyEn: String,
    val titleAr: String,
    val bodyAr: String,
    val minVersionCode: Int,
    val expiresAt: Long?,
    val updatedAt: Long,
    /** The picture in the message, if it has one: the path of an object in
     *  the project's public storage bucket (AnnouncementImages). */
    val imagePath: String? = null,
) {

    /**
     * How loud the message is, as the row says it. The order is the app's own
     * ([rank]): of several new messages at once, the loudest is the one the
     * shade shows first.
     */
    enum class Severity(val rank: Int) {
        INFO(0),
        NOTICE(1),
        WARNING(2),
        CRITICAL(3),
        ;

        companion object {
            /**
             * The severity [text] names, or [INFO] for one this build does not
             * know: a value added to the table after this release must not
             * stop the message reaching a phone that has not updated - the
             * words are the point, and the severity only decides how they are
             * announced.
             */
            fun of(text: String): Severity =
                entries.firstOrNull { it.name.equals(text.trim(), ignoreCase = true) } ?: INFO
        }
    }

    /**
     * What the app knows this message by, between one look and the next: its
     * slug and the moment the row last changed.
     *
     * The pair, not the slug alone, so that editing a message - a corrected
     * date, another sentence - is a message the phone has not been told yet,
     * while a row that was only touched by the table's own trigger is not.
     */
    val key: String get() = "$slug@$updatedAt"

    /** Whether it belongs in the loud channel: a warning, or a critical
     *  message, rather than a note. */
    val important: Boolean get() = severity.rank >= Severity.WARNING.rank

    fun title(arabic: Boolean): String = if (arabic) titleAr else titleEn

    fun body(arabic: Boolean): String = if (arabic) bodyAr else bodyEn

    /**
     * Whether a phone running [installedCode] should be shown this at [now]
     * (milliseconds since the epoch).
     */
    fun showsOn(installedCode: Int, now: Long): Boolean =
        minVersionCode <= installedCode && (expiresAt == null || expiresAt > now)
}
