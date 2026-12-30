cd "$(git rev-parse --show-toplevel)" || exit 1; S=/tmp/claude-0/s/927380556413/scratchpad/w2
run() { echo "=== $1"; python3 $S/group.py $S/eng.json $1 bash tools/book3/p.sh :engine:test --tests 'studio.engine.bench.*'; }
echo "=== clean"; bash tools/book3/p.sh :engine:test --tests 'studio.engine.bench.*' :sim:test --tests '*BenchTitleTest' --tests '*BenchAnswersTest'
run 1,2,9,10,16,18,19; run 3,6,15; run 0,4,11,14; run 5,12,17; run 7,13; run 8
sim() { echo "=== sim $1"; python3 $S/group.py $S/sim.json $1 bash tools/book3/p.sh :sim:test --tests '*BenchTitleTest' --tests '*BenchAnswersTest'; }
sim 0; sim 1; sim 2; sim 3
