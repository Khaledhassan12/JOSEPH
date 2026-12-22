package com.khaledhassan.joseph.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.recorder.OffMode
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings

/** A choice's name: the row in Settings shows it as the setting's value, the
 *  screen as the choice - one wording, so the two cannot drift. */
internal fun offModeTitle(mode: OffMode): String = when (mode) {
    OffMode.KEEP_DEBUGGING -> Strings.get(R.string.whenoff_keep_debugging_on)
    OffMode.HIDE_DEVELOPER_OPTIONS -> Strings.get(R.string.whenoff_hide_developer_options)
    OffMode.ALL_DEBUGGING_OFF -> Strings.get(R.string.whenoff_turn_all_debugging_off)
}

/**
 * Each choice's two facts, worded the same way for all three so they read
 * across: what goes off with JemRec, and what turning it back on takes. The
 * user read an earlier draft three times and could not tell the second choice
 * from the third (2026-10-26) - one said "Wireless debugging goes off too",
 * the other "All of it" - and the difference is exactly these two lines.
 * Wireless debugging is named in none of them since 1.5: it is off already
 * while JemRec runs (Revive.askWirelessOff), and the footer says so - with
 * the one case left, a Wireless debugging the user switched on, which the
 * last two still switch off (DebugSwitchesOff.switchOff). [portSet]: adbd is
 * on Start without Wi-Fi's port, so the third comes back with no Wi-Fi too.
 * Until 1.14 the third's also said "No answering machine until then", which
 * took it to four lines at 360 dp, past Material's three (SettingsLinesTest):
 * turning off away from Wi-Fi asks first, and says so (TurnOffAwayFromWifiDialog).
 */
internal fun offModeLines(mode: OffMode, portSet: Boolean): List<Pair<String, String>> = when (mode) {
    OffMode.KEEP_DEBUGGING -> listOf(
        Strings.get(R.string.whenoff_label_switches_off) to Strings.get(R.string.whenoff_nothing_else),
        Strings.get(R.string.whenoff_label_back_on) to Strings.get(R.string.whenoff_instantly_anywhere),
    )
    OffMode.HIDE_DEVELOPER_OPTIONS -> listOf(
        Strings.get(R.string.whenoff_label_switches_off) to Strings.get(R.string.whenoff_developer_options),
        Strings.get(R.string.whenoff_label_back_on) to Strings.get(R.string.whenoff_instantly_anywhere),
    )
    OffMode.ALL_DEBUGGING_OFF -> listOf(
        Strings.get(R.string.whenoff_label_switches_off) to Strings.get(R.string.whenoff_developer_options_and_usb),
        Strings.get(R.string.whenoff_label_back_on) to Strings.get(
            R.string.whenoff_back_on_slow,
            Strings.get(if (portSet) R.string.whenoff_anywhere else R.string.whenoff_needs_wifi),
        ),
    )
}

/**
 * When JemRec is off (DebugSwitchesOff): what else goes off with it, for the
 * apps - banking ones mostly - that will not open while Developer options or
 * debugging is on (issue #37). Picked in place, as Android's settings
 * guidelines allow a single choice on a screen of its own. And whether a
 * JemRec left off says so after an hour (OffReminder).
 */
@Composable
fun WhenOffScreen(state: UiState, vm: MainViewModel, modifier: Modifier = Modifier) {
    Column(modifier) {
        // One group to TalkBack, as the choice dialogs' radios are: it then
        // says "1 of 3" with each, so they are heard as one choice.
        Column(Modifier.selectableGroup()) {
            SettingsGroup {
                OffMode.entries.forEach { mode ->
                    row(mode) {
                        ChoiceRow(
                            title = offModeTitle(mode),
                            selected = mode == state.offMode,
                            onSelect = { vm.setOffMode(mode) },
                            lines = offModeLines(mode, state.portSet),
                        )
                    }
                }
            }
        }
        // Its own block: not a fourth choice, and it holds with any of them.
        Column(Modifier.padding(top = 16.dp)) {
            SettingsGroup {
                row {
                    SwitchRow(
                        title = stringResource(R.string.offreminder_remind_me),
                        summary = stringResource(R.string.offreminder_remind_me_summary),
                        checked = state.offReminder,
                        onCheckedChange = vm::setOffReminder,
                    )
                }
            }
        }
        SettingsFooter(*whenOffFooter(state).toTypedArray())
    }
}

/**
 * The When JemRec is off screen's footer. The port is adbd's, and adbd runs
 * while USB debugging is on: the first two choices leave it open - Hide
 * Developer options, the one tried first for a bank, included
 * (StartWithoutWifi). Said with the switch on, and with it off while the port
 * is open all the same - a computer's `adb tcpip`, or a close that did not
 * take - where pointing at the switch would contradict the lines above,
 * which say Back on: anywhere; someone else's port the same way with the
 * switch on, as it is not the switch's. Named by its number, as Settings
 * names it. The choice applies at the next off: On puts back what the last
 * off switched off, whatever this says by then.
 */
internal fun whenOffFooter(state: UiState): List<String> = listOfNotNull(
    Strings.get(R.string.whenoff_some_banking_apps_won_t),
    Strings.get(R.string.whenoff_wireless_debugging_is_off_while),
    when {
        // Not "is open": with all debugging off adbd is stopped, and nothing
        // listens until On (as the Settings summary says). Someone else's
        // port first: open until a restart whatever the switch says.
        state.portSet && (!state.portOurs || !state.startWithoutWifi) ->
            Strings.get(
                R.string.whenoff_debugging_port_5555_stays_open,
                portWords(state.portNumber).replaceFirstChar { it.uppercase() },
            )
        state.startWithoutWifi ->
            Strings.get(R.string.whenoff_with_start_without_wi_fi, portWords(state.portNumber))
        else ->
            Strings.get(R.string.whenoff_to_turn_back_on_away)
    },
    Strings.get(R.string.whenoff_joseph_is_off_now_so)
        .takeIf { !state.enabled },
)
