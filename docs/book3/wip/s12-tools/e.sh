cd /home/user/eyes-d; bash tools/book3/g.sh "$@" -Pstudio.titles=tareekh,demo-two,mini,p53,p67,p70,p72,p73 2>&1 | cut -c1-240 | tail -3
grep -hE "^e: |> .* FAILED$" -A2 $(ls -t build/book3-logs/*.log | head -1) | cut -c1-240 | head -${N:-12}
