"""tools/green_full_run.py: the run a release may take as its proof instead of
asking for another full matrix - the emulator workflow, on that exact commit,
dispatched or pushed, within 24 hours, with a green full job for each of the
three blocking images - and the three answers a caller has to tell apart:
"green", "waiting" (the run is under way and carries all three), and nothing,
which is either "there is none" (1) or "could not tell" (3, 2026-12-11).

The CLI half runs against a stand-in gh on PATH, as test_released.py does.
"""
import importlib.util
import json
import os
import stat
import subprocess
import sys
import tempfile
import time
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
SCRIPT = HERE.parent / "green_full_run.py"

spec = importlib.util.spec_from_file_location("green_full_run", SCRIPT)
gfr = importlib.util.module_from_spec(spec)
spec.loader.exec_module(gfr)

NOW = 1765470000.0  # 2026-12-11T15:00:00Z, the day this was written
THREE = ["jemrec-api31-0.14", "jemrec-api34", "jemrec-api35"]


def at(hours_ago, base=NOW):
    import time as _time
    return _time.strftime("%Y-%m-%dT%H:%M:%SZ", _time.gmtime(base - hours_ago * 3600))


def run(id=1, event="workflow_dispatch", status="completed", conclusion="success", hours_ago=2, base=NOW):
    """A run as the API writes it. [base] is NOW for the unit tests, and the
    clock for the CLI tests, which run in another process."""
    return dict(id=id, event=event, status=status, conclusion=conclusion, created_at=at(hours_ago, base),
                html_url=f"https://github.com/o/r/actions/runs/{id}")


def jobs(avds=THREE, conclusion="success", status="completed"):
    made = [dict(name="changed", status=status, conclusion=conclusion)]
    images = {"jemrec-api31-0.14": "android-31", "jemrec-api34": "android-34", "jemrec-api35": "android-35"}
    for avd in avds:
        made.append(dict(name=f"full ({avd}:{images[avd]})", status=status, conclusion=conclusion))
    return made


class WhatCounts(unittest.TestCase):
    def judge(self, one, its_jobs=None):
        return gfr.judge(one, jobs() if its_jobs is None else its_jobs, NOW)

    def test_a_green_dispatch_with_the_three_blocking_images_is_the_proof(self):
        self.assertEqual(self.judge(run()), ("green", ""))

    def test_a_push_run_that_ran_the_three_counts_too(self):
        self.assertEqual(self.judge(run(event="push")), ("green", ""))

    def test_a_pull_request_run_is_not(self):
        kind, why = self.judge(run(event="pull_request"))
        self.assertIsNone(kind)
        self.assertIn("pull_request", why)

    def test_a_red_run_is_not(self):
        kind, why = self.judge(run(conclusion="failure"))
        self.assertIsNone(kind)
        self.assertIn("failure", why)

    def test_a_run_past_the_24_hours_is_not(self):
        self.assertEqual(self.judge(run(hours_ago=23))[0], "green")
        kind, why = self.judge(run(hours_ago=25))
        self.assertIsNone(kind)
        self.assertIn("24-hour window", why)

    def test_a_push_run_with_only_the_changed_job_is_not(self):
        # Every push to main runs the changed job and no full job at all, so a
        # green push run alone never proves a release.
        kind, why = self.judge(run(event="push"), [dict(name="changed", status="completed", conclusion="success")])
        self.assertIsNone(kind)
        for avd in THREE:
            self.assertIn(avd, why)

    def test_two_of_the_three_images_is_not(self):
        kind, why = self.judge(run(), jobs(avds=THREE[:2]))
        self.assertIsNone(kind)
        self.assertIn("jemrec-api35", why)

    def test_a_blocking_job_that_failed_is_not_green_whatever_the_run_says(self):
        its = jobs()
        its[2]["conclusion"] = "failure"
        kind, why = self.judge(run(), its)
        self.assertIsNone(kind)
        self.assertIn("jemrec-api34", why)

    def test_a_run_under_way_with_the_three_is_waited_on(self):
        self.assertEqual(self.judge(run(status="in_progress", conclusion=None),
                                    jobs(conclusion=None, status="in_progress")), ("waiting", ""))

    def test_a_run_under_way_without_them_is_not_waited_on(self):
        kind, _ = self.judge(run(status="in_progress", conclusion=None),
                             [dict(name="changed", status="in_progress", conclusion=None)])
        self.assertIsNone(kind)


class WhichOne(unittest.TestCase):
    def choose(self, runs, job_sets):
        return gfr.choose(runs, lambda id: job_sets[id], NOW)

    def test_green_is_taken_over_a_newer_run_under_way(self):
        green = run(id=10, hours_ago=5)
        going = run(id=11, status="in_progress", conclusion=None, hours_ago=0.2)
        kind, run_taken = self.choose([green, going], {10: jobs(), 11: jobs()})
        self.assertEqual((kind, run_taken["id"]), ("green", 10))

    def test_the_newest_green_is_taken(self):
        older = run(id=20, hours_ago=6)
        newer = run(id=21, hours_ago=1)
        kind, run_taken = self.choose([older, newer], {20: jobs(), 21: jobs()})
        self.assertEqual((kind, run_taken["id"]), ("green", 21))

    def test_a_run_under_way_is_taken_when_nothing_is_green(self):
        going = run(id=30, status="in_progress", conclusion=None)
        self.assertEqual(self.choose([going], {30: jobs()})[0], "waiting")

    def test_nothing_acceptable_is_none(self):
        self.assertEqual(self.choose([run(conclusion="failure")], {1: jobs()}), (None, None))


FAKE = """#!/bin/sh
case "$2" in
  *"/runs?"*) cat "$FIX/runs.json" ;;
  *"/runs/"*) id=$(printf '%s' "$2" | sed -E 's#.*/runs/([0-9]+)/jobs.*#\\1#'); cat "$FIX/jobs-$id.json" ;;
  *) echo "unexpected path: $2" >&2; exit 1 ;;
esac
"""


class TheCommand(unittest.TestCase):
    def run_with(self, runs, job_sets, gh=None, sha="abc1234"):
        with tempfile.TemporaryDirectory() as tmp:
            gh_path = Path(tmp) / "gh"
            gh_path.write_text(gh or FAKE)
            gh_path.chmod(gh_path.stat().st_mode | stat.S_IEXEC)
            fix = Path(tmp) / "fix"
            fix.mkdir()
            (fix / "runs.json").write_text(json.dumps({"workflow_runs": runs}))
            for id, its in job_sets.items():
                (fix / f"jobs-{id}.json").write_text(json.dumps({"jobs": its}))
            env = dict(os.environ, PATH=f"{tmp}{os.pathsep}{os.environ['PATH']}", FIX=str(fix))
            return subprocess.run([sys.executable, str(SCRIPT), sha], env=env, capture_output=True, text=True)

    def test_it_says_which_run_and_when_it_ran(self):
        now = time.time()
        done = self.run_with([run(id=7, base=now)], {7: jobs()})
        self.assertEqual(done.returncode, 0, done.stderr)
        kind, id, created, url = done.stdout.split()
        self.assertEqual((kind, id), ("green", "7"))
        self.assertEqual(created, at(2, now))
        self.assertTrue(url.endswith("/actions/runs/7"))

    def test_a_run_under_way_says_waiting(self):
        done = self.run_with([run(id=8, status="in_progress", conclusion=None, base=time.time())],
                             {8: jobs(conclusion=None, status="in_progress")})
        self.assertEqual(done.returncode, 0, done.stderr)
        self.assertEqual(done.stdout.split()[0], "waiting")

    def test_none_is_1_and_says_so(self):
        done = self.run_with([run(id=9, conclusion="failure", base=time.time())], {9: jobs()})
        self.assertEqual(done.returncode, 1)
        self.assertEqual(done.stdout.strip(), "")
        self.assertIn("no full emulator run", done.stderr)

    def test_a_listing_that_failed_is_3_not_1(self):
        done = self.run_with([], {}, gh='#!/bin/sh\necho "gh: Bad credentials (HTTP 401)" >&2\nexit 1\n')
        self.assertEqual(done.returncode, 3)
        self.assertIn("Bad credentials", done.stderr)

    def test_a_run_whose_jobs_could_not_be_read_is_3(self):
        # The listing worked and named a run; its jobs did not come back. That
        # is unknown, not "none": the caller must not read it as an empty answer.
        gh = """#!/bin/sh
case "$2" in
  *"/runs?"*) cat "$FIX/runs.json" ;;
  *) echo "gh: Server Error (HTTP 502)" >&2; exit 1 ;;
esac
"""
        done = self.run_with([run(id=5, base=time.time())], {5: jobs()}, gh=gh)
        self.assertEqual(done.returncode, 3)
        self.assertIn("could not be read", done.stderr)

    def test_a_bad_usage_is_2(self):
        done = subprocess.run([sys.executable, str(SCRIPT)], capture_output=True, text=True)
        self.assertEqual(done.returncode, 2)


if __name__ == "__main__":
    unittest.main()
