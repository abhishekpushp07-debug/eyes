# Starts the test phone and waits until it is awake; if it does not wake, says why.
set -euo pipefail
adb="$ANDROID_HOME/platform-tools/adb"
log="$RUNNER_TEMP/emulator.log"
ANDROID_AVD_HOME="$HOME/avd" nohup "$ANDROID_HOME/emulator/emulator" -avd phone -no-window -no-audio -no-boot-anim \
  -no-snapshot -gpu swiftshader_indirect -cores 2 >"$log" 2>&1 &
for _ in $(seq 120); do
  [ "$("$adb" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && { echo awake; exit 0; }
  sleep 2
done
tail -40 "$log"
exit 1
