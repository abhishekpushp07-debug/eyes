# Android compile of every module with its tests, and the APK
cd $1; unset STUDIO_PURE; export WORKERS=3
tools/book3/g.sh --continue mountCheck :engine:apiDump :script:model:apiDump compileDebugUnitTestKotlin :engine:compileTestKotlin :sim:compileTestKotlin :script:compiler:compileTestKotlin :panel:compileTestKotlin 2>&1 | tail -1 | cut -c1-200
L=$(ls -t build/book3-logs/*.log | head -1); grep -aE "^e: |> Task .*FAILED|^BUILD|disappeared|error [A-Z_]+ " "$L" | sort -u | head -60 | cut -c1-260; grep -a -A6 "What went wrong" $L | grep "^>" | sort -u | head; date -u +%H:%M:%S
