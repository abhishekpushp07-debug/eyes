# Every compiled title on its best road, one after the other.
S=/tmp/claude-0/s/437526839489/scratchpad/lead
for t in "$@"; do
  echo "=== $t"; bash $S/walk.sh '*OrderedWalkTest*' $t "" best
  mkdir -p /home/user/wt/w/build/walks/$t; rm -rf /home/user/wt/w/build/walks/$t/*; cp -rp /home/user/wt/w/app/build/walk/OrderedWalkTest/. /home/user/wt/w/build/walks/$t/ 2>/dev/null
  grep -ho 'finding=[^<]*' /home/user/wt/w/app/build/test-results/testDebugUnitTest/*OrderedWalkTest.xml | sort -u | cut -c1-240
done
