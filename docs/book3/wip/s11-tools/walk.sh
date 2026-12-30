#!/usr/bin/env bash
# The APK over the version that lies on the emulator, then from nothing, then a new story killed in the middle:  walk.sh <tree>     30 minutes, no hardware help, 3 GB
cd "${1:?tree}" || exit 1
T=tools/book3/emulator.sh; A=/opt/android-sdk/platform-tools/adb; APK=app/build/outputs/apk/debug/app-debug.apk; P=app.placeholder.studio
now() { date -u +%H:%M:%S; }
tree() { timeout 90 $A shell "uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; cat /sdcard/ui.xml"; }
words() { tree | grep -oE '(text|content-desc)="[^"]+"' | cut -d= -f2- | awk '!s[$0]++' | tr '\n' ' ' | cut -c1-900; echo; }
until_() { local e=$((SECONDS+$2)); while [ $SECONDS -lt $e ]; do tree | grep -qE "(text|content-desc)=\"[^\"]*($1)" && { echo "$(now) sees $1"; return 0; }; sleep 3; done; echo "$(now) NEVER saw $1"; words; return 1; }
tap() { bash $T tap "$1"; }
echo "$(now) start"; bash $T up
until $A shell pm path $P 2>/dev/null | grep -q package; do sleep 5; [ $SECONDS -gt 400 ] && break; done
echo "installed before: $($A shell dumpsys package $P | grep -m1 lastUpdateTime)"
$A install -r $APK | tail -1; $A logcat -c; $A shell am start -W -n $P/studio.app.StudioActivity | grep -E "Wait|Error"
echo "== over the old version"; until_ "Your library" 240; words
tap Continue; until_ "Conversation options|Unlock|Message" 180; words
tap Send; sleep 30; words
echo "== killed and opened again"; bash $T again | tail -1; until_ "Your library|Conversation options" 240; tap Continue; until_ "Conversation options|Unlock|Message" 180; words
echo "== from nothing"; $A shell pm clear $P; $A shell am start -W -n $P/studio.app.StudioActivity | grep -E "Wait|Error"; sleep 60; words
until_ "Your library|Studio|Start|Next|Continue" 240; words
$A logcat -d -b crash | tail -5 | cut -c1-220; echo "crash lines: $($A logcat -d -b crash | grep -c FATAL) · ANR: $($A logcat -d | grep -c 'ANR in app.placeholder')"; now
echo "== a new story"; press "The Long Shift"; until_ "Play" 120; words; press Play; until_ "Unlock|Conversation options|Swipe|Message" 240; words; press Unlock; sleep 30; words; sleep 40; words
echo "== killed in the middle"; bash $T again | tail -1; until_ "Continue|Conversation options|Unlock" 240; words; press Continue; until_ "Conversation options|Unlock|Message" 240; words
echo "== Settings and back"; $A shell input keyevent 4; sleep 12; words
echo "crash lines: $($A logcat -d -b crash | grep -c FATAL) · ANR: $($A logcat -d | grep -c 'ANR in app.placeholder')"; now; $A emu kill
