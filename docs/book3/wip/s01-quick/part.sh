cd /home/user/eyes && bash tools/book3/p.sh "$@" --continue | tail -1
L=build/book3-logs/$(ls -t build/book3-logs | grep 'log$' | head -1)
grep -E '^> Task .* FAILED|> .* FAILED$|^e: |tests completed' $L | sed 's#file:///home/user/eyes/##' | sort -u | cut -c1-220 | head -60
