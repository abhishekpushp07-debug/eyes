cd "$(git rev-parse --show-toplevel)"; D=titles/_fixtures/p63/seasons/s1
trap 'git checkout -q -- $D' EXIT
run(){ WORKERS=2 bash tools/book3/p.sh compileTitles -Pstudio.titles=p63 2>/dev/null | tail -1; L=$(ls -t build/book3-logs/*.log | grep -v droid | head -1); grep -n "BIND_\|: error" $L | cut -c1-900 | head -8; }
sed -i 's/\[pin P04\]/[pin P04 x]/' $D/e2.story; echo "--- question 3 without P04"; run; git checkout -q -- $D
sed -i 's/\[pin P03\]/[pin P03 x]/' $D/e2.story; echo "--- question 2 without P03"; run; git checkout -q -- $D
sed -i 's/\[pin P05\]/[pin P05 x]/; s/\[pin P06 x\]/[pin P06]/' $D/e1.story; echo "--- question 1, only the edited comment"; run
