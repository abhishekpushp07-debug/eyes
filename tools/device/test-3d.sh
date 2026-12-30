#!/usr/bin/env bash
# Run from the repository root with an ES 3 phone or emulator.
set -euo pipefail
: "${ANDROID_SERIAL:?Select one device with ANDROID_SERIAL}"
state=$(adb get-state)
[[ "$state" == device ]]
output=build/reports/device/scene3d
mkdir -p "$output"
start=$(mktemp)
trap 'unlink "$start"' EXIT
{
    model=$(adb shell getprop ro.product.model | tr -d '\r')
    api=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
    driver=$(adb shell dumpsys SurfaceFlinger | tr -d '\r' | awk '/GLES:/ && !seen++')
    [[ -n "$model" && -n "$api" && "$driver" =~ GLES:.*[^[:space:]] ]] ||
        { echo "Missing device or GLES driver information" >&2; exit 2; }
    echo "Device $model"
    echo "API $api"
    echo "$driver"
    tests=studio.render.scene3d
    ./gradlew :render:scene3d:connectedDebugAndroidTest \
        "-Pandroid.testInstrumentationRunnerArguments.class=$tests.FilamentRenderTest,$tests.FilamentLifecycleTest,$tests.PlaceLifecycleTest"
    python3 - "$start" <<'PY'
import sys
from pathlib import Path
from xml.etree import ElementTree

start = Path(sys.argv[1]).stat().st_mtime_ns
output = Path("render/scene3d/build/outputs/androidTest-results/connected")
expected = {
    ("FilamentRenderTest", "facesAndVisibleSurfaceMatchAtFourYaws"),
    ("FilamentLifecycleTest", "repeatedOpeningAndClosingReturnsToTheWarmedBaseline"),
    ("FilamentLifecycleTest", "replacementRetiresBothLoadingAndVisibleViewers"),
    ("FilamentLifecycleTest", "rotateDuringARealReadAndReattachBeforePublishing"),
    ("PlaceLifecycleTest", "openingAndClosingAPlaceReturnsToTheWarmedBaseline"),
}
for report in output.rglob("TEST-*.xml"):
    if report.stat().st_mtime_ns <= start:
        continue
    for test in ElementTree.parse(report).iter("testcase"):
        name = test.get("classname", "").removeprefix("studio.render.scene3d."), test.get("name")
        if name not in expected or any(test.find(tag) is not None for tag in ("error", "failure", "skipped")):
            sys.exit(f"Unexpected, failed or skipped test {name}")
        expected.remove(name)
if expected:
    sys.exit(f"Missing fresh passing device results for {sorted(expected)}")
print("Renderer and lifecycle tests passed (5/5)")
PY
} 2>&1 | tee "$output/render.log"
