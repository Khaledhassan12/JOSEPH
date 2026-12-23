package com.khaledhassan.joseph.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.recordings.FileNames

/**
 * Export or import settings (SettingsFile): the two rows, then - a file
 * picked - what it would change, and after an import what is left to do by
 * hand. One at a time, each in the place of the one before.
 */
@Composable
fun SettingsFileScreen(
    state: UiState,
    vm: MainViewModel,
    askForCallLog: () -> Unit,
    save: () -> Unit,
    pick: () -> Unit,
    pickFolder: (android.net.Uri?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val file = state.settingsFile
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when {
            file.asking -> {
                // Allowed on Android's own page, where its dialog no longer
                // comes: seen as JemRec is back on the screen.
                if (file.needsContacts && state.canReadContacts) LaunchedEffect(Unit) { vm.settingsFile.permissionsAnswered() }
                Asking(file, vm, askForCallLog)
            }
            file.imported != null -> Imported(state, vm, askForCallLog, pickFolder)
            else -> ExportAndImport(state, save, pick)
        }
    }
}

@Composable
private fun ExportAndImport(state: UiState, save: () -> Unit, pick: () -> Unit) {
    val file = state.settingsFile
    Column {
        SettingsGroup {
            row {
                SettingsRow(
                    title = stringResource(R.string.settingsfile_export_settings),
                    summary = file.exportProblem ?: exportSummary(state),
                    summaryColor = problemColor(file.exportProblem),
                    icon = SettingsIcons.Upload,
                    onClick = save,
                    enabled = !file.working,
                )
            }
            row {
                SettingsRow(
                    title = stringResource(R.string.settingsfile_import_settings),
                    summary = file.importProblem ?: stringResource(R.string.settingsfile_shows_what_would_change),
                    summaryColor = problemColor(file.importProblem),
                    icon = SettingsIcons.Download,
                    onClick = pick,
                    enabled = !file.working,
                )
            }
        }
        SettingsFooter(
            stringResource(R.string.settingsfile_most_settings_travel),
        )
    }
}

@Composable
private fun problemColor(problem: String?) =
    if (problem != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant

/** What the file will hold of other people: their numbers, while the rules
 *  name them, or that they cannot be read. With none it says why: "No names,
 *  numbers or recordings" read as never any (the user, on the Honor,
 *  2026-12-22). People chosen before stay on the list while the rules go by
 *  nobody, so "nobody is chosen" is not said of those. */
internal fun exportSummary(state: UiState): String = when {
    !SettingsFile.needsPeople(state.ruleContacts) ->
        Strings.get(R.string.settingsfile_saves_no_numbers_rules_not_chosen)
    !state.canReadContacts ->
        Strings.get(R.string.settingsfile_saves_without_anyone_contacts)
    state.ruleChosen.isEmpty() -> Strings.get(R.string.settingsfile_saves_no_numbers_nobody)
    // Not how many: one with no number is not in it.
    else -> Strings.get(R.string.settingsfile_saves_with_numbers)
}

/** Over the list of an import not made yet. */
internal fun askingWords(file: SettingsFileUi): String = when {
    file.lookedAgain -> Strings.get(R.string.settingsfile_something_changed_looked_again)
    file.changes.isEmpty() -> Strings.get(R.string.settingsfile_nothing_else_would_change)
    file.changes.size == 1 -> Strings.get(R.string.settingsfile_would_change_one)
    else -> Strings.get(R.string.settingsfile_would_change_many, file.changes.size)
}

@Composable
private fun Asking(file: SettingsFileUi, vm: MainViewModel, askForCallLog: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Said(askingWords(file))
    if (file.needsContacts) {
        SettingsGroup {
            row {
                SettingsRow(
                    title = stringResource(R.string.settingsfile_allow_your_call_log_and_contacts),
                    summary = stringResource(R.string.settingsfile_to_find_the_person, peopleInFile(file.left.people)),
                    icon = Icons.Filled.Person,
                    onClick = askForCallLog,
                    enabled = !file.working,
                )
            }
        }
    }
    if (file.changes.isNotEmpty()) {
        SettingsGroup {
            file.changes.forEach { change ->
                row(key = change.title) {
                    SettingsRow(
                        title = change.title,
                        summary = "${change.from} → ${change.to}" + change.note?.let { "\n$it" }.orEmpty(),
                        summaryColor = if (change.alarm) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    // Each by name, however many: a number is matched as Android matches a
    // caller's, and the user is the one who can tell who it should be.
    if (file.people.isNotEmpty()) {
        SettingsGroup(file.peopleLine) {
            file.people.forEachIndexed { i, person ->
                row(key = "$i ${person.name}") {
                    SettingsRow(
                        title = person.name,
                        summary = person.note,
                        leading = { CallerAvatar(caller = person.name, photo = null) },
                    )
                }
            }
        }
    }
    NotUsed(file.notUsed)
    if (file.changes.isEmpty()) {
        ButtonPair(listOf(Strings.get(R.string.settingsfile_cancel))) { _, modifier -> CancelButton(file, vm, modifier) }
    } else {
        ButtonPair(listOf(Strings.get(R.string.settingsfile_cancel), Strings.get(R.string.settingsfile_import))) { i, modifier ->
            if (i == 0) {
                CancelButton(file, vm, modifier)
            } else {
                Button(
                    onClick = { haptics.confirm(); vm.settingsFile.import() },
                    enabled = !file.working,
                    modifier = modifier,
                ) { ButtonLabel(Strings.get(R.string.settingsfile_import)) }
            }
        }
    }
}

@Composable
private fun CancelButton(file: SettingsFileUi, vm: MainViewModel, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    FilledTonalButton(
        onClick = { haptics.tap(); vm.settingsFile.cancel() },
        enabled = !file.working,
        modifier = modifier,
    ) { ButtonLabel(Strings.get(R.string.settingsfile_cancel)) }
}

private fun peopleInFile(people: Int): String =
    if (people == 1) Strings.get(R.string.settingsfile_the_person_in_the_file)
    else Strings.get(R.string.settingsfile_the_people_in_the_file, people)

@Composable
private fun Said(words: String) {
    Text(words, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun NotUsed(notUsed: List<String>) {
    notUsed.forEach { TipCard(it) }
}

@Composable
private fun Imported(state: UiState, vm: MainViewModel, askForCallLog: () -> Unit, pickFolder: (android.net.Uri?) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val answer by vm.answer.state.collectAsState()
    val file = state.settingsFile
    Said(
        when (file.imported) {
            // Not where some of the file was not used, or somebody in it is not
            // here: that is said below.
            0 -> if (file.notUsed.isEmpty() && file.left.missing.isEmpty()) Strings.get(R.string.settingsfile_nothing_to_change) else Strings.get(R.string.settingsfile_nothing_was_changed)
            1 -> Strings.get(R.string.settingsfile_one_setting_changed)
            else -> Strings.get(R.string.settingsfile_settings_changed, file.imported)
        },
    )
    NotUsed(file.notUsed)
    val left = leftToDo(file.left, state, answer)
    if (left.isNotEmpty()) {
        SettingsGroup(stringResource(R.string.settingsfile_left_to_do_here)) {
            left.forEach { line ->
                row(key = line.title) {
                    SettingsRow(
                        title = line.title,
                        summary = line.summary,
                        onClick = {
                            when (line.place) {
                                LeftToDo.Place.PERMISSIONS -> askForCallLog()
                                LeftToDo.Place.FOLDER -> pickFolder(vm.folderPickerStart())
                                LeftToDo.Place.HONOR_FOLDER -> pickFolder(FileNames.honorFolderUri)
                                LeftToDo.Place.WHOSE_CALLS -> vm.showScreen(Screen.WHOSE_CALLS)
                                LeftToDo.Place.MACHINE -> vm.showScreen(Screen.ANSWERING_MACHINE)
                                LeftToDo.Place.CALLER_NAMES -> vm.showScreen(Screen.MESSENGER_CALLS)
                                LeftToDo.Place.RECORD_BUTTON -> vm.showSettingsAt(SettingsSpot.RECORD_BUTTON)
                                LeftToDo.Place.START_WITHOUT_WIFI -> vm.showSettingsAt(SettingsSpot.START_WITHOUT_WIFI)
                                LeftToDo.Place.MONO -> vm.showSettingsAt(SettingsSpot.MONO)
                            }
                        },
                    )
                }
            }
        }
    }
    ButtonPair(listOf(Strings.get(R.string.settingsfile_done))) { _, modifier ->
        FilledTonalButton(onClick = { haptics.tap(); vm.settingsFile.cancel() }, modifier = modifier) { ButtonLabel(Strings.get(R.string.settingsfile_done)) }
    }
}
