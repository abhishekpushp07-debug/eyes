# One Gradle at a time, nothing begins after 00:30 UTC. Waits for and.sh to end.
source /tmp/claude-0/s/781144393200/scratchpad/r17/lib.sh night
late() { [ "$(date -u +%Y%m%d%H%M)" -ge 202612310030 ]; }
until grep -q '^end' /tmp/claude-0/s/781144393200/scratchpad/r17/and/sum.txt; do sleep 5; done
A=(); for c in A B C D E F G H I J K L M N O P Q R S T U V W X Y Z; do A+=(--tests "studio.surfaces.$c*"); done
B=(); for c in bench compare field grounds leak paper place search timeline unlock; do B+=(--tests "studio.surfaces.$c.*"); done
late || step surfaces1 l g.sh :surfaces:testDebugUnitTest "${A[@]}"
late || step surfaces2 l g.sh :surfaces:testDebugUnitTest "${B[@]}"
late || step sim p p.sh :sim:test :testkit:test
late || step evidence l g.sh :apps:evidence:testDebugUnitTest
late || step photos l g.sh :apps:photos:testDebugUnitTest
late || step own ../eyes g.sh :apps:social:testDebugUnitTest
echo end >> $S/sum.txt
