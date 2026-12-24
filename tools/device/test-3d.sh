#!/usr/bin/env bash
# Run from the repository root with an ES 3 phone or emulator.
set -euo pipefail
: "${ANDROID_SERIAL:?Select one device with ANDROID_SERIAL}"
[[ "$(adb get-state)" == device ]]
output=build/reports/device/scene3d
mkdir -p "$output"
{
    echo "Device $(adb shell getprop ro.product.model | tr -d '\r')"
    echo "API $(adb shell getprop ro.build.version.sdk | tr -d '\r')"
    driver=$(adb shell dumpsys SurfaceFlinger | grep -m1 'GLES:' | tr -d '\r' || true)
    [[ -n "$driver" ]] || { echo "No GLES driver information available" >&2; exit 2; }
    echo "$driver"
    tests=studio.render.scene3d
    ./gradlew :render:scene3d:connectedDebugAndroidTest \
        "-Pandroid.testInstrumentationRunnerArguments.class=$tests.FilamentRenderTest,$tests.FilamentLifecycleTest"
} 2>&1 | tee "$output/render.log"
