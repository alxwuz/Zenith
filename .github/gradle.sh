#!/usr/bin/env bash
# Runs Gradle; when Maven Central answers "too many requests" (429) it waits and tries again. Any other failure counts at once.
log="${RUNNER_TEMP:-/tmp}/gradle.log"

# Tests that hang say nothing. After six minutes this prints what every thread waits for, and stops them.
watch_tests() {
  local since=0 pid
  while sleep 10; do
    pid=$(pgrep -x java -a | grep "[G]radle Test Executor" | head -n1 | cut -d' ' -f1)
    [ -n "$pid" ] && since=$((since + 10)) || since=0
    if [ "$since" -ge "${TEST_LIMIT:-360}" ]; then
      echo "::error::The tests hang. This is where:"
      jstack -l "$pid"
      kill -9 "$pid"
      since=0
    fi
  done
}
watch_tests &
watcher=$!
trap 'kill "$watcher" 2>/dev/null' EXIT

for try in 1 2 3 4; do
  bash ./gradlew "$@" --no-configuration-cache 2>&1 | tee "$log"
  [ "${PIPESTATUS[0]}" = 0 ] && exit 0
  grep -q "status code 429" "$log" || exit 1
  sleep $((try * 60))
done
exit 1
