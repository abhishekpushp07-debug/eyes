#!/usr/bin/env bash
# Current C only. Keep the A31 pinned source and RESUME.md unchanged. See PAUSED.md.
set -euo pipefail
cd "${A:?Set A to the absolute original P35.15 directory}"
out=$(mktemp -d "${RUN:?}/paused.XXXXXX")
original=resume/src/test/kotlin/studio/ui/phone/TimedReturnTest.kt
echo "ecb6f2b5b011ee87e376f175ac526745fdca949b8159927fe83f35985cafd5c7  $original" | sha256sum -c -
cp=$(printf '%s:' "${LIB:?}"/*.jar)
cp=${cp%:}
kc=(java -XX:-UsePerfData -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx384m -cp "$cp"
    org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17)
python3 "${C:?}"/P33.07/prepare_stream_host.py "${TECH:?}" "$out/tech"
"${kc[@]}" -cp "$cp" -d "$out/phone" src/main resume/src/main
"${kc[@]}" -cp "$cp" -d "$out/stream" "$out"/tech/*.kt "$C"/P33.04/*.kt \
    "$C"/P33.06/{Streams,StreamCue}.kt "$C"/P33.07/StreamBinding.kt "$C"/P33.08/{StreamSelector,TypedStream}.kt \
    "$C"/P33.09/*.kt
cp="$out/phone:$out/stream:$cp"
tests=("${kc[@]}" -cp "$cp" -Xfriend-paths="$out/phone,$out/stream")
if [[ ${CHECK_OLD:-0} == 1 ]]; then
    status=0
    diagnostics=$("${tests[@]}" -d "$out/old" "$original" 2>&1) || status=$?
    printf '%s\n' "$diagnostics"
    mapfile -t errors < <(grep -F 'error:' <<< "$diagnostics")
    [[ $status == 1 && ${#errors[@]} == 2 ]]
    [[ ${errors[0]} == "$original:47:21: error: no value passed for parameter 'slot'." ]]
    [[ ${errors[1]} == "$original:47:29: error: argument type mismatch:"*"but 'RealtimeRun.Host?' was expected." ]]
fi
# The retired pre-pause host cannot transfer the visit. The paused writer has no active owner.
sed -e '/check(visit.replace(slot)/i\        check(!visit.replace(first, slot) \&\& slot.claim() == null)' \
    -e 's/visit.replace(slot)/visit.replace(null, slot)/' \
    -e '/val host = checkNotNull(back.host)/a\        assertNull(visit.attach(now))' \
    "$original" > "$out/TimedReturnTest.kt"
echo "f1d086779cc222aba5d00499b368ed806ed57e3eff7207773a872859e1e76068  $out/TimedReturnTest.kt" | sha256sum -c -
"${tests[@]}" -d "$out/tests" src/test "$out/TimedReturnTest.kt"
java -cp "$out/tests:$cp" org.junit.runner.JUnitCore studio.ui.phone.{TimedReturnTest,MidEpisodeReturnTest}
java -cp "$cp" studio.engine.RealtimeRunTestKt
java -cp "$cp" studio.apps.stream.StreamPluginTestKt
