p = 'app/src/main/java/com/khaledhassan/joseph/ui/SettingsFile.kt'
s = open(p).read()

pairs = [
# the "Section: row" way the answering machine's settings are named
('''    /** What a rule that removes more than the one here does. */
    private const val TO_THE_TRASH = "here go to Recently deleted for ${Trash.DAYS} days. Kept ones stay"''',
 '''    /** What a rule that removes more than the one here does: "Older ones
     *  here go to Recently deleted for 30 days. Kept ones stay". */
    private val TO_THE_TRASH: String get() = Strings.get(R.string.settingsfile_to_the_trash, Trash.DAYS)

    /** The answering machine's rows, named as Settings names the screen they
     *  are on and the row itself: "Answering machine: Answer after". */
    private fun section(row: Int): String =
        Strings.get(R.string.settingsfile_section_row, Strings.get(R.string.settings_answering_machine), Strings.get(row))'''),
# titles
('''        choice<RecordingMode>("recording_mode", "Automatic recording", RecordingMode::of, { _, mode -> if (mode == RecordingMode.AUTOMATIC) "On" else "Off" }) {''',
 '''        choice<RecordingMode>(
            "recording_mode", Strings.get(R.string.settings_record_every_call), RecordingMode::of,
            { _, mode -> if (mode == RecordingMode.AUTOMATIC) Strings.get(R.string.settingsfile_on) else Strings.get(R.string.settings_off) },
        ) {'''),
('''        number("answer_delay_s", "Answering machine: Answer after", AnsweringMachine.DELAYS, AnsweringMachine::delay, { "$it seconds" }) {''',
 '''        number("answer_delay_s", section(R.string.answeringmachine_answer_after), AnsweringMachine.DELAYS, AnsweringMachine::delay, {
            Strings.plural(R.plurals.count_seconds, it, it)
        }) {'''),
('''        switch("answer_dnd_short", "Answering machine: With Do Not Disturb on", AnsweringMachine::dndShort, ::afterRings) {''',
 '''        switch("answer_dnd_short", section(R.string.answeringmachine_with_do_not_disturb_on), AnsweringMachine::dndShort, ::afterRings) {'''),
('''        switch("answer_strangers_at_once", "Answering machine: Numbers not in your contacts", AnsweringMachine::strangersAtOnce, ::strangersAnswered) {''',
 '''        switch(
            "answer_strangers_at_once", section(R.string.settingsfile_numbers_not_in_your_contacts),
            AnsweringMachine::strangersAtOnce, ::strangersAnswered,
        ) {'''),
('''        number("answer_longest_s", "Answering machine: Longest message", AnsweringMachine.LONGEST, AnsweringMachine::longest, ::longestMessage) {''',
 '''        number(
            "answer_longest_s", section(R.string.answeringmachine_longest_message),
            AnsweringMachine.LONGEST, AnsweringMachine::longest, ::longestMessage,
        ) {'''),
('''        switch("answer_beep", "Answering machine: Beep after your greeting", AnsweringMachine::beep) { answer.setBeep(it) },''',
 '''        switch(
            "answer_beep", section(R.string.answeringmachine_beep_after_your_greeting),
            AnsweringMachine::beep,
        ) { answer.setBeep(it) },'''),
('''            "voip_apps", "Messenger calls",''',
 '''            "voip_apps", Strings.get(R.string.settings_messenger_calls),'''),
('''            notHere = { context, apps -> if (apps.isEmpty() || VoipApps.supported(context)) null else "Messenger calls: recording them needs Android 14 or later" },''',
 '''            notHere = { context, apps ->
                if (apps.isEmpty() || VoipApps.supported(context)) null else Strings.get(R.string.settingsfile_messenger_needs_android_14)
            },'''),
('''            "call_tracking", "Exact call tracking", CallTracking::enabled,
            note = { context, _, on -> if (!on && AnsweringMachine.enabled(context)) "The answering machine goes off with it" else null },''',
 '''            "call_tracking", Strings.get(R.string.settings_exact_call_tracking), CallTracking::enabled,
            note = { context, _, on ->
                if (!on && AnsweringMachine.enabled(context)) Strings.get(R.string.settingsfile_machine_goes_off) else null
            },'''),
('''        choice<Look>("look", "Theme", { Looks.choice(it).look }, { _, look -> lookName(look) }) { settings.setLook(it) },''',
 '''        choice<Look>("look", Strings.get(R.string.settings_theme), { Looks.choice(it).look }, { _, look -> lookName(look) }) {
            settings.setLook(it)
        },'''),
('''        choice<LightDark>("light_dark", "Light or dark", { Looks.choice(it).lightDark }, { _, choice -> lightDarkSummary(choice).replaceFirstChar(Char::uppercase) }) {''',
 '''        choice<LightDark>(
            "light_dark", Strings.get(R.string.settingsfile_light_or_dark), { Looks.choice(it).lightDark },
            { _, choice -> lightDarkSummary(choice).replaceFirstChar(Char::uppercase) },
        ) {'''),
('''            "play_through", "Play recordings",''',
 '''            "play_through", Strings.get(R.string.settings_play_recordings),'''),
('''                if (choice == PlayThrough.LOUDSPEAKER_AND_EAR || EarWatch.hasEarpiece(context)) null else "Play recordings: this phone has no earpiece"''',
 '''                if (choice == PlayThrough.LOUDSPEAKER_AND_EAR || EarWatch.hasEarpiece(context)) {
                    null
                } else {
                    Strings.get(R.string.settingsfile_no_earpiece)
                }'''),
('''        switch("both_ears", "Both sides in both ears", BothEarsSetting::of) { settings.setBothEars(it) },''',
 '''        switch("both_ears", Strings.get(R.string.settings_both_sides_in_both_ears), BothEarsSetting::of) { settings.setBothEars(it) },'''),
('''            "file_names", "File names", FileNames::format, { _, format -> fileNamesLabel(format) },''',
 '''            "file_names", Strings.get(R.string.settings_file_names), FileNames::format, { _, format -> fileNamesLabel(format) },'''),
('''                if (format != FileNames.Format.HONOR || FileNames.honorDialer(context)) null else "File names: this phone has no Honor Phone app"''',
 '''                if (format != FileNames.Format.HONOR || FileNames.honorDialer(context)) {
                    null
                } else {
                    Strings.get(R.string.settingsfile_no_honor_app)
                }'''),
('''        choice<RecordingQuality>("recording_quality", "Quality", QualitySetting::of, { _, quality -> qualityLabel(quality) }) {''',
 '''        choice<RecordingQuality>(
            "recording_quality", Strings.get(R.string.settings_quality), QualitySetting::of,
            { _, quality -> qualityLabel(quality) },
        ) {'''),
('''            "auto_delete_after_days", "Auto-delete old recordings", Retention.AGE_CHOICES, Retention::maxAgeDays, ::oldSummary,
            note = { _, now, wanted -> if (wanted != 0 && (now == 0 || wanted < now)) "Older ones $TO_THE_TRASH" else null },''',
 '''            "auto_delete_after_days", Strings.get(R.string.settings_auto_delete_old_recordings),
            Retention.AGE_CHOICES, Retention::maxAgeDays, ::oldSummary,
            note = { _, now, wanted ->
                if (wanted != 0 && (now == 0 || wanted < now)) Strings.get(R.string.settingsfile_older_ones, TO_THE_TRASH) else null
            },'''),
('''            "auto_delete_shorter_than", "Auto-delete short calls", Retention.SHORT_CHOICES, Retention::minSeconds, ::shortSummary,
            note = { _, now, wanted -> if (wanted > now) "Shorter ones $TO_THE_TRASH" else null },''',
 '''            "auto_delete_shorter_than", Strings.get(R.string.settings_auto_delete_short_calls),
            Retention.SHORT_CHOICES, Retention::minSeconds, ::shortSummary,
            note = { _, now, wanted ->
                if (wanted > now) Strings.get(R.string.settingsfile_shorter_ones, TO_THE_TRASH) else null
            },'''),
('''        switch("after_call_notice", "Show each call when it ends", AfterCall::enabled) { settings.setAfterCallNotice(it) },''',
 '''        switch("after_call_notice", Strings.get(R.string.settings_show_each_call_when_it_ends), AfterCall::enabled) {
            settings.setAfterCallNotice(it)
        },'''),
('''        choice<OffMode>("off_mode", "When JemRec is off", DebugSwitchesOff::mode, { _, mode -> offModeTitle(mode) }) { recorder.setOffMode(it) },''',
 '''        choice<OffMode>(
            "off_mode", Strings.get(R.string.settings_when_joseph_is_off), DebugSwitchesOff::mode,
            { _, mode -> offModeTitle(mode) },
        ) { recorder.setOffMode(it) },'''),
('''        switch("off_reminder", "Remind me when JemRec is left off", OffReminder::enabled) { recorder.setOffReminder(it) },''',
 '''        switch("off_reminder", Strings.get(R.string.offreminder_remind_me), OffReminder::enabled) { recorder.setOffReminder(it) },'''),
# value words
('''    private fun afterRings(short: Boolean): String =
        if (short) "After 2 rings (about ${AnsweringMachine.DND_DELAY} seconds)" else "The same delay"

    private fun strangersAnswered(atOnce: Boolean): String = if (atOnce) "At once" else "The same delay"

    private fun longestMessage(seconds: Int): String = when {
        seconds == AnsweringMachine.NO_LIMIT -> "No limit"
        seconds % 60 == 0 -> if (seconds == 60) "1 minute" else "${seconds / 60} minutes"
        else -> "$seconds seconds"
    }''',
 '''    private fun afterRings(short: Boolean): String = if (short) {
        Strings.get(R.string.answeringmachine_after_2_rings_about_seconds, AnsweringMachine.DND_DELAY)
    } else {
        Strings.get(R.string.answeringmachine_the_same_delay)
    }

    private fun strangersAnswered(atOnce: Boolean): String =
        if (atOnce) Strings.get(R.string.settingsfile_at_once) else Strings.get(R.string.answeringmachine_the_same_delay)

    private fun longestMessage(seconds: Int): String = when {
        seconds == AnsweringMachine.NO_LIMIT -> Strings.get(R.string.answeringmachine_no_limit_2)
        seconds % 60 == 0 -> Strings.plural(R.plurals.count_minutes, seconds / 60, seconds / 60)
        else -> Strings.plural(R.plurals.count_seconds, seconds, seconds)
    }'''),
]

for a, b in pairs:
    assert a in s, a[:70]
    s = s.replace(a, b)

if 'import com.khaledhassan.joseph.language.Strings' not in s:
    s = s.replace('import com.khaledhassan.joseph.calls.CallRules',
                  'import com.khaledhassan.joseph.R\nimport com.khaledhassan.joseph.calls.CallRules', 1)
    s = s.replace('import com.khaledhassan.joseph.recordings.FileNames',
                  'import com.khaledhassan.joseph.language.Strings\nimport com.khaledhassan.joseph.recordings.FileNames', 1)

open(p, 'w').write(s)
print('JemRec left:', s.count('JemRec'), 'R.string refs:', s.count('R.string.'))
