p = 'app/src/main/java/com/khaledhassan/joseph/ui/SettingsFile.kt'
s = open(p).read()
s = s.replace('private const val APP_NAME = "JemRec"', 'private const val APP_NAME = "Joseph"')
open(p, 'w').write(s)

p = 'app/src/test/java/com/khaledhassan/joseph/ui/SettingsFileTest.kt'
t = open(p).read()
t = t.replace('assertEquals(Read.Newer, SettingsFile.read("""{"app":"JemRec","format":99}"""))',
              'assertEquals(Read.Newer, SettingsFile.read("""{"app":"Joseph","format":99}"""))')
open(p, 'w').write(t)

p = 'app/src/test/java/com/khaledhassan/joseph/ui/SettingsImportTest.kt'
t = open(p).read()
t = t.replace('emptyList<List<String>>() to "the file has nobody JemRec can look for"',
              'emptyList<List<String>>() to Strings.get(R.string.settingsplan_file_has_nobody)')
t = t.replace('assertEquals(listOf("Whose calls to record stays as it was here: $why"), ui.notUsed)',
              'assertEquals(listOf(Strings.get(R.string.settingsplan_rules_held, why)), ui.notUsed)')
t = t.replace('assertEquals(listOf("Whose calls to record stays as it was here: none of the people in the file are in your contacts"), ui.notUsed)',
              'assertEquals(\n            listOf(Strings.get(R.string.settingsplan_rules_held, Strings.get(R.string.settingsplan_none_in_contacts))),\n            ui.notUsed,\n        )')
t = t.replace('listOf("Whose calls to record stays as it was here: JemRec could not read the contacts when it made the file, so the person chosen then is not in it"),',
              'listOf(Strings.get(R.string.settingsplan_rules_held, Strings.get(R.string.settingsplan_contacts_unread_one))),')
t = t.replace('listOf("Whose calls to record stays as it was here: JemRec could not read your contacts. Allow them and import the file again"), ui.notUsed,',
              'listOf(Strings.get(R.string.settingsplan_rules_held, Strings.get(R.string.settingsplan_allow_contacts_and_import))), ui.notUsed,')
t = t.replace('                "2 settings in the file are not ones this version of JemRec can use",',
              '                Strings.get(R.string.settingsplan_settings_not_usable, 2),')
t = t.replace('assertEquals(listOf("1 setting in the file is not one this version of JemRec can use"), ui.notUsed)',
              'assertEquals(listOf(Strings.get(R.string.settingsplan_one_setting_not_usable)), ui.notUsed)')
t = t.replace('document.file.writeText("""{"app":"JemRec","format":2,"settings":{}}""")',
              'document.file.writeText("""{"app":"Joseph","format":2,"settings":{}}""")')
t = t.replace('assertEquals("A newer JemRec made that file. Update JemRec on this phone first", problem())',
              'assertEquals(Strings.get(R.string.settingsfile_a_newer_joseph_made_that_file), problem())')
open(p, 'w').write(t)

p = 'app/src/test/java/com/khaledhassan/joseph/ui/screens/BehaviourTest.kt'
t = open(p).read()
t = t.replace('compose.onNodeWithText("after your greeting before JemRec hangs up", substring = true).assertExists()',
              'compose.onNodeWithText("after your greeting before Joseph hangs up", substring = true).assertExists()')
open(p, 'w').write(t)
print('done')
