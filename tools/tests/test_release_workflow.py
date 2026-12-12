"""Holds release.yml to the tool that finds the run it takes.

The acceptance (2026-12-11) is a python script run inside the release's
`checked` job, and that job had no checkout: the script would not have been
there, the step would have read the failure as "could not tell" and quietly
asked for the hour it exists to save. These are the text-level facts that keep
that from coming back, without a YAML parser the runners may not have: the job
that runs a tools/ script checks the repository out, the run is looked for
before one is asked for, and the images the release asks for are the images
the tool accepts.
"""
import importlib.util
import json
import re
import subprocess
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RELEASE = ROOT / ".github" / "workflows" / "release.yml"
TOOL = ROOT / "tools" / "green_full_run.py"

spec = importlib.util.spec_from_file_location("green_full_run", TOOL)
gfr = importlib.util.module_from_spec(spec)
spec.loader.exec_module(gfr)


def text():
    return RELEASE.read_text()


def job(name):
    """One job's text: from `  name:` to the next line that starts a job."""
    said = text()
    start = said.index(f"\n  {name}:\n")
    rest = said[start + 1:]
    ends = [m.start() for m in re.finditer(r"\n  [a-z][a-z-]*:\n", rest)]
    return rest[:ends[0]] if ends else rest


class TheReleaseWorkflow(unittest.TestCase):
    def test_the_job_that_runs_the_tool_checks_the_repository_out(self):
        self.assertIn("tools/green_full_run.py", job("checked"))
        self.assertIn("actions/checkout@", job("checked"))

    def test_the_run_is_looked_for_before_one_is_asked_for(self):
        said = job("checked")
        self.assertLess(said.index("tools/green_full_run.py"), said.index("gh workflow run emulator.yml"))

    def test_the_images_the_release_asks_for_are_the_ones_it_accepts(self):
        asked = re.search(r"-f 'avds=(\[[^']*\])'", text())
        self.assertIsNotNone(asked, "the full run's avds are no longer a JSON array in one -f")
        names = tuple(pair.split(":")[0] for pair in json.loads(asked.group(1)))
        self.assertEqual(names, gfr.BLOCKING)

    def test_a_run_already_green_is_taken_and_one_under_way_waited_on(self):
        said = job("checked")
        self.assertIn("ACCEPTED_RUN", said)
        self.assertIn("WAIT_RUN", said)
        # Judged by the next step, which reads the three lists out of its log.
        self.assertIn("ACCEPTED_RUN", job("checked") + text().split("  checked:", 1)[1])

    def test_the_lists_are_read_out_of_a_log_gh_writes_one_or_two_fields_before_the_time(self):
        # gh run view --log writes "<job>\t<step>\t<time> <line>", and a job's
        # own download writes "<time> <line>". The list lines have to come out
        # with their indentation intact either way: awk drops the job and step
        # columns where they are there, and sed the timestamp after them.
        awk = re.search(r"awk -F'\\t' '([^']*)'", text())
        self.assertIsNotNone(awk, "the job and step columns are no longer dropped with awk")
        sed = re.search(r"sed -E '([^']+)'", text())
        self.assertIsNotNone(sed, "the timestamp is no longer stripped with sed -E")
        said = ("full (jemrec-api34:android-34)\tEvery check these two versions take\t"
                "2026-12-11T18:04:40.1234567Z      known reds for jemrec-api34 (tools/known_reds.txt): 2\n"
                "2026-12-11T18:04:40.1234567Z      blocking on jemrec-api34: 0\n")
        cut = subprocess.run(["awk", "-F", "\t", awk.group(1)], input=said,
                             capture_output=True, text=True)
        done = subprocess.run(["sed", "-E", sed.group(1)], input=cut.stdout,
                              capture_output=True, text=True)
        self.assertEqual(done.stdout.splitlines(),
                         ["     known reds for jemrec-api34 (tools/known_reds.txt): 2",
                          "     blocking on jemrec-api34: 0"])

    def test_could_not_tell_is_never_read_as_none(self):
        # 3 is retried and then the ask goes ahead: the branch that dispatches
        # must still be reachable after the loop.
        said = job("checked")
        self.assertIn('if [ "$rc" -eq 1 ]', said)
        self.assertIn("read_ok=0", said)


if __name__ == "__main__":
    unittest.main()
