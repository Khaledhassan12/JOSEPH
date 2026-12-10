"""Holds .github/workflows/emulator.yml to the script it runs.

The workflow is the only place the checks run without a person typing the
command, so what it names has to be what the script knows: the AVDs it makes
are read by name for their Android version (AVDS, SDK_OF), and a name that
drifts - or an image whose version is not the one that name means - would run
the checks on a phone they were not picked for, or fail on a name the script
has never heard of. Standard library only, like the rest of tools/tests.
"""
import importlib.util
import os
import re
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
WORKFLOW = os.path.join(ROOT, ".github", "workflows", "emulator.yml")

spec = importlib.util.spec_from_file_location("emulator_checks", os.path.join(ROOT, "tools", "emulator_checks.py"))
ec = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ec)


def workflow():
    with open(WORKFLOW) as f:
        return f.read()


def made_avds(text):
    """Every AVD the workflow makes, as (name, image): the pairs it names to
    the loop that creates them, `jemrec-api31-0.14:android-31`."""
    return re.findall(r"(jemrec-[a-z0-9.\-]+):(android-[0-9.]+)", text)


class TheWorkflowItself(unittest.TestCase):
    def test_it_runs_the_checks_and_not_only_their_decisions(self):
        # The gap this workflow closes (2026-12-08): CI ran the script's own
        # tests, which boot nothing, and no job ever ran the checks.
        self.assertIn("python3 tools/emulator_checks.py", workflow())

    def test_the_emulator_is_hardware_accelerated(self):
        # Without the udev rule the emulator falls back to software emulation
        # and says nothing: every check then times out, and the run proves
        # nothing about the phone (GitHub's changelog, 2024-04-02).
        text = workflow()
        self.assertIn('KERNEL=="kvm"', text)
        self.assertIn("/dev/kvm", text)


class TheAvdsItMakes(unittest.TestCase):
    def setUp(self):
        self.avds = made_avds(workflow())

    def test_every_avd_is_one_the_script_knows(self):
        known = set(ec.AVDS.values())
        named = {name for name, _ in self.avds}
        self.assertTrue(named, "the workflow makes no AVD")
        self.assertEqual(set(), named - known,
                         f"AVDs the script does not know: {sorted(named - known)}; it knows {sorted(known)}")

    def test_each_image_is_the_android_version_that_name_means(self):
        for name, image in self.avds:
            sdk = ec.SDK_OF[name]
            self.assertTrue(image == f"android-{sdk}" or image.startswith(f"android-{sdk}."),
                            f"{name} is Android {sdk} to the script, made from {image}")

    def test_the_changed_run_is_what_the_script_picks(self):
        # Which versions a change takes is the script's decision (spread,
        # pick), read from the change itself: the workflow asks for --changed
        # with the commit main moved from, and does not name versions of its
        # own. A change the script takes every check for - itself, the build,
        # a manifest - is capped to the core here, because every check on
        # every version is the weekly run's job and hours of a merge's time.
        text = workflow()
        changed = text.split("\n  changed:")[1].split("\n  full:")[0]
        self.assertIn('--changed "$BASE"', changed)
        self.assertIn("python3 tools/emulator_checks.py --core", changed)
        # The base a push is read against is the commit main moved from: read
        # against main's tip it is the commit itself, and every change would
        # fall back to the core checks.
        self.assertIn("github.event.before", changed)

    def test_the_notice_stills_are_a_record_and_not_a_gate(self):
        # A photograph of the real notice is worth having and worth nothing as
        # a merge gate: the step is continue-on-error, so a picture that cannot
        # be taken - an emulator that will not boot, a shade that will not open
        # - is said in the log and the job goes on. It boots a phone of its own,
        # so it is taken only where a change can move the notice.
        changed = workflow().split("\n  changed:")[1].split("\n  full:")[0]
        self.assertIn("tools/emulator_checks.py --stills", changed)
        step = changed.split("- name: The standing notice, in the shade")[1].split("- name:")[0]
        self.assertIn("continue-on-error: true", step)
        self.assertIn("ReadyService", step)

    def test_the_full_run_covers_every_version_once(self):
        # --full is every check on every version the script can run: a matrix
        # that leaves one out is a full run that is not one, and a version
        # named twice is a job wasted.
        matrix = re.search(r"matrix:\s*\n(.*?)\n\s{4}steps:", workflow(), re.S)
        self.assertIsNotNone(matrix, "no matrix in the workflow")
        text = matrix.group(1)
        sdk_lists = re.findall(r'"([^"]*jemrec[^"]*)"', text)
        self.assertTrue(sdk_lists, "the matrix names no AVDs")
        sdks = []
        for line in sdk_lists:
            for name, _ in made_avds(line):
                sdks.append(ec.SDK_OF[name])
        self.assertEqual(sorted(ec.SDKS), sorted(sdks),
                         f"the full matrix covers {sorted(sdks)}, not {sorted(ec.SDKS)}")


if __name__ == "__main__":
    unittest.main()
