# go.sh "line" "line"...: sends orders and prints what they answered
S=/tmp/claude-0/s/146179328951/scratchpad; H=${H:-$S/w/seen}
b=$(wc -l < $H/orders.txt); s=$(wc -l < $H/log.txt)
for l in "$@"; do echo "$l" >> $H/orders.txt; done
e=$((b+$#)); for i in $(seq 200); do grep -q "^ok $e\$" $H/log.txt && break; sleep 0.5; done
tail -n +$((s+1)) $H/log.txt | grep -v '^ok '
