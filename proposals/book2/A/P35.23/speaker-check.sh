#!/usr/bin/env bash
# Run from the P35.23 proposal. Only this synthetic test sees both modules.
set -euo pipefail
out=$(mktemp -d "${RUN:?}/speaker.XXXXXX")
a="${BASE:?}/proposals/book2/A"
c="$BASE/proposals/book2/C"
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
kc=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp"
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17)
kernel=("${TECH:?}"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt)
"${kc[@]}" -cp "$cp" -d "$out/phone" "$a"/P35.05/src/main "$a"/P35.15/{src,resume/src}/main \
    "$a"/P35.23/{src,timed/src}/main
"${kc[@]}" -cp "$cp" -d "$out/stream" "${kernel[@]}" "$c"/P33.04/RealtimeRun.kt \
    "$c"/P33.06/{Streams,StreamCue}.kt "$c"/P33.08/StreamSelector.kt \
    "$c"/P33.09/{StreamDirector,StreamPage,StreamPlugin,StreamVisit}.kt "$c"/P33.23/StreamA11y.kt
cp="$out/phone:$out/stream:$cp"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/phone,$out/stream" -d "$out/tests" speaker/src/test
java -XX:-UsePerfData -cp "$out/tests:$cp" org.junit.runner.JUnitCore studio.ui.phone.TimedSpeechTest
