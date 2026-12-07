package com.khaledhassan.joseph.update

import android.content.Context
import android.os.Environment
import android.util.Log
import java.io.File

/**
 * The APK on its way down, and where it waits.
 *
 * JOSEPH'S OWN DOWNLOAD (UpdateFetch), not Android's DownloadManager. That
 * system downloader failed on a real phone without saying why, so the update
 * could not be installed from the app. Here the download runs on a thread of
 * our own, the progress is read from it directly, and a failure is one of a
 * few named reasons (Failure) that the sheet words in plain language.
 *
 * THE BYTES ARE KEPT. The file is written as joseph-<code>.apk.part and only
 * renamed to joseph-<code>.apk when it has exactly the size GitHub gave. If
 * the connection drops it retries a few times by itself, resuming; if the
 * phone is restarted or Joseph is killed, the next Install Joseph carries on
 * from the part file instead of starting again.
 *
 * IN THE APP'S OWN FOLDER, under Download/updates in the app's external files
 * dir, matched by res/xml/file_paths.xml, which is what lets the installer
 * read the file (RecordingsFileProvider). Nothing else on the phone can read
 * or delete it, and Android removes it with the app.
 *
 * KEPT UNTIL INSTALLED. Nothing here deletes a finished download. The file
 * goes when the version it holds is the version running (UpdateInstall.tidyUp)
 * or when the user cancels.
 *
 * ONE RUN, ONE STATE. [state] is the whole of what either surface knows: the
 * sheet draws it and the notification is written from the same reading, in the
 * same pass, so the two can never show different numbers (Khaled, 2026-12-07).
 * It is rebuilt from what is on disk by [reconcile] when Joseph starts, so a
 * download that outlived the process is not lost: a part file is a download
 * that can carry on, not a silent nothing.
 */
object UpdateDownload {

    const val APK_MIME = "application/vnd.android.package-archive"

    /** The folder under the app's external files dir. */
    private const val DIR = "updates"

    /** A download's state, as the sheet draws it. */
    enum class Status { RUNNING, PAUSED, DONE, FAILED }

    /** Why a download ended without a file. The sheet words each in plain language. */
    enum class Failure {
        /** The connection dropped or never came. */
        NETWORK,
        /** The server answered, but not with the file. */
        SERVER,
        /** Joseph could not write the file: no room, or the folder is closed. */
        STORAGE,
        /** The file ended before its full size. */
        INCOMPLETE,
        /** The file came down the wrong bytes: its SHA-256 is not the one the
         *  release published. It is deleted, so Download again starts clean. */
        CORRUPT,
        /** Anything else. */
        UNKNOWN,
    }

    data class State(
        val status: Status,
        val done: Long,
        val total: Long,
        /** Set when [status] is FAILED. */
        val failure: Failure? = null,
    ) {
        /** 0 until the total is known. */
        val fraction: Float get() = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
        val finished: Boolean get() = status == Status.DONE
        val running: Boolean get() = status == Status.RUNNING || status == Status.PAUSED
    }

    /** One download in this process. Written by its thread, read by the sheet. */
    private class Job(val code: Int) {
        @Volatile var status = Status.RUNNING
        @Volatile var done = 0L
        @Volatile var total = 0L
        @Volatile var failure: Failure? = null
        @Volatile var cancelled = false
        /** Whether a thread is moving this job's bytes. Set when the thread is
         *  launched, cleared when it ends: a job rebuilt from the disk by
         *  [reconcile] has none, and starting it again attaches one. */
        @Volatile var live = false
    }

    @Volatile
    private var job: Job? = null

    /** Tries after a dropped connection before the sheet is told it failed. */
    private const val RETRIES = 4

    /** The wait before each retry, times the attempt: 1, 2, 3 and 4 seconds, so
     *  a download that cannot go says so in ten seconds rather than twenty. */
    private const val RETRY_STEP_MS = 1000

    /** Left on the disk after the APK: room for the part file's own growth and
     *  for what Android writes while it installs. */
    private const val ROOM_MARGIN = 2L * 1024 * 1024

    /** Where the APK for [versionCode] is, or will be. */
    fun file(context: Context, versionCode: Int): File =
        File(folder(context), "joseph-$versionCode.apk")

    private fun part(context: Context, versionCode: Int): File =
        File(folder(context), "joseph-$versionCode.apk.part")

    private fun folder(context: Context): File =
        File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), DIR)

    /**
     * Starts the download for [release], or carries on the one already going.
     *
     * Null only when the release has no APK to fetch. Every other failure
     * shows up as a FAILED state with its reason, never as a silent null.
     */
    fun start(context: Context, release: Release): Long? {
        val url = release.apkUrl ?: return null
        val code = release.versionCode
        if (whole(context, release)) return code.toLong()
        synchronized(this) {
            val current = job
            if (current != null && current.code == code) {
                // Going already: nothing to do.
                if (current.live) return code.toLong()
                // A run that outlived the process, or one that stopped to
                // wait: it carries on from the bytes on disk - UpdateFetch
                // asks the server for the rest (Range).
                current.cancelled = false
                current.failure = null
                current.status = Status.RUNNING
                UpdateStore.download(context, code.toLong(), code)
                launch(context, current, url, release)
                return code.toLong()
            }
            current?.cancelled = true
            val mine = Job(code).also { it.total = release.apkSize }
            job = mine
            // Asked before a byte is written: a disk that cannot hold the APK
            // should say so at once, not after filling up.
            if (context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) == null) {
                finish(mine, Failure.STORAGE)
                return code.toLong()
            }
            val room = room(context)
            if (release.apkSize > 0 && room in 1 until release.apkSize + ROOM_MARGIN) {
                finish(mine, Failure.STORAGE)
                return code.toLong()
            }
            UpdateStore.download(context, code.toLong(), code)
            launch(context, mine, url, release)
        }
        return code.toLong()
    }

    /**
     * How much the phone can still write, in bytes: StorageManager's own
     * answer for the volume Joseph's files are on, which counts the cached
     * data Android would clear to make room - the same number the installer
     * weighs the APK against, where a File's usableSpace counts only what is
     * free now. 0 when Android will not say, which reads as no check at all
     * and lets the download start.
     */
    private fun room(context: Context): Long = runCatching {
        context.getSystemService(android.os.storage.StorageManager::class.java)
            .getAllocatableBytes(android.os.storage.StorageManager.UUID_DEFAULT)
    }.getOrDefault(0L)

    /** [mine]'s thread. Marked live before it starts, so a caller that reads
     *  the state at once does not see a download that has not begun. */
    private fun launch(context: Context, mine: Job, url: String, release: Release) {
        val app = context.applicationContext
        mine.live = true
        Thread({ run(app, mine, url, release) }, "joseph-update-download").apply {
            isDaemon = true
            start()
        }
    }

    private fun run(context: Context, mine: Job, url: String, release: Release) {
        try {
            val dir = folder(context)
            if (!dir.isDirectory && !dir.mkdirs() && !dir.isDirectory) {
                finish(mine, Failure.STORAGE)
                return
            }
            val part = part(context, mine.code)
            var attempt = 0
            while (true) {
                try {
                    val finished = UpdateFetch.run(
                        url, part, release.apkSize, { mine.cancelled },
                        { done, total ->
                            mine.done = done
                            if (total > 0) mine.total = total
                        },
                    )
                    if (!finished) return
                    break
                } catch (e: UpdateFetch.Failed) {
                    Log.w("JemRec", "update: the download stopped - ${e.failure}")
                    val retry = (e.failure == Failure.NETWORK || e.failure == Failure.INCOMPLETE) && attempt < RETRIES
                    if (!retry) {
                        finish(mine, e.failure)
                        return
                    }
                    attempt++
                    // Waiting for the connection: the sheet says so, and the
                    // bytes already fetched are kept for the next request.
                    mine.status = Status.PAUSED
                    var waited = 0
                    while (waited < attempt * RETRY_STEP_MS && !mine.cancelled) {
                        Thread.sleep(250)
                        waited += 250
                    }
                    if (mine.cancelled) return
                    mine.status = Status.RUNNING
                }
            }
            if (mine.cancelled) return
            val target = file(context, mine.code)
            target.delete()
            val moved = part.renameTo(target) || runCatching {
                part.copyTo(target, overwrite = true)
                part.delete()
                true
            }.getOrDefault(false)
            if (!moved) {
                finish(mine, Failure.STORAGE)
                return
            }
            // Checked before anyone is offered Install: a file that came down
            // wrong is not an update (Khaled, 2026-12-07).
            val expected = release.apkSha256
            if (!expected.isNullOrBlank()) {
                val actual = UpdateFetch.sha256Of(target)
                if (!expected.equals(actual, ignoreCase = true)) {
                    Log.w("JemRec", "update: the APK's hash is not the release's")
                    runCatching { target.delete() }
                    finish(mine, Failure.CORRUPT)
                    return
                }
            }
            mine.done = target.length()
            mine.total = target.length()
            mine.status = Status.DONE
        } catch (e: InterruptedException) {
            finish(mine, Failure.UNKNOWN)
        } catch (e: Throwable) {
            Log.w("JemRec", "update: the download failed - ${e.javaClass.simpleName}")
            finish(mine, Failure.UNKNOWN)
        } finally {
            mine.live = false
        }
    }

    private fun finish(mine: Job, failure: Failure) {
        mine.failure = failure
        mine.status = Status.FAILED
    }

    /**
     * Where the download for [release] stands, or null when none is going in
     * this process (never started, cancelled, or Joseph was restarted: the
     * next Install Joseph carries on from the part file).
     */
    fun state(context: Context, release: Release): State? {
        if (whole(context, release)) {
            return State(Status.DONE, release.apkSize, release.apkSize)
        }
        val current = job?.takeIf { it.code == release.versionCode && !it.cancelled } ?: return null
        val total = if (current.total > 0) current.total else release.apkSize
        return State(current.status, current.done, total, current.failure)
    }

    /** Whether a thread is moving bytes right now: the difference between a
     *  download that is going and one the disk remembers. */
    fun live(): Boolean = job?.live == true

    /** Whether the APK for [release] is already here and whole. */
    fun whole(context: Context, release: Release): Boolean {
        val file = file(context, release.versionCode)
        if (!file.isFile) return false
        // A release whose asset size GitHub did not give: any file there is
        // taken as the whole of it.
        return release.apkSize <= 0 || file.length() == release.apkSize
    }

    /** The APK for [release], once it is here. */
    fun apk(context: Context, release: Release): File? = file(context, release.versionCode).takeIf { it.isFile }

    /** The APK is installed, or no longer wanted: it goes, and so does its
     *  record. This is the only place a downloaded update is deleted. */
    fun delete(context: Context) {
        job?.cancelled = true
        job = null
        UpdateStore.forgetDownload(context)
        sweep(context, installed = Int.MAX_VALUE)
    }

    /**
     * The user stopped the download: it stops and the bytes still on their way
     * go, so the next Install Joseph starts clean.
     *
     * A WHOLE APK IS NOT DELETED. Cancelling is about the download, and a
     * finished one is not a download: deleting it threw away a good file
     * because a notice left in the shade had a Cancel button on it (found in
     * the 1.16.1 review, 2026-12-07).
     */
    fun cancel(context: Context) {
        val code = UpdateStore.downloadCode(context)
        job?.cancelled = true
        job = null
        UpdateStore.forgetDownload(context)
        if (code != 0) runCatching { part(context, code).delete() }
    }

    /**
     * What is on the disk, said as a state, when Joseph has just started or the
     * sheet has just opened: a whole APK is DONE, a part file is a download
     * that can carry on (PAUSED, and the button says Continue), and a run that
     * was recorded with nothing left on disk ended without its file.
     *
     * It only fills in when this process knows nothing: a run that is going
     * here is the truth about itself.
     */
    fun reconcile(context: Context, release: Release) {
        if (job != null) return
        val code = release.versionCode
        if (whole(context, release)) {
            job = Job(code).also {
                it.total = release.apkSize
                it.done = release.apkSize
                it.status = Status.DONE
            }
            return
        }
        if (UpdateStore.downloadCode(context) != code) return
        val part = part(context, code)
        job = if (part.isFile) {
            Job(code).also {
                it.total = if (release.apkSize > 0) release.apkSize else part.length()
                it.done = part.length()
                it.status = Status.PAUSED
            }
        } else {
            Job(code).also {
                it.total = release.apkSize
                it.failure = Failure.INCOMPLETE
                it.status = Status.FAILED
            }
        }
    }

    /** Throws this release's download away, whole or not, so Download again
     *  starts from nothing. Nothing else on the disk is touched. */
    fun discard(context: Context, release: Release) {
        job?.cancelled = true
        job = null
        UpdateStore.forgetDownload(context)
        runCatching { part(context, release.versionCode).delete() }
        runCatching { file(context, release.versionCode).delete() }
    }

    /** Every APK (or part of one) here that is not newer than [installed]
     *  goes: a download for a version this phone has moved past, or the one
     *  it just installed. */
    fun sweep(context: Context, installed: Int) {
        folder(context).listFiles()?.forEach { file ->
            val code = file.name.removePrefix("joseph-").removeSuffix(".part").removeSuffix(".apk").toIntOrNull()
                ?: return@forEach
            if (code <= installed) runCatching { file.delete() }
        }
    }
}
