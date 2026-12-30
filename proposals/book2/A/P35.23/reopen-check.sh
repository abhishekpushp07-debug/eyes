#!/usr/bin/env bash
# Run with absolute BASE, LIB and RUN. Uses the original A42 host extraction and current public F fixture.
# A fa5e6ff8bbdd25a686800b3d5207dfea63007a1a, F 4f443c0b0a3240db795e170337df92ff4b904b25
# Technical 5318a2bce38e7d2a08aaed51390d89613e977155. CONTROL=1 compiles unchanged A42 production.
set -euo pipefail
cd "$(dirname "$0")"
source <(sed '/^cd /d; /P33.04\/RealtimeRun.kt/d; /^echo .*internal class DerivedState/d; /-Xfriend-paths/,$d' \
    "$BASE/proposals/book2/A/P35.23/page-check.sh")
sed -n '/^internal fun DirectorState.awaitingInput(/,/^$/p; /^internal class SessionNavigation</,/^}/p' \
    "$shell/SessionNavigation.kt" | sed '/Log\.w {/d' >> "$out/shell/Host.kt"
sed -n -e '/^package /p' -e '/^internal data class Arrival</,/^)/p' \
    -e '/^internal data class NoticeGroup</,/^)/p' "$phone/notify/NotificationCenter.kt" > "$out/Notices.kt"
sed -e '/^@file:/d; /@Serializable/d; /^import kotlinx.serialization/d; /import .*PlaceSerializer/d' \
    -e 's/spots.frozenList()/spots.toList()/' \
    "$f/P30.02/script/model/src/main/kotlin/studio/script/model/Places.kt" > "$out/Places.kt"
main=selection/src/main
if [[ ${CONTROL:-0} == 1 ]]; then main="$a/P35.23/$main"; fi
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/fixtures" -d "$out/selection" \
    "$out/Places.kt" "$out/Notices.kt" "$f"/P30.{06,07,09,10,11}/ui/phone/src/main \
    "$out/shell" "$a"/P35.{05,15}/src/main "$a"/P35.23/{src/main,deadline/src/main} \
    "$a"/P35.23/deadline/src/test/kotlin/studio/ui/phone/PageReturnTest.kt "$main" selection/src/test
java -cp "$out/selection:$cp" org.junit.runner.JUnitCore studio.ui.phone.{PageReturnTest,PageReturnsTest}
