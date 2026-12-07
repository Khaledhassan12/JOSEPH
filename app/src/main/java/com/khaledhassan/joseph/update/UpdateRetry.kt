package com.khaledhassan.joseph.update

import android.content.Context

/**
 * The retry, wherever it is tapped from: the failure notice's tap, and the
 * sheet's one button, which ends in the same UpdateDownload.start.
 *
 * Khaled, 2026-12-07: on a failure the retry lives in both places and both do
 * the same thing - carry on from the bytes already on the disk, and, when the
 * file came down wrong and was deleted, start again from nothing.
 */
internal object UpdateRetry {

    /** Starts the release this phone was last offered, and puts the progress
     *  notice back up at once: the tap may have come from the notification of
     *  a Joseph that is not on screen, and a notice left saying "the download
     *  stopped" while the download runs again would be a lie. Null when there
     *  is nothing to retry - no release kept, or one with no APK. */
    fun run(context: Context): UpdateDownload.State? {
        val app = context.applicationContext
        val release = UpdateStore.saved(app, UpdateCheck.installedCode(app)) ?: return null
        if (!release.hasApk) return null
        if (UpdateDownload.state(app, release)?.failure == UpdateDownload.Failure.CORRUPT) {
            UpdateDownload.discard(app, release)
        }
        UpdateDownload.start(app, release)
        val state = UpdateDownload.state(app, release)
        UpdateProgressNotice.running(app, release, state)
        return state
    }
}
