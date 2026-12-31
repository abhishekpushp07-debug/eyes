#!/usr/bin/env bash
# walk161.sh <apk> <name> [times]: the evening that was killed while a reply was open, brought back from the same save each time.
S=/tmp/claude-0/s/504804402993/scratchpad; A=/opt/android-sdk/platform-tools/adb; P=app.placeholder.studio; W="python3 $S/older_save.py"; O=$S/walk161-$2.txt
exec > >(tee -a $O) 2>&1
echo "=== $2 $(date -u +%T) $(md5sum < $1 | cut -c1-8)"; $W kill; $W apk $1
$A push $S/walk/r14-answered/files.tar /data/local/tmp/files.tar >/dev/null 2>&1; $A shell chmod 644 /data/local/tmp/files.tar
for n in $(seq ${3:-2}); do
  echo "--- $2 round $n"; $W kill
  $A shell "run-as $P sh -c 'rm -rf files/saves files/settings.*; tar xf /data/local/tmp/files.tar; ls -l files/saves/big'"
  $W logclear; $W open; $W wait "Your library" 300 || continue
  $W tap "Continue"; $W wait "Conversation options" 300 || continue
  if $W wait "Choose a reply" 75; then echo "RESULT $2 $n: the options are there"; else
    echo "RESULT $2 $n: EMPTY, no options"
    $A shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | head -2
    $W tap "Back"; $W wait "Your turn|Search conversations" 90; $W tap "Dorn"; $W wait "Conversation options" 90
    $W wait "Choose a reply" 60 && echo "AFTER leaving and coming back: there" || echo "AFTER leaving and coming back: still empty"
  fi
  $W log "161-$2-$n"; grep -c P161 "$S/walk/161-$2-$n.logcat"
done
echo "=== end $2 $(date -u +%T)"
