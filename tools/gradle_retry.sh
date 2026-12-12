#!/bin/sh
# ./gradlew, with a plugin fetch that failed tried again.
#
# The Kotlin Compose plugin is resolved over the network on every build here:
# the Gradle cache keeps its metadata and the artifact comes from Maven
# Central, and that fetch fails intermittently in about seven seconds, before
# anything is compiled - "Plugin [id: 'org.jetbrains.kotlin.plugin.compose',
# version: '2.4.21'] was not found" failed build.yml's checks job on 4e37ebd
# (2026-12-11) while the same job passed twenty minutes before on the commit
# under it. tools/emulator_checks.py's build_attempts() tries the build again
# for the same reason; this is that retry for the workflow's own steps.
#
# ONLY that failure is tried again. Any other failure ends here with its own
# status, so a retry cannot turn a red step green: what the second try answers
# is what the step answers, and a real build failure is reported as it is.
set -u

out=$(mktemp)
trap 'rm -f "$out"' EXIT

./gradlew "$@" >"$out" 2>&1
status=$?
cat "$out"
[ "$status" -eq 0 ] && exit 0

if grep -qE "Plugin \[id: [^]]*\] was not found" "$out"; then
  echo "::warning::the plugin fetch failed (above); trying again, asking the repositories rather than a cached answer"
  exec ./gradlew --refresh-dependencies "$@"
fi

exit "$status"
