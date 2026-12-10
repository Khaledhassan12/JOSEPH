package com.khaledhassan.joseph.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.khaledhassan.joseph.announcements.AnnouncementCheck
import java.util.concurrent.TimeUnit

/**
 * The look for a newer release that happens without the app being open.
 *
 * WHY WORKMANAGER. The feature asks for the check to happen while Joseph is in
 * the background, "because the app runs in the background a lot anyway" - and
 * the way that is true here is WorkManager: the job survives a reboot, runs
 * when Android decides the phone may wake for it, and needs no service and no
 * process of its own. The recorder's keep-alive is the same machinery
 * (RecorderKeepAlive), and the names WorkManager stores are held by
 * FrozenNamesTest.
 *
 * ONLY WHILE ONLINE, as the feature asks: the job carries a network
 * constraint, so Android runs it when there is a connection and holds it
 * otherwise - no wake-up that would only fail.
 *
 * TWO REQUESTS, ONE LOOK. The look also reads the developer's messages
 * (AnnouncementCheck, in the announcements package): a small table of notes
 * the app can be told about without a new version, fetched here rather than by
 * a job of its own.
 *
 * EVERY FIFTEEN MINUTES, AND NEVER MORE OFTEN THAN ANDROID ALLOWS. That is
 * WorkManager's floor for a periodic job. GitHub cannot push to a phone, and
 * Joseph asks nobody but GitHub, so asking often is how a release is found
 * soon after it is published; Doze and battery limits may still space the
 * looks out. Opening the app starts one look of its own (JemRecApp), and the
 * app's check on the sheet is separate.
 */
class UpdateCheckWorker(
    context: Context,
    params: WorkerParameters,
) : Worker(context, params) {

    override fun doWork(): Result {
        val app = applicationContext
        // Switched off between the job being scheduled and it running: it
        // goes quietly, and the next arm puts it back when it is on again.
        if (!UpdateStore.automatic(app)) return Result.success()
        // The messages Joseph's developer writes ride this same look
        // (AnnouncementCheck): one wake, one network constraint, and the one
        // switch - a phone with the background look off asks nothing at all.
        // Either request failing retries the look, because a phone that was
        // offline for one of them was offline for the other.
        val update = UpdateCheck.run(app, notify = true).isSuccess
        val messages = AnnouncementCheck.run(app, notify = true).isSuccess
        return if (update && messages) Result.success() else Result.retry()
    }

    companion object {

        /** One job, however many times this is called: the name is what
         *  makes it unique. */
        private const val WORK = "jemrec.update.check"

        /** Called at every start of the process, and when the switch is turned
         *  back on. Idempotent: UPDATE gives a job already scheduled the
         *  current period - a phone that had the six-hour job from before
         *  gets the new one - and leaves an unchanged one as it was. */
        fun arm(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(UpdateCheck.EVERY_MINUTES, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build(),
                )
                .build()
            runCatching {
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
            }.onFailure { android.util.Log.w("JemRec", "update: the check was not scheduled - ${it.javaClass.simpleName}") }
        }

        /** The switch turned off: no more background looks, and the queued one
         *  goes with them. */
        fun disarm(context: Context) {
            runCatching { WorkManager.getInstance(context).cancelUniqueWork(WORK) }
            // The notices that come back are part of the same feature: switched
            // off means nothing is posted, not even about a version already
            // found.
            UpdateNudge.stop(context)
        }
    }
}
