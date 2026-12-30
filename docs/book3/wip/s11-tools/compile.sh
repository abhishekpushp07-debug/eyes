#!/usr/bin/env bash
# Every module with its tests for Android, and the API pages written anew:  compile.sh <tree>     1 to 5 minutes, half an hour the first time
cd "${1:?tree}" || exit 1; unset STUDIO_PURE; export WORKERS=3
tools/book3/g.sh --continue mountCheck :engine:apiDump :kernel:apiDump :script:model:apiDump compileDebugUnitTestKotlin :engine:compileTestKotlin :sim:compileTestKotlin :script:compiler:compileTestKotlin :panel:compileTestKotlin 2>&1 | tail -1 | cut -c1-200
L=$(ls -t build/book3-logs/*.log | head -1); grep -aE "^e: |> Task .*FAILED|^BUILD|disappeared|error [A-Z_]+ " "$L" | sort -u | head -60 | cut -c1-260; git status --short | head
