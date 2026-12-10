package com.khaledhassan.joseph.announcements

import android.content.Context
import android.util.Log
import com.khaledhassan.joseph.update.UpdateCheck

/**
 * One look for the messages, and what the app does with the answer.
 *
 * IN THE LOOK THAT ALREADY HAPPENS. The app asks GitHub for a newer release
 * every fifteen minutes while the phone is online (UpdateCheckWorker); the
 * messages are read in that same look, on the same network constraint, rather
 * than by a job of their own - one wake, two small requests, and the switch
 * that turns the background look off turns both of them off, which is what
 * "no background network" has to mean.
 *
 * ONLY WHAT IS NEW IS ANNOUNCED. Every message the phone was told about is
 * remembered by slug and the moment its row changed (Announcement.key); a look
 * that finds the same messages again posts nothing. An edit to a message is a
 * message the phone has not been told yet, and is announced.
 *
 * A FAILED LOOK CHANGES NOTHING THAT WAS STORED. The phone may be offline, or
 * the project may be paused; the copy kept from the last answer stays, and is
 * still enough to take down a notice whose message has expired since.
 *
 * Blocking on purpose - HttpURLConnection is - and called from the worker's
 * thread. See AnnouncementSource.
 */
internal object AnnouncementCheck {

    /** The most notices one look posts. A shade that fills with six messages
     *  at once is not read; the ones left over are still untold, and the next
     *  look posts them. */
    private const val MOST_AT_ONCE = 3

    /**
     * Asks for the messages and stores what came back.
     *
     * [installedCode] is this app's versionCode, and [fetch] the request:
     * both are parameters so a test can put a phone of a given version in
     * front of a recorded answer, and neither changes what a real look does.
     *
     * Returns the messages this phone should be showing, or the failure the
     * look ended with.
     */
    fun run(
        context: Context,
        notify: Boolean,
        installedCode: Int = UpdateCheck.installedCode(context),
        fetch: () -> Result<AnnouncementSource.Fetched> = AnnouncementSource::fetch,
    ): Result<List<Announcement>> {
        val now = System.currentTimeMillis()
        val answer = fetch()
        answer.onSuccess { found ->
            AnnouncementStore.cache(context, found.raw)
            AnnouncementStore.checked(context, now)
            val visible = found.rows.filter { it.showsOn(installedCode, now) }
            if (notify) announce(context, visible)
        }.onFailure {
            Log.w("JemRec", "messages: nothing new - ${it.javaClass.simpleName}")
            if (notify) sweep(context, cachedVisible(context, installedCode, now))
        }
        return answer.map { found -> found.rows.filter { it.showsOn(installedCode, now) } }
    }

    /**
     * What the last good copy says this phone should be showing now: the copy
     * that was kept, read again against the version and the clock - the two
     * things that change while no answer arrives.
     */
    fun cachedVisible(context: Context, installedCode: Int, now: Long): List<Announcement> {
        val raw = AnnouncementStore.cached(context) ?: return emptyList()
        return runCatching { AnnouncementSource.parse(raw) }
            .getOrDefault(emptyList())
            .filter { it.showsOn(installedCode, now) }
    }

    private fun announce(context: Context, visible: List<Announcement>) {
        val told = AnnouncementStore.told(context)
        val fresh = visible
            .filter { it.key !in told }
            // The loudest first, and the newest of equals: what a person
            // should read before the rest if only one notice fits.
            .sortedWith(compareByDescending<Announcement> { it.severity.rank }.thenByDescending { it.updatedAt })
        val posting = fresh.take(MOST_AT_ONCE)
        for (announcement in posting) {
            // The picture is fetched here, on the worker's thread, so the
            // shade draws it as the notice arrives and the sheet has it to
            // open - once per message, and never more than the limit.
            val picture = AnnouncementImages.decode(AnnouncementImages.fetch(context, announcement))
            AnnouncementNotice.show(context, announcement, picture)
        }
        // Only what was posted counts as told, so a burst larger than the
        // shade should take is finished by the next look instead of being
        // swallowed by this one.
        if (posting.isNotEmpty()) AnnouncementStore.told(context, told + posting.map { it.key })
        sweep(context, visible)
    }

    /** The notices in the shade, held to what should be there: one whose
     *  message has expired, been unpublished, or was written for another
     *  version comes down, and the ones that should be there are remembered so
     *  the next look can do this again. */
    private fun sweep(context: Context, visible: List<Announcement>) {
        val live = visible.map { it.slug }.toSet()
        val shown = AnnouncementStore.shown(context)
        for (slug in shown - live) AnnouncementNotice.cancel(context, slug)
        if (shown != live) AnnouncementStore.shown(context, live)
        // And the pictures of what is gone go with it, so the free plan's
        // storage is spent on what is being said now.
        AnnouncementImages.prune(context, live)
    }
}
