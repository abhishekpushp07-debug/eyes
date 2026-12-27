#!/usr/bin/env bash
# Temporary diagnostic only. Never substitute this result for the joined renderer.
set -euo pipefail
[[ ${GITHUB_ACTIONS:-} == true && ${RUNNER_ENVIRONMENT:-} == github-hosted ]]
[[ $(git rev-parse HEAD) == "$GITHUB_SHA" && -z $(git status --porcelain) ]]
folder=apps/chat/src/main/kotlin/studio/apps/chat/media
old=317af5c1cbd9815ca72b92e537780562828507c5
source=$folder/ArtPlaceholderView.kt
temp=$folder/PreviousPaint.kt
caller=$folder/PackArtwork.kt
test ! -e "$temp"
test "$(git rev-parse "$old:$source")" = 4153e11199df7acfd83fa672b6e10cb9554b9ea2
test "$(git hash-object "$source")" = e803ad2137262ea6798dd606b50cb54683a21efc
test "$(git hash-object "$caller")" = f98d2959bf52fc2ca9c6ed8010bc321737f22792
trap 'rm -f "$temp"; git restore -- "$caller"' EXIT
git show "$old:$source" | sed 's/internal fun artPlaceholderView(/internal fun previousPaint(/' >"$temp"
sed -i 's/artPlaceholderView(card,/previousPaint(card,/' "$caller"
test "$(grep -c 'previousPaint(card,' "$caller")" = 1
status=0
./gradlew --max-workers=2 --console=plain -Porg.gradle.java.installations.fromEnv=JAVA_HOME_17_X64,JAVA_HOME_21_X64 \
  :apps:chat:testDebugUnitTest --tests studio.apps.chat.MediaShotsTest.render >"$RUNNER_TEMP/paint" 2>&1 || status=$?
echo "previous_paint_exit=$status"
grep -Eo '(PackArtwork|PreviousPaint)\.kt:[0-9]+:[0-9]+' "$RUNNER_TEMP/paint" | sort -u | head -10 || true
git diff --exit-code --quiet -- apps/chat/src/test/snapshots
python3 -BI - "$status" 2>"$RUNNER_TEMP/paint-errors" <<'PY'
import re, runpy, sys
from xml.etree import ElementTree
read = runpy.run_path("tools/gate_metrics.py")["read_report"]
raw = read("apps/chat/build/test-results/testDebugUnitTest/TEST-studio.apps.chat.MediaShotsTest.xml")
assert "<!DOCTYPE" not in raw and "<!ENTITY" not in raw and "\0" not in raw
root = ElementTree.fromstring(raw)
case, = root.findall("testcase")
assert case.get("classname") == "studio.apps.chat.MediaShotsTest"
assert case.get("name").removesuffix("[37]").removesuffix("()") == "render"
assert root.get("tests") == "1" and root.get("errors") == root.get("skipped") == "0"
frames = {}
for line in (root.findtext("system-out") or "").splitlines():
    if line.startswith("frame="):
        name, result = line.split(" failed=")
        assert name not in frames and result in {"true", "false"}
        frames[name] = result == "true"
expected = {"frame=media-voice width=360 dark=false", "frame=media-album width=360 dark=false"}
for dark in ("true", "false"):
    names = ["album", "document", "note-true", "note-false"]
    names += [f"passage-{i}-{state}" for i in range(3) for state in ("true", "false")]
    expected.update(f"frame=media-{name} width=412 dark={dark}" for name in names)
assert set(frames) == expected
failed = sum(frames.values())
assert len(case) == len(case.findall("failure")) == int(root.get("failures")) == int(failed > 0)
assert bool(failed) == bool(int(sys.argv[1]))
subset = sum(v for k, v in frames.items() if re.match(r"frame=media-passage-[0-2]-true ", k))
print(f"previous_only_frames=22 failed={failed} placeholder_failed={subset} other_failed={failed-subset}")
PY
test "$status" -eq 0
