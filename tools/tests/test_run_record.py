"""What a run leaves as data, and the clock a hung check is stopped by.

A run's failures were read off two AVD logs, a version apart, and a check
that failed on both versions read as two separate lines of two logs. The run
now writes each AVD's own record (<avd>.json) and the run's (summary.json),
so the workflow, a later flake count or a person reads one table. And a check
that hung was left to the AVD's own timer, which kills the process: nothing
of it reached the summary, the evidence or the history. Standard library
only, like the rest of tools/tests.
"""
import contextlib
import importlib.util
import io
import json
import os
import signal
import tempfile
import time
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))

spec = importlib.util.spec_from_file_location("emulator_checks", os.path.join(ROOT, "tools", "emulator_checks.py"))
ec = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ec)


def a_check(name, status="PASS", message="", fault=None, seconds=12.0, tries=1):
    """One check's tries as _tries records them: the first try, then a rerun
    after an emulator fault where [tries] is 2."""
    ended = dict(status=status, fault=fault, seconds=seconds, message=message)
    if tries > 1:
        return dict(name=name, tries=[dict(status="EMU", fault="radio_race", seconds=seconds, message=""), ended])
    return dict(name=name, tries=[ended])


class TheRunsOwnRecord(unittest.TestCase):
    def setUp(self):
        self.folder = tempfile.mkdtemp()
        self.was = ec.RUN_DIR
        ec.RUN_DIR = self.folder

    def tearDown(self):
        ec.RUN_DIR = self.was

    def a_run(self, avd, sdk, checks):
        with open(os.path.join(self.folder, f"{avd}.json"), "w") as out:
            json.dump(dict(avd=avd, sdk=sdk, apk="app-debug.apk", passed=True, checks=checks), out)

    def summary(self):
        said = io.StringIO()
        with contextlib.redirect_stdout(said):
            ec.keep_the_summary(self.folder, ["jemrec-api31-0.14", "jemrec-api37.2"])
        with open(os.path.join(self.folder, "summary.json")) as kept:
            return said.getvalue(), json.load(kept)

    def test_a_failure_names_the_check_the_version_and_why(self):
        # The one line a person needs, and the one a later tool reads: the
        # check, the Android version it failed on, and its own message - not
        # "exit 1" and a log to search.
        self.a_run("jemrec-api31-0.14", "31", [a_check("ringing", "FAIL", "no call was listed on the Calls screen")])
        self.a_run("jemrec-api37.2", "37", [a_check("ringing", "FAIL", "no call was listed on the Calls screen")])
        said, record = self.summary()
        self.assertIn("FAILED  ringing  on Android 31: no call was listed on the Calls screen", said)
        self.assertIn("FAILED  ringing  on Android 37: no call was listed on the Calls screen", said)
        self.assertEqual([(f["check"], f["sdk"]) for f in record["failed"]], [("ringing", "31"), ("ringing", "37")])

    def test_a_check_that_needed_a_second_try_is_said_apart(self):
        # Passed on its rerun after an emulator fault: not a failure, and not
        # silence either - a check that needs a rerun every run is the flake
        # the history is kept for (remember).
        self.a_run("jemrec-api31-0.14", "31", [a_check("succession", tries=2),
                                               a_check("ringing")])
        said, record = self.summary()
        self.assertEqual(record["failed"], [])
        self.assertIn("every check passed on every version it ran on", said)
        self.assertIn("passed on try 2  succession  on Android 31", said)
        self.assertEqual([entry["check"] for entry in record["second_tries"]], ["succession"])

    def test_a_version_that_left_no_record_is_not_read_as_a_pass(self):
        # A run killed by its own timer writes no record: the summary says so
        # by leaving it out of the versions it read, rather than counting the
        # silence as a pass.
        self.a_run("jemrec-api31-0.14", "31", [a_check("ringing")])
        said, record = self.summary()
        self.assertEqual([entry["avd"] for entry in record["avds"]], ["jemrec-api31-0.14"])
        self.assertIn("every check passed", said)


class TheChecksClock(unittest.TestCase):
    def test_a_hung_check_is_stopped_and_named(self):
        # Under the AVD's own timer a hung check killed the process and said
        # nothing of which check it was; this raises inside the check, so its
        # traceback is where it hung and its cleanup runs as for any failure.
        was = ec.CHECK_TIMEOUT_S
        ec.CHECK_TIMEOUT_S = 1
        try:
            began = time.monotonic()
            with self.assertRaises(TimeoutError) as caught:
                with ec.check_clock("power_cut"):
                    time.sleep(10)
            self.assertLess(time.monotonic() - began, 5, "the clock did not ring")
            self.assertIn("power_cut ran longer than", str(caught.exception))
        finally:
            ec.CHECK_TIMEOUT_S = was

    def test_the_clock_is_off_after_the_check(self):
        # One check's clock must not ring during the next: the handler put
        # back and the timer cancelled, whatever the check did.
        before = signal.getsignal(signal.SIGALRM)
        with ec.check_clock("ringing"):
            pass
        self.assertEqual(signal.getsignal(signal.SIGALRM), before)
        self.assertEqual(signal.getitimer(signal.ITIMER_REAL)[0], 0.0)

    def test_a_check_that_fails_is_not_held_by_its_clock(self):
        with self.assertRaises(ValueError):
            with ec.check_clock("ringing"):
                raise ValueError("the Calls screen had no call on it")
        self.assertEqual(signal.getitimer(signal.ITIMER_REAL)[0], 0.0)


if __name__ == "__main__":
    unittest.main()
