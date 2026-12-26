#!/usr/bin/env bash
# Run on the host with one connected benchmark phone. See --help before installing.
set -euo pipefail
export LC_ALL=C

usage() {
    cat <<'HELP'
Usage
  tools/device/cold-start.sh [path/to/app-benchmark.apk]

Connect an unlocked ARM phone with USB debugging enabled. Authorize it, keep the
screen on and use ANDROID_SERIAL to select it if multiple devices are attached.
Put Android platform-tools on PATH. Use the same thermal and power conditions for
each phone, and close competing apps. Confirm adb devices lists the phone first.

By default the script builds and installs the benchmark variant with both titles.
For a prebuilt APK, leave its output-metadata.json beside it or supply APP_ID.
Use a dedicated test installation. adb install -r retains app data and refuses
a differently signed app. The script never uninstalls an app or clears its saves.
A launch may update the app's own last-played state. Set ADB to select adb.

Each of the ten library runs and ten direct mini runs starts a new process.
Filesystem caches are dropped only when the connected shell already has write
access. Otherwise a process-cold launch may have warm filesystem caches. Warm or
hot process reuse invalidates the run. No root access is requested.

The library number is Activity Manager TotalTime to initial display. The mini
number includes cold startup, catalog work and title boot through the app's
"title ready" message. It uses Android log timestamps from the same phone.
Neither number measures an isolated warm title boot.

For a separate debug-APK check, set APP_ID to the installed debug package and run
  adb shell am start -S -W -n "$APP_ID/studio.app.StudioActivity" \
    --es studio.debug.title mini --ez studio.debug.play true \
    --es studio.debug.policy first --el studio.debug.seed 1
  adb logcat -s Studio:I
Look for EPISODE_ENDED, world hash and revealed seq. To inspect the menu instead,
use --ez studio.debug.menu true or long-press with three fingers. The benchmark
APK accepts the direct title extra only. The release APK has no developer menu.

Send both medians, device model, Android version and cache status to the release
owner. If the floor budget is missed by more than 20 percent, capture a Perfetto
startup trace and rank the three largest studio.startup.* sections before tuning.
HELP
}

fail() {
    printf 'Benchmark stopped. %s\n' "$*" >&2
    exit 1
}

# Return the average of the two central observations for the even-sized series.
median() {
    sort -n "$1" | awk '
        { sample[NR] = $1 }
        END {
            if (NR != 10) exit 1
            printf "%.1f", (sample[5] + sample[6]) / 2
        }'
}

total_time() {
    awk '
        # Older releases omit LaunchState. An explicit reuse always fails.
        $1 == "Status:" { statuses++; if (NF != 2 || $2 != "ok") invalid = 1 }
        $1 == "LaunchState:" { states++; if (NF != 2 || $2 != "COLD") invalid = 1 }
        $1 == "TotalTime:" {
            totals++
            if (NF != 2 || $2 !~ /^[0-9]+$/ || $2 + 0 <= 0) invalid = 1
            total = $2
        }
        /Warning: Activity not started/ { invalid = 1 }
        END {
            if (invalid || statuses != 1 || states > 1 || totals != 1) exit 1
            print total
        }'
}

# A fresh marker immediately precedes am on the device. Ignore previous launches
# without clearing system logs, and accept the ready message only from this PID.
ready_delay() {
    awk -v marker="$1" -v pid="$2" '
        $1 ~ /^[0-9]+([.][0-9]+)?$/ && $2 ~ /^[0-9]+$/ && $3 ~ /^[0-9]+$/ && $4 ~ /^[IWEF]$/ {
            message = $0
            sub(/^[[:space:]]*[0-9.]+[[:space:]]+[0-9]+[[:space:]]+[0-9]+[[:space:]]+[IWEF][[:space:]]+/, "", message)
            if (sub(/^StudioBench[[:space:]]*:[[:space:]]*/, "", message)) {
                if (message == marker) start = $1
            } else if (!done && start && $2 == pid && message ~ /^Studio[[:space:]]*:[[:space:]]*title ready[[:space:]]*$/) {
                elapsed = int(($1 - start) * 1000 + 0.5)
                if (elapsed > 0) { print elapsed; done = 1 }
            }
        }
        END { if (!done) exit 1 }'
}

await_ready() {
    local marker=$1 pid result deadline
    pid=$("$adb" shell pidof -s "$package" | tr -d '\r') || fail "The application exited during boot."
    [[ $pid =~ ^[1-9][0-9]*$ ]] || fail "Cannot identify the launched process."
    deadline=$((SECONDS + 20))
    while ((SECONDS < deadline)); do
        if result=$("$adb" logcat -b main -d -v epoch -s StudioBench:I Studio:I |
            tr -d '\r' | ready_delay "$marker" "$pid"); then
            printf '%s\n' "$result"
            return
        fi
        sleep 0.2
    done
    fail "No title ready message for this launch. Verify mini is installed and check logcat."
}

prepare_launch() {
    "$adb" shell am force-stop "$package" || fail "Unable to stop the process."
    "$adb" shell '
        if [ -w /proc/sys/vm/drop_caches ] && sync && (echo 3 > /proc/sys/vm/drop_caches) 2>/dev/null; then
            echo dropped
        else
            echo retained
        fi' | tr -d '\r'
}

measure() {
    local mode=$1 index marker output total result cache
    for ((index = 1; index <= 10; index++)); do
        cache=$(prepare_launch)
        [[ $cache == dropped || $cache == retained ]] || fail "Unexpected cache status."
        if [[ $mode == library ]]; then
            output=$("$adb" shell am start -W -n "$component" 2>&1 | tr -d '\r') ||
                fail "Activity Manager failed to start the library."
        else
            marker="start-$run_id-$index"
            output=$("$adb" shell "log -p i -t StudioBench $marker && am start -W -n $component --es studio.debug.title mini" 2>&1 |
                tr -d '\r') || fail "Activity Manager failed to start the title."
        fi
        total=$(total_time <<< "$output") || fail "Expected a cold activity start with one positive TotalTime."
        result=$total
        if [[ $mode == mini ]]; then result=$(await_ready "$marker"); fi
        printf '%s\n' "$result" >> "$work/$mode"
        printf '%-7s %2d/10   %s ms   filesystem caches %s\n' "$mode" "$index" "$result" "$cache"
    done
}

if [[ ${1:-} == --help || ${1:-} == -h ]]; then usage; exit 0; fi
(( $# <= 1 )) || fail "Use --help for supported arguments."
adb=${ADB:-adb}
command -v "$adb" >/dev/null || fail "Install Android platform-tools first."
[[ $("$adb" get-state | tr -d '\r') == device ]] || fail "Connect and authorize one Android device."
if (( $# == 0 )); then
    root=$(cd "$(dirname "$0")/../.." && pwd)
    (cd "$root" && ./gradlew :app:assembleBenchmark)
    apk="$root/app/build/outputs/apk/benchmark/app-benchmark.apk"
else
    apk=$1
fi
[[ -f $apk ]] || fail "Missing benchmark APK at $apk"
metadata="$(dirname "$apk")/output-metadata.json"
package=${APP_ID:-}
if [[ -z $package && -f $metadata ]]; then
    package=$(awk -F '"' '/"applicationId"[[:space:]]*:/ { print $4; exit }' "$metadata")
fi
[[ $package =~ ^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z][a-zA-Z0-9_]*)+$ ]] ||
    fail "Set APP_ID to the benchmark APK's application ID."
component="$package/studio.app.StudioActivity"
run_id="$$-$(date +%s)"
work=$(mktemp -d)
trap 'rm -f "$work/library" "$work/mini"; rmdir "$work"' EXIT
printf 'Phone %s, Android %s\n' "$("$adb" shell getprop ro.product.model | tr -d '\r')" \
    "$("$adb" shell getprop ro.build.version.release | tr -d '\r')"
"$adb" install -r "$apk"
measure library
measure mini
library_ms=$(median "$work/library")
mini_ms=$(median "$work/mini")
printf '\nLibrary cold TotalTime median     %s ms\n' "$library_ms"
printf 'Mini cold title ready median      %s ms\n' "$mini_ms"
