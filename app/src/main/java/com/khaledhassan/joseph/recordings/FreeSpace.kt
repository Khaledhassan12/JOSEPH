package com.khaledhassan.joseph.recordings

import android.app.PendingIntent
import android.content.Context
import android.os.StatFs
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.khaledhassan.joseph.DeepLink
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.calls.AfterCall
import com.khaledhassan.joseph.language.Strings

/**
 * The one thing that can cut a call short that no code of Joseph's is on the
 * other side of: a phone with no room left. The recorder writes the call to
 * its own file, and a full disk ends that file where it stands - nothing
 * fails, nothing is retried, and the recording that comes back is simply
 * shorter than the call. So a call that starts on a phone this full is told,
 * once, before it happens: free some space, or the next call may be cut.
 *
 * Asked of the app's own storage, the same volume the recorder writes to
 * (/data/local/tmp), and only ever asked - never a reason to refuse a call,
 * which is the recorder's to make and not this notice's.
 */
internal object FreeSpace {

    private const val TAG = "JemRec"

    /** Below this a call is at risk: an hour of Opus is about 60 MB, so this
     *  is a couple of hours of calls, said before the last of them is lost.
     *  Khaled's number, 2026-12-13: under 200 MB. */
    const val LOW_BYTES = 200L * 1024 * 1024

    private const val LOW_SPACE_ID = 43

    /** Room left where recordings are written; asked, so it cannot throw. */
    @VisibleForTesting
    internal var room: (Context) -> Long = { context ->
        StatFs(context.filesDir.absolutePath).availableBytes
    }

    /** Whether a call starting now may be cut short for want of room. */
    fun low(context: Context): Boolean = runCatching { room(context) < LOW_BYTES }.getOrDefault(false)

    /** Said once for the call that just started, and only when it is low. */
    fun warnIfLow(context: Context) {
        if (!low(context)) return
        runCatching {
            val tap = PendingIntent.getActivity(
                context, 0, DeepLink.home(context),
                PendingIntent.FLAG_IMMUTABLE,
            )
            AfterCall.notifyProblem(
                context,
                LOW_SPACE_ID,
                AfterCall.problem(
                    context,
                    Strings.get(R.string.freespace_the_phone_is_low_on_space),
                    Strings.get(R.string.freespace_a_recording_may_be_cut_short),
                    tap,
                ).build(),
                "monitor",
            )
        }.onFailure { Log.w(TAG, "monitor: could not say the phone is low on space", it) }
    }
}
