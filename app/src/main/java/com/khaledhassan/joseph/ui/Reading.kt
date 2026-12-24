package com.khaledhassan.joseph.ui

import android.app.Application
import com.khaledhassan.joseph.adb.AdbTransport
import com.khaledhassan.joseph.applock.AppLock
import com.khaledhassan.joseph.calls.AfterCall
import com.khaledhassan.joseph.calls.CallButton
import com.khaledhassan.joseph.calls.CallHistory
import com.khaledhassan.joseph.calls.CallLogLookup
import com.khaledhassan.joseph.calls.CallRules
import com.khaledhassan.joseph.calls.CallTracking
import com.khaledhassan.joseph.calls.VoipApps
import com.khaledhassan.joseph.calls.VoipCallNotes
import com.khaledhassan.joseph.capture.AudioAccess
import com.khaledhassan.joseph.capture.CaptureDaemon
import com.khaledhassan.joseph.capture.DebugNotificationCleaner
import com.khaledhassan.joseph.capture.PhoneCallsSetting
import com.khaledhassan.joseph.capture.RecordingMode
import com.khaledhassan.joseph.playback.BothEarsSetting
import com.khaledhassan.joseph.playback.PlayThroughSetting
import com.khaledhassan.joseph.recorder.DebugSwitchesOff
import com.khaledhassan.joseph.recorder.KeepPaired
import com.khaledhassan.joseph.recorder.NetworkRevive
import com.khaledhassan.joseph.recorder.OffReminder
import com.khaledhassan.joseph.recorder.RecorderHealth
import com.khaledhassan.joseph.recorder.RecorderSwitch
import com.khaledhassan.joseph.recorder.StartWithoutWifi
import com.khaledhassan.joseph.recordings.Favourites
import com.khaledhassan.joseph.recordings.FileNames
import com.khaledhassan.joseph.recordings.MergeCallsSetting
import com.khaledhassan.joseph.recordings.MergeCandidates
import com.khaledhassan.joseph.recordings.MonoCallsSetting
import com.khaledhassan.joseph.recordings.PlacesAnswered
import com.khaledhassan.joseph.recordings.QualitySetting
import com.khaledhassan.joseph.recordings.Recording
import com.khaledhassan.joseph.recordings.RecordingLibrary
import com.khaledhassan.joseph.recordings.RecordingStore
import com.khaledhassan.joseph.recordings.Retention
import com.khaledhassan.joseph.setup.PairingNotification
import com.khaledhassan.joseph.setup.Setup
import com.khaledhassan.joseph.system.ShellGrant
import com.khaledhassan.joseph.system.UsbDefault
import com.khaledhassan.joseph.ui.theme.Look
import com.khaledhassan.joseph.ui.theme.Looks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A setting the screen shows: read off the main thread, then put into the
 *  state as it is when the reading arrives. */
internal typealias Read = suspend (Application) -> (UiState) -> UiState

/** [get]'s value, put by [put]. One that throws leaves the state's own
 *  value as it was, and the reading lands with the rest: thrown on, it kept
 *  the window unread - home at Checking, every other screen blank - until
 *  the next return to the app (review, 2026-11-18). */
internal fun <T> read(get: suspend (Application) -> T, put: UiState.(T) -> UiState): Read = { app ->
    val read: Result<T> = try {
        Result.success(get(app))
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.w("JemRec", "reading: one read failed, its value kept", e)
        Result.failure(e)
    }
    read.fold(onSuccess = { value -> { state -> state.put(value) } }, onFailure = { { state -> state } })
}

/**
 * The settings saved while a reading may be under way, read as it lands,
 * not with the rest: one saved between the reading's read and its landing
 * was shown and then put back by the reading until the next.
 *
 * - The ones the screen watches as they are saved (RecorderSwitch's,
 *   DebugSwitchesOff's, VoipCallNotes' and DebugNotificationCleaner's
 *   watch): the tile, a notification-access grant that outlived its screen.
 * - Everything the screen saves and shows at once, without a reading of its
 *   own: every choice Settings saves from its rows, the tile's answer, the
 *   selection tip seen, the call-log offer dismissed, the two permissions'
 *   answers. A reading can take seconds, a large folder's; one made then -
 *   "Play recordings", file names, the rules, the tile - came back as it was
 *   before (the 1.1 review, 2026-11-15).
 *
 * Preferences, read from memory, and permission checks, which Android
 * answers from its own cache: quick enough for the main thread, where the
 * landing is. Nothing here may read a file or query a provider.
 */
internal fun asSaved(app: Application, state: UiState): UiState = state.copy(
    enabled = RecorderSwitch.isOn(app),
    debuggingOff = DebugSwitchesOff.recorderGone(app),
    voipNames = VoipCallNotes.enabled(app),
    debugNotificationHidden = DebugNotificationCleaner.hiding(app),
    keepPairedWaiting = KeepPaired.waiting(app),
    keepPairedRefused = KeepPaired.refused(app),
    automatic = RecordingMode.of(app) == RecordingMode.AUTOMATIC,
    phoneCalls = PhoneCallsSetting.of(app),
    callButton = CallButton.enabled(app),
    afterCallNotice = AfterCall.enabled(app),
    playThrough = PlayThroughSetting.of(app),
    bothEars = BothEarsSetting.of(app),
    offMode = DebugSwitchesOff.mode(app),
    offReminder = OffReminder.enabled(app),
    startWithoutWifi = StartWithoutWifi.enabled(app),
    autoDeleteAfterDays = Retention.maxAgeDays(app),
    autoDeleteShorterThan = Retention.minSeconds(app),
    ruleContacts = CallRules.contacts(app),
    ruleOtherNumbers = CallRules.otherNumbers(app),
    callTracking = CallTracking.enabled(app),
    voipEnabled = VoipApps.enabled(app),
    fileNames = FileNames.format(app),
    quality = QualitySetting.of(app),
    monoCalls = MonoCallsSetting.of(app),
    mergeCalls = MergeCallsSetting.of(app),
    appLock = AppLock.method(app),
    tileAdded = RecorderTile.isAdded(app),
    selectHintSeen = SelectHint.seen(app),
    canReadCallLog = CallLogLookup.granted(app),
    canReadAudio = AudioAccess.granted(app),
    canReadContacts = CallLogLookup.photosGranted(app),
    // What is left to offer is read with the rest; a dismissal, as it lands.
    offerCallLog = state.offerCallLog && !CallLogLookup.bannerDismissed(app),
    // What the notice says, as it lands: the mode switched, or the notice
    // put away, while a reading was out came back as before - the header
    // Ready over Ask first's question off (review, 2026-11-18). From what
    // the reading found Android saying, and preferences.
    notificationsOff = com.khaledhassan.joseph.calls.NotificationHealth.notice(app, state.notificationSwitches, state.overlayAllowed == true),
    batteryNotice = com.khaledhassan.joseph.system.BatteryHealth.notice(app, state.batteryRestricted),
    // The recorder's last answer: its answer now is in the other half.
    usbDefaultFunctions = UsbDefault.stored(app),
).withUsbNotice(app)

/** What home says of the Default USB configuration, from the recorder's word
 *  on it and whether the lock is secure: each in its own half of a reading,
 *  so decided as either lands. */
private fun UiState.withUsbNotice(app: Application): UiState = copy(
    usbDefaultNotice = UsbDefault.notice(app, usbDefaultFunctions, secureLock),
    usbDefaultDidNotStay = UsbDefault.didNotStay(app, usbDefaultFunctions),
)

/** Whether the phone is on Wi-Fi, in both halves: the header needs it as the
 *  recorder is found down, and the setup report beside what it read of the
 *  settings. */
private val ON_WIFI: Read = read(NetworkRevive::onWifi) { copy(onWifi = it) }

/**
 * What the recorder says, and what the header says when it does not answer:
 * the half of a reading that lands on its own ([Reading.now]). In the order
 * it is read: why it is down is asked once it is known to be.
 */
private val RECORDER: List<Read> = listOf(
    // CONFIRMED, because this reading decides whether to revive.
    //
    // A single ping is a health check; here it was a death certificate. One
    // missed reply - and on battery, with the CPU throttled and the app just
    // resumed, they are missed - meant "the recorder is down", which fired a
    // revive, which re-armed Wireless debugging, which made Android post its
    // notification. Every trip to the home screen and back. Plugged into USB
    // the phone stays awake, the ping never misses, and none of it happens;
    // that is what made it look like a mystery rather than a timeout.
    read(CaptureDaemon::isRunningConfirmed) { copy(daemonRunning = it) },
    // Why the recorder is down, once for both of the header's readings of it.
    read(RecorderHealth::cause) {
        copy(
            networkNotAllowed = it == RecorderHealth.Problem.NETWORK_NOT_ALLOWED,
            pairingRefused = it == RecorderHealth.Problem.CANNOT_CONNECT,
        )
    },
    // With it: if the recorder is down, the header needs to know whether the
    // phone is on Wi-Fi before it tells the user to join one.
    ON_WIFI,
    // The Default USB configuration, asked of the recorder: whether a lock
    // stops it (UsbDefault). The last answer kept where none comes.
    read(UsbDefault::read) { copy(usbDefaultFunctions = it) },
)

/**
 * Everything else a reading takes in besides the lists and the settings read
 * as it lands ([asSaved]), in the order it is read: each once, its read
 * beside the field it fills. A new one is one line here - or in [asSaved],
 * for a setting saved from the screen. Nothing here may ask the recorder: the
 * lists land with these ([Reading.now]), and one that hangs would hold them
 * 3 s a question. (The Calls tab's reading does ask it, for what is being
 * saved, and waits: CallHistory.Before.)
 */
private val SETTINGS: List<Read> = listOf(
    read(Setup::wirelessDebuggingOn) { copy(wirelessDebuggingOn = it) },
    read(Setup::usbDebugging) { copy(usbDebugging = it) },
    read(Setup::developerOptionsHidden) { copy(developerOptionsHidden = it) },
    read(PairingNotification::blocked) { copy(pairingNotificationsBlocked = it) },
    // What Android says is off of JemRec's notifications: questions to its
    // notification service, so here, off the main thread; what the notice
    // says of it is decided as the reading lands (asSaved).
    read(com.khaledhassan.joseph.calls.NotificationHealth::switches) { copy(notificationSwitches = it) },
    // And whether it lets the button over calls show: a question to its app
    // ops, so here too.
    read({ CallButton.changes.get() to CallButton.allowed(it) }) { (changes, allowed) ->
        // Asked for or taken back since it was read, or just now: that is
        // what it says. Until 1.19.2 a reading that landed before the
        // recorder's answer said it was off, the red words of a refusal.
        if (overlayAsked || changes != CallButton.changes.get()) this else copy(overlayAllowed = allowed)
    },
    // The Battery setting Restricted: a question to Android's activity
    // manager, so here; the notice is decided as the reading lands.
    read(com.khaledhassan.joseph.system.BatteryHealth::read) { copy(batteryRestricted = it) },
    ON_WIFI,
    // Whether the lock is secure: with the Default USB configuration
    // (RECORDER) it decides whether a lock stops the recorder (UsbDefault).
    read(UsbDefault::secureLock) { copy(secureLock = it) },
    // Only until setup is done: a getprop, on the phones that may have the
    // switch.
    read({ !Setup.isComplete(it) && ShellGrant.switchMayBeOff() }) { copy(systemOptimizationSwitch = it) },
    read(RecordingStore::describe) { copy(folder = it) },
    read({ if (com.khaledhassan.joseph.system.AutoStart.available(it)) com.khaledhassan.joseph.system.AutoStart.label(it) else null }) { copy(autoStartLabel = it) },
    read(com.khaledhassan.joseph.recordings.FolderAccess::lost) { copy(folderLost = it) },
    read({ RecordingStore.treeUri(it) == null }) { copy(usingDefaultFolder = it) },
    // An earpiece, and a proximity sensor to know when it is at the ear:
    // what "Play recordings" offers.
    read({ EarWatch.hasEarpiece(it) to EarWatch.canDarkenScreen(it) }) { (earpiece, darkens) ->
        copy(earpieceAvailable = earpiece, raiseAvailable = earpiece && darkens)
    },
    // Android's pairing timeout, for Keep JemRec paired: a settings query.
    read(KeepPaired::timeoutMs) { copy(pairingKept = it == 0L, pairingDays = KeepPaired.days(it)) },
    // Android's own answer to whether Joseph's keep-alive accessibility
    // service is on: never a preference of Joseph's, so the switch cannot say
    // on while Android says off (AccessibilityKeepAlive).
    read({ com.khaledhassan.joseph.capture.AccessibilityKeepAlive.isOn(it) }) { copy(accessibilityOn = it) },
    // The other half of the same row: the service's own answer that the system
    // has it bound here, not Android's list. Read with everything else, so the
    // row shows it when the screen is drawn and again on every return.
    read({ com.khaledhassan.joseph.capture.AccessibilityKeepAlive.connected }) { copy(accessibilityConnected = it) },
    read(StartWithoutWifi::readyForUser) { copy(portSet = it) },
    read({ StartWithoutWifi.isOurs(it) }) { copy(portOurs = it) },
    read(StartWithoutWifi::portNumber) { copy(portNumber = it) },
    read(StartWithoutWifi::ownPort) { copy(ownPort = it) },
    read(StartWithoutWifi::failedThisBoot) { copy(portFailed = it) },
    read(StartWithoutWifi::closeFailedThisBoot) { copy(portCloseFailed = it) },
    read({ CallLogLookup.anythingLeftToOffer(it) && !CallLogLookup.bannerDismissed(it) }) { copy(offerCallLog = it) },
    // Whose calls: the choice, the contacts chosen - a contacts query or two
    // each, so only for the choices that list them - and whether contacts
    // may be read at all, which telling who is who needs. Each read once.
    read({ app ->
        val contacts = CallRules.contacts(app)
        val canReadContacts = CallLogLookup.photosGranted(app)
        val listed = canReadContacts && (contacts == CallRules.Contacts.ALL_BUT || contacts == CallRules.Contacts.ONLY)
        Triple(contacts, canReadContacts, if (listed) CallRules.chosen(app) else emptyList())
    }) { (_, _, chosen) ->
        // The choice and the permission are read as the reading lands
        // (asSaved); the contacts chosen, a query, here.
        copy(ruleChosen = chosen)
    },
    read(VoipApps::installed) { copy(voipInstalled = it) },
    read(VoipApps::supported) { copy(voipSupported = it) },
    read(FileNames::honorDialer) { copy(honorDialer = it) },
    read(FileNames::inHonorFolder) { copy(inHonorFolder = it) },
    read(::appVersion) { copy(appVersion = it) },
    // Check Updates' row: the version running, the switch, and the release
    // last found - preferences and one package query, on IO with the rest.
    // Only those parts: a sheet that is up, or a download on its way, is the
    // controller's, and a reading must not put it away.
    read(::savedUpdate) { saved ->
        copy(
            update = update.copy(
                installedVersion = saved.installedVersion,
                installedCode = saved.installedCode,
                automatic = saved.automatic,
                release = saved.release,
                skipped = saved.skipped,
                recent = saved.recent,
            ),
        )
    },
)

/**
 * The screen's reading of everything it shows from outside itself, off the
 * main thread, in two halves read side by side and each put into the state
 * at once:
 *
 * - what the phone holds: the recordings and the trash, the call log while
 *   its tab is up, Multitrack's caller colours and every setting (SETTINGS),
 *   with the switches the screen watches as they are saved then ([asSaved]);
 * - what the recorder says (RECORDER).
 *
 * Until 1.19.2 they were one, and the lists waited for the recorder: 2.4 s at
 * every start and every return to the app while it was down or switched off
 * - the five pings that tell a dead recorder from a slow one
 * (DaemonLauncher.isRunningConfirmed) - with the list itself read in 15 to
 * 20 ms (the OnePlus 13, 2026-12-18; issue #211). Android's guide to the UI
 * layer says it of any state: where its parts are unrelated, or one changes
 * more often than another, the cost of bundling them may outweigh the good of
 * it (developer.android.com, UI layer, read 2026-12-18). Only the header needs
 * both, and it says Checking until both are in (recorderStatus).
 *
 * After the first half is put in, in this order: the selection keeps only the
 * rows still shown, the answering machine reads its own settings again,
 * playback hears of the list (Playback.listRead), and the waveforms of what
 * is no longer kept go (WaveformFill.prune).
 */
/** How often the recorder is asked whether a call is being recorded, while
 *  the screen is up: often enough that the mark beats within a few seconds of
 *  a call connecting, rarely enough that it is not a connection per second. */
private const val WATCH_EVERY_MS = 3_000L

internal class Reading(
    private val app: Application,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<UiState>,
    private val answer: AnswerController,
    private val playback: Playback,
    private val fill: WaveformFill,
) {
    /** Readings begun, and the latest whose lists, and whose word from the
     *  recorder, are on screen. Main thread. */
    private var started = 0L
    private var listsApplied = 0L
    private var recorderApplied = 0L

    /** The watch on the recorder, while the screen is up (watchRecording). */
    private var watchJob: Job? = null

    /**
     * The recorder's own word on whether a call is being recorded, read while
     * the screen is up: the header's record mark beats with it.
     *
     * A round trip to the recorder that it answers from its own memory, every
     * few seconds. A pulse that starts within one of a call connecting is
     * what the mark is for, and asking more often than that buys nothing but
     * a connection each time. Stopped when the screen goes, so a phone in a
     * pocket is not asked anything.
     */
    fun watchRecording(on: Boolean) {
        if (!on) {
            watchJob?.cancel()
            watchJob = null
            if (state.value.recordingNow) state.update { it.copy(recordingNow = false) }
            return
        }
        if (watchJob?.isActive == true) return
        watchJob = scope.launch {
            while (isActive) {
                val watch = runCatching { CaptureDaemon.watch(app) }.getOrNull()
                val now = watch != null && watch.recordingSince > 0
                if (state.value.recordingNow != now) state.update { it.copy(recordingNow = now) }
                delay(WATCH_EVERY_MS)
            }
        }
    }

    /**
     * Fire and forget, for callers that only want the screen to catch up.
     *
     * Anything that needs the READING before it carries on must await [now]
     * instead. This one returns the instant it is called, which is how a
     * caller could finish, drop its busy flag and let the screen render a
     * verdict from before the work it had just done.
     */
    fun refresh(): Job = scope.launch { now() }

    /** A reading, both halves put into the state before it returns - each as
     *  soon as it is in. [onRecorder] runs as the recorder's word is in, on
     *  the main thread, before anything is drawn of it: what is to be done
     *  about a recorder that is down does not wait for the lists. */
    suspend fun now(onRecorder: () -> Unit = {}) = coroutineScope {
        // Readings overlap - a resume, a save announced, a keep toggled. One
        // started earlier and finishing later must not put back a list from
        // before the other: a recording just saved vanished until the next
        // resume. Nor what the recorder said before.
        val generation = ++started
        val recorder = launch {
            recorder(generation)
            onRecorder()
        }
        try {
            phone(generation)
        } finally {
            // The recorder's word is put in whatever became of the lists:
            // lost with them, the header stayed at Checking and nothing
            // brought a lost recorder back.
            recorder.join()
        }
    }

    /** A reading, returned from once its lists are in: for what needs only
     *  them - a notification's Play is not to come 2.4 s after the list,
     *  over whatever the user has begun in it since. */
    suspend fun lists() {
        val generation = ++started
        scope.launch { recorder(generation) }
        phone(generation)
    }

    /** The recorder's word, and why it gives none. */
    private suspend fun recorder(generation: Long) {
        val said = withContext(Dispatchers.IO) { RECORDER.map { it(app) } }
        if (generation < recorderApplied) return
        recorderApplied = generation
        state.update { now ->
            said.fold(now) { s, put -> put(s) }.copy(connected = AdbTransport.lastKnownConnected, recorderUnread = false)
                .withUsbNotice(app)
        }
    }

    /** The lists and the settings. */
    private suspend fun phone(generation: Long) {
        // ALL of this is file I/O and it must not run on the main thread.
        // The screen's scope dispatches on Main, and listing recordings
        // queries MediaStore, asks a chosen folder's provider for its files
        // and opens each whose length is not known yet (RecordingLengths). On
        // the UI thread that freezes the app - and
        // because the activity had been brought to the front over the dialer,
        // it froze the dialer's touches with it. An unresponsive phone right
        // after a call is about the worst thing this app could do.
        val reading = withContext(Dispatchers.IO) {
            val callsTab = state.value.homeTab == HomeTab.CALLS
            // The recorder's list and the ledger before the recordings: a
            // save inside this reading then reads as not saved yet or saved,
            // never as deleted (CallHistory.Before).
            val before = if (callsTab) CallHistory.before(app) else null
            val library = RecordingLibrary.read(app)
            val (recordings, trashed) = library
            // Only while the tab is up: it is the call log and a contacts
            // lookup per number, and nobody is looking at it otherwise. Null
            // when not read, so this reading leaves alone a list a later one
            // has read already.
            // Whether this is the call log itself: without the permission the
            // list is an empty one, which says nothing of the calls - and a
            // reading that began before a grant and lands after it took the
            // tab out of unread with it (review, 2026-11-18). Asked once, by
            // before(), for the whole reading: a grant since is read as no
            // grant, and the next reading reads the log (review round 2).
            // The star on a call: Joseph's own answer where the user gave one,
            // else the address book's - the same rule a recording's row draws
            // by, so the Favourites chip on both tabs narrows to the same
            // calls.
            val calls = before?.let { b -> Favourites.onto(app, CallHistory.load(app, b, recordings, trashed, library.answered)) }
            val callsRead = calls != null && before?.withLog == true
            // Before the lists reach the screen, so no row shows a colour and
            // then changes it; and given only in Multitrack, the one look that
            // has them - a look never chosen keeps nothing. Once given, they
            // stay through a change of look, so a caller's colour is theirs.
            val colours = if (Looks.choice(app).look == Look.MULTITRACK) {
                CallerColours.update(
                    app,
                    recordings.map { it.caller to (it.startedAtMillis ?: 0L) } + (calls ?: state.value.calls).map { it.label to it.at },
                )
            } else {
                emptyMap()
            }
            val settings = SETTINGS.map { it(app) }
            // What Auto Merge would join, worked out here with the list and
            // not where it lands: it reads every recording against the others
            // (by parts, then by caller and time), and it was worked out
            // inside the state's own update - on the main thread, on the way
            // to the frame that shows the list (Khaled's performance pass,
            // 2026-12-07). Pure, so nothing of it changes.
            val mergeGroups = MergeCandidates.groups(recordings)
            Lists(recordings, trashed, library.answered, calls, colours, callsRead, mergeGroups) to settings
        }
        val (lists, settings) = reading

        if (generation < listsApplied) return
        listsApplied = generation
        // The row playing, as the list before this one had it: where it was
        // saved, should this list not have it (Playback.listRead).
        val wasPlaying = state.value.let { now -> now.recordings.firstOrNull { it.name == now.playingName } }
        state.update { now ->
            asSaved(app, settings.fold(now) { s, put -> put(s) }).copy(
                recordings = lists.recordings,
                // Read with the list, off the main thread: the toolbar's Auto
                // Merge icon and the sheet it opens both ask this, once per
                // reading, instead of each recomposition working out again
                // what is one call.
                mergeGroups = lists.mergeGroups,
                trashed = lists.trashed,
                placesAnswered = lists.answered,
                calls = lists.calls ?: now.calls,
                callerColours = lists.colours,
                listUnread = false,
                callsUnread = now.callsUnread && !lists.callsRead,
            ).let { next ->
                // A name that is no longer shown cannot stay selected. It would
                // still be counted by the toolbar - the count the user reads
                // before confirming a deletion - and deleted with the rest.
                next.copy(selected = stillShown(next))
            }
        }
        answer.reload()
        playback.listRead(lists.recordings, lists.answered, wasPlaying)
        fill.prune()
    }

    /** The lists a reading takes in, and what is worked out from them
     *  before they reach the screen. */
    private class Lists(
        val recordings: List<Recording>,
        val trashed: List<Recording>,
        /** Which places answered. */
        val answered: PlacesAnswered,
        val calls: List<CallHistory.Call>?,
        val colours: Map<String, Int>,
        /** [calls] read from the call log, the permission held. */
        val callsRead: Boolean,
        /** The groups Auto Merge would join, from [recordings]. */
        val mergeGroups: List<MergeCandidates.Group>,
    )
}
