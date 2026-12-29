#!/usr/bin/env bash
# Run from a checkout with one unlocked test device selected by ANDROID_SERIAL.
#   tools/device/kill-test.sh [the seed that an earlier run has printed]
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

python3 tools/device/kill_robot.py "$adb_tool" "$application" "$run" "$@"
