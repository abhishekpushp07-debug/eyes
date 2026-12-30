cd "$(git rev-parse --show-toplevel)" || exit 1; S=/tmp/claude-0/s/927380556413/scratchpad/w2
run() { echo "=== $1"; python3 $S/group.py $S/comp.json $1 bash tools/book3/p.sh :script:compiler:test --tests '*BenchSidecarTest' --tests '*SoundBindingTest' --tests '*SoundPackTest'; }
run 0,1,3,10,11,12,14,15,17,18,20,21,22,23,27; run 5,6,24,25,26; run 2,7,9,13; run 4,8,16
