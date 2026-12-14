"""Holds the retry build.yml's Gradle steps run through (tools/gradle_retry.sh)
to what it promises: the plugin fetch that failed is tried again, and nothing
else is, so a retry can never turn a red step green. And holds every Gradle
step in the workflow to going through it - a step left on a bare ./gradlew is
a step the fetch can still fail, which is the gap this closes (2026-12-11,
build.yml's checks job on 4e37ebd).

Standard library only, like the rest of tools/tests.
"""
import os
import re
import subprocess
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(os.path.dirname(HERE))
SCRIPT = os.path.join(ROOT, "tools", "gradle_retry.sh")
WORKFLOW = os.path.join(ROOT, ".github", "workflows", "build.yml")

# A ./gradlew that says what it was asked, and fails the way the runner's did
# when asked to: the plugin not found on the first try (FAIL_FIRST), on the
# first two (FAIL_TWICE), on every try (FAIL_EVERY), or a build failure of its
# own (FAIL_BUILD).
GRADLEW = """#!/bin/sh
here=$(dirname "$0")
echo "$@" >> "$here/calls.txt"
n=$(wc -l < "$here/calls.txt")
notfound="Plugin [id: 'org.jetbrains.kotlin.plugin.compose', version: '2.4.21'] was not found in any of the following sources:"
if [ -n "${FAIL_EVERY:-}" ] || { [ -n "${FAIL_FIRST:-}" ] && [ "$n" = 1 ]; } \
   || { [ -n "${FAIL_TWICE:-}" ] && [ "$n" -le 2 ]; }; then
  echo "$notfound" >&2
  exit 1
fi
if [ -n "${FAIL_BUILD:-}" ]; then
  echo "Execution failed for task ':app:compileDebugKotlin'." >&2
  exit 1
fi
exit 0
"""


class TheWorkflowRunsIt(unittest.TestCase):
    def test_every_gradle_step_goes_through_the_retry(self):
        with open(WORKFLOW) as f:
            text = f.read()
        bare = [line for line in text.splitlines()
                if re.match(r"\s*(run: )?\./gradlew ", line) and not line.lstrip().startswith("#")]
        self.assertEqual([], bare, "a Gradle step is still on a bare ./gradlew, so the plugin fetch can fail it")
        self.assertGreaterEqual(text.count("tools/gradle_retry.sh"), 8)


class TheRetryItself(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.addCleanup(self.dir.cleanup)
        self.calls = os.path.join(self.dir.name, "calls.txt")
        gradlew = os.path.join(self.dir.name, "gradlew")
        with open(gradlew, "w") as f:
            f.write(GRADLEW)
        os.chmod(gradlew, 0o755)

    def run_it(self, **env):
        full = dict(os.environ)
        full.pop("FAIL_FIRST", None)
        full.pop("FAIL_EVERY", None)
        full.pop("FAIL_TWICE", None)
        full["RETRY_WAIT_1"] = "0"
        full["RETRY_WAIT_2"] = "0"
        full.pop("FAIL_BUILD", None)
        full.update(env)
        return subprocess.run(["sh", SCRIPT, "test", "--tests", "*Foo*"],
                              cwd=self.dir.name, capture_output=True, text=True, env=full)

    def calls_made(self):
        with open(self.calls) as f:
            return f.read().splitlines()

    def test_a_build_that_passes_is_run_once(self):
        done = self.run_it()
        self.assertEqual(0, done.returncode, done.stdout + done.stderr)
        self.assertEqual(["test --tests *Foo*"], self.calls_made())
        self.assertNotIn("::warning::", done.stdout)

    def test_the_plugin_fetch_that_failed_is_tried_again(self):
        done = self.run_it(FAIL_FIRST="1")
        self.assertEqual(0, done.returncode, done.stdout + done.stderr)
        self.assertEqual(["test --tests *Foo*", "--refresh-dependencies test --tests *Foo*"], self.calls_made())
        self.assertIn("::warning::the plugin fetch failed", done.stdout)
        # What the fetch said is in the log, not only the retry's own line.
        self.assertIn("was not found", done.stdout)

    def test_any_other_failure_is_the_steps_own(self):
        done = self.run_it(FAIL_BUILD="1")
        self.assertEqual(1, done.returncode)
        self.assertEqual(["test --tests *Foo*"], self.calls_made(),
                         "a build failure was tried again: a retry may not turn a red step green")
        self.assertIn("compileDebugKotlin", done.stdout)

    def test_a_fetch_that_fails_twice_is_tried_a_third_time(self):
        # One retry was not enough on 2026-12-14: the second try failed in
        # three seconds too, a fetch answered by nothing rather than by a no.
        done = self.run_it(FAIL_TWICE="1")
        self.assertEqual(0, done.returncode, done.stdout + done.stderr)
        self.assertEqual(3, len(self.calls_made()))
        self.assertEqual(2, done.stdout.count("::warning::the plugin fetch failed"))

    def test_a_fetch_that_never_answers_is_a_failure(self):
        done = self.run_it(FAIL_EVERY="1")
        self.assertEqual(1, done.returncode)
        self.assertEqual(3, len(self.calls_made()),
                         "three tries, then the step fails: a retry may not turn a red step green")
        self.assertIn("::error::the plugin fetch failed three times", done.stdout)


if __name__ == "__main__":
    unittest.main()
