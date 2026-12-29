set -eu
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp=$(printf '%s:' "${LIB:?}"/*.jar)
compile() {
    java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m \
        -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror "$@"
}
compile -cp "${cp%:}" -d "$out/engine" ../P27.16/fixtures/KernelIds.kt engine
java -XX:-UsePerfData -cp "$out/engine:$cp" org.junit.runner.JUnitCore studio.engine.RecorderSelectorTest
compile -cp "$out/engine:${cp%:}" -d "$out/app" ../P27.16/apps ../P27.19/apps
java -XX:-UsePerfData -cp "$out/app:$out/engine:$cp" org.junit.runner.JUnitCore \
    studio.apps.recorder.RecordingViewTest studio.apps.recorder.RecordingPlaybackTest studio.apps.recorder.QueuedHurryTest
