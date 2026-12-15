#!/bin/sh
# ./gradlew, with a plugin fetch that failed tried again.
#
# The Kotlin Compose plugin is resolved over the network on every build here:
# the Gradle cache keeps its metadata and the artifact comes from Maven
# Central, and that fetch fails intermittently before anything is compiled -
# "Plugin [id: 'org.jetbrains.kotlin.plugin.compose', version: '2.4.21'] was
# not found" failed build.yml's checks job on 4e37ebd (2026-12-11) while the
# same job passed twenty minutes before on the commit under it, and it failed
# the scheduled full run's api31 and api35 jobs on 1b9fb7be (2026-12-14
# 18:28), where the same commit's push build had been green twelve hours
# earlier. tools/emulator_checks.py's build_attempts() tries the build again
# for the same reason; this is that retry for the workflow's own steps.
#
# SEVEN TRIES, WAITING IN BETWEEN (2026-12-14, again at 21:54, and again on
# 2026-12-15): one retry was not enough, and neither were three - that run's
# three attempts failed inside eighty seconds while another runner built the
# same commit at the same time - nor were five, which spent five minutes
# failing on run 49462008560's api35 job while the same commit built on the
# other image of the same run. A runner that cannot reach the repositories
# for a few minutes should cost the run those minutes, not the night's
# checks: the waits grow to about twelve minutes, and the first try uses the
# cache as it is while the retries ask the repositories.
#
# ONLY that failure is tried again. Any other failure ends here with its own
# status, so a retry cannot turn a red step green: what the last try answers
# is what the step answers, and a real build failure is reported as it is.
set -u

out=$(mktemp)
trap 'rm -f "$out"' EXIT

waits=${RETRY_WAITS:-"15 45 90 120 180 240"}
attempt=1
while : ; do
  if [ "$attempt" -eq 1 ]; then
    ./gradlew "$@" >"$out" 2>&1
  else
    ./gradlew --refresh-dependencies "$@" >"$out" 2>&1
  fi
  status=$?
  cat "$out"
  [ "$status" -eq 0 ] && exit 0
  if ! grep -qE "Plugin \[id: [^]]*\] was not found" "$out"; then
    exit "$status"
  fi
  wait_s=$(printf '%s\n' $waits | sed -n "${attempt}p")
  if [ -z "$wait_s" ]; then
    echo "::error::the plugin fetch failed on every try; the repositories are not answering from this runner"
    # Why it could not be reached, for the next person: the resolution's own
    # cause is only in the log with --info, so the lines that carry one are
    # printed here rather than the whole build.
    grep -aE "Could not (resolve|GET|HEAD)|UnknownHost|timed out|PKIX|SSLHandshake|Connection refused" "$out" | tail -5 || true
    exit "$status"
  fi
  attempt=$((attempt + 1))
  echo "::warning::the plugin fetch failed (above); trying again in ${wait_s}s, asking the repositories rather than a cached answer"
  sleep "$wait_s"
done
