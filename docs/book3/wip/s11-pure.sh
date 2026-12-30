# pure run of a trial tree; prints compile errors, failed tasks, failed tests
cd $1; export STUDIO_PURE=1 WORKERS=3; touch /tmp/claude-0/s/162015290044/scratchpad/tp
tools/book3/g.sh --continue mountCheck checkGenericity checkSecrets checkPurity checkModuleGraph $EXTRA :kernel:test :script:model:test :panel:test :testkit:test :script:cli:test :script:compiler:test :engine:test :sim:test 2>&1 | tail -1 | cut -c1-200
L=$(ls -t build/book3-logs/*.log | head -1); echo "log $L"; date -u +%H:%M
grep -aE "^e: |> Task .*FAILED|^BUILD" $L | sort -u | cut -c1-260
grep -aE "error [A-Z_]+ " $L | sort -u | cut -c1-200 | head -30
grep -aE " FAILED$" $L | sort -u | grep "Test >" || true
