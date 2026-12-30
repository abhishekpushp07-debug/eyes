cd /home/user/w/c; timeout 580 bash tools/book3/p.sh :script:compiler:test --tests '*ZzBreak*' -i 2>&1 | tail -1
L=$(ls -t build/book3-logs/*.log | head -1); grep "^e: " $L | cut -c1-250 | head; grep -o "ZZ .*" $L
