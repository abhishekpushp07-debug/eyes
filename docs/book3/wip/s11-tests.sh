#!/bin/bash
# The pure round without the two style checks (detekt.sh runs those alone).   tests.sh folder
cd "$1" || exit 1; export BOOK3_LOCK=/tmp/book3-join.lock STUDIO_PURE=1 WORKERS=3
tools/book3/g.sh --continue mountCheck checkGenericity checkSecrets checkPurity checkModuleGraph seamCheck :kernel:apiCheck :script:model:apiCheck :engine:apiCheck \
  :kernel:test :script:model:test :engine:test :sim:test :testkit:test :panel:test :script:cli:test :script:compiler:test compileTitles | tail -1 | cut -c1-200
L=$(ls -t build/book3-logs/*.log | head -1); grep -aE "> Task .*FAILED|^[A-Za-z]+Test.* FAILED$|^BUILD|disappeared" "$L" | sort -u
sed -n '/^> .*\.kt[:( ]/,/^\* Try/p' "$L" | cut -c1-230 | head -30; echo "tests over"
