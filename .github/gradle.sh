#!/usr/bin/env bash
# Runs Gradle; when Maven Central answers "too many requests" (429) it waits and tries again. Any other failure counts at once.
log="${RUNNER_TEMP:-/tmp}/gradle.log"
for try in 1 2 3 4; do
  bash ./gradlew "$@" --no-configuration-cache 2>&1 | tee "$log"
  [ "${PIPESTATUS[0]}" = 0 ] && exit 0
  grep -q "status code 429" "$log" || exit 1
  sleep $((try * 60))
done
exit 1
