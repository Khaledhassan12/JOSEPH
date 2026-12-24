package com.khaledhassan.joseph.ui

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.applock.AppLockSheet
import com.khaledhassan.joseph.applock.LocalAppLocked
import com.khaledhassan.joseph.calls.CallRules
import com.khaledhassan.joseph.calls.VoipApps
import com.khaledhassan.joseph.capture.AccessibilityKeepAlive
import com.khaledhassan.joseph.capture.PermissionGuide
import com.khaledhassan.joseph.language.Language
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.playback.PlayThrough
import com.khaledhassan.joseph.recordings.FileNames
import com.khaledhassan.joseph.recordings.RecordingQuality
import com.khaledhassan.joseph.recordings.Retention
import com.khaledhassan.joseph.recordings.Trash
import com.khaledhassan.joseph.setup.Setup
import com.khaledhassan.joseph.system.AutoStart
import com.khaledhassan.joseph.ui.theme.JemRecColors
import com.khaledhassan.joseph.ui.theme.LocalLookChoice
import com.khaledhassan.joseph.ui.theme.lookMono

/** Which of Settings' dialogs is open. Saved by name, so a rotation keeps it. */
private enum class SettingsDialog { FOLDER, FILE_NAMES, QUALITY, OLD, SHORT, TRACKING_OFF, PLAY_THROUGH, LANGUAGE }

/**
 * The things that are not the answer to "would a call be recorded right now".
 *
 * ONE SCREEN THAT CAN BE READ AT A GLANCE. It was fourteen cards, each a
 * paragraph with its control somewhere inside, about eight screens of
 * scrolling with the current values buried in the prose. Now it is Android's
 * settings list (source.android.com/docs/core/settings/settings-guidelines):
 * four groups, every row its name and what it is set to, a switch where on and
 * off is the whole question, and anything longer one tap away - a dialog for a
 * choice, a screen of its own (Whose calls to keep, Messenger calls,
 * Diagnostics) where the explanation is worth keeping, in a footer there.
 *
 * Configuration only. Deleting recordings briefly lived here and should not
 * have: settings are where you change how the app behaves, not where you act
 * on its contents. Recently deleted is reached from here, beside the
 * auto-delete rules that fill it, because it is somewhere you go now and then
 * to take something back - not part of the list you use every day.
 */
@Composable
fun SettingsScreen(
    state: UiState,
    vm: MainViewModel,
    askForCallLog: () -> Unit,
    pickFolder: (android.net.Uri?) -> Unit,
    modifier: Modifier = Modifier,
) {

    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    // The app lock's sheet: opened by its switch, and the switch stays off
    // until the sheet comes back having seen a real check (AppLockSheet).
    var lockSheet by rememberSaveable { mutableStateOf(false) }
    // Read with the rest of the state, on IO (Reading): both mean resolving
    // a dozen activities through the package manager.
    val autoStart = state.autoStartLabel
    // The row a tap elsewhere sends the user to brought into view: at its
    // top Settings showed nothing of it (review round 9).
    val spots = remember { SettingsSpot.entries.associateWith { BringIntoViewRequester() } }
    // Once the row is drawn - the background's only on a phone with such a
    // screen, its name read on IO, which may land after the tap - and laid
    // out: asked before the first layout, the request does nothing (review
    // round 10; the narrowing row waits a frame the same way).
    androidx.compose.runtime.LaunchedEffect(state.settingsSpot, autoStart) {
        val spot = state.settingsSpot
        if (spot != null && (spot != SettingsSpot.BACKGROUND || autoStart != null)) {
            androidx.compose.runtime.withFrameNanos { }
            runCatching { spots.getValue(spot).bringIntoView() }
            vm.spotShown()
        }
    }
    // Left before then - no such screen on this phone: not revealed the
    // next time Settings opens.
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { vm.spotShown() } }


    // A sheet is a window of its own, above the app's: one opened while the
    // lock is up would paint over the lock instead of under it
    // (LocalAppLocked). The dialogs below it are only ever opened by a tap on
    // this screen, and the lock takes the taps, so they need no gate of their
    // own.
    val locked = LocalAppLocked.current

    // Check Updates' sheet, over Settings: the row opens it, and so does a
    // new version's notification (DeepLink.Kind.UPDATE).
    if (state.update.sheet && !locked) UpdateSheet(state, vm)

    if (lockSheet && !locked) {
        AppLockSheet(
            onLocked = { method ->
                lockSheet = false
                vm.lockJoseph(method)
            },
            onDismiss = { lockSheet = false },
        )
    }

    if (state.confirmingReset) {
        AlertDialog(
            onDismissRequest = vm::cancelReset,
            title = { Text(stringResource(R.string.settings_start_fresh)) },
            text = {
                Text(startFreshWords(handsBack = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU))
            },
            confirmButton = {
                TextButton(onClick = { haptics.confirm(); vm.confirmReset() }) { Text(stringResource(R.string.settings_start_fresh_2)) }
            },
            dismissButton = { TextButton(onClick = vm::cancelReset) { Text(stringResource(R.string.settings_cancel)) } },
        )
    }

    when (dialog) {
        SettingsDialog.FOLDER -> FolderDialog(
            state,
            change = { dialog = null; pickFolder(vm.folderPickerStart()) },
            useDefault = { dialog = null; vm.useDefaultFolder() },
            dismiss = { dialog = null },
        )
        SettingsDialog.FILE_NAMES -> FileNamesDialog(
            state, vm,
            allow = askForCallLog,
            chooseHonorFolder = { pickFolder(FileNames.honorFolderUri) },
            dismiss = { dialog = null },
        )
        SettingsDialog.LANGUAGE -> LanguageSheet(onDismiss = { dialog = null })
        SettingsDialog.QUALITY -> ChoiceDialog(
            title = stringResource(R.string.settings_quality),
            intro = stringResource(R.string.settings_for_calls_recorded_from_now_on),
            choices = RecordingQuality.entries,
            selected = state.quality,
            label = ::qualityLabel,
            detail = ::qualityDetail,
            detailIsExample = false,
            onChoose = vm::setQuality,
            onDismiss = { dialog = null },
        )
        SettingsDialog.OLD -> ChoiceDialog(
            title = stringResource(R.string.settings_auto_delete_old_recordings),
            intro = KEPT_AND_TRASH,
            choices = Retention.AGE_CHOICES,
            selected = state.autoDeleteAfterDays,
            label = ::ageChoice,
            onChoose = { vm.setAutoDelete(afterDays = it) },
            onDismiss = { dialog = null },
            enabled = !state.busy,
        )
        SettingsDialog.SHORT -> ChoiceDialog(
            title = stringResource(R.string.settings_auto_delete_short_calls),
            intro = KEPT_AND_TRASH,
            choices = Retention.SHORT_CHOICES,
            selected = state.autoDeleteShorterThan,
            label = ::shortSummary,
            onChoose = { vm.setAutoDelete(shorterThan = it) },
            onDismiss = { dialog = null },
            enabled = !state.busy,
        )
        SettingsDialog.PLAY_THROUGH -> ChoiceDialog(
            title = stringResource(R.string.settings_play_recordings),
            intro = stringResource(R.string.settings_headphones_or_bluetooth_when_they_are),
            choices = PlayThrough.entries.filter { it != PlayThrough.LOUDSPEAKER_AND_EAR || state.raiseAvailable },
            selected = state.playThrough.takeIf { it != PlayThrough.LOUDSPEAKER_AND_EAR || state.raiseAvailable }
                ?: PlayThrough.LOUDSPEAKER,
            label = { playThroughLabel(it, state.raiseAvailable) },
            detail = ::playThroughDetail,
            detailIsExample = false,
            onChoose = vm::setPlayThrough,
            onDismiss = { dialog = null },
        )
        // Exact call tracking switched off with the answering machine on: the
        // machine goes off with it, and did without a word (the user found it,
        // 2026-10-24). Asked first - Material's dialog "to provide
        // confirmation of a choice before committing to it" - with the
        // question itself as the headline and a confirm named for what it
        // does. Cancel leaves both on.
        SettingsDialog.TRACKING_OFF -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.settings_turn_off_the_answering_machine_too)) },
            text = {
                Text(
                    stringResource(R.string.settings_the_answering_machine_needs_exact_call)
                )
            },
            confirmButton = {
                TextButton(onClick = { haptics.confirm(); dialog = null; vm.setCallTracking(false) }) { Text(stringResource(R.string.settings_turn_both_off)) }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.settings_cancel)) } },
        )
        null -> Unit
    }

    Column(modifier) {

        // Only while it is worth offering. Once granted there is nothing to
        // do here, and the recordings list shows the result better than a
        // settings row saying "on" ever could.
        if (!state.canReadCallLog) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(R.string.settings_show_who_called), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.settings_each_recording_labelled_with_the_contact),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    FilledTonalButton(
                        onClick = { haptics.tap(); askForCallLog() },
                        modifier = Modifier.align(Alignment.End),
                    ) { Text(stringResource(R.string.settings_allow)) }
                }
            }
        }

        // The four settings the header marks carry its mark here, where their
        // icon would be: one function decides both (headerMark).
        val answer by vm.answer.state.collectAsState()
        // Phone calls off is said by its own row, not in the messengers' mark
        // ("MSG ONLY", too wide for it) nor by the mode's, set all the same.
        val headerFacts = rowMarks(state, answer.enabled)
        val status = rowStatus(state)
        SettingsGroup(stringResource(R.string.settings_recording)) {
            row {
                SwitchRow(
                    title = stringResource(R.string.settings_record_every_call),
                    summary = if (state.automatic) {
                        stringResource(R.string.settings_every_call_without_asking)
                    } else {
                        stringResource(R.string.settings_asks_with_a_notification_when_a)
                    },
                    mark = headerMark(Marked.MODE, headerFacts, status),
                    checked = state.automatic,
                    onCheckedChange = vm::setAutomatic,
                )
            }
            // Ask first's, under what turns it on (CallButton). With Android's
            // permission gone it reads on, and says it is not shown: off puts
            // the words away, and on again asks for it. On, it is here in
            // Record every call too: its permission is, until it is off.
            if (!state.automatic || state.callButton) {
                val refused = state.callButton && !state.automatic && state.overlayAllowed == false
                row {
                    Box(Modifier.bringIntoViewRequester(spots.getValue(SettingsSpot.RECORD_BUTTON))) {
                        SwitchRow(
                            title = stringResource(R.string.settings_record_button_over_calls),
                            summary = when {
                                !state.callButton -> stringResource(R.string.settings_asks_with_a_button_on_the)
                                state.automatic -> stringResource(R.string.settings_only_while_record_every_call_is)
                                refused ->
                                    stringResource(R.string.settings_not_shown_display_over_other_apps)
                                else -> stringResource(R.string.settings_stays_on_the_call_screen_until)
                            },
                            summaryColor = if (refused) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            icon = SettingsIcons.RecordButton,
                            checked = state.callButton,
                            onCheckedChange = vm::setCallButton,
                        )
                    }
                }
            }
            row {
                val phone = phoneCallsSummary(state, answer.enabled)
                Box(Modifier.bringIntoViewRequester(spots.getValue(SettingsSpot.PHONE_CALLS))) {
                    SwitchRow(
                        title = "Phone calls",
                        summary = phone.text,
                        summaryColor = if (phone.nothing) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        icon = SettingsIcons.Dialpad,
                        checked = state.phoneCalls,
                        onCheckedChange = vm::setPhoneCalls,
                    )
                }
            }
            row {
                val rules = rulesSummary(state)
                SettingsRow(
                    title = stringResource(R.string.settings_whose_calls_to_keep),
                    summary = rules.text,
                    summaryColor = if (rules.nothing) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    icon = Icons.Filled.Person,
                    onClick = { vm.showScreen(Screen.WHOSE_CALLS) },
                )
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_answering_machine),
                    summary = answerSummary(answer, strangersAtOnce(answer, state)),
                    mark = headerMark(Marked.ANSWERING, headerFacts, status),
                    onClick = { vm.showScreen(Screen.ANSWERING_MACHINE) },
                )
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_messenger_calls),
                    summary = messengerSummary(state),
                    mark = headerMark(Marked.MESSENGERS, headerFacts, status),
                    onClick = { vm.showScreen(Screen.MESSENGER_CALLS) },
                )
            }
            // Telecom's own account of each call. Its switch is on unless turned
            // off, and off is exactly how JemRec worked before it. See CallTracking.
            row {
                SwitchRow(
                    title = stringResource(R.string.settings_exact_call_tracking),
                    summary = if (state.callTracking) {
                        stringResource(R.string.settings_starts_each_recording_at_the_answer)
                    } else {
                        stringResource(R.string.settings_recordings_start_when_a_call_does)
                    },
                    icon = Icons.Filled.Phone,
                    checked = state.callTracking,
                    // Off with the answering machine on turns that off too:
                    // asked first (SettingsDialog.TRACKING_OFF).
                    onCheckedChange = { on ->
                        if (!on && vm.trackingOffTakesTheMachine()) dialog = SettingsDialog.TRACKING_OFF else vm.setCallTracking(on)
                    },
                )
            }
            // Off until it is wanted: most people never have a call in parts,
            // and the merge lives in the selection toolbar, where deletes are.
            // Under the recording switches because that is what it is about -
            // what happens to a recording once it is on the list. See
            // MergeCallsSetting.
            row {
                SwitchRow(
                    title = Strings.get(R.string.settings_merge_split_calls),
                    summary = Strings.get(R.string.settings_merge_split_calls_what),
                    icon = SettingsIcons.Join,
                    checked = state.mergeCalls,
                    onCheckedChange = vm::setMergeCalls,
                )
            }
        }

        SettingsGroup(stringResource(R.string.settings_look)) {
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_theme),
                    summary = LocalLookChoice.current.let { "${lookName(it.look)} · ${lightDarkSummary(it.lightDark)}" },
                    icon = SettingsIcons.Palette,
                    onClick = { vm.showScreen(Screen.THEME) },
                )
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_language),
                    summary = languageName(Language.choice(context)),
                    icon = SettingsIcons.Language,
                    onClick = { dialog = SettingsDialog.LANGUAGE },
                )
            }
        }

        // Where recordings play (AtTheEar): only on a phone with an earpiece -
        // a tablet has none - and the earpiece at the ear only with a
        // proximity sensor to know when it is there. Both sides in both ears
        // everywhere: headphones are everywhere.
        SettingsGroup(stringResource(R.string.settings_playing)) {
            if (state.earpieceAvailable) {
                row {
                    SettingsRow(
                        title = stringResource(R.string.settings_play_recordings),
                        summary = playThroughLabel(state.playThrough, state.raiseAvailable),
                        icon = EarpieceIcons.Ear,
                        onClick = { dialog = SettingsDialog.PLAY_THROUGH },
                    )
                }
            }
            row {
                SwitchRow(
                    title = stringResource(R.string.settings_both_sides_in_both_ears),
                    summary = if (state.bothEars) {
                        stringResource(R.string.settings_each_ear_hears_the_whole_call)
                    } else {
                        stringResource(R.string.settings_each_side_of_the_call_in)
                    },
                    icon = SettingsIcons.Headset,
                    checked = state.bothEars,
                    onCheckedChange = vm::setBothEars,
                )
            }
        }

        SettingsGroup(stringResource(R.string.settings_saving)) {
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_saving_to),
                    summary = state.folder,
                    icon = SettingsIcons.Folder,
                    onClick = { dialog = SettingsDialog.FOLDER },
                )
            }
            row {
                val problem = fileNamesProblem(state)
                SettingsRow(
                    title = stringResource(R.string.settings_file_names),
                    summary = problem ?: fileNamesLabel(state.fileNames),
                    summaryColor = if (problem != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    icon = Icons.Filled.Edit,
                    onClick = { dialog = SettingsDialog.FILE_NAMES },
                )
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_quality),
                    summary = Strings.get(R.string.settings_about_mb_an_hour, qualityLabel(state.quality), state.quality.mbPerHour),
                    icon = SettingsIcons.GraphicEq,
                    onClick = { dialog = SettingsDialog.QUALITY },
                )
            }
            // Both rules off until chosen. Nothing they remove is gone: it waits
            // in Recently deleted, said in their dialogs so nobody picks a rule
            // fearing it.
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_auto_delete_old_recordings),
                    summary = oldSummary(state.autoDeleteAfterDays),
                    mark = headerMark(Marked.AUTO_DELETE, headerFacts, status),
                    onClick = { dialog = SettingsDialog.OLD },
                )
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_auto_delete_short_calls),
                    summary = shortSummary(state.autoDeleteShorterThan),
                    icon = SettingsIcons.Timer,
                    onClick = { dialog = SettingsDialog.SHORT },
                )
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_recently_deleted),
                    summary = when (val count = state.trashed.size) {
                        0 -> stringResource(R.string.settings_empty)
                        1 -> Strings.get(R.string.settings_1_recording_restorable_for_days, Trash.DAYS)
                        else -> Strings.get(R.string.settings_recordings_restorable_for_days, count, Trash.DAYS)
                    },
                    icon = Icons.Filled.Delete,
                    onClick = vm::showTrash,
                )
            }
        }

        // The lock is privacy, not playback or saving: it is about who may
        // open Joseph at all. Off until a method is set, and the switch turns
        // on only when the sheet has seen the phone check the user - the
        // switch is the state, so a setup left half-way leaves it off
        // (AppLock, AppLockSheet).
        SettingsGroup(stringResource(R.string.settings_privacy)) {
            row {
                SwitchRow(
                    title = stringResource(R.string.settings_lock_joseph),
                    summary = state.appLock?.let { stringResource(it.label) }
                        ?: stringResource(R.string.settings_lock_off),
                    icon = SettingsIcons.Lock,
                    checked = state.appLock != null,
                    onCheckedChange = { on ->
                        if (on) lockSheet = true else vm.unlockJoseph()
                    },
                )
            }
        }

        SettingsGroup(stringResource(R.string.settings_notifications_and_shortcuts)) {
            // The notification that follows each call. Its switch is only about
            // the everyday one: a recording that came out silent is reported
            // either way, because that is the news nobody should miss.
            row {
                SwitchRow(
                    title = stringResource(R.string.settings_show_each_call_when_it_ends),
                    summary = if (state.afterCallNotice) {
                        stringResource(R.string.settings_a_notification_with_play_share_and)
                    } else {
                        stringResource(R.string.settings_only_when_a_recording_comes_out)
                    },
                    icon = Icons.Filled.Notifications,
                    checked = state.afterCallNotice,
                    onCheckedChange = vm::setAfterCallNotice,
                )
            }
            // The tile is the same switch as the one in the header. Android 13
            // and later can add it for the user; before that, all this row can
            // do is say where it is. Once it is in the panel the row says so -
            // it used to go on offering to add it, and a tap then met nothing,
            // because Android answers a tile already added without a word. The
            // row stays tappable: if the tile was taken out since, Android asks
            // again; if not, its answer is said back.
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_quick_settings_tile),
                    summary = when {
                        state.tileAdded -> stringResource(R.string.settings_in_your_quick_settings_panel)
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                            stringResource(R.string.settings_turn_recording_on_and_off_from)
                        else -> stringResource(R.string.settings_edit_the_quick_settings_panel_and)
                    },
                    icon = SettingsIcons.Tile,
                    onClick = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        { addTile(context, vm::onTileAddAnswer) }
                    } else {
                        null
                    },
                )
            }
        }

        // Debugging, and what JemRec does with it: Android's reminder that it is
        // on, and what else goes off when JemRec does (issue #37).
        SettingsGroup(stringResource(R.string.settings_debugging)) {
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_when_joseph_is_off),
                    summary = offModeTitle(state.offMode),
                    icon = SettingsIcons.Power,
                    onClick = { vm.showScreen(Screen.WHEN_OFF) },
                )
            }
            // StartWithoutWifi. What it costs is in the summary whichever way
            // it is set: an open port is not a detail to find out later.
            row {
                Box(Modifier.bringIntoViewRequester(spots.getValue(SettingsSpot.START_WITHOUT_WIFI))) {
                    SwitchRow(
                        title = stringResource(R.string.settings_start_without_wi_fi),
                        summary = startWithoutWifiSummary(state),
                        summaryColor = if (startWithoutWifiFailed(state)) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        icon = SettingsIcons.WifiOff,
                        checked = state.startWithoutWifi,
                        onCheckedChange = vm::setStartWithoutWifi,
                    )
                }
            }
            // Setup's debugging question, answerable again. USB debugging is
            // not a choice while JemRec is on - the recorder needs it - so the
            // summary says what stays on whichever way the switch is set, and
            // the switch is only about Android's reminder of it. Wireless
            // debugging is on only while a start needs it (Revive.askWirelessOff).
            // See DebugNotificationCleaner.
            row {
                SwitchRow(
                    title = stringResource(R.string.settings_hide_the_debugging_notification),
                    summary = state.debugNotificationProblem?.let(::grantProblem)
                        ?: (stringResource(R.string.settings_usb_debugging_stays_on_for_recording)),
                    summaryColor = if (state.debugNotificationProblem != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    icon = SettingsIcons.Hidden,
                    checked = state.debugNotificationHidden,
                    onCheckedChange = vm::setHideDebugNotification,
                )
            }
            // Setup's pairing question, answerable again (KeepPaired). The
            // switch shows Android's setting as read, whoever set it.
            row {
                SwitchRow(
                    title = stringResource(R.string.settings_keep_joseph_paired),
                    summary = keepPairedSummary(state),
                    summaryColor = if (state.keepPairedRefused) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    icon = SettingsIcons.Link,
                    checked = state.pairingKept,
                    onCheckedChange = vm::setKeepPaired,
                )
            }
        }

        // The settings themselves, taken to another phone or past a reinstall
        // (SettingsFile). With an import's list not done, how much of it is
        // left: the screen is where the user comes back to it.
        SettingsGroup(stringResource(R.string.settings_your_settings)) {
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_export_or_import_settings),
                    summary = when (val left = if (state.settingsFile.imported != null) leftToDo(state.settingsFile.left, state, answer).size else 0) {
                        0 -> stringResource(R.string.settings_for_a_new_phone_or_after)
                        1 -> stringResource(R.string.settings_one_thing_left_to_do)
                        else -> stringResource(R.string.settings_things_left_to_do, left)
                    },
                    icon = SettingsIcons.Transfer,
                    onClick = { vm.showScreen(Screen.SETTINGS_FILE) },
                )
            }
        }

        SettingsGroup(stringResource(R.string.settings_troubleshooting)) {
            // ONLY WHERE THERE IS SOMETHING TO OPEN. On a phone with no launch
            // manager this row would be an offer to fix something that is not
            // broken, which is worse than saying nothing - so AutoStart answers
            // whether the screen exists before the row is drawn at all.
            if (autoStart != null) {
                row {
                    SettingsRow(
                        title = stringResource(R.string.settings_survive_a_restart),
                        summary = surviveSummary(autoStart),
                        icon = Icons.Filled.Refresh,
                        onClick = { AutoStart.open(context) },
                        modifier = Modifier.bringIntoViewRequester(spots.getValue(SettingsSpot.BACKGROUND)),
                    )
                }
            }
            // For a phone whose calls come out with only its owner's voice
            // (issue #145): off is how every call was recorded before 1.13.
            // And for the answering machine: on a Redmi Note 10T it worked
            // only with this on, while calls answered by hand recorded both
            // voices in stereo (discussion #74, 2026-12-01 to 12-04;
            // ARCHITECTURE) - its test call names this switch since 1.15.
            // See MonoCallsSetting for why it is a choice.
            row {
                Box(Modifier.bringIntoViewRequester(spots.getValue(SettingsSpot.MONO))) {
                    SwitchRow(
                        title = Strings.get(R.string.settings_phone_calls_in_mono),
                        summary = if (state.monoCalls) {
                            Strings.get(R.string.settings_phone_calls_in_mono_on)
                        } else {
                            Strings.get(R.string.settings_phone_calls_in_mono_off)
                        },
                        icon = SettingsIcons.CallMerge,
                        checked = state.monoCalls,
                        onCheckedChange = vm::setMonoCalls,
                    )
                }
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_diagnostics),
                    summary = recorderLine(state),
                    summaryColor = if (state.daemonRunning || state.recorderUnread) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    icon = Icons.Filled.Build,
                    onClick = { vm.showScreen(Screen.DIAGNOSTICS) },
                )
            }
            // In the destructive colour, so a glance tells it apart, and it
            // still asks before doing anything.
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_start_fresh_2),
                    summary = stringResource(R.string.settings_set_joseph_up_again_from_the),
                    titleColor = MaterialTheme.colorScheme.error,
                    iconTint = MaterialTheme.colorScheme.error,
                    icon = SettingsIcons.Restore,
                    // Live while the app checks: it only asks, and the
                    // yes waits its turn (START_FRESH, QUEUED).
                    onClick = vm::askReset,
                )
            }
        }

        // The one thing an ordinary app can ask Android for that keeps its
        // process alive (AccessibilityKeepAlive), off until the user turns it
        // on in Android's own settings. It sits with the other reliability
        // offers and after them, because it is the strongest and the one that
        // asks the user to trust Joseph with an accessibility service - so it
        // is offered last, with what it can see said plainly under it, and
        // nothing here pushes it.
        SettingsGroup(
            title = stringResource(R.string.settings_background_priority),
            note = stringResource(R.string.settings_accessibility_note),
        ) {
            row {
                // The switch is Android's, not Joseph's: it shows what Android
                // says (state.accessibilityOn, read from AccessibilityManager)
                // and a tap opens the screen where only the user can change
                // it. Joseph never writes enabled_accessibility_services,
                // though it holds the permission that would let it.
                SwitchRow(
                    title = stringResource(R.string.settings_stay_running),
                    // Three states, and the difference matters: Off is
                    // Android's list without Joseph (nothing is holding the
                    // process); on but not bound is Android's list WITH Joseph
                    // while the system has not started the service in this
                    // process yet; running is both. The switch is Android's
                    // answer either way - it is the line under it that says
                    // which of the two "on" states this is.
                    summary = when {
                        !state.accessibilityOn -> stringResource(R.string.settings_stay_running_off)
                        state.accessibilityConnected -> stringResource(R.string.settings_stay_running_on)
                        else -> stringResource(R.string.settings_stay_running_waiting)
                    },
                    icon = SettingsIcons.StayOn,
                    checked = state.accessibilityOn,
                    // On: Android's own screen, to turn it off there. Off: the
                    // guide's card, which takes him to that screen and closes
                    // itself when Android lists the service (PermissionGuide).
                    onCheckedChange = {
                        if (state.accessibilityOn) {
                            AccessibilityKeepAlive.open(context)
                        } else {
                            PermissionGuide.start(context)
                        }
                    },
                )
            }
        }

        // What is installed, and the way to the newest: Check Updates asks
        // the project's GitHub for it and installs it here, where the row
        // before 1.9 opened the release page in the browser and left the
        // install to the user.
        SettingsGroup(stringResource(R.string.settings_about)) {
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_check_updates),
                    summary = updateSummary(state),
                    summaryColor = if (state.update.failed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    icon = Icons.Filled.Refresh,
                    onClick = vm::openUpdateSheet,
                )
            }
            // The background look, and what it costs: the one request Joseph
            // makes off the phone, said where it is switched on or off.
            row {
                SwitchRow(
                    title = stringResource(R.string.settings_check_updates_automatically),
                    summary = stringResource(R.string.settings_checks_github_every_few_hours),
                    icon = Icons.Filled.Notifications,
                    checked = state.update.automatic,
                    onCheckedChange = vm::setUpdateChecks,
                )
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_joseph_version),
                    summary = state.appVersion,
                    icon = Icons.Filled.Info,
                )
            }
            // Who makes it, and where to find him: a page of its own, reached
            // from here rather than a row that opens a browser.
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_developer),
                    summary = stringResource(R.string.developer_role),
                    icon = Icons.Filled.Person,
                    onClick = { vm.showScreen(Screen.DEVELOPER) },
                )
            }
        }
    }
}

/**
 * Check Updates' row under its name: what there is, in one line - a look in
 * flight, a version waiting, an answer that did not come, or the newest
 * already here.
 */
internal fun updateSummary(state: UiState): String = when {
    state.update.checking -> Strings.get(R.string.settings_checking_for_updates)
    state.update.release != null -> Strings.get(R.string.settings_update_ready, state.update.release.versionName)
    state.update.failed -> Strings.get(R.string.settings_could_not_check_updates)
    state.update.answered -> Strings.get(R.string.settings_up_to_date)
    else -> Strings.get(R.string.settings_asks_github_for_a_newer_version)
}

/** What auto-delete promises, said wherever one of its rules is chosen. */
private val KEPT_AND_TRASH: String get() = Strings.get(R.string.settings_kept_and_trash, Trash.DAYS)

/** An age to choose, in the header's words for it (ageWords) - or Never. */
private fun ageChoice(days: Int): String = if (days == 0) Strings.get(R.string.settings_never) else ageWords(days)

/** The two auto-delete rows' summaries. */
internal fun oldSummary(days: Int): String =
    if (days == 0) Strings.get(R.string.settings_never) else Strings.get(R.string.settings_older_than, ageChoice(days))

internal fun shortSummary(seconds: Int): String =
    if (seconds == 0) Strings.get(R.string.settings_off) else Strings.get(R.string.settings_shorter_than_seconds, seconds)

/** "Play recordings" in Settings' words. Without a proximity sensor the
 *  earpiece at the ear is not offered, and the default reads as the
 *  loudspeaker it is there (AtTheEar watches no sensor). */
internal fun playThroughLabel(playThrough: PlayThrough, raiseAvailable: Boolean): String = when (playThrough) {
    PlayThrough.LOUDSPEAKER -> Strings.get(R.string.settings_loudspeaker)
    PlayThrough.LOUDSPEAKER_AND_EAR -> if (raiseAvailable) Strings.get(R.string.settings_loudspeaker_earpiece_at_your_ear) else Strings.get(R.string.settings_loudspeaker)
    PlayThrough.EARPIECE -> Strings.get(R.string.settings_earpiece)
}

/** Each choice's line in the dialog: what holding the phone does. */
private fun playThroughDetail(playThrough: PlayThrough): String = when (playThrough) {
    PlayThrough.LOUDSPEAKER -> Strings.get(R.string.settings_holding_the_phone_to_your)
    PlayThrough.LOUDSPEAKER_AND_EAR -> Strings.get(R.string.settings_hold_the_phone_to_your)
    PlayThrough.EARPIECE -> Strings.get(R.string.settings_never_moves_to_the_loudspeaker)
}

/** Survive a restart's line, in the phone's own name for the screen it opens
 *  (AutoStart.label) - the longest, "the app's start-up settings", within
 *  three lines too (SettingsLinesTest). */
internal fun surviveSummary(autoStart: String): String =
    Strings.get(R.string.settings_allow_joseph_in_so_it, autoStart)

/**
 * Why a switch that needs notification access was not turned on
 * (Setup.grantNotificationAccess), in one wording for both. It said "it
 * needs Wi-Fi" for every failure, on Wi-Fi too, where what was missing was
 * Wireless debugging, and the recorder grants it now without either.
 */
internal fun grantProblem(problem: Setup.GrantProblem): String = when (problem) {
    Setup.GrantProblem.NO_ANSWER -> Strings.get(R.string.settings_could_not_turn_this_on)
    Setup.GrantProblem.REFUSED -> Strings.get(R.string.settings_could_not_turn_this_on_2)
}

/**
 * Keep JemRec paired's summary: what Android does with the pairing as the
 * switch stands, and what keeping it costs - a computer's approval is kept
 * too, and turning it off can cost the pairing at once. A choice no recorder
 * has carried out says when it will be; one the recorder could not, says so,
 * in red, until a try works.
 */
internal fun keepPairedSummary(state: UiState): String = when {
    state.keepPairedRefused -> Strings.get(R.string.settings_could_not_change_this_android)
    state.keepPairedWaiting == true && !state.pairingKept ->
        Strings.get(R.string.settings_turns_on_when_the_recorder)
    state.keepPairedWaiting == false && state.pairingKept ->
        Strings.get(R.string.settings_turns_off_when_the_recorder)
    // Turned off, Android deletes a pairing older than its days at once:
    // its own check runs as the setting changes (AdbDebuggingManager).
    state.pairingKept -> Strings.get(R.string.settings_no_pairing_is_forgotten_nor)
    else -> Strings.get(R.string.settings_android_forgets_joseph_s_pairing, pairingDays(state.pairingDays))
}

/** Settings' names for [RecordingQuality]: plain words, the rate in the detail. */
internal fun qualityLabel(quality: RecordingQuality): String = when (quality) {
    RecordingQuality.SMALLEST -> Strings.get(R.string.settings_smallest)
    RecordingQuality.STANDARD -> Strings.get(R.string.settings_standard)
    RecordingQuality.HIGH -> Strings.get(R.string.settings_high)
    RecordingQuality.HIGHEST -> Strings.get(R.string.settings_highest)
}

/** What each choice costs, and the one thing the smallest gives up: in a
 *  blind test its messenger call "sounds in mono" (RecordingQuality). */
private fun qualityDetail(quality: RecordingQuality): String {
    val size = Strings.get(R.string.settings_kbps_about_mb_an_hour, quality.bitRate / 1000, quality.mbPerHour)
    return when (quality) {
        RecordingQuality.SMALLEST -> Strings.get(R.string.settings_the_two_sides_of_a, size)
        RecordingQuality.HIGHEST -> Strings.get(R.string.settings_as_every_recording_was_before, size)
        else -> "$size."
    }
}

/** A format's name - the same words in the dialog and on the row, so the row
 *  shows the option that was picked. */
internal fun fileNamesLabel(format: FileNames.Format): String = when (format) {
    FileNames.Format.DATE -> Strings.get(R.string.settings_date_and_time)
    FileNames.Format.DATE_AND_CALLER -> Strings.get(R.string.settings_with_the_caller)
    FileNames.Format.DATE_AND_NUMBER -> Strings.get(R.string.settings_with_the_phone_number)
    FileNames.Format.HONOR -> Strings.get(R.string.settings_for_honor_s_phone_app)
}

/** What stops the chosen format from working yet, or null. */
internal fun fileNamesProblem(state: UiState): String? = when {
    state.fileNames != FileNames.Format.DATE && !state.canReadCallLog ->
        Strings.get(R.string.settings_needs_your_call_log_named)
    state.fileNames == FileNames.Format.HONOR && !state.inHonorFolder ->
        Strings.get(R.string.settings_not_saving_to_yet, FileNames.HONOR_FOLDER)
    else -> null
}

/** The rules in a few words, for the row, or as a sentence for the top of
 *  their screen; [nothing] when no call would be kept. Tested, with the others
 *  below, in SettingsSummaryTest. */
internal class RulesSummary(val text: String, val nothing: Boolean = false)

/**
 * What the rules come to, decided once for both the row and the sentence, so
 * the two cannot disagree - they were two copies of this, and a fix to one
 * (all but nobody read "except calls with 0 contacts") had to be made twice.
 */
private enum class RulesCase { PHONE_CALLS_OFF, ASKS, EVERY, CONTACTS, ALL_BUT, CONTACTS_BUT, STRANGERS, SOME_AND_STRANGERS, SOME, NOTHING }

/** The rules decide only whom the answering machine answers: phone calls are
 *  not recorded, or JemRec asks about each (CallRules.applies). */
private fun rulesForMachineOnly(state: UiState): Boolean = !state.phoneCalls || !state.automatic

private fun rulesCase(state: UiState): RulesCase {
    if (!state.phoneCalls) return RulesCase.PHONE_CALLS_OFF
    // Ask first asks about every call, whoever it is with (CallRules.applies):
    // none of what follows is true of it, "no call" least of all.
    if (!state.automatic) return RulesCase.ASKS
    // They cannot apply without knowing who called.
    if (!state.canReadCallLog || !state.canReadContacts) return RulesCase.EVERY
    val n = state.ruleChosen.size
    val other = state.ruleOtherNumbers
    return when (state.ruleContacts) {
        // All but nobody - until someone is added - is all, and is said so.
        CallRules.Contacts.ALL -> if (other) RulesCase.EVERY else RulesCase.CONTACTS
        CallRules.Contacts.ALL_BUT -> when {
            n == 0 -> if (other) RulesCase.EVERY else RulesCase.CONTACTS
            other -> RulesCase.ALL_BUT
            else -> RulesCase.CONTACTS_BUT
        }
        CallRules.Contacts.ONLY -> when {
            n == 0 -> if (other) RulesCase.STRANGERS else RulesCase.NOTHING
            other -> RulesCase.SOME_AND_STRANGERS
            else -> RulesCase.SOME
        }
        CallRules.Contacts.NONE -> if (other) RulesCase.STRANGERS else RulesCase.NOTHING
    }
}

private fun people(state: UiState): String =
    Strings.plural(R.plurals.count_contacts, state.ruleChosen.size, state.ruleChosen.size)

/** Phone calls' row: on, what is done with them and what the switch is for,
 *  and off what is still
 *  recorded - in red where nothing is, as the header then says it cannot
 *  record (Marks.nothingOn). */
internal fun phoneCallsSummary(state: UiState, answering: Boolean): RulesSummary = when {
    // On, and unmistakable about it: this is the setting that turns the
    // app's one job off, so it says so in full rather than in a word.
    state.phoneCalls -> RulesSummary(
        Strings.get(
            if (state.automatic) R.string.settings_phone_calls_on_recorded
            else R.string.settings_phone_calls_on_asked,
        ),
    )
    // The messengers installed come with the first reading.
    state.listUnread -> RulesSummary(Strings.get(R.string.settings_phone_calls_off_short))
    marks(state, answering).messengers -> RulesSummary(Strings.get(R.string.settings_phone_calls_off_messengers))
    answering -> RulesSummary(Strings.get(R.string.settings_phone_calls_off_machine))
    else -> RulesSummary(Strings.get(R.string.settings_phone_calls_off_nothing), nothing = true)
}

/**
 * How it is done, at the foot of the rules' screen: not recorded at all with
 * exact call tracking, which names the caller as the phone rings, and deleted
 * at the call's end without it. One footer said the second of both from 0.14,
 * when tracking came, to 1.17.
 */
internal fun rulesFooter(state: UiState): String = when {
    !state.phoneCalls && !state.automatic -> Strings.get(R.string.settings_rules_footer_phone_and_auto)
    !state.phoneCalls -> Strings.get(R.string.settings_rules_footer_phone)
    !state.automatic -> Strings.get(R.string.settings_rules_footer_auto)
    state.callTracking -> Strings.get(R.string.settings_rules_footer_tracking)
    else -> Strings.get(R.string.settings_rules_footer_ends)
}

/** What the rules' screen says without the call log and the contacts, over
 *  the button that asks for them. With a choice made before they were taken
 *  back, the answering machine answers nobody: it cannot tell who is calling
 *  (AnsweringMachine.decide). */
internal fun rulesWithoutPermission(state: UiState): String {
    val needs = if (!rulesForMachineOnly(state)) {
        Strings.get(R.string.settings_rules_without_permission)
    } else {
        Strings.get(R.string.settings_rules_without_permission_machine, rulesSentence(state).text)
    }
    val chosenBefore = state.ruleContacts != CallRules.Contacts.ALL || !state.ruleOtherNumbers
    return if (chosenBefore) needs + Strings.get(R.string.settings_rules_without_permission_nobody) else needs
}

internal fun rulesSummary(state: UiState): RulesSummary {
    if (!state.canReadCallLog || !state.canReadContacts) return RulesSummary(Strings.get(R.string.settings_every_call))
    val people = people(state)
    return when (rulesCase(state)) {
        RulesCase.PHONE_CALLS_OFF -> RulesSummary(Strings.get(R.string.settings_not_used_while_phone_calls))
        RulesCase.ASKS -> RulesSummary(Strings.get(R.string.settings_not_used_while_automatic))
        RulesCase.EVERY -> RulesSummary(Strings.get(R.string.settings_every_call))
        RulesCase.CONTACTS -> RulesSummary(Strings.get(R.string.settings_your_contacts_not_other_numbers))
        RulesCase.ALL_BUT -> RulesSummary(Strings.get(R.string.settings_everyone_but, people))
        RulesCase.CONTACTS_BUT -> RulesSummary(Strings.get(R.string.settings_your_contacts_but_not_other, people))
        RulesCase.STRANGERS -> RulesSummary(Strings.get(R.string.settings_only_numbers_not_in_your))
        RulesCase.SOME_AND_STRANGERS -> RulesSummary(Strings.get(R.string.settings_and_numbers_not_in_your, people))
        RulesCase.SOME -> RulesSummary(Strings.get(R.string.settings_only, people))
        RulesCase.NOTHING -> RulesSummary(Strings.get(R.string.settings_no_call_will_be_kept), nothing = true)
    }
}

/** What is asked for, or said, over the chosen contacts, in Ask first too:
 *  there the list still decides whom the answering machine answers. */
internal fun rulesListLine(state: UiState): String {
    val leaveOut = state.ruleContacts == CallRules.Contacts.ALL_BUT
    return when {
        rulesForMachineOnly(state) -> when {
            state.ruleChosen.isEmpty() && leaveOut -> Strings.get(R.string.settings_add_the_contacts_the_machine_should_not)
            state.ruleChosen.isEmpty() -> Strings.get(R.string.settings_add_the_contacts_the_machine_should)
            leaveOut -> Strings.get(R.string.settings_the_machine_should_not_answer_these)
            else -> Strings.get(R.string.settings_the_machine_should_answer_these)
        }
        state.ruleChosen.isEmpty() && leaveOut -> Strings.get(R.string.settings_add_the_contacts_whose_calls)
        state.ruleChosen.isEmpty() -> Strings.get(R.string.settings_add_the_contacts_whose_calls_2)
        leaveOut -> Strings.get(R.string.settings_calls_with_these_contacts_are)
        else -> Strings.get(R.string.settings_calls_with_these_contacts_are_2)
    }
}

/** The rules as a sentence, at the top of their screen. */
internal fun rulesSentence(state: UiState): RulesSummary {
    val people = people(state)
    return when (rulesCase(state)) {
        RulesCase.PHONE_CALLS_OFF -> RulesSummary(Strings.get(R.string.settings_phone_calls_off_machine_only))
        RulesCase.ASKS -> RulesSummary(Strings.get(R.string.settings_asks_each_call_machine_only))
        RulesCase.EVERY -> RulesSummary(Strings.get(R.string.settings_every_call_is_kept))
        RulesCase.CONTACTS -> RulesSummary(Strings.get(R.string.settings_calls_with_your_contacts_are))
        RulesCase.ALL_BUT -> RulesSummary(Strings.get(R.string.settings_every_call_is_kept_except, people))
        RulesCase.CONTACTS_BUT ->
            RulesSummary(Strings.get(R.string.settings_calls_with_your_contacts_are_2, people))
        RulesCase.STRANGERS -> RulesSummary(Strings.get(R.string.settings_only_calls_with_numbers_not))
        RulesCase.SOME_AND_STRANGERS ->
            RulesSummary(Strings.get(R.string.settings_calls_with_and_with_numbers, people))
        RulesCase.SOME -> RulesSummary(Strings.get(R.string.settings_only_calls_with_are_kept, people))
        RulesCase.NOTHING -> RulesSummary(Strings.get(R.string.settings_as_set_no_call_will), nothing = true)
    }
}

/**
 * Start without Wi-Fi, as Settings says it: what it does while off, where it
 * stands while on - the port open, or waiting for the Wi-Fi it is opened over
 * - and, open or waiting, that the port is open to every network the phone
 * joins (StartWithoutWifi). Switched off with the port it opened still open
 * - the close waits for a Wi-Fi that allows Wireless debugging, a call's end, and
 * JemRec back on if its off switched debugging off (CaptureDaemon
 * .portChangeDue, portChangeOver) - it says that, not
 * the off text. An ask that left the port unopened is said too, unless the port is
 * open after all: the switch would otherwise claim a door that is not there,
 * or deny one that is. And while JemRec is off with all debugging, adbd is
 * stopped and nothing listens: a set port is closed until On, which is the
 * point of that choice for a bank. First of all, switched off with a close
 * that did not take (StartWithoutWifi.closeFailedThisBoot), in red: the port
 * stays open until a restart, which no other text would say.
 *
 * A port JemRec did not open - a computer's `adb tcpip`, or Tasker's ADB
 * Wifi, which its guide sets up that way - is said too, the switch on or off,
 * the port's state first as the other lines do. JemRec leaves it to whoever
 * opened it (StartWithoutWifi.portStep), but it is open to every network all
 * the same, and JemRec starts over it with no Wi-Fi (Revive: overPort).
 * Before 1.10 this said the plain off text, as if the port were shut, while
 * When JemRec is off said "Back on: anywhere" for the same port (the Honor,
 * 2026-11-26, discussion #144).
 *
 * Every line names the port's own number ([UiState.portNumber]): since 1.11
 * JemRec's is one picked for this phone, not 5555, and someone else's can be
 * any. Before a port exists, no number: "a debugging port". Since 1.14 "Port
 * 62817", not "Debugging port 62817": the row is under the Debugging heading,
 * and the word took a line in Deck's type.
 *
 * Each within Material's three lines at 360 dp in every look, the number at
 * its longest (SettingsLinesTest): they ran to seven before 1.14. What that left out is
 * in the manual's Start without Wi-Fi section - that the Wi-Fi which closes
 * the port is one that allows Wireless debugging, and that JemRec starts over
 * someone else's port with no Wi-Fi.
 */
internal fun startWithoutWifiSummary(state: UiState): String {
    val port = portWords(state.portNumber)
    val portFirst = port.replaceFirstChar { it.uppercase() }
    val theirs = state.portSet && !state.portOurs
    return when {
        !state.startWithoutWifi && state.portSet && state.portOurs && state.portCloseFailed ->
            if (state.debuggingOff) {
                Strings.get(R.string.settings_this_phone_would_not_close, port)
            } else {
                Strings.get(R.string.settings_this_phone_would_not_close_2, port)
            }
        !state.startWithoutWifi && state.portSet && state.portOurs && state.debuggingOff ->
            Strings.get(R.string.settings_debugging_port_5555_is_closed, portFirst)
        !state.startWithoutWifi && state.portSet && state.portOurs ->
            Strings.get(R.string.settings_debugging_port_5555_is_still, portFirst)
        theirs && state.debuggingOff ->
            Strings.get(R.string.settings_debugging_port_5555_is_closed_3, portFirst)
        theirs ->
            Strings.get(R.string.settings_debugging_port_5555_is_open_2, portFirst)
        !state.startWithoutWifi ->
            Strings.get(R.string.settings_turn_joseph_back_on_with)
        state.portSet && state.debuggingOff ->
            Strings.get(R.string.settings_debugging_port_5555_is_closed_2, portFirst)
        state.portSet ->
            Strings.get(R.string.settings_debugging_port_5555_is_open, portFirst)
        state.portFailed ->
            Strings.get(R.string.settings_this_phone_would_not_open, portWords(state.ownPort))
        else -> Strings.get(R.string.settings_opens_debugging_port_5555_the)
    }
}

/** A port as the lines name it: by its number, or - none known - "the
 *  debugging port". */
internal fun portWords(number: Int?): String =
    number?.let { Strings.get(R.string.settings_port_words_number, it) } ?: Strings.get(R.string.settings_port_words_generic)

/** The summaries said as an error: switched on and the port not opened, or
 *  switched off and JemRec's port not closed. */
internal fun startWithoutWifiFailed(state: UiState): Boolean =
    if (state.startWithoutWifi) {
        state.portFailed && !state.portSet
    } else {
        state.portCloseFailed && state.portSet && state.portOurs
    }

internal fun messengerSummary(state: UiState): String = when {
    !state.voipSupported -> Strings.get(R.string.settings_needs_android_14_or_later)
    state.voipInstalled.isEmpty() -> Strings.get(R.string.settings_none_of_the_supported_apps)
    else -> state.voipInstalled.filter { it.pkg in state.voipEnabled }
        .joinToString(", ") { it.settingsName }
        .ifEmpty { Strings.get(R.string.settings_off) }
}

/** Where recordings go, and the way to change it. */
@Composable
private fun FolderDialog(state: UiState, change: () -> Unit, useDefault: () -> Unit, dismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(R.string.settings_saving_to)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    state.folder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    when {
                        state.usingDefaultFolder ->
                            Strings.get(R.string.settings_the_phone_s_standard_recordings)
                        state.folderLost ->
                            Strings.get(R.string.settings_a_folder_you_chose_but, com.khaledhassan.joseph.recordings.FolderAccess.WHY_LOST)
                        else -> Strings.get(R.string.settings_a_folder_you_chose)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            // Live while the screen is busy: the folder picked is taken at
            // once (FOLDER_CHOSEN bypasses it), as the busy table has it.
            TextButton(onClick = change) { Text(stringResource(R.string.settings_change)) }
        },
        dismissButton = {
            Row {
                if (!state.usingDefaultFolder) {
                    TextButton(onClick = useDefault, enabled = !state.busy) { Text(stringResource(R.string.settings_use_default)) }
                }
                TextButton(onClick = dismiss) { Text(stringResource(R.string.settings_cancel)) }
            }
        },
    )
}

/**
 * How new recordings are named (see FileNames), with an example under each so
 * nobody has to imagine it. The Honor format only on a phone with Honor's
 * Phone app, and with the one folder that app looks in a tap away.
 *
 * It stays open after a choice: what the choice needs - the call log, Honor's
 * folder - appears under it, with the button that gives it.
 */
@Composable
private fun FileNamesDialog(
    state: UiState,
    vm: MainViewModel,
    allow: () -> Unit,
    chooseHonorFolder: () -> Unit,
    dismiss: () -> Unit,
) {
    val formats = FileNames.Format.entries.filter {
        it != FileNames.Format.HONOR || state.honorDialer || state.fileNames == FileNames.Format.HONOR
    }
    val needsCallLog = state.fileNames != FileNames.Format.DATE && !state.canReadCallLog
    val needsHonorFolder = state.fileNames == FileNames.Format.HONOR && !state.inHonorFolder
    ChoiceDialog(
        title = stringResource(R.string.settings_file_names),
        choices = formats,
        selected = state.fileNames,
        label = ::fileNamesLabel,
        detail = { format ->
            val example = when (format) {
                FileNames.Format.DATE -> "20261020_165705_out.ogg"
                FileNames.Format.DATE_AND_CALLER -> Strings.get(R.string.settings_20261020_165705_out_priya_raman)
                FileNames.Format.DATE_AND_NUMBER -> Strings.get(R.string.settings_20261020_165705_out_447700900123_ogg)
                FileNames.Format.HONOR -> Strings.get(R.string.settings_priya_raman_447700900123_20261020165705_ogg)
            }
            // Free to wrap after a _ or an @, between the name's parts: with
            // no space in it, the number's example broke as "...123.o" over
            // "gg" (the screen tests, 360 dp, 2026-11-01).
            example.replace("_", "_\u200B").replace("@", "@\u200B")
        },
        onChoose = vm::setFileNames,
        onDismiss = dismiss,
        closeOnChoose = false,
        footer = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    when (state.fileNames) {
                        FileNames.Format.DATE ->
                            Strings.get(R.string.settings_when_the_call_began_and)
                        FileNames.Format.DATE_AND_CALLER ->
                            Strings.get(R.string.settings_the_same_then_the_contact)
                        FileNames.Format.DATE_AND_NUMBER ->
                            Strings.get(R.string.settings_the_same_then_the_number)
                        FileNames.Format.HONOR ->
                            Strings.get(R.string.settings_the_name_honor_s_own, FileNames.HONOR_FOLDER)
                    } + Strings.get(R.string.settings_new_recordings_only_the_ones),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (needsCallLog) {
                    Text(
                        stringResource(R.string.settings_needs_your_call_log_to_know),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (needsHonorFolder) {
                    Text(
                        Strings.get(R.string.settings_recordings_are_not_going_to, FileNames.HONOR_FOLDER),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        action = when {
            needsCallLog -> {
                { TextButton(onClick = allow) { Text(stringResource(R.string.settings_allow)) } }
            }
            needsHonorFolder -> {
                { TextButton(onClick = chooseHonorFolder) { Text(stringResource(R.string.settings_choose_the_folder)) } }
            }
            else -> null
        },
    )
}

/**
 * Whose calls to keep (see CallRules): which contacts, and other numbers.
 *
 * Both questions need to know who a call was with, which only the call log
 * and the contacts can say - so without them the screen says what it would do
 * and offers the permission, rather than showing switches that cannot work.
 */
@Composable
fun WhoseCallsScreen(
    state: UiState,
    vm: MainViewModel,
    askForCallLog: () -> Unit,
    pickContact: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current

    Column(modifier) {
        if (!state.canReadCallLog || !state.canReadContacts) {
            Text(
                stringResource(R.string.settings_every_call_is_kept_to_leave),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            FilledTonalButton(
                onClick = { haptics.tap(); askForCallLog() },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) { Text(stringResource(R.string.settings_allow)) }
            return@Column
        }

        val sentence = rulesSentence(state)
        Text(
            sentence.text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (sentence.nothing) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )

        SettingsHeading(Strings.get(R.string.settings_your_contacts), top = 8.dp)
        ConnectedChoices(
            choices = CallRules.Contacts.entries,
            selected = state.ruleContacts,
            label = { contacts ->
                when (contacts) {
                    CallRules.Contacts.ALL -> Strings.get(R.string.settings_all)
                    CallRules.Contacts.ALL_BUT -> Strings.get(R.string.settings_all_but)
                    CallRules.Contacts.ONLY -> Strings.get(R.string.settings_only_2)
                    CallRules.Contacts.NONE -> Strings.get(R.string.settings_none)
                }
            },
            onChoose = vm::setRuleContacts,
        )

        if (state.ruleContacts == CallRules.Contacts.ALL_BUT || state.ruleContacts == CallRules.Contacts.ONLY) {
            val leaveOut = state.ruleContacts == CallRules.Contacts.ALL_BUT
            Text(
                when {
                    state.ruleChosen.isEmpty() && leaveOut -> Strings.get(R.string.settings_add_the_contacts_whose_calls)
                    state.ruleChosen.isEmpty() -> Strings.get(R.string.settings_add_the_contacts_whose_calls_2)
                    leaveOut -> Strings.get(R.string.settings_calls_with_these_contacts_are)
                    else -> Strings.get(R.string.settings_calls_with_these_contacts_are_2)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
            )
            SettingsGroup {
                state.ruleChosen.forEach { chosen ->
                    row(key = chosen.key) {
                        SettingsRow(
                            title = chosen.name,
                            leading = { CallerAvatar(caller = chosen.name, photo = chosen.photo) },
                            trailing = {
                                IconButton(
                                    onClick = { haptics.tap(); vm.removeRuleContact(chosen.key) },
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = Strings.get(R.string.settings_remove, chosen.name))
                                }
                            },
                        )
                    }
                }
                row {
                    SettingsRow(
                        title = stringResource(R.string.settings_add_a_contact),
                        titleColor = MaterialTheme.colorScheme.primary,
                        iconTint = MaterialTheme.colorScheme.primary,
                        icon = Icons.Filled.Person,
                        onClick = { pickContact() },
                    )
                }
            }
        }

        SettingsGroup(stringResource(R.string.settings_everyone_else)) {
            row {
                SwitchRow(
                    title = stringResource(R.string.settings_numbers_not_in_your_contacts),
                    summary = stringResource(R.string.settings_and_hidden_numbers),
                    checked = state.ruleOtherNumbers,
                    onCheckedChange = vm::setRuleOtherNumbers,
                )
            }
        }

        SettingsFooter(
            Strings.get(
                R.string.settings_who_a_call_was_with,
                if (state.automatic) "" else Strings.get(R.string.settings_in_ask_first_mode_a),
            ),
        )
    }
}

/**
 * Messenger calls (see VoipApps): one switch per supported app that is
 * installed, all off until turned on - with a line under it where the app's
 * own code shows why a recording may fail - and caller names from their call
 * notifications - which needs notification access, said plainly.
 */
@Composable
fun MessengerCallsScreen(state: UiState, vm: MainViewModel, modifier: Modifier = Modifier) {
    Column(modifier) {
        if (!state.voipSupported) {
            Text(
                Strings.get(R.string.settings_whatsapp_telegram_signal_viber_and_google, VoipApps.names(Strings.get(R.string.voip_names_and))),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            // Every app that is recorded on Android 14 and later, by name, with
            // its switch dimmed and off: so it is plain which apps Joseph
            // records, and what this phone is missing. One row for each name
            // (Telegram's builds and imo's are one row), and an app added to
            // VoipApps.KNOWN later shows here with no change to this screen.
            SettingsGroup(stringResource(R.string.settings_record_calls_in)) {
                VoipApps.KNOWN.distinctBy { it.label }.forEach { app ->
                    row {
                        SwitchRow(
                            title = app.label,
                            checked = false,
                            enabled = false,
                            onCheckedChange = {},
                            leading = { AppIcon(app) },
                        )
                    }
                }
            }
            return@Column
        }
        if (state.voipInstalled.isEmpty()) {
            Text(
                Strings.get(R.string.settings_none_of_whatsapp_telegram_signal_viber, VoipApps.names(Strings.get(R.string.voip_names_or))),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            return@Column
        }

        SettingsGroup(stringResource(R.string.settings_record_calls_in)) {
            state.voipInstalled.forEach { app ->
                row {
                    SwitchRow(
                        title = app.settingsName,
                        summary = app.note?.let { Strings.get(it) },
                        checked = app.pkg in state.voipEnabled,
                        onCheckedChange = { vm.setVoipApp(app.pkg, it) },
                        leading = { AppIcon(app) },
                    )
                }
            }
        }

        if (state.voipEnabled.isNotEmpty()) {
            SettingsGroup(stringResource(R.string.settings_caller_names)) {
                row {
                    SwitchRow(
                        title = stringResource(R.string.settings_show_who_called),
                        summary = state.voipNamesProblem?.let(::grantProblem)
                            ?: Strings.get(R.string.settings_from_each_app_s_call),
                        summaryColor = if (state.voipNamesProblem != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        checked = state.voipNames,
                        enabled = !state.busy,
                        onCheckedChange = vm::setVoipNames,
                    )
                }
            }
        }

        SettingsFooter(
            Strings.get(R.string.settings_both_sides_are_recorded_the),
            Strings.get(R.string.settings_these_are_not_phone_calls),
        )
    }
}

/**
 * The app's own icon, so each switch is recognisable at a glance. Every app on
 * VoipApps' list ships its real launcher art, so one that is not installed
 * still shows its icon rather than a blank square (Khaled's report, 2026-12-02:
 * nine dimmed apps, nine dark squares) - and never a letter, his ask of
 * 2026-12-13: the icon shows whether or not the app is installed.
 *
 * The letter tile below is the last resort, for a package the list does not
 * know. A known app should never reach it, and VoipTest fails the build when
 * one is ever added without art.
 */
@Composable
private fun AppIcon(app: VoipApps.App) {
    val bitmap = rememberAppIcon(listOf(app.pkg), 40.dp)
    if (bitmap != null) {
        Image(bitmap, contentDescription = null, modifier = Modifier.size(40.dp))
    } else {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                app.label.first().uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The recorder's state in words, on Settings' Diagnostics row and at the top
 *  of Diagnostics. Asked and not yet answered, that: both screens are up
 *  before the recorder is found to be down (UiState.recorderUnread). */
private fun recorderLine(state: UiState): String = when {
    state.recorderUnread -> Strings.get(R.string.settings_checking_the_recorder)
    state.daemonRunning -> Strings.get(R.string.settings_recorder_running)
    else -> Strings.get(R.string.settings_recorder_not_running)
}

/**
 * What a bug report needs, and nothing that only looks like it.
 *
 * This was the whole app while the transport was being proven, and it kept the
 * shape of that: two text fields for a pairing port and code, a Disconnect
 * button, and a line reading "ADB not connected" above all of it.
 *
 * Every one of those was misleading by the time anyone else saw it.
 *
 * "ADB NOT CONNECTED" was the worst, because it is the NORMAL state and it read
 * as a fault. ADB is a bootstrap here, not a transport: it exists to start the
 * shell-side daemon, and once that daemon is up it serves loopback and needs no
 * adbd, no mDNS and no Wi-Fi. A phone recording calls perfectly well on mobile
 * data has no ADB session and should not be told it is missing one. So the
 * screen answers the question that matters - is the recorder running - and
 * describes the ADB session as what it is.
 *
 * THE PORT AND CODE FIELDS ARE GONE. Typing a code into the app cannot work:
 * leaving Settings closes the pairing dialog, which is what generates the code
 * and listens for it. That is exactly why pairing moved to the notification
 * shade. A control that cannot work is worse than no control, and worse still
 * on a screen people open when something is already wrong.
 *
 * What is left is what someone would actually use: the state, the things that
 * test and repair it, and the log. Its own screen now, reached from Settings'
 * Troubleshooting group, where it used to sit at the foot of the one long page.
 */
@Composable
fun DiagnosticsScreen(state: UiState, vm: MainViewModel, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SettingsGroup {
            row {
                SettingsRow(
                    title = recorderLine(state),
                    titleColor = if (state.daemonRunning || state.recorderUnread) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    summary = if (state.connected) {
                        Strings.get(R.string.settings_adb_session_open_only_needed)
                    } else {
                        Strings.get(R.string.settings_no_adb_session_normal_it)
                    },
                    leading = {
                        StatusDot(
                            when {
                                state.recorderUnread -> MaterialTheme.colorScheme.outline
                                state.daemonRunning -> JemRecColors.play
                                else -> MaterialTheme.colorScheme.error
                            },
                        )
                    },
                )
            }
        }

        // Two related actions, one language: tonal buttons sharing the row at
        // equal width, not a loud one beside a faint one.
        ButtonPair(listOf(Strings.get(R.string.settings_self_test), Strings.get(R.string.settings_start_recorder))) { i, modifier ->
            if (i == 0) {
                FilledTonalButton(
                    onClick = { haptics.tap(); vm.selfTest() },
                    enabled = !state.busy,
                    modifier = modifier,
                ) { ButtonLabel(Strings.get(R.string.settings_self_test)) }
            } else {
                // Off when there is nothing to start: against a running
                // recorder it short-circuits on the first ping and reports
                // success, which is indistinguishable from doing nothing -
                // because it is.
                FilledTonalButton(
                    onClick = { haptics.tap(); vm.bootstrapDaemon() },
                    enabled = !state.busy && !state.daemonRunning && !state.recorderUnread,
                    modifier = modifier,
                ) { ButtonLabel(Strings.get(R.string.settings_start_recorder)) }
            }
        }

        // The answering machine's report row, for the last call: on when the
        // recorder is not, as that one is, and saying so in the report.
        SettingsGroup {
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_copy_a_report),
                    summary = stringResource(R.string.settings_this_phone_and_how_its_last),
                    icon = Icons.Filled.Share,
                    onClick = { haptics.tap(); vm.copyCallReport() },
                )
            }
        }

        if (state.log.isNotEmpty()) {
            // A block of its own: the log is output, set apart on the rows'
            // tone the way a code block is. Not the lowest container it wore
            // inside the old card: on the bare screen that is white on white.
            Text(
                text = state.log,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        RoundedCornerShape(20.dp),
                    )
                    .padding(12.dp),
                fontFamily = lookMono(),
                style = MaterialTheme.typography.bodySmall,
                overflow = TextOverflow.Clip,
            )
        }
    }
}

/** Android 13 and later: ask the system to add the tile, in its own dialog,
 *  and hand its answer to [answered]. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun addTile(context: Context, answered: (Int) -> Unit) {
    runCatching {
        context.getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(context, RecorderTile::class.java),
            Strings.get(R.string.settings_joseph),
            Icon.createWithResource(context, R.drawable.ic_tile),
            context.mainExecutor,
        ) { result ->
            Log.i("JemRec", "tile: add request answered $result")
            answered(result)
        }
    }.onFailure { Log.w("JemRec", "tile: could not ask to add it", it) }
}

/**
 * What Start fresh does, and what it cannot: the permissions allowed are
 * handed back where Android lets an app do that ([handsBack]: Android 13 and
 * later), and what setup granted over debugging stays (Setup.reset says why).
 * It used to promise the permissions back on every version, and handed back
 * one.
 */
internal fun startFreshWords(handsBack: Boolean): String {
    val permissions = if (handsBack) {
        Strings.get(R.string.settings_joseph_will_hand_back_the)
    } else {
        Strings.get(R.string.settings_joseph_will_turn_wireless_debugging)
    }
    val stays = if (handsBack) {
        ""
    } else {
        Strings.get(R.string.settings_android_12_does_not_let)
    }
    return permissions + Strings.get(R.string.settings_forget_its_pairing_and_stop, stays)
}
