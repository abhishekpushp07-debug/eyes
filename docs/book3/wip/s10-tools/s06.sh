cd /home/user/s10-q
bash tools/book3/g.sh :app:testDebugUnitTest --tests '*OpenQuestionWalkTest' --tests '*StaleGlassTest' --tests '*CalledAwayWalkTest' --continue 2>&1 | tail -1 | cut -c1-200; python3 /home/user/s10-t/sum.py . testDebugUnitTest app | cut -c1-900; grep -E "^e: " $(ls -t build/book3-logs/*.log | head -1) | head -5
