#!/usr/bin/env bash
# Run bash selection-check.sh with absolute BASE, LIB and RUN as in page-check.sh.
# Technical 5318a2bce38e7d2a08aaed51390d89613e977155, A 9a74568b2ff23e0d03d9e7d64e466b295913540a
# C 88db40435b6139f2efc40b4c70e9869a19cda30b, F 99c53cb8d30054f46272cb2dde74b79919d59604
# Ordinary app pages only. Use PageReturns.phone for both present and choose. Key speech by presenter.
# Bind synchronously after committed navigation. Pass the live playing check to PhoneReturn as in page-check.sh.
# JVM host only. As in F P30.11, isolate the notice records. Omit serialization for the empty test place.
set -euo pipefail
cd "$(dirname "$0")"
source <(sed '/^cd /d; /-Xfriend-paths/,$d' "$BASE/proposals/book2/A/P35.23/page-check.sh")
sed -n -e '/^package /p' -e '/^internal data class Arrival</,/^)/p' \
    -e '/^internal data class NoticeGroup</,/^)/p' "$phone/notify/NotificationCenter.kt" > "$out/Notices.kt"
sed -e '/^@file:/d; /@Serializable/d; /^import kotlinx.serialization/d; /import .*PlaceSerializer/d' \
    -e 's/spots.frozenList()/spots.toList()/' \
    "$f/P30.02/script/model/src/main/kotlin/studio/script/model/Places.kt" > "$out/Places.kt"
"${kc[@]}" -cp "$cp" -Xfriend-paths="$out/fixtures" -d "$out/selection" \
    "$out/Places.kt" "$out/Notices.kt" "$f"/P30.{06,07,09,10}/ui/phone/src/main "$f"/P30.11/ui/phone/src \
    "$out/shell" "$a"/P35.{05,15}/src/main "$a"/P35.23/{src/main,deadline/src/main} \
    "$a"/P35.23/deadline/src/test/kotlin/studio/ui/phone/PageReturnTest.kt selection/src
java -cp "$out/selection:$cp" org.junit.runner.JUnitCore studio.ui.phone.{ReturnToPhoneTest,PageReturnTest}
java -cp "$out/selection:$cp" org.junit.runner.JUnitCore studio.ui.phone.PageReturnsTest
