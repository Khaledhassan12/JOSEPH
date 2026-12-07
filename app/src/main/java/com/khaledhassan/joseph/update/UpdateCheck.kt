package com.khaledhassan.joseph.update

import android.content.Context

/**
 * One look for a newer release, and what the app does with the answer.
 *
 * THE SAME PATH FOR BOTH KINDS OF LOOK. The background worker asks when the
 * phone is online, and the sheet asks when its row is tapped; both come here,
 * so the stored release, the notification and the "already told" mark cannot
 * disagree with each other. Only [notify] differs: a look the user just asked
 * for puts the answer on the screen they are reading, and a notification about
 * it would be noise.
 *
 * Blocking on purpose - HttpURLConnection is - and called from a worker's
 * thread or from IO. See UpdateSource.
 */
internal object UpdateCheck {

    /** How often the background worker asks, in minutes. Fifteen is the
     *  least WorkManager allows a periodic job, so a release reaches a phone
     *  that is online within about that long, when Android lets the job run
     *  (Doze and battery limits can still hold it back). Each look is one
     *  small request. */
    const val EVERY_MINUTES = 15L

    /** How stale a look may be before a look made as the app starts counts as
     *  the same answer again. Short, so opening Joseph shortly after a release
     *  finds it, and long enough that a process that keeps restarting does not
     *  ask GitHub each time. */
    const val FRESH_MS = 5L * 60 * 1000

    /** This app's versionCode, as Android installed it; 0 if it cannot say. */
    fun installedCode(context: Context): Int = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toInt()
    }.getOrDefault(0)

    fun installedName(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull().orEmpty()

    /** Whether the last answer is old enough to be worth asking again (used
     *  by the look at process start, [JemRecApp]). */
    fun due(context: Context): Boolean =
        System.currentTimeMillis() - UpdateStore.checkedAt(context) >= FRESH_MS

    /**
     * Asks GitHub what the newest release is, and stores the answer.
     *
     * A newer release: stored, and announced once ([notify] and not told
     * before). Nothing newer, or no releases at all: what was stored is
     * forgotten and the notification taken down - a version installed by hand
     * must stop being offered by the app that now runs it.
     *
     * A failed look changes nothing that was stored: the phone may simply be
     * offline, and an answer from an hour ago is better than an empty sheet.
     */
    fun run(context: Context, notify: Boolean): Result<Release?> {
        val installed = installedCode(context)
        val answer = UpdateSource.newest(installed)
        answer.onSuccess { found ->
            UpdateStore.checked(context, System.currentTimeMillis())
            // What Settings can be opened to read later, whatever this phone
            // runs: the newest few releases, one line each.
            UpdateStore.recent(context, found.recent.map { ReleaseLine.of(it) })
            val release = found.newest
            if (release == null) {
                UpdateStore.forget(context)
                UpdateNotice.cancel(context)
                UpdateNudge.stop(context)
            } else {
                // The hash the release published, read once here so the phone
                // can check the file it downloads without asking again.
                val checked = release.copy(apkSha256 = release.apkShaUrl?.let { UpdateFetch.sha256(it) })
                UpdateStore.save(context, checked)
                // The versions this phone never ran, one line each, so the
                // sheet can say what it missed without a page of notes.
                UpdateStore.skipped(context, found.skipped.map { ReleaseLine.of(it) })
                if (notify) {
                    if (UpdateStore.told(context) < release.versionCode) {
                        UpdateNotice.show(context, release)
                        UpdateStore.told(context, release.versionCode)
                    }
                    // And the chain that brings it back until it is installed
                    // (UpdateNudge). Armed here, where a newer release is
                    // first known, and again if the chain that was recorded is
                    // gone - a force stop clears WorkManager's jobs and keeps
                    // nothing else, and a phone should still be reminded.
                    if (UpdateNudge.missing(context)) UpdateNudge.scheduleNext(context)
                }
            }
        }
        return answer.map { it.newest }
    }
}
