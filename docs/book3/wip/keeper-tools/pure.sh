#!/usr/bin/env bash
# All pure modules whole with guards and titles:  EXTRA="compileTitles simTitles" pure.sh <tree>     11 to 16 minutes beside the Android run
cd "${1:?tree}" || exit 1; export STUDIO_PURE=1 WORKERS=3
tools/book3/g.sh --continue seamCheck mountCheck checkGenericity checkSecrets checkPurity checkModuleGraph $EXTRA :kernel:test :script:model:test :panel:test :testkit:test :script:cli:test :script:compiler:test :engine:test :sim:test 2>&1 | tail -1 | cut -c1-200
L=$(ls -t build/book3-logs/*.log | head -1); grep -aE "^e: |> Task .*FAILED|^BUILD" $L | sort -u | cut -c1-260; grep -aE " FAILED$" $L | sort -u | grep "Test >" || true
