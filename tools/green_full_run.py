#!/usr/bin/env python3
"""An existing full emulator run on a commit, for a release to take instead of
asking for another one.

A release used to ask for its own full matrix - every check on three images, an
hour or more - and wait, on a commit a run may already have proved. This finds
that run: the emulator workflow, on this exact commit, dispatched or from the
push, created within the last 24 hours, with a green full job for each of the
three blocking images. A run that has not finished yet but already carries
those three jobs is returned as "waiting", so a release waits on the run that
is under way rather than starting a second identical one (2026-12-11, a
release that took three hours).

  tools/green_full_run.py SHA     -> "green <id> <created_at> <url>"      exit 0
                                     "waiting <id> <created_at> <url>"    exit 0
                                     nothing                              exit 1
                                     nothing, why on stderr               exit 3

Exit 3 is "could not tell" - GitHub not reached, a bad token, a listing that
failed - never "there is none": a caller that reads it as "none" asks for a
fresh run, which proves the commit anyway, while reading it as "green" would
release on nothing.

Needs gh with GH_TOKEN in the environment, in a checkout of the repository, as
tools/released.sh does. Standard library only.
"""
import json
import subprocess
import sys
import time
from datetime import datetime, timezone

# The images a release is judged on: the two the full run is over (Khaled,
# 2026-12-12 - the same steps run on every image, so four of them bought
# nothing). The changed job's own image is not one of them: a release is
# judged on the full run.
BLOCKING = ("jemrec-api31-0.14", "jemrec-api35")
WORKFLOW = "emulator.yml"
# A full run is hours, so "today's proof" is measured in a day, not in hours:
# a run that started 23 hours ago on the release's own commit still says what
# that commit does.
WINDOW = 24 * 3600
EVENTS = ("workflow_dispatch", "push")
UNFINISHED = ("queued", "in_progress", "waiting", "pending", "requested")


class GhError(Exception):
    """gh could not answer: not reached, a token refused, a rate limit."""


def gh(path):
    done = subprocess.run(["gh", "api", path], capture_output=True, text=True)
    if done.returncode != 0:
        raise GhError((done.stderr or done.stdout).strip()[:300])
    return json.loads(done.stdout)


def when(text):
    """A run's created_at as seconds since the epoch. GitHub writes
    "2026-12-11T18:04:40Z"."""
    return datetime.strptime(text, "%Y-%m-%dT%H:%M:%SZ").replace(tzinfo=timezone.utc).timestamp()


def blocking_jobs(jobs, blocking=BLOCKING):
    """{avd: conclusion or status} for the full job of each blocking image in
    this run. The full job's name carries its matrix entry - `full
    (jemrec-api34:android-34)` - so the AVD names it, and the changed job,
    which is every push run's only job, names none of them."""
    found = {}
    for job in jobs:
        name = job.get("name") or ""
        if not name.startswith("full ("):
            continue
        for avd in blocking:
            if avd in name:
                found[avd] = job.get("conclusion") or job.get("status")
    return found


def judge(run, jobs, now, blocking=BLOCKING, window=WINDOW):
    """("green" | "waiting", "") when this run is the proof a release may take,
    else (None, why not)."""
    event = run.get("event")
    if event not in EVENTS:
        return None, f"it came from {event}, not a dispatch or a push"
    try:
        age = now - when(run["created_at"])
    except (KeyError, ValueError):
        return None, "its created_at could not be read"
    if age > window:
        return None, f"it was created {age / 3600:.1f} hours ago, past the 24-hour window"
    if age < -3600:
        return None, "its created_at is in the future"
    found = blocking_jobs(jobs, blocking)
    missing = [avd for avd in blocking if avd not in found]
    if missing:
        return None, f"it has no full job for {', '.join(missing)}"
    status, conclusion = run.get("status"), run.get("conclusion")
    if status == "completed":
        if conclusion != "success":
            return None, f"it ended {conclusion}"
        # The run's own conclusion, and each blocking job's: a job that ended
        # otherwise cannot stand for the image whatever the run says.
        red = [avd for avd in blocking if found[avd] != "success"]
        if red:
            return None, f"its full job for {', '.join(red)} ended {found[red[0]]}"
        return "green", ""
    if status in UNFINISHED:
        # Only once its three blocking jobs exist: a run still queued has not
        # said which images it takes, and waiting on one that turns out to be
        # a single check would hold a release for nothing.
        return "waiting", ""
    return None, f"it is {status}"


def choose(runs, jobs_of, now, blocking=BLOCKING, window=WINDOW):
    """The run to take: a green one first, the newest, then one still going."""
    judged = []
    for run in runs:
        kind, why = judge(run, jobs_of(run.get("id")), now, blocking, window)
        if kind:
            judged.append((kind, run))
        elif why:
            print(f"green_full_run.py: run {run.get('id')} is not it: {why}", file=sys.stderr)
    judged.sort(key=lambda pair: pair[1].get("created_at") or "", reverse=True)
    for kind in ("green", "waiting"):
        for got, run in judged:
            if got == kind:
                return kind, run
    return None, None


def main(argv):
    if len(argv) != 2 or not argv[1]:
        print("usage: green_full_run.py SHA", file=sys.stderr)
        return 2
    sha = argv[1]
    try:
        listed = gh(f"repos/{{owner}}/{{repo}}/actions/workflows/{WORKFLOW}/runs"
                    f"?head_sha={sha}&per_page=100")
        runs = listed["workflow_runs"]
    except (GhError, KeyError, ValueError) as said:
        print(f"green_full_run.py: the emulator runs on {sha} could not be listed - {said}", file=sys.stderr)
        return 3

    blind = []

    def jobs_of(run_id):
        try:
            return gh(f"repos/{{owner}}/{{repo}}/actions/runs/{run_id}/jobs?per_page=100")["jobs"]
        except (GhError, KeyError, ValueError) as said:
            blind.append(run_id)
            print(f"green_full_run.py: run {run_id}'s jobs could not be read - {said}", file=sys.stderr)
            return []

    kind, run = choose(runs, jobs_of, time.time())
    if kind is None:
        if blind:
            print(f"green_full_run.py: {len(blind)} run(s) on {sha} could not be read, so whether one is "
                  f"green is unknown", file=sys.stderr)
            return 3
        print(f"green_full_run.py: no full emulator run on {sha} with the three blocking images, "
              f"dispatched or pushed, in the last 24 hours", file=sys.stderr)
        return 1
    print(f"{kind} {run['id']} {run['created_at']} {run.get('html_url', '')}".strip())
    print(f"green_full_run.py: taking run {run['id']} on {sha}: {kind}, created {run['created_at']}",
          file=sys.stderr)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
