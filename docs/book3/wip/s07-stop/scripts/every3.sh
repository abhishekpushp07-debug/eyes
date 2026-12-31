cd /home/user/lead; rm -rf */build/test-results */*/build/test-results
bash tools/book3/g.sh --continue :app:testDebugUnitTest --tests '*EveryTool*' 2>&1 | tail -1 | cut -c1-300
python3 /tmp/claude-0/s/204040053741/scratchpad/sum.py /home/user/lead
grep -hE '^e: ' $(ls -t build/book3-logs/*.log | head -1) | cut -c1-260
date -u +%T
