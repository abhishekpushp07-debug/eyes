#!/usr/bin/env bash
# The app on a real Android 11 without a phone and without KVM: slow (3 minutes to boot, 2 to install, 35 seconds to open), but true. It needs 3 GB beside a build.
#   tools/book3/emulator.sh up                      installs the image once, boots, comes back when Android stands Pictures come out black here, so nobody can judge the look with it.
#   tools/book3/emulator.sh open [apk]              installs the debug APK and opens it
#   tools/book3/emulator.sh see                     every word on the screen, from the tree a screen reader gets (pictures stay black here: judge no look)
#   tools/book3/emulator.sh tap "words"             a finger on the first thing that says so
#   tools/book3/emulator.sh again | down            kills the app and opens it anew | shuts Android down
SDK=${STUDIO_SDK:-/opt/android-sdk}; A=$SDK/platform-tools/adb; export ANDROID_SDK_ROOT=$SDK
APP=app.placeholder.studio; IMAGE="system-images;android-30;aosp_atd;x86_64"
tree() { timeout 60 "$A" shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; "$A" shell cat /sdcard/ui.xml; }
start() { "$A" shell am start -n $APP/studio.app.StudioActivity | tail -1; }
case ${1:-} in
up)
  [ -d "$SDK/system-images/android-30/aosp_atd/x86_64" ] || yes | "$SDK"/cmdline-tools/latest/bin/sdkmanager emulator "$IMAGE" >/dev/null 2>&1
  [ -d ~/.android/avd/small.avd ] || echo no | "$SDK"/cmdline-tools/latest/bin/avdmanager create avd -n small -k "$IMAGE" -d pixel >/dev/null 2>&1
  ANDROID_I_WANT_MY_TCG=yes nohup "$SDK"/emulator/emulator -avd small -no-window -accel off -no-snapshot -no-audio -no-boot-anim -gpu swiftshader_indirect \
    -memory 2048 -cores 2 >/tmp/book3-emulator.log 2>&1 &
  for _ in $(seq 1 180); do [ "$("$A" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && { echo "Android stands"; exit; }; sleep 5; done
  echo "it did not boot: /tmp/book3-emulator.log"; exit 1 ;;
open) "$A" install -r "${2:-app/build/outputs/apk/debug/app-debug.apk}" | tail -1 && start ;;
see) tree | grep -oE '(text|content-desc)="[^"]+"' | cut -d= -f2- | awk '!s[$0]++' ;;
tap)
  at=$(tree | python3 -c '
import re, sys
for node in re.findall(r"<node [^>]*>", sys.stdin.read()):
    if re.search(r"(text|content-desc)=\"[^\"]*" + re.escape(sys.argv[1]), node):
        a = [int(n) for n in re.findall(r"\d+", re.search(r"bounds=\"([^\"]*)", node)[1])]
        print((a[0] + a[2]) // 2, (a[1] + a[3]) // 2)
        break' "$2")
  [ -n "$at" ] || { echo "nothing says \"$2\""; exit 1; }
  "$A" shell input tap $at && echo "tapped $2 at $at" ;;
again) "$A" shell am force-stop $APP; start ;;
down) "$A" emu kill ;;
*) sed -n 2,8p "$0"; exit 1 ;;
esac
