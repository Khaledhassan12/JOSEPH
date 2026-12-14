#!/bin/sh
# ./gradlew, with a plugin fetch that failed tried again.
#
# The Kotlin Compose plugin is resolved over the network on every build here:
# the Gradle cache keeps its metadata and the artifact comes from Maven
# Central, and that fetch fails intermittently in about seven seconds, before
# anything is compiled - "Plugin [id: 'org.jetbrains.kotlin.plugin.compose',
# version: '2.4.21'] was not found" failed build.yml's checks job on 4e37ebd
# (2026-12-11) while the same job passed twenty minutes before on the commit
# under it, and it failed the scheduled full run's api31 and api35 jobs on
# 1b9fb7be (2026-12-14 18:28), where the same commit's push build had been
# green twelve hours earlier. tools/emulator_checks.py's build_attempts()
# tries the build again for the same reason; this is that retry for the
# workflow's own steps.
#
# THREE TRIES, WAITING IN BETWEEN (2026-12-14): one retry was not enough that
# evening - the second try failed in three seconds too, which is a fetch
# answered by nothing rather than by a "no". A few seconds of Maven Central
# being unreachable should cost the run a minute, not the night's checks. The
# first try uses the cache as it is, the retries ask the repositories.
#
# ONLY that failure is tried again. Any other failure ends here with its own
# status, so a retry cannot turn a red step green: what the last try answers
# is what the step answers, and a real build failure is reported as it is.
set -u

out=$(mktemp)
trap 'rm -f "$out"' EXIT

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
  if [ "$attempt" -ge 3 ]; then
    echo "::error::the plugin fetch failed three times; the repositories are not answering"
    exit "$status"
  fi
  attempt=$((attempt + 1))
  # The waits, overridable so a test of this file does not spend a minute asleep.
  wait_s=$([ "$attempt" -eq 2 ] && echo "${RETRY_WAIT_1:-15}" || echo "${RETRY_WAIT_2:-45}")
  echo "::warning::the plugin fetch failed (above); trying again in ${wait_s}s, asking the repositories rather than a cached answer"
  sleep "$wait_s"
done
