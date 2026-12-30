# The walk of the committed state of s06-a, in a folder of its own.
cd /home/user/wt/w; S=/tmp/claude-0/s/437526839489/scratchpad/lead
git checkout -q --detach s06-a; git log --oneline -1
export STUDIO_WALK=all; export STUDIO_WALK_TITLE="$2" STUDIO_WALK_EPISODE="$3" STUDIO_WALK_ROADS="$4"; rm -rf app/build/walk; rm -f app/build/test-results/testDebugUnitTest/*walk.*.xml
bash tools/book3/g.sh :app:testDebugUnitTest --tests "${1:-studio.app.walk.*}" > $S/walk.full 2>&1; echo "code $?"
grep -nE 'exit |daemon' $S/walk.full | cut -c1-300 | head -5
grep -hE '^e:' $(ls -t build/book3-logs/*.log | head -1) | sort -u | cut -c1-260 | head
python3 - <<'P'
import glob,xml.etree.ElementTree as E,os
for f in sorted(glob.glob("app/build/test-results/testDebugUnitTest/*walk.*.xml")):
    for c in E.parse(f).getroot().iter('testcase'):
        x=c.find('failure'); print(c.get('name'),c.get('time'),'RED' if x is not None else 'green')
        if x is not None: print('   ',x.text[:520].split('\n\tat')[0])
P
# The pictures outlive the next walk.
for d in app/build/walk/*/; do n=$(basename "$d"); [ "$n" = OrderedWalkTest ] && continue; [ -d "$d" ] && { mkdir -p build/walks/$n; rm -rf "build/walks/$n/"*; cp -rp "$d". build/walks/$n/; }; done
