package com.khaledhassan.joseph.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The two taps of the download notification: Cancel while it goes, and the
 * retry when it stopped.
 *
 * Not exported: only this app's own immutable PendingIntents
 * (UpdateProgressNotice) reach it. Cancel stops the system's download, forgets
 * it and removes the notice; if the sheet's loop is alive it sees the download
 * gone and says "cancelled" itself. The retry does what the sheet's one button
 * does (UpdateRetry). The work runs on IO with goAsync(), as the app's other
 * receivers do, and finishes in `finally`.
 */
internal class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val cancel = intent.action == UpdateProgressNotice.ACTION_CANCEL
        if (!cancel && intent.action != UpdateProgressNotice.ACTION_RETRY) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (cancel) {
                    UpdateDownload.cancel(context)
                    UpdateProgressNotice.cancel(context)
                } else {
                    UpdateRetry.run(context)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
