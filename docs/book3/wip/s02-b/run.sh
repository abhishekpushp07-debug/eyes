# run.sh <gradle args>: runs, prints the end and each failure
cd /home/user/w/b; O=$S/b; S=$O/stamp.$$ L=$O/run.$$.log; touch $S
for try in 1 2 3; do bash tools/book3/g.sh --continue "$@" > $L 2>&1; c=$?; grep -q "daemon disappeared" $L || break; done; tail -30 $L | cut -c1-260
find . -path '*/build/test-results/*' -name 'TEST-*.xml' -newer $S | xargs -r python3 -c "
import sys,xml.etree.ElementTree as E
for f in sys.argv[1:]:
  for t in E.parse(f).iter('testcase'):
    x=t.find('failure')
    if x is not None: print('RED',t.get('classname').split('.')[-1]+'.'+t.get('name'),'|',(x.get('message') or '')[:260].replace(chr(10),' '))
"
grep "^> Task .* FAILED" $L | sed "s/^/STEP /"; echo "done $c"
