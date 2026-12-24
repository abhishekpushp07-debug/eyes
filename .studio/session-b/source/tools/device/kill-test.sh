#!/usr/bin/env bash
# Run from a checkout with one unlocked test device selected by ANDROID_SERIAL.
set -euo pipefail
cd "$(dirname "$0")/../.."
adb_tool="${ADB:-adb}"
"$adb_tool" get-state >/dev/null
# Keep installation, force-stops and robot saves separate from every player build.
application=studio.app.devicetest
./gradlew :app:assembleDebug -Pstudio.applicationId="$application" -Pstudio.titles=mini
apk_dir=app/build/outputs/apk/debug
apk=$(python3 - "$apk_dir" "$application" <<'PY'
import hashlib, json, pathlib, sys, zipfile

directory = pathlib.Path(sys.argv[1])
metadata = json.loads((directory / "output-metadata.json").read_text(encoding="utf-8"))
if metadata["applicationId"] != sys.argv[2]:
    sys.exit("Expected an isolated device-test APK")
filename = metadata["elements"][0]["outputFile"]
with zipfile.ZipFile(directory / filename) as apk:
    root = "assets/titles/mini/"
    index = json.loads(apk.read(root + "index.json"))
    records = {row["path"]: row for row in index["files"]}
    for path in ("title.pack", "s1/e01.pack"):
        payload = apk.read(root + path)
        if hashlib.sha256(payload).hexdigest() != records[path]["sha256"]:
            sys.exit("Invalid mini pack in the debug APK")
print(filename)
PY
)
"$adb_tool" install -r "$apk_dir/$apk"
run="$(python3 -c 'import secrets; print(secrets.randbits(128))')"
"$adb_tool" shell run-as "$application" mkdir -p no_backup
printf '%s\n' "$run" | "$adb_tool" shell -T run-as "$application" sh -c "'cat > no_backup/kill-run'"

start_round() {
    "$adb_tool" shell am start -W -n "$application/studio.app.StudioActivity" -a studio.app.action.KILL_TEST \
        --es run "$run" --ei round "$1" --ei inputs "$((1 + RANDOM % 5))" >/dev/null
}

read_checkpoint() {
    local event="$1" round="$2" until_second=$((SECONDS + 30)) result
    while ((SECONDS < until_second)); do
        result=$("$adb_tool" logcat -d -v raw -s StudioKill:I '*:S' | tr -d '\r' |
            awk -v run="$run" -v event="$event" -v round="$round" '
                $1 == run && $2 == "FAIL" { failure=$4 }
                $1 == run && $2 == event && $3 == round { result=$4 " " $5 }
                END { if (failure) print "FAIL " failure; else print result }')
        if [[ "$result" == FAIL* ]]; then
            echo "$result" >&2
            return 1
        fi
        if [[ "$result" =~ ^[0-9a-f]{64}[[:space:]][0-9]+$ ]]; then
            printf '%s\n' "$result"
            return
        fi
        sleep 0.2
    done
    echo "No $event checkpoint for round $round" >&2
    return 1
}

start_round 0
passes=0
for ((round=1; round<=20; round++)); do
    before=$(read_checkpoint BEFORE "$round") || { echo "Round $round FAIL"; exit 1; }
    sleep "$((RANDOM % 3)).$((100 + RANDOM % 900))"
    "$adb_tool" shell am force-stop "$application"
    start_round "$round"
    after=$(read_checkpoint AFTER "$round") || { echo "Round $round FAIL"; exit 1; }
    if [[ "$before" == "$after" ]]; then
        echo "Round $round PASS $after"
        passes=$((passes+1))
    else
        echo "Round $round FAIL before $before after $after"
    fi
done
echo "$passes/20 durable checkpoints matched"
((passes == 20))
