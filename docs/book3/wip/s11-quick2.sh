#!/usr/bin/env bash
# quick2.sh folder [lock]: dumps, compile and cheap guards; names the log it wrote itself.
cd "$1" || exit 1; export STUDIO_PURE=1 BOOK3_LOCK=${2:-/tmp/book3-gradle.lock}
O=$(tools/book3/g.sh --continue :kernel:apiDump :script:model:apiDump :engine:apiDump :engine:compileTestKotlin :script:model:compileTestKotlin :script:compiler:compileTestKotlin :script:cli:compileTestKotlin :sim:compileTestKotlin :panel:compileTestKotlin mountCheck checkGenericity checkPurity checkSecrets seamCheck compileTitles 2>&1 | tail -1); echo "$O"
L=$(echo "$O" | grep -oE "build/book3-logs/[^ ]+"); [ -f "$L" ] || { echo "no log"; exit 1; }
grep -aE "^e: |> Task .*FAILED|^BUILD|: error " "$L" | sed "s#file://$1/##" | sort -u | cut -c1-240 | head -40
sed -n '/^> .*\.kt[:( ]/,/^\* Try/p' "$L" | cut -c1-230 | head -40
sed -n '/went wrong/,/^\* Try/p' "$L" | cut -c1-260 | head -30
python3 tools/book3/api_docs.py; diff docs/seams.sha256 build/reports/seams/current.sha256
grep -nE '\)Ljava/util/(List|Map|Set|Collection|ArrayList|HashSet|HashMap);' engine/api/engine.api | cut -c1-160; echo quick over
