#!/bin/bash
# overlay.sh on|off : a temporary copy of what the lead and A have not committed yet
cd /home/user/eyes-b
if [ "$1" = on ]; then
  git -C /home/user/eyes diff -- engine/src/main script/model/src/main/kotlin/studio/script/model/story/RoomSpeech.kt > /tmp/s14/b/lead.patch
  git -C /home/user/eyes-a diff -- engine/src/main/kotlin/studio/engine/paper/SpeechReader.kt > /tmp/s14/b/a.patch
  git apply --check /tmp/s14/b/lead.patch && git apply --check /tmp/s14/b/a.patch && git apply /tmp/s14/b/lead.patch && git apply /tmp/s14/b/a.patch && echo overlay on
else
  git apply -R /tmp/s14/b/a.patch; git apply -R /tmp/s14/b/lead.patch; echo overlay off
fi
git status --short -- engine/src/main script/model/src/main
