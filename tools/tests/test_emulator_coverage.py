"""A screen a person opens is reached by a check, not by a catch-all.

`FILE_TAGS` maps a changed file to the checks a run takes for it. A screen
with no entry of its own fell to `ui/*` - the screens' checks, which open the
list and the deck - so a new screen could ship with nothing that ever opened
it, and the gate would still have run. Each screen, sheet and dialog has an
entry of its own now, and this holds every one of them to it: add
`ui/NewFeatureScreen.kt` and the run here fails until the entry naming the
checks that reach it is written.

And the `settings` tag is held to the checks that open the Settings screen:
it is narrower than `screens` on purpose, and a check added to it that never
opens Settings would quietly widen it back.
"""
import fnmatch
import importlib.util
import os
import re
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
UI = os.path.join(ROOT, "app", "src", "main", "java", "com", "khaledhassan", "joseph", "ui")
CATCH_ALL = "app/src/main/java/com/khaledhassan/joseph/ui/*"

spec = importlib.util.spec_from_file_location("emulator_checks", os.path.join(ROOT, "tools", "emulator_checks.py"))
ec = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ec)


def screens():
    """Every file in ui/ that draws something a person opens: a screen, a
    sheet, a dialog."""
    return sorted(f"app/src/main/java/com/khaledhassan/joseph/ui/{name}"
                  for name in os.listdir(UI)
                  if re.search(r"(Screen|Sheet|Sheets|Dialog)\.kt$", name))


def own_entries(path):
    """The FILE_TAGS entries that name [path] other than the catch-all."""
    return [pattern for pattern, _ in ec.FILE_TAGS
            if pattern != CATCH_ALL and fnmatch.fnmatchcase(path, pattern)]


class EveryScreenIsReached(unittest.TestCase):
    def test_every_screen_has_an_entry_of_its_own(self):
        # The list is read from the app, so a screen added to it is held to
        # this before any check of it is written.
        missing = [path for path in screens() if not own_entries(path)]
        self.assertEqual(missing, [], f"no FILE_TAGS entry of their own: {missing}")

    def test_a_new_screen_with_no_entry_is_caught(self):
        # The teeth, on a name the app does not have: this is what the test
        # above does to a screen that arrives without its entry.
        made_up = "app/src/main/java/com/khaledhassan/joseph/ui/NewFeatureScreen.kt"
        self.assertEqual(own_entries(made_up), [])
        self.assertEqual(ec.tags_of(made_up), ("screens",))  # the catch-all's


class TheSettingsTagIsTheSettingsScreen(unittest.TestCase):
    def a_checks_source(self, name):
        with open(os.path.join(ROOT, "tools", "emulator_checks.py"), encoding="utf-8") as kept:
            whole = kept.read()
        found = re.search(rf"\ndef {name}\(.*?\n(?=\ndef |\n# )", whole, re.S)
        self.assertIsNotNone(found, f"{name} not found in the script")
        return found.group(0)

    def test_every_check_in_it_opens_settings(self):
        for name in ec.TAGS["settings"]:
            with self.subTest(check=name):
                source = self.a_checks_source(name)
                self.assertTrue("open_settings_row(" in source or '"Settings"' in source,
                                f"{name} is tagged for the Settings screen and never opens it")

    def test_it_names_checks_that_exist(self):
        names = {check.__name__ for check in ec.CHECKS}
        self.assertEqual([name for name in ec.TAGS["settings"] if name not in names], [])

    def test_a_change_to_the_settings_screen_takes_it(self):
        picked, platform, why = ec.pick(["app/src/main/java/com/khaledhassan/joseph/ui/SettingsScreen.kt"])
        self.assertIn("settings", why[0])
        for name in ec.TAGS["settings"]:
            self.assertIn(name, picked)
        self.assertFalse(platform, "the Settings screen takes the two AVDs, not the six")


if __name__ == "__main__":
    unittest.main()
