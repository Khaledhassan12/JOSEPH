package com.khaledhassan.joseph.ui

import android.app.Application
import androidx.annotation.StringRes
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.update.Release
import com.khaledhassan.joseph.update.ReleaseLine
import com.khaledhassan.joseph.update.UpdateCheck
import com.khaledhassan.joseph.update.UpdateCheckWorker
import com.khaledhassan.joseph.update.UpdateDownload
import com.khaledhassan.joseph.update.UpdateInstall
import com.khaledhassan.joseph.update.UpdateProgressNotice
import com.khaledhassan.joseph.update.UpdateSignature
import com.khaledhassan.joseph.update.UpdateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What Settings' Check Updates row and its sheet show, and nothing else.
 *
 * Kept beside the state it belongs to rather than spread through UiState's
 * hundred fields: the sheet draws from this one object, and a reading that
 * refreshes it cannot disturb what the sheet is in the middle of.
 */
data class UpdateUi(
    /** The version running, as Android installed it: the left side of the
     *  sheet's "from this to that". */
    val installedVersion: String = "",
    val installedCode: Int = 0,
    /** The newer release found, or null when there is none to offer. */
    val release: Release? = null,
    /** The versions this phone skipped on the way to [release], one line each:
     *  what it missed, said briefly. */
    val skipped: List<ReleaseLine> = emptyList(),
    /** The newest few releases, one line each, whatever this phone runs - what
     *  Settings can be opened to read later, in the same short form. */
    val recent: List<ReleaseLine> = emptyList(),
    /** A look is in flight. */
    val checking: Boolean = false,
    /** A look has answered in this session - so "nothing newer" can be said
     *  rather than "not asked yet". */
    val answered: Boolean = false,
    /** The last look could not reach GitHub. Not the same as being up to
     *  date, and the sheet says which. */
    val failed: Boolean = false,
    /** Automatic background checks, as the switch stands. */
    val automatic: Boolean = true,
    /** The sheet is up. */
    val sheet: Boolean = false,
    /** The download's progress, once one is known. */
    val download: UpdateDownload.State? = null,
    /** Android has not been allowed to install from Joseph yet, and the sheet
     *  says what to turn on. */
    val cannotInstall: Boolean = false,
    /** Install Joseph was tapped and the system has not yet taken the
     *  download: the button is already off, so a second tap cannot start a
     *  second download. */
    val starting: Boolean = false,
    /** The sheet was minimized with the download going: it lives in a
     *  notification until it ends or the sheet is opened again. */
    val minimized: Boolean = false,
    /** The user cancelled the download (from the notification). */
    val cancelled: Boolean = false,
    /** The download stopped on its own, or Android would not start it. */
    val downloadFailed: Boolean = false,
    /** The downloaded APK is signed with another key than the running app, so
     *  Android will not install it over this one: the sheet says to remove
     *  the current version first. */
    val signatureDiffers: Boolean = false,
    /** The download is whole and the installer is waiting on Android's own
     *  permission: coming back to Joseph carries the install on by itself, so
     *  nothing has to be tapped twice (Khaled, 2026-12-07). */
    val pendingInstall: Boolean = false,
) {
    /** Which of the six states of the download this is. */
    val phase: UpdatePhase
        get() = when {
            download?.finished == true -> UpdatePhase.DONE
            starting || download?.running == true ->
                if (minimized) UpdatePhase.MINIMIZED else UpdatePhase.DOWNLOADING
            downloadFailed || download?.status == UpdateDownload.Status.FAILED -> UpdatePhase.ERROR
            cancelled -> UpdatePhase.CANCELLED
            else -> UpdatePhase.IDLE
        }

    /** The sheet is held open: no swipe, back or tap outside lets it go while
     *  the download is in its hands, because that is what keeps it whole. */
    val locked: Boolean get() = phase == UpdatePhase.DOWNLOADING
}

/** The download as the sheet and the notification know it. */
enum class UpdatePhase { IDLE, DOWNLOADING, MINIMIZED, CANCELLED, DONE, ERROR }

/** The words under the bar, by where the download is: which of them is up is
 *  a plain function of the progress, so it can be checked without a screen. */
internal object UpdateWords {
    /** Why the download stopped, in words a person can act on. */
    @StringRes
    fun failure(reason: UpdateDownload.Failure?): Int = when (reason) {
        UpdateDownload.Failure.NETWORK -> R.string.update_failed_network
        UpdateDownload.Failure.SERVER -> R.string.update_failed_server
        UpdateDownload.Failure.STORAGE -> R.string.update_failed_storage
        UpdateDownload.Failure.INCOMPLETE -> R.string.update_failed_incomplete
        UpdateDownload.Failure.CORRUPT -> R.string.update_failed_corrupt
        UpdateDownload.Failure.UNKNOWN, null -> R.string.update_failed_unknown
    }

    @StringRes
    fun status(progress: UpdateDownload.State?): Int = when {
        progress == null || (progress.status == UpdateDownload.Status.RUNNING && progress.done <= 0) ->
            R.string.update_status_starting
        progress.status == UpdateDownload.Status.PAUSED -> R.string.update_status_paused
        progress.finished -> R.string.update_status_done
        progress.fraction >= 0.8f -> R.string.update_status_late
        progress.fraction >= 0.5f -> R.string.update_status_half
        else -> R.string.update_status_early
    }
}

/** The parts of [UpdateUi] that survive a reading: prefs, and one package
 *  query. Read on IO (Reading), never on the main thread. */
internal data class SavedUpdate(
    val installedVersion: String,
    val installedCode: Int,
    val automatic: Boolean,
    val release: Release?,
    val skipped: List<ReleaseLine>,
    val recent: List<ReleaseLine>,
)

internal fun savedUpdate(app: Application): SavedUpdate {
    val code = UpdateCheck.installedCode(app)
    return SavedUpdate(
        installedVersion = UpdateCheck.installedName(app),
        installedCode = code,
        automatic = UpdateStore.automatic(app),
        release = UpdateStore.saved(app, code),
        skipped = UpdateStore.skipped(app),
        recent = UpdateStore.recent(app),
    )
}

/**
 * Check Updates, start to finish: the look, the download, and handing the APK
 * to Android's installer.
 *
 * THE NETWORK IS NEVER ON THIS THREAD. Every call into update/ that could
 * block - GitHub, the download's state - goes out on IO, and what comes
 * back lands in the state the sheet draws. A look asked for twice (a tap, and
 * the sheet opening behind it) runs once.
 */
internal class UpdateController(
    private val app: Application,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<UiState>,
    private val log: ActionLog,
    /** The look itself - UpdateCheck in the app, a stub in the screen tests. */
    private val checkForUpdates: (Application) -> Result<Release?>,
) {

    /** The progress loop, while a download is going and the sheet is up. */
    private var watching: Job? = null

    /** What the notification last showed, so it is refreshed when it matters. */
    private var lastNoticePercent = -1
    private var lastNoticeAt = 0L

    /** How the notice last ended: 0 nothing, 1 done, 2 failed, 3 gone. An
     *  ending is posted once, not on every pass of the loop. */
    private var lastNoticeEnding = ENDING_NONE

    /** When the installer was last opened, against a double tap. */
    private var lastInstallTap = 0L

    /** The version whose download has already opened the installer by itself,
     *  so a progress loop that sees it whole again does not open it again. */
    private var autoInstalled = 0

    /** Settings' Check Updates row: the sheet, filled with what is saved
     *  before anything is asked, and a fresh look. */
    fun opened() {
        val installed = UpdateCheck.installedCode(app)
        val saved = UpdateStore.saved(app, installed)
        state.update {
            it.copy(
                update = it.update.copy(
                    sheet = true,
                    installedVersion = UpdateCheck.installedName(app),
                    installedCode = installed,
                    automatic = UpdateStore.automatic(app),
                    release = saved,
                    skipped = UpdateStore.skipped(app),
                    recent = UpdateStore.recent(app),
                    cannotInstall = saved != null && !UpdateInstall.allowed(app),
                    // Opened again - by the row or by the notification's tap -
                    // the sheet is the window on the download once more.
                    minimized = false,
                ),
            )
        }
        // What the disk says before anything is asked: a download that
        // outlived the process is a download, not a blank sheet.
        saved?.let { UpdateDownload.reconcile(app, it) }
        watchDownload()
        check()
    }

    /** The sheet dismissed. The download, if there is one, carries on: it is
     *  the system's, and the sheet is only its window. */
    fun closed() {
        // Held open while it is downloading: the dismissals the sheet cannot
        // stop itself (a tap outside, the back gesture) end here.
        if (state.value.update.locked) return
        watching?.cancel()
        watching = null
        state.update { it.copy(update = it.update.copy(sheet = false)) }
    }

    /**
     * Minimize: the sheet goes and the download carries on in a notification
     * with its progress and a Cancel button. Only while it is downloading, and
     * only when Android will show our notification - otherwise the download
     * would vanish from view with nothing in its place, so the sheet stays and
     * says why.
     */
    fun minimize() {
        val current = state.value.update
        if (!current.locked) return
        val release = current.release ?: return
        if (!UpdateProgressNotice.canShow(app)) {
            log.tell(Strings.get(R.string.update_minimize_needs_notifications))
            return
        }
        state.update { it.copy(update = it.update.copy(sheet = false, minimized = true)) }
        UpdateProgressNotice.running(app, release, current.download)
        lastNoticePercent = -1
        lastNoticeAt = 0L
        watchDownload()
    }

    /** A look now: the sheet's own, and its Try again. */
    fun check() {
        if (state.value.update.checking) return
        state.update { it.copy(update = it.update.copy(checking = true, failed = false)) }
        scope.launch {
            val result = withContext(Dispatchers.IO) { checkForUpdates(app) }
            val installed = UpdateCheck.installedCode(app)
            state.update { current ->
                current.copy(
                    update = current.update.copy(
                        checking = false,
                        answered = true,
                        failed = result.isFailure,
                        installedVersion = UpdateCheck.installedName(app),
                        installedCode = installed,
                        release = UpdateStore.saved(app, installed),
                        skipped = UpdateStore.skipped(app),
                        recent = UpdateStore.recent(app),
                        cannotInstall = !UpdateInstall.allowed(app),
                    ),
                )
            }
            if (result.isFailure) log.tell(Strings.get(R.string.update_check_failed))
            watchDownload()
        }
    }

    /** The switch under the row: the job is armed or taken away with it. */
    fun setAutomatic(on: Boolean) {
        UpdateStore.setAutomatic(app, on)
        if (on) UpdateCheckWorker.arm(app) else UpdateCheckWorker.disarm(app)
        state.update { it.copy(update = it.update.copy(automatic = on)) }
    }

    /**
     * Install Joseph. One button for the whole of it, as the feature asks: the
     * first tap downloads, and the tap once it is here opens Android's
     * installer - asking for the install permission on the way when Android
     * has not been told yet.
     */
    fun install() {
        val current = state.value.update
        val release = current.release ?: return
        // A download is under way (or being started): a second tap does
        // nothing, so two downloads can never fight over one file.
        if (current.phase == UpdatePhase.DOWNLOADING || current.phase == UpdatePhase.MINIMIZED) return
        if (current.download?.finished != true) {
            download(release)
            return
        }
        // Signed with another key: the installer would refuse, and the sheet
        // already says what to do. Nothing is opened, and the tap is answered
        // rather than swallowed.
        if (current.signatureDiffers) {
            log.tell(Strings.get(R.string.update_signature_differs))
            return
        }
        // The installer opening takes a moment: a tap in the meantime would
        // open it twice.
        val now = System.currentTimeMillis()
        if (now - lastInstallTap < INSTALL_TAP_MS) return
        lastInstallTap = now
        if (!UpdateInstall.allowed(app)) {
            askForPermission()
            return
        }
        openInstaller(release)
    }

    /**
     * Joseph came back to the front. Android's permission for installing is
     * granted on Android's own screen, so this is the moment a waiting
     * install carries on: he turned it on and came back, and there is nothing
     * left to tap inside Joseph (Khaled, 2026-12-07).
     */
    fun resumed() {
        val current = state.value.update
        if (!current.pendingInstall) return
        val release = current.release ?: return
        if (current.download?.finished != true) return
        if (!UpdateInstall.allowed(app)) return
        state.update { it.copy(update = it.update.copy(pendingInstall = false, cannotInstall = false)) }
        openInstaller(release)
    }

    /**
     * Download again, on a finished download as well as on a failure: what is
     * on the disk goes and the same release comes down afresh. The hash check
     * is why it exists - a file that came down wrong cannot be fixed by
     * asking the installer to try it again (Khaled, 2026-12-07).
     */
    fun downloadAgain() {
        val release = state.value.update.release ?: return
        autoInstalled = 0
        lastNoticeEnding = ENDING_NONE
        state.update {
            it.copy(
                update = it.update.copy(
                    download = null,
                    downloadFailed = false,
                    cancelled = false,
                    signatureDiffers = false,
                    pendingInstall = false,
                ),
            )
        }
        UpdateProgressNotice.cancel(app)
        UpdateDownload.discard(app, release)
        download(release)
    }

    /** The installer, once, however it was reached: the download finishing by
     *  itself, the button, or coming back from Android's screen. */
    private fun openInstaller(release: Release) {
        // Opened, so nothing is waiting on the permission any more. Android's
        // installer is the user's to dismiss: cancelling it leaves the APK
        // where it is and the sheet offering Install again, and coming back
        // must not open the installer a second time by itself (Khaled,
        // 2026-12-07).
        state.update { it.copy(update = it.update.copy(pendingInstall = false)) }
        val now = System.currentTimeMillis()
        if (now - lastInstallTap < INSTALL_TAP_MS) return
        lastInstallTap = now
        UpdateInstall.install(app, release).onFailure {
            log.tell(Strings.get(R.string.update_install_failed))
        }
    }

    /** Android has not been told it may install from Joseph: the sheet says
     *  why, Android's own screen opens, and the install waits for the answer
     *  (resumed). */
    private fun askForPermission() {
        state.update { it.copy(update = it.update.copy(cannotInstall = true, pendingInstall = true)) }
        log.tell(Strings.get(R.string.update_allow_installs))
        UpdateInstall.askToAllow(app)
    }

    private fun download(release: Release) {
        if (release.apkUrl == null) {
            log.tell(Strings.get(R.string.update_no_apk))
            return
        }
        // The button is off from this very tap, before anything is asked of
        // the system.
        state.update {
            it.copy(update = it.update.copy(starting = true, cancelled = false, downloadFailed = false))
        }
        scope.launch {
            val id = withContext(Dispatchers.IO) { UpdateDownload.start(app, release) }
            if (id == null) {
                state.update { it.copy(update = it.update.copy(starting = false, downloadFailed = true)) }
                log.tell(Strings.get(R.string.update_download_failed))
                return@launch
            }
            state.update { it.copy(update = it.update.copy(starting = false)) }
            watchDownload()
        }
    }

    /**
     * The download's progress, while one is going: asked of the download a
     * few times a second and put in the state, so the sheet's bar moves. The
     * loop ends with the download - done, failed, or its record gone - and
     * with the sheet.
     */
    private fun watchDownload() {
        val release = state.value.update.release ?: return
        watching?.cancel()
        watching = scope.launch {
            while (isActive) {
                val progress = withContext(Dispatchers.IO) { UpdateDownload.state(app, release) }
                // A download that was going and is gone from the system's
                // list was cancelled - from the notification's button.
                val before = state.value.update
                // A newer release found while this one downloaded is a
                // different run, not a cancellation: the loop moves to it
                // instead of calling the old download cancelled.
                if (before.release?.versionCode != release.versionCode) {
                    watchDownload()
                    return@launch
                }
                val gone = progress == null && before.download?.running == true
                state.update {
                    it.copy(
                        update = it.update.copy(
                            download = progress,
                            cancelled = it.update.cancelled || gone,
                            downloadFailed = progress?.status == UpdateDownload.Status.FAILED ||
                                (progress == null && it.update.downloadFailed),
                            minimized = it.update.minimized && !gone,
                        ),
                    )
                }
                if (progress?.finished == true && autoInstalled != release.versionCode) {
                    autoInstalled = release.versionCode
                    // The signing answer comes first: an APK signed with
                    // another key would only be refused by Android, and the
                    // sheet already says what to do about it.
                    checkSignature(release) { installWhenWhole(release) }
                }
                // Both surfaces read this one reading, in this one pass: the
                // sheet above, the notification here. The notice is kept
                // whether the sheet is up or minimized - it is the download's
                // own place, and it must never sit on a number the sheet has
                // moved past (Khaled, 2026-12-07).
                noticeFor(release, progress, gone)
                // A paused run with no thread behind it is the disk's
                // memory of a download, not a download: the loop stops and
                // the button carries it on (UpdateDownload.start).
                if (progress == null || !progress.running || !UpdateDownload.live()) break
                delay(PROGRESS_MS)
            }
        }
    }

    /**
     * Reads the finished APK's signing certificate once and puts the answer
     * in the state. Unknown counts as the same. [then] runs when the answer is
     * in and the key is not a different one - the moment the installer may
     * open by itself.
     */
    private fun checkSignature(release: Release, then: () -> Unit = {}) {
        if (state.value.update.signatureDiffers) return
        val file = UpdateDownload.apk(app, release) ?: return
        scope.launch {
            val differs = withContext(Dispatchers.IO) { UpdateSignature.differs(app, file) } == true
            if (differs) {
                state.update { it.copy(update = it.update.copy(signatureDiffers = true)) }
            } else {
                then()
            }
        }
    }

    /**
     * The download is whole: the installer opens by itself, so the one tap
     * left is Android's own confirmation. When Android has not been allowed
     * to install from Joseph, the sheet says why and sends him to that one
     * screen instead - the install waits for him to come back (resumed).
     */
    private fun installWhenWhole(release: Release) {
        if (state.value.update.signatureDiffers) return
        if (!UpdateInstall.allowed(app)) {
            askForPermission()
            return
        }
        openInstaller(release)
    }

    /**
     * The notification, written from the same reading as the sheet: a refresh
     * when the percentage moves or every few seconds, so Android is not
     * flooded and the notice's timeout (see UpdateProgressNotice) keeps being
     * pushed back - and, at the end, the one notice that says how it ended,
     * posted once and left up.
     */
    private fun noticeFor(release: Release, progress: UpdateDownload.State?, gone: Boolean) {
        when {
            gone || progress == null -> {
                if (lastNoticeEnding != ENDING_GONE) {
                    lastNoticeEnding = ENDING_GONE
                    UpdateProgressNotice.cancel(app)
                }
            }
            progress.finished -> {
                if (lastNoticeEnding != ENDING_DONE) {
                    lastNoticeEnding = ENDING_DONE
                    UpdateProgressNotice.done(app, release)
                }
                state.update { it.copy(update = it.update.copy(minimized = false)) }
            }
            progress.status == UpdateDownload.Status.FAILED -> {
                if (lastNoticeEnding != ENDING_FAILED) {
                    lastNoticeEnding = ENDING_FAILED
                    UpdateProgressNotice.failed(app, release)
                }
                state.update { it.copy(update = it.update.copy(minimized = false)) }
            }
            else -> {
                lastNoticeEnding = ENDING_NONE
                val percent = UpdateProgressNotice.percent(progress)
                val now = System.currentTimeMillis()
                if (percent != lastNoticePercent || now - lastNoticeAt >= NOTICE_HEARTBEAT_MS) {
                    lastNoticePercent = percent
                    lastNoticeAt = now
                    UpdateProgressNotice.running(app, release, progress)
                }
            }
        }
    }

    private companion object {
        /** Four looks a second is smoother than the eye needs and cheap: one
         *  binder query each. */
        const val PROGRESS_MS = 400L

        /** A refresh of the notification at least this often while it is up. */
        const val NOTICE_HEARTBEAT_MS = 5_000L

        const val INSTALL_TAP_MS = 1_500L

        const val ENDING_NONE = 0
        const val ENDING_DONE = 1
        const val ENDING_FAILED = 2
        const val ENDING_GONE = 3
    }
}
