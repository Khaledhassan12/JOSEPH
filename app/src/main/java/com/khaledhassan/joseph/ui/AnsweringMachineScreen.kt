package com.khaledhassan.joseph.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.khaledhassan.joseph.answering.AnswerDiagnostics
import com.khaledhassan.joseph.answering.AnsweringMachine
import com.khaledhassan.joseph.answering.EmergencyPause
import com.khaledhassan.joseph.answering.Greeting
import com.khaledhassan.joseph.calls.CallRules
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Which of the answering machine's dialogs is open. Saved by name. */
private enum class AnswerDialog { DELAY, DND, STRANGERS, LONGEST, NO_LIMIT, SIM, TEST, CARRIER, RESUME }

/**
 * THE ANSWERING MACHINE: it answers the phone calls you do not take, plays your own
 * greeting to the caller with your microphone muted, and records their
 * message. Off until switched on, and it can be switched on only once the
 * no-call checks pass and a greeting is recorded. The test call underneath is
 * how a phone goes from "possible" to "works".
 */
@Composable
fun AnsweringMachineScreen(
    state: UiState,
    vm: MainViewModel,
    askForCallLog: () -> Unit,
    pickGreeting: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val a by vm.answer.state.collectAsState()
    // A take holding the microphone, this screen's or another window's: the
    // greeting takes no tap - a preview would go into the take - and Record
    // and Delete wait, as for this screen's own take.
    val holder by Greeting.holder.collectAsState()
    val listening = a.takeListening || holder != null
    // A take being made a greeting of, here or in another window: Record
    // would overwrite the file being read, and the saving undo a Delete.
    val making by Greeting.making.collectAsState()
    val processing = a.processingTake || making != null
    // A take made a greeting of past its screen - closed meanwhile - is
    // shown once saved: the screen opened since said "No greeting yet".
    // How a take ended, kept for the screen in front - this one, if it is
    // (readTakeEnding): a window behind another leaves it for that one.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(making) {
        if (making == null) {
            vm.answer.reload()
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) vm.answer.readTakeEnding()
        }
    }
    val haptics = LocalHapticFeedback.current
    var dialog by rememberSaveable { mutableStateOf<AnswerDialog?>(null) }

    LaunchedEffect(Unit) { vm.answeringMachineOpened() }
    // Back at the front: where a test kept when its watch ended unanswered,
    // or still under way, stands; and how a take made past its screen ended.
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        vm.answer.readPendingTest()
        vm.answer.readTakeEnding()
    }
    val now = LocalNow.current

    when (dialog) {
        AnswerDialog.DELAY -> ChoiceDialog(
            title = stringResource(R.string.answeringmachine_answer_after),
            intro = stringResource(R.string.answeringmachine_how_long_it_rings_before_joseph),
            choices = AnsweringMachine.DELAYS,
            selected = a.delay,
            label = { Strings.plural(R.plurals.count_seconds, it, it) },
            onChoose = vm.answer::setDelay,
            onDismiss = { dialog = null },
        )
        AnswerDialog.DND -> ChoiceDialog(
            title = stringResource(R.string.answeringmachine_with_do_not_disturb_on),
            intro = stringResource(R.string.answeringmachine_for_callers_do_not_disturb_would) +
                if (strangersAtOnce(a, state)) " " + Strings.get(R.string.answeringmachine_callers_you_dont_know_are_answered_at_once) else "",
            choices = listOf(true, false),
            selected = a.dndShort,
            label = { if (it) Strings.get(R.string.answeringmachine_after_2_rings_about_seconds, AnsweringMachine.DND_DELAY) else Strings.get(R.string.answeringmachine_the_same_delay) },
            onChoose = vm.answer::setDndShort,
            onDismiss = { dialog = null },
        )
        AnswerDialog.STRANGERS -> StrangersDialog(a, state, vm, allow = askForCallLog, dismiss = { dialog = null })
        AnswerDialog.LONGEST -> ChoiceDialog(
            title = stringResource(R.string.answeringmachine_longest_message),
            intro = stringResource(
                if (a.beep) R.string.answeringmachine_how_long_a_caller_can_speak_after_the_beep
                else R.string.answeringmachine_how_long_a_caller_can_speak_after_your_greeting,
            ),
            choices = AnsweringMachine.LONGEST,
            selected = a.longest,
            label = ::longestLabel,
            // No limit is asked about first, in a dialog of its own.
            onChoose = {
                if (it == AnsweringMachine.NO_LIMIT) dialog = AnswerDialog.NO_LIMIT else vm.answer.setLongest(it)
            },
            onDismiss = { if (dialog == AnswerDialog.LONGEST) dialog = null },
        )
        AnswerDialog.NO_LIMIT -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.answeringmachine_no_limit)) },
            text = {
                Text(
                    Strings.get(R.string.answeringmachine_the_message_runs_until_the, AnsweringMachine.SILENCE_HANGUP_SECONDS),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    haptics.confirm()
                    vm.answer.setLongest(AnsweringMachine.NO_LIMIT)
                    dialog = null
                }) { Text(stringResource(R.string.answeringmachine_no_limit_2)) }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.settings_cancel)) } },
        )
        AnswerDialog.SIM -> ChoiceDialog(
            title = stringResource(R.string.answeringmachine_answer_on),
            choices = a.sims.map { it.first } + AnsweringMachine.SIM_BOTH,
            selected = when (a.sim) {
                AnsweringMachine.SIM_DEFAULT -> a.defaultSim ?: AnsweringMachine.SIM_BOTH
                else -> a.sim
            },
            label = { id -> if (id == AnsweringMachine.SIM_BOTH) Strings.get(R.string.answeringmachine_both_sims) else simLabel(a, id) },
            onChoose = vm.answer::setSim,
            onDismiss = { dialog = null },
        )
        AnswerDialog.TEST -> TestDialog(
            pausedUntil = a.pausedUntil,
            beep = a.beep,
            start = { incoming, number -> dialog = null; vm.answer.startTest(incoming, number) },
            dismiss = { dialog = null },
        )
        AnswerDialog.CARRIER -> CarrierDialog(a, vm, dismiss = { dialog = null })
        AnswerDialog.RESUME -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(R.string.answeringmachine_answer_calls_again)) },
            text = {
                Text(
                    stringResource(R.string.answeringmachine_you_called_an_emergency_number_if) +
                        (a.pausedUntil?.let { Strings.get(R.string.answeringmachine_the_pause_ends_by_itself, pauseEnd(it)) } ?: ""),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    haptics.confirm()
                    vm.answer.resumeAfterEmergency()
                    dialog = null
                }) { Text(stringResource(R.string.answeringmachine_answer_again)) }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.answeringmachine_keep_paused)) } },
        )
        null -> Unit
    }

    a.askHeard?.let { type ->
        AlertDialog(
            onDismissRequest = vm.answer::dismissHeard,
            title = { Text(stringResource(R.string.answeringmachine_did_the_caller_hear_your_greeting)) },
            text = { Text(stringResource(R.string.answeringmachine_all_of_it_from_the_start)) },
            confirmButton = { TextButton(onClick = { haptics.confirm(); vm.answer.heard(type, true) }) { Text(stringResource(R.string.answeringmachine_yes)) } },
            dismissButton = { TextButton(onClick = { vm.answer.heard(type, false) }) { Text(stringResource(R.string.answeringmachine_no)) } },
        )
    }

    Column(modifier) {
        SettingsGroup {
            row {
                val blocked = a.blocked
                val paused = a.paused
                SwitchRow(
                    title = stringResource(R.string.settings_answering_machine),
                    summary = when {
                        blocked != null && !a.enabled -> blocked
                        paused != null -> Strings.get(R.string.answeringmachine_paused_after_an_emergency_call, pauseEnd(paused))
                        a.enabled && strangersAtOnce(a, state) ->
                            Strings.get(R.string.answeringmachine_answers_callers_you_dont_know_at_once, a.delay)
                        a.enabled -> Strings.get(R.string.answeringmachine_answers_the_phone_calls_you, a.delay)
                        else -> Strings.get(R.string.settings_off)
                    },
                    summaryColor = if (blocked != null && a.stageOne?.possible == false || paused != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    // ANS, as on the Settings row that leads here.
                    mark = headerMark(Marked.ANSWERING, rowMarks(state, a.enabled), rowStatus(state)),
                    checked = a.enabled,
                    enabled = a.enabled || blocked == null,
                    onCheckedChange = vm.answer::setEnabled,
                )
            }
            // A day after a call to an emergency number it stands down, so a
            // callback rings on (EmergencyPause). Ending that early is the
            // user's to choose, warned.
            if (a.paused != null) {
                row {
                    SettingsRow(
                        title = stringResource(R.string.answeringmachine_answer_again_now),
                        summary = stringResource(R.string.answeringmachine_it_stands_down_for_a_day),
                        icon = Icons.Filled.Warning,
                        onClick = { dialog = AnswerDialog.RESUME },
                    )
                }
            }
        }

        SettingsGroup(
            stringResource(R.string.answeringmachine_when_it_answers),
            note = stringResource(R.string.answeringmachine_it_answers_only_the_callers_joseph),
        ) {
            row {
                SettingsRow(
                    title = stringResource(R.string.answeringmachine_answer_after),
                    summary = Strings.plural(R.plurals.count_seconds, a.delay, a.delay) + (a.carrierSeconds?.takeIf { it <= a.delay }
                        ?.let { Strings.get(R.string.answeringmachine_carrier_answers_first, it) } ?: ""),
                    summaryColor = if (a.carrierSeconds?.let { it <= a.delay } == true) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    icon = SettingsIcons.Timer,
                    onClick = { dialog = AnswerDialog.DELAY },
                )
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.answeringmachine_with_do_not_disturb_on),
                    summary = if (a.dndShort) Strings.get(R.string.answeringmachine_after_2_rings) else Strings.get(R.string.answeringmachine_the_same_delay),
                    icon = Icons.Filled.Notifications,
                    onClick = { dialog = AnswerDialog.DND },
                )
            }
            row {
                val strangers = strangersSummary(a, state)
                SettingsRow(
                    title = "Numbers not in your contacts",
                    summary = strangers.text,
                    summaryColor = if (strangers.problem) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    icon = Icons.Filled.Person,
                    onClick = { dialog = AnswerDialog.STRANGERS },
                )
            }
            if (a.sims.size >= 2) {
                row {
                    SettingsRow(
                        title = stringResource(R.string.answeringmachine_answer_on),
                        summary = when (a.sim) {
                            AnsweringMachine.SIM_BOTH -> Strings.get(R.string.answeringmachine_both_sims)
                            AnsweringMachine.SIM_DEFAULT -> a.defaultSim?.let { simLabel(a, it) } ?: Strings.get(R.string.answeringmachine_both_sims)
                            else -> simLabel(a, a.sim)
                        },
                        icon = Icons.Filled.Call,
                        onClick = { dialog = AnswerDialog.SIM },
                    )
                }
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.answeringmachine_longest_message),
                    summary = if (a.longest == AnsweringMachine.NO_LIMIT) {
                        Strings.get(R.string.answeringmachine_no_limit_it_hangs_up, AnsweringMachine.SILENCE_HANGUP_SECONDS)
                    } else {
                        Strings.get(R.string.answeringmachine_then_it_hangs_up, seconds(a.longest))
                    },
                    icon = SettingsIcons.Timer,
                    onClick = { dialog = AnswerDialog.LONGEST },
                )
            }
        }

        SettingsGroup(stringResource(R.string.answeringmachine_greeting)) {
            row {
                SettingsRow(
                    title = when {
                        a.recordingTake -> Strings.get(R.string.answeringmachine_recording_your_greeting)
                        a.greetingSeconds != null -> Strings.get(R.string.answeringmachine_your_greeting)
                        else -> Strings.get(R.string.answeringmachine_no_greeting_yet)
                    },
                    summary = when {
                        a.recordingTake -> Strings.get(R.string.answeringmachine_speak_now_tap_stop_when, com.khaledhassan.joseph.answering.Greeting.MAX_SECONDS)
                        // Asked to start, or to stop, and not yet answered:
                        // no "Tap to play it" on a row that takes no tap.
                        listening -> Strings.get(R.string.answeringmachine_waiting_for_the_recorder)
                        a.greetingProblem != null -> a.greetingProblem
                        a.greetingSeconds != null ->
                            "${seconds((a.greetingSeconds ?: 0.0).toInt().coerceAtLeast(1))}. " +
                                if (a.playing) Strings.get(R.string.answeringmachine_playing_tap_to_stop) else Strings.get(R.string.answeringmachine_tap_to_play_it)
                        else -> Strings.get(R.string.answeringmachine_record_what_callers_hear_or_use)
                    },
                    // Red only for the problem itself: "Waiting for the
                    // recorder..." over an earlier take's problem showed red.
                    summaryColor = if (a.greetingProblem != null && !a.recordingTake && !listening) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    icon = if (a.recordingTake) SettingsIcons.Mic else Icons.Filled.PlayArrow,
                    // Not while the recorder's microphone may be open for a
                    // take: the greeting would go into it.
                    onClick = if (a.greetingSeconds != null && !listening) vm.answer::togglePreview else null,
                )
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.answeringmachine_use_an_audio_file),
                    summary = if (a.readingFile) {
                        stringResource(R.string.answeringmachine_reading_the_file)
                    } else {
                        stringResource(R.string.answeringmachine_mp3_wav_ogg_or_m4a, Greeting.MAX_SECONDS)
                    },
                    icon = SettingsIcons.AudioFile,
                    // As Record: not while a take, or another file, is on its
                    // way to being the greeting.
                    enabled = !processing && !listening,
                    onClick = pickGreeting,
                )
            }
            row {
                SwitchRow(
                    title = stringResource(R.string.answeringmachine_beep_after_your_greeting),
                    checked = a.beep,
                    onCheckedChange = vm.answer::setBeep,
                    summary = if (a.beep) {
                        stringResource(R.string.answeringmachine_tells_callers_when_to_speak)
                    } else {
                        stringResource(R.string.answeringmachine_callers_hear_only_your_greeting)
                    },
                    icon = SettingsIcons.Sound,
                    // As Delete, below: a test under way was armed with it as
                    // it was, and plays the greeting that way.
                    enabled = a.test == null,
                )
            }
        }
        val record = if (a.greetingSeconds == null) Strings.get(R.string.callbuttonpill_record) else Strings.get(R.string.answeringmachine_record_again)
        val labels = when {
            a.recordingTake -> listOf(Strings.get(R.string.answeringmachine_stop))
            a.greetingSeconds != null -> listOf(record, Strings.get(R.string.home_delete))
            else -> listOf(record)
        }
        ButtonPair(labels, Modifier.padding(top = 8.dp)) { i, modifier ->
            when (labels[i]) {
                Strings.get(R.string.answeringmachine_stop) -> FilledTonalButton(
                    onClick = { haptics.tap(); vm.answer.stopTake() },
                    modifier = modifier,
                ) { ButtonLabel(Strings.get(R.string.answeringmachine_stop)) }
                // Not while a test call is being armed, armed or under way: the
                // test plays this greeting. With it deleted the recorder did
                // not answer an incoming test's caller - the screen waited on,
                // and said no call came - and an outgoing test measured
                // nothing played, and was put down as not working.
                Strings.get(R.string.home_delete) -> FilledTonalButton(
                    onClick = { haptics.tap(); vm.answer.deleteGreeting() },
                    enabled = a.test == null && !processing && !listening,
                    modifier = modifier,
                ) { ButtonLabel(Strings.get(R.string.home_delete)) }
                else -> FilledTonalButton(
                    onClick = { haptics.tap(); vm.answer.startTake() },
                    // Not while the last take is made a greeting of: tapped
                    // then, it did nothing, with no sign.
                    enabled = state.daemonRunning && !processing && !listening,
                    modifier = modifier,
                ) { ButtonLabel(record) }
            }
        }
        if (a.recordingTake) TakeTimer(a.takeStartedAt)

        SettingsGroup(stringResource(R.string.answeringmachine_test_on_this_phone)) {
            row {
                val stage = a.stageOne
                SettingsRow(
                    title = stringResource(R.string.answeringmachine_checks),
                    summary = when {
                        a.checking -> Strings.get(R.string.setup_checking)
                        stage == null -> Strings.get(R.string.answeringmachine_not_run_yet_tap_to)
                        stage.possible -> Strings.get(R.string.answeringmachine_passed_this_phone_can_play)
                        else -> stage.problem
                    },
                    summaryColor = if (stage?.possible == false) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    icon = Icons.Filled.Build,
                    onClick = vm.answer::runChecks,
                    enabled = !a.checking && state.daemonRunning,
                )
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.answeringmachine_test_call),
                    summary = when (a.test) {
                        "arming" -> if (a.testIncoming) Strings.get(R.string.answeringmachine_getting_the_recorder_ready) else Strings.get(R.string.answeringmachine_calling)
                        "armed" -> when {
                            // Read late, its window over: not "until" a time
                            // gone by.
                            a.testUntil < now() -> Strings.get(R.string.answeringmachine_asking_the_recorder_how_it)
                            a.testIncoming -> Strings.get(R.string.answeringmachine_waiting_for_someone_to_call, timeOfDay(a.testUntil))
                            else -> Strings.get(R.string.answeringmachine_calling)
                        }
                        "running" -> Strings.get(R.string.answeringmachine_testing_your_greeting_is_playing)
                        else -> testedSummary(a)
                    },
                    icon = Icons.Filled.Call,
                    onClick = if (a.test == null) ({ dialog = AnswerDialog.TEST }) else null,
                    enabled = a.stageOne?.possible == true && a.greetingSeconds != null && state.daemonRunning,
                )
            }
            // Only when a test found a message would not be kept: what to
            // try is a switch in Settings, which a tap brings into view.
            AnswerDiagnostics.messagesProblem(a.messages, a.mixer, state.monoCalls)?.let { problem ->
                row {
                    SettingsRow(
                        title = "Messages",
                        summary = problem.text,
                        summaryColor = MaterialTheme.colorScheme.error,
                        // Not the voicemail mark: Carrier voicemail's, the
                        // row under it. The Calls tab's for a greeting that
                        // failed (CallRows).
                        icon = Icons.Filled.Warning,
                        // Only where the switch is the thing to try: not
                        // through the mixer, nor where mono was refused.
                        onClick = if (problem.trySwitch) {
                            { haptics.tap(); vm.showMonoSwitch() }
                        } else {
                            null
                        },
                    )
                }
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.answeringmachine_carrier_voicemail),
                    summary = when {
                        a.checkingCarrier -> Strings.get(R.string.answeringmachine_asking_your_carrier_this_takes)
                        a.carrier == null -> Strings.get(R.string.answeringmachine_tap_to_ask_your_carrier)
                        a.carrier?.startsWith("off") == true -> Strings.get(R.string.answeringmachine_carrier_off)
                        a.carrierSeconds != null -> Strings.get(R.string.answeringmachine_answers_unanswered_calls_after_seconds, a.carrierSeconds)
                        else -> Strings.get(R.string.answeringmachine_your_carrier_did_not_say)
                    },
                    icon = SettingsIcons.Voicemail,
                    onClick = { dialog = AnswerDialog.CARRIER },
                    enabled = state.daemonRunning,
                )
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.settings_copy_a_report),
                    summary = stringResource(R.string.answeringmachine_this_phone_and_what_the_tests),
                    icon = Icons.Filled.Share,
                    onClick = { haptics.tap(); vm.answer.copyReport() },
                )
            }
        }

        SettingsFooter(
            Strings.get(
                if (a.beep) R.string.answeringmachine_when_it_answers_your_microphone_then
                else R.string.answeringmachine_when_it_answers_your_microphone,
            ),
            Strings.get(R.string.answeringmachine_it_answers_phone_calls_only),
            Strings.get(R.string.answeringmachine_joseph_records_your_greeting_the),
        )
    }
}

/**
 * When callers the user does not know are answered (KnownCallers). Without the
 * call log and the contacts nobody can be told from a contact, so the dialog
 * then stays open after a choice, and offers them - as File names does.
 */
@Composable
private fun StrangersDialog(
    a: AnswerUi,
    state: UiState,
    vm: MainViewModel,
    allow: () -> Unit,
    dismiss: () -> Unit,
) {
    // Left out of what is recorded, they are not answered whatever is chosen
    // here, and allowing nothing would change that.
    val leftOut = !state.ruleOtherNumbers
    val needs = needsToTellStrangers(a, state) && !leftOut
    // As the dialog opened: allowed while it is up, it keeps Done, the choice
    // made already, and not a lone Cancel.
    val closes = rememberSaveable { canTellStrangers(state) }
    ChoiceDialog(
        title = "Numbers not in your contacts",
        intro = "Hidden numbers too. Answered at once, your phone may still ring for a moment. " +
            "Numbers you have called ring as usual. Spam callers hear your greeting too.",
        choices = listOf(false, true),
        selected = a.strangersAtOnce,
        label = { if (it) "At once" else "The same delay" },
        onChoose = vm.answer::setStrangersAtOnce,
        onDismiss = dismiss,
        closeOnChoose = closes,
        footer = if (needs || leftOut) {
            {
                Text(
                    when {
                        leftOut -> "Not answered now: Whose calls to record leaves these callers out."
                        state.ruleContacts == CallRules.Contacts.ALL ->
                            "Needs your call log and contacts, to know who is calling. Until then, " +
                                "these callers ring as long as everyone else."
                        // As in strangersSummary.
                        else ->
                            "Needs your call log and contacts, to know who is calling. Until then, nobody is answered."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (leftOut) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                )
            }
        } else {
            null
        },
        action = if (needs) {
            { TextButton(onClick = allow) { Text("Allow") } }
        } else {
            null
        },
    )
}

@Composable
private fun TakeTimer(since: Long) {
    // The app's clock, which the screen tests fix.
    val clock = LocalNow.current
    var now by androidx.compose.runtime.remember { mutableLongStateOf(clock()) }
    LaunchedEffect(since) {
        while (true) {
            now = clock()
            delay(250)
        }
    }
    Text(
        takeSeconds(now - since),
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.padding(16.dp),
    )
}

@Composable
private fun TestDialog(pausedUntil: Long?, beep: Boolean, start: (Boolean, String) -> Unit, dismiss: () -> Unit) {
    val context = LocalContext.current
    var number by rememberSaveable { mutableStateOf("") }
    // Sent as a USSD code, not dialled: no call would come of it, and the
    // next call the user made would be taken as the test.
    val code = number.endsWith("#")
    // Never dialled for a test: the call it made would be an emergency call.
    val emergency = remember(number) { EmergencyPause.isEmergencyNumber(context, number) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(R.string.answeringmachine_test_call)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    if (pausedUntil == null) {
                        // A test's caller hears two sounds: the check tone
                        // before the greeting and the beep after it, where the
                        // beep is on - so the text names which one.
                        Strings.get(
                            if (beep) R.string.answeringmachine_best_someone_calls_you_the
                            else R.string.answeringmachine_best_someone_calls_you_the_without_a_beep,
                        )
                    } else {
                        // Whoever calls in its three minutes is answered: in
                        // the day after an emergency call, that may be them.
                        Strings.get(R.string.answeringmachine_someone_calling_you_is_a, pauseEnd(pausedUntil))
                    },
                )
                Text(
                    stringResource(R.string.answeringmachine_or_joseph_calls_a_number_that),
                )
                OutlinedTextField(
                    value = number,
                    onValueChange = { v -> number = v.filter { it.isDigit() || it in "+*#" }.take(32) },
                    label = { Text(stringResource(R.string.answeringmachine_number_to_call)) },
                    singleLine = true,
                    isError = code || emergency,
                    supportingText = when {
                        code -> {
                            { Text(stringResource(R.string.answeringmachine_a_code_ending_in_is_not)) }
                        }
                        emergency -> {
                            { Text(stringResource(R.string.answeringmachine_never_an_emergency_number)) }
                        }
                        else -> null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { start(true, "") }, enabled = pausedUntil == null) { Text(stringResource(R.string.answeringmachine_someone_calls_me)) }
        },
        dismissButton = {
            TextButton(onClick = { start(false, number) }, enabled = number.length >= 3 && !code && !emergency) {
                Text(stringResource(R.string.answeringmachine_call_the_number))
            }
        },
    )
}

@Composable
private fun CarrierDialog(a: AnswerUi, vm: MainViewModel, dismiss: () -> Unit) {
    val longer = a.carrierSeconds?.let { it < 30 } == true
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(R.string.answeringmachine_carrier_voicemail)) },
        text = {
            Text(
                stringResource(R.string.answeringmachine_your_carrier_s_own_voicemail_takes) + if (longer) {
                        Strings.get(R.string.answeringmachine_and_make_it_wait_the)
                    } else {
                        "."
                    },
            )
        },
        confirmButton = {
            if (longer) {
                TextButton(onClick = { dismiss(); vm.answer.carrierWaitLonger() }) { Text(stringResource(R.string.answeringmachine_wait_30_seconds)) }
            } else {
                TextButton(onClick = { dismiss(); vm.answer.checkCarrier() }) { Text(stringResource(R.string.answeringmachine_ask_the_carrier)) }
            }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.answeringmachine_close)) } },
    )
}

private fun simLabel(a: AnswerUi, id: String): String =
    a.sims.firstOrNull { it.first == id }?.second ?: Strings.get(R.string.answeringmachine_sim)

private fun seconds(s: Int): String = when {
    s < 60 -> Strings.plural(R.plurals.count_seconds, s, s)
    s % 60 == 0 -> Strings.plural(R.plurals.count_minutes, s / 60, s / 60)
    else -> Strings.plural(R.plurals.count_seconds, s, s)
}

private fun longestLabel(s: Int): String = if (s == AnsweringMachine.NO_LIMIT) Strings.get(R.string.answeringmachine_no_limit_2) else seconds(s)

/** How long the take has run, in whole seconds. */
internal fun takeSeconds(elapsedMs: Long): String = "%d s".format(Locale.US, (elapsedMs / 1000).coerceAtLeast(0))

/** A time of day, as the screen writes it: in Latin digits in any
 *  language, as the rest of the app's times are (clock) - the phone's own
 *  made Arabic-Indic digits in Arabic or Persian, which the looks' fonts do
 *  not have. */
internal fun timeOfDay(millis: Long): String = SimpleDateFormat("HH:mm", Locale.US).format(Date(millis))

/** When a pause ends, with its day: a pause is a day long, so "14:30" alone
 *  would read as today. The month in English, as the words around it are,
 *  and Latin digits (timeOfDay). */
internal fun pauseEnd(millis: Long, locale: Locale = Locale.US): String =
    SimpleDateFormat("d MMM 'at' HH:mm", locale).format(Date(millis))

/** The Test call row with no test under way: how the tests came out, and
 *  why an update cleared any (AnswerDiagnostics.Cleared), until a test is
 *  filed again. Tested in AnswerSummaryTest. */
internal fun testedSummary(a: AnswerUi): String {
    val results = AnswerDiagnostics.summary(a.results)
    val why = when (a.cleared) {
        AnswerDiagnostics.Cleared.VOLTE ->
            Strings.get(R.string.answeringmachine_your_volte_test_was_cleared)
        AnswerDiagnostics.Cleared.ROUTES ->
            Strings.get(R.string.answeringmachine_your_tests_were_cleared_since)
        null -> null
    }
    return when {
        why == null -> results ?: Strings.get(R.string.answeringmachine_not_tested_on_this_phone)
        results == null -> why
        else -> "$results. $why"
    }
}

private fun canTellStrangers(state: UiState): Boolean = state.canReadCallLog && state.canReadContacts

/** Chosen, and waiting for the call log or the contacts. */
private fun needsToTellStrangers(a: AnswerUi, state: UiState): Boolean = a.strangersAtOnce && !canTellStrangers(state)

/** Whether callers the user does not know are answered at once as things
 *  are: chosen, able to be told, and not left out of what is recorded - and
 *  so answered - altogether. */
internal fun strangersAtOnce(a: AnswerUi, state: UiState): Boolean =
    a.strangersAtOnce && canTellStrangers(state) && state.ruleOtherNumbers

internal class StrangersSummary(val text: String, val problem: Boolean = false)

/** The row *Numbers not in your contacts*: what happens to them now, which
 *  is not always what was chosen. Tested in AnswerSummaryTest. */
internal fun strangersSummary(a: AnswerUi, state: UiState): StrangersSummary = when {
    // Whatever is chosen here: the rules decide who is answered at all.
    !state.ruleOtherNumbers -> StrangersSummary(Strings.get(R.string.answeringmachine_not_answered_whose))
    // With some contacts left out there, nobody can be answered until then:
    // any caller may be one of them (CallRules.verdict).
    needsToTellStrangers(a, state) -> StrangersSummary(
        Strings.get(
            if (state.ruleContacts == CallRules.Contacts.ALL) {
                R.string.answeringmachine_needs_call_log_same_delay
            } else {
                R.string.answeringmachine_needs_call_log_not_answered
            },
        ),
        problem = true,
    )
    a.strangersAtOnce -> StrangersSummary(Strings.get(R.string.answeringmachine_at_once))
    else -> StrangersSummary(Strings.get(R.string.answeringmachine_the_same_delay))
}

/** The answering machine in a few words, for its row in Settings;
 *  [strangersAtOnce] as the function of that name has it. Tested in
 *  AnswerSummaryTest. */
internal fun answerSummary(a: AnswerUi, strangersAtOnce: Boolean = false): String = when {
    a.paused != null -> Strings.get(R.string.answeringmachine_paused_after_an_emergency_call_2)
    a.enabled -> Strings.get(R.string.answeringmachine_after_seconds, a.delay,
        (if (strangersAtOnce) Strings.get(R.string.answeringmachine_callers_you_dont_know_at_once) else "") + when {
            a.cleared != null -> Strings.get(R.string.answeringmachine_test_again_after_the_update)
            a.results.isEmpty() -> Strings.get(R.string.answeringmachine_not_tested_on_this_phone_2)
            else -> ""
        })
    a.stageOne?.possible == false -> Strings.get(R.string.answeringmachine_not_available_on_this_phone)
    // Why it is off, where the user looks: Android's settings guide, a
    // dependent setting with "a brief explanation of why" it is unavailable.
    !a.callTracking -> Strings.get(R.string.answeringmachine_off_needs_exact_call_tracking)
    else -> Strings.get(R.string.settings_off)
}

/** The icon the row and the list share. */
internal val messageIcon = SettingsIcons.Voicemail
