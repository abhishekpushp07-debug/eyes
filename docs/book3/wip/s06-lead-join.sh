# The run before a hash is named in JOIN: first the pure half, then the Android half, on a folder that nobody edits.
S=/tmp/claude-0/s/437526839489/scratchpad/lead; cd /home/user/wt/j; git checkout -q --detach ${1:-book3/s06}; git log --oneline -1
bash tools/book3/g.sh :kernel:test :script:model:test :script:compiler:test :engine:test :sim:test detekt ktlintCheck checkGenericity checkPurity compileTitles simTitles --continue > $S/join1.full 2>&1; echo "pure: $(grep -E '^exit' $S/join1.full | tail -1 | cut -c1-200)"
grep -E ' FAILED$|^e:' $(ls -t build/book3-logs/*.log | head -1) | sort -u | head -20 | cut -c1-250
bash tools/book3/g.sh :apps:files:testDebugUnitTest :apps:photos:testDebugUnitTest :apps:chat:testDebugUnitTest :ui:phone:testDebugUnitTest :surfaces:testDebugUnitTest --continue > $S/join2.full 2>&1; echo "android: $(grep -E '^exit' $S/join2.full | tail -1 | cut -c1-200)"
grep -E ' FAILED$|^e:' $(ls -t build/book3-logs/*.log | head -1) | sort -u | head -30 | cut -c1-250
bash tools/book3/g.sh mountCheck :app:testDebugUnitTest --tests '*PluginWiringTest' > $S/join3.full 2>&1; echo "app: $(grep -E '^exit' $S/join3.full | tail -1 | cut -c1-200)"
grep -E ' FAILED$|^e:' $(ls -t build/book3-logs/*.log | head -1) | sort -u | head | cut -c1-250
