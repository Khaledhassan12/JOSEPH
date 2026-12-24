package com.khaledhassan.joseph.ui

import android.content.Context
import com.khaledhassan.joseph.R
import com.khaledhassan.joseph.calls.CallLogLookup
import com.khaledhassan.joseph.calls.CallRules
import com.khaledhassan.joseph.capture.PhoneCallsSetting
import com.khaledhassan.joseph.capture.RecordingMode
import com.khaledhassan.joseph.language.Strings
import com.khaledhassan.joseph.recordings.FileNames
import com.khaledhassan.joseph.ui.SettingsFile.Outcome

/** One line of what an import would change; [alarm] in red. */
data class SettingsChange(
    val title: String,
    val from: String,
    val to: String,
    val note: String? = null,
    val alarm: Boolean = false,
)

/** Someone in the file, by the name in this phone's contacts - or, not among
 *  them, a number - with what else there is to say; or someone chosen here
 *  whom the file does not have. */
data class FilePerson(val name: String, val note: String? = null)

/** What a phone had that does not travel, by its [word] in the file: the
 *  user of the next one has it to do by hand. */
enum class ByHand(val word: String) {
    FOLDER("folder"),
    MACHINE("answering_machine"),
    RECORD_BUTTON("record_button"),
    CALLER_NAMES("caller_names"),
    START_WITHOUT_WIFI("start_without_wifi"),
    MONO("mono"),
}

/** What an import leaves to the user, as the file has it: which of it is
 *  still to do is [leftToDo]'s to say. */
data class LeftByHand(
    val had: Set<ByHand> = emptySet(),
    /** The rules ask for people, and none could be put in. */
    val nobodyChosen: Boolean = false,
    /** How many people the file has, and the numbers of those not among
     *  this phone's contacts. */
    val people: Int = 0,
    val missing: List<String> = emptyList(),
    /** The links to those chosen here once the import was done: the missing
     *  are in once as many others are. */
    val chosen: Set<String> = emptySet(),
)

/**
 * What a settings file comes to on this phone, worked out before anything is
 * changed: the lines the user is shown and the saves an import makes, from
 * one look, so that what is done is what was said.
 */
internal class SettingsPlan(
    val changes: List<SettingsChange>,
    /** What of the file cannot be used here, and why. */
    val notUsed: List<String>,
    /** The file's people wait for the contacts to be allowed. */
    val needsContacts: Boolean,
    /** And imported without them, what is said of it. */
    val withoutContacts: String?,
    val left: LeftByHand,
    val saves: List<(SettingsFile.Switches) -> Unit>,
    /** The rules to put in, and the people for them, if they change. */
    val rules: SettingsFile.Rules?,
    val people: List<ChosenPeople.Person>,
    /** Them, those not found and those no longer chosen, as shown, under
     *  what the list is for. */
    val peopleShown: List<FilePerson>,
    val peopleLine: String?,
) {
    companion object {
        /** Blocking: the contacts are asked about each number. */
        fun of(context: Context, file: SettingsFile.Contents): SettingsPlan {
            val changes = mutableListOf<SettingsChange>()
            val notUsed = mutableListOf<String>()
            val saves = mutableListOf<(SettingsFile.Switches) -> Unit>()
            var unusable = file.unknown
            for (setting in SettingsFile.SETTINGS) {
                val value = file.values[setting.name] ?: continue
                unusable += setting.leftOut(value)
                when (val outcome = setting.outcome(context, value)) {
                    Outcome.Unusable -> unusable++
                    Outcome.Same -> Unit
                    is Outcome.NotHere -> notUsed += outcome.why
                    is Outcome.Changes -> {
                        changes += outcome.change
                        saves += outcome.save
                    }
                }
            }
            val rules = file.rules?.let { rules(context, it, notForRecording(context, file)) } ?: RulesPlan()
            rules.change?.let { changes.add(0, it) }
            if (!rules.needsContacts) rules.held?.let { notUsed += it }
            if (unusable > 0) {
                notUsed += if (unusable == 1) {
                    Strings.get(R.string.settingsplan_one_setting_not_usable)
                } else {
                    Strings.get(R.string.settingsplan_settings_not_usable, unusable)
                }
            }
            return SettingsPlan(
                changes, notUsed, rules.needsContacts,
                withoutContacts = rules.held.takeIf { rules.needsContacts },
                left = LeftByHand(file.byHand, rules.held != null, file.rules?.people.orEmpty().size, rules.missing),
                saves = saves,
                rules = file.rules.takeIf { rules.change != null },
                people = rules.people,
                peopleShown = rules.shown,
                peopleLine = rules.line,
            )
        }
    }
}

/** Why the rules on whose calls to record decide only whom the answering
 *  machine answers once [file] is imported - phone calls switched off, or
 *  JemRec asking about each - or null where they decide the recording too. */
private fun notForRecording(context: Context, file: SettingsFile.Contents): String? {
    val mode = RecordingMode.entries.firstOrNull { it.name == file.values["recording_mode"] } ?: RecordingMode.of(context)
    val phoneCalls = file.values[PhoneCallsSetting.KEY] as? Boolean ?: PhoneCallsSetting.of(context)
    return when {
        !phoneCalls -> "while phone calls are not recorded"
        mode == RecordingMode.ON_DEMAND -> "while JemRec asks about each call"
        else -> null
    }
}

/** What the file's rules on whose calls to record come to here. */
private class RulesPlan(
    val change: SettingsChange? = null,
    val people: List<ChosenPeople.Person> = emptyList(),
    val shown: List<FilePerson> = emptyList(),
    val line: String? = null,
    val missing: List<String> = emptyList(),
    val needsContacts: Boolean = false,
    /** Why the file's rules do not go in, in words: this phone's stay. */
    val held: String? = null,
)

/** Said wherever the file's rules on whose calls to record are not used: with
 *  nothing said, an import that left them out read as one that had nothing to
 *  change (1.23's review). */
internal fun rulesHeld(why: String): String = Strings.get(R.string.settingsplan_rules_held, why)

/**
 * "Only these people" with nobody chosen records no contact at all, so rules
 * that ask for people go in with at least one of them, or not at all: the
 * file's choice, its other-numbers switch and its people together.
 */
private fun rules(context: Context, wanted: SettingsFile.Rules, notRecording: String?): RulesPlan {
    val now = SettingsFile.Rules(CallRules.contacts(context), CallRules.otherNumbers(context), null)
    if (!wanted.needsPeople) {
        val change = ruleChange(now, wanted, ChosenPeople.count(context), people = 0, notRecording)
        // All but nobody and all are one rule in two settings, in their words too.
        return RulesPlan(change.takeUnless { it.from == it.to })
    }
    if (wanted.people.isNullOrEmpty()) {
        val whom = when (wanted.leftOut) {
            0 -> Strings.get(R.string.settingsplan_file_has_nobody)
            1 -> Strings.get(R.string.settingsplan_contacts_unread_one)
            else -> Strings.get(R.string.settingsplan_contacts_unread_many, wanted.leftOut)
        }
        return RulesPlan(held = rulesHeld(whom))
    }
    if (!CallLogLookup.photosGranted(context)) {
        return RulesPlan(
            needsContacts = true,
            held = rulesHeld(Strings.get(R.string.settingsplan_allow_contacts_and_import)),
        )
    }
    val looked = ChosenPeople.find(context, wanted.people)
    val here = ChosenPeople.here(context)
    if (looked == null || here == null) {
        return RulesPlan(held = rulesHeld(Strings.get(R.string.settingsplan_contacts_did_not_answer)))
    }
    if (looked.found.isEmpty()) {
        val nobody = if (looked.missing.size == 1) {
            Strings.get(R.string.settingsplan_person_not_in_contacts)
        } else {
            Strings.get(R.string.settingsplan_none_in_contacts)
        }
        return RulesPlan(held = rulesHeld(nobody), missing = looked.missing)
    }
    val ids = looked.found.map { it.id }.toSet()
    if (wanted.contacts == now.contacts && wanted.others == now.others && here.map { it.id }.toSet() == ids) {
        return RulesPlan(missing = looked.missing)
    }
    // A number in no contact is one of the other numbers to the rules
    // (CallRules.keeps), whoever it is.
    val stranger = when {
        notRecording != null && wanted.others -> Strings.get(R.string.settingsplan_stranger_machine_answers)
        notRecording != null -> Strings.get(R.string.settingsplan_stranger_machine_does_not)
        wanted.others -> Strings.get(R.string.settingsplan_stranger_kept)
        else -> Strings.get(R.string.settingsplan_stranger_not_kept)
    }
    val shown = looked.found.map { FilePerson(it.name, looked.apart[it.id]?.let(::apart)) } +
        looked.missing.map { FilePerson(it, stranger) } +
        here.filterNot { it.id in ids }.map {
            FilePerson(it.name, Strings.get(R.string.settingsplan_chosen_here_not_in_file))
        }
    return RulesPlan(
        ruleChange(now, wanted, here.size, looked.found.size, notRecording), looked.found, shown,
        line = rulesListLine(rulesState(wanted, looked.found.size, recording = notRecording == null)),
        missing = looked.missing,
    )
}

/** Of someone found, whose contact here has not every number the file has for
 *  them - or is someone else, of the same landline. Calls with those numbers
 *  go by whoever has them here, a contact not chosen or the switch for other
 *  numbers, and the name alone would not say so. */
private fun apart(numbers: List<String>): String {
    val more = numbers.size - 1
    val which = numbers.first() + when (more) {
        0 -> ""
        1 -> Strings.get(R.string.settingsplan_and_one_more_number)
        else -> Strings.get(R.string.settingsplan_and_more_numbers, more)
    }
    return Strings.get(R.string.settingsplan_also_has_numbers, which)
}

/** [rules] with [chosen] people in their list, for Settings' own words of
 *  them: as if JemRec could tell who calls - what they are without that is in
 *  what is left to do. */
private fun rulesState(rules: SettingsFile.Rules, chosen: Int, recording: Boolean) = UiState(
    automatic = recording, canReadCallLog = true, canReadContacts = true,
    ruleContacts = rules.contacts, ruleOtherNumbers = rules.others,
    ruleChosen = List(chosen) { CallRules.Chosen("$it", "", null) },
)

private fun ruleChange(now: SettingsFile.Rules, wanted: SettingsFile.Rules, here: Int, people: Int, notRecording: String?): SettingsChange {
    // Settings says no more of the rules in Ask first, or with phone calls
    // off, than that they are not used for recording; what they are changed to is said all the same.
    fun words(rules: SettingsFile.Rules, chosen: Int) =
        rulesSummary(rulesState(rules, chosen, recording = notRecording == null)).let {
            if (it.nothing && notRecording != null) RulesSummary(Strings.get(R.string.settingsplan_nobody)) else it
        }
    val to = words(wanted, people)
    val from = words(now, here)
    return SettingsChange(
        Strings.get(R.string.settings_whose_calls_to_keep), from.text,
        // As many people, and not the same ones.
        if (wanted.needsPeople && to.text == from.text) {
            Strings.get(R.string.settingsplan_not_the_same_ones, to.text)
        } else {
            to.text
        },
        note = notRecording?.let { Strings.get(R.string.settingsplan_decides_only_whom_it, it) },
        alarm = to.nothing,
    )
}

/** As many numbers as a row's three lines have room for, and how many more. */
private const val NUMBERS_SHOWN = 2

private fun numbers(all: List<String>): String =
    all.take(NUMBERS_SHOWN).joinToString(", ") +
        if (all.size > NUMBERS_SHOWN) Strings.get(R.string.settingsplan_and_more, all.size - NUMBERS_SHOWN) else ""

/** One thing still to do by hand after an import, and where it is done. */
internal data class LeftToDo(val place: Place, val title: String, val summary: String) {
    enum class Place { FOLDER, HONOR_FOLDER, WHOSE_CALLS, MACHINE, RECORD_BUTTON, CALLER_NAMES, START_WITHOUT_WIFI, MONO, PERMISSIONS }
}

/**
 * What is still to do of [left], as the settings are now: a line goes once
 * its thing is done, wherever the user did it.
 */
internal fun leftToDo(left: LeftByHand, state: UiState, answer: AnswerUi): List<LeftToDo> = buildList {
    fun line(place: LeftToDo.Place, title: String, summary: String) = add(LeftToDo(place, title, summary))
    val honorNames = state.fileNames == FileNames.Format.HONOR
    if (!state.canReadCallLog || !state.canReadContacts) {
        val rulesSet = state.ruleContacts != CallRules.Contacts.ALL || !state.ruleOtherNumbers
        val waiting = listOfNotNull(
            Strings.get(R.string.settings_whose_calls_to_keep).takeIf { rulesSet || left.nobodyChosen },
            // A number is the call log's to give, a name too: the contacts
            // only add to it.
            Strings.get(R.string.settings_file_names).takeIf { state.fileNames != FileNames.Format.DATE && !state.canReadCallLog },
            Strings.get(R.string.settingsplan_the_answering_machine).takeIf {
                (answer.enabled || ByHand.MACHINE in left.had) && strangersSummary(answer, state).problem
            },
        )
        if (waiting.isNotEmpty()) {
            val need = if (waiting.size == 1 && waiting[0] != Strings.get(R.string.settings_file_names)) {
                R.string.settingsplan_what_waits_needs_them
            } else {
                R.string.settingsplan_what_waits_need_them
            }
            val whatWaits = listOf(waiting.dropLast(1).joinToString(", "), waiting.last())
                .filter(String::isNotEmpty).joinToString(" and ")
            line(
                LeftToDo.Place.PERMISSIONS,
                Strings.get(R.string.settingsfile_allow_your_call_log_and_contacts),
                Strings.get(need, whatWaits).replaceFirstChar(Char::uppercase),
            )
        }
    }
    if (honorNames && state.honorDialer && !state.inHonorFolder) {
        line(
            LeftToDo.Place.HONOR_FOLDER,
            Strings.get(R.string.settingsplan_choose_honor_folder, FileNames.HONOR_FOLDER),
            Strings.get(R.string.settingsplan_honor_folder_only),
        )
    } else if (ByHand.FOLDER in left.had && state.usingDefaultFolder) {
        line(
            LeftToDo.Place.FOLDER,
            Strings.get(R.string.settingsplan_choose_folder),
            Strings.get(R.string.settingsplan_until_then_standard_folder),
        )
    }
    val peopleIn = SettingsFile.needsPeople(state.ruleContacts) && state.ruleChosen.isNotEmpty()
    if (left.nobodyChosen && left.missing.isEmpty() && !peopleIn) {
        line(
            LeftToDo.Place.WHOSE_CALLS,
            Strings.get(R.string.settingsplan_choose_people),
            Strings.get(R.string.settingsplan_until_then_unchanged),
        )
    }
    if (left.missing.isNotEmpty() && state.ruleChosen.count { it.key !in left.chosen } < left.missing.size) {
        line(
            LeftToDo.Place.WHOSE_CALLS,
            if (left.missing.size == 1) {
                Strings.get(R.string.settingsplan_add_one_person)
            } else {
                Strings.get(R.string.settingsplan_add_people, left.missing.size)
            },
            Strings.get(R.string.settingsplan_then_choose_them, numbers(left.missing)),
        )
    }
    if (ByHand.MACHINE in left.had && !answer.enabled) {
        line(
            LeftToDo.Place.MACHINE, Strings.get(R.string.settingsplan_turn_on_machine),
            if (answer.greetingSeconds == null) {
                Strings.get(R.string.settingsplan_record_greeting_or_file)
            } else {
                Strings.get(R.string.settingsplan_greeting_here)
            },
        )
    }
    if (ByHand.RECORD_BUTTON in left.had && !state.callButton && !state.automatic) {
        line(
            LeftToDo.Place.RECORD_BUTTON,
            Strings.get(R.string.settingsplan_turn_on_record_button),
            Strings.get(R.string.settingsplan_android_must_allow),
        )
    }
    if (ByHand.CALLER_NAMES in left.had && !state.voipNames && state.voipSupported && state.voipEnabled.isNotEmpty() && state.voipInstalled.isNotEmpty()) {
        line(
            LeftToDo.Place.CALLER_NAMES,
            Strings.get(R.string.settingsplan_turn_on_caller_names),
            Strings.get(R.string.settingsplan_for_messenger_calls_allow),
        )
    }
    if (ByHand.START_WITHOUT_WIFI in left.had && !state.startWithoutWifi) {
        line(
            LeftToDo.Place.START_WITHOUT_WIFI,
            Strings.get(R.string.settingsplan_turn_on_start_without_wifi),
            Strings.get(R.string.settingsplan_port_open_to_any_network),
        )
    }
    if (ByHand.MONO in left.had && !state.monoCalls) {
        line(
            LeftToDo.Place.MONO,
            Strings.get(R.string.settingsplan_mono_if_needed),
            Strings.get(R.string.settingsplan_mono_if_only_your_voice),
        )
    }
}
