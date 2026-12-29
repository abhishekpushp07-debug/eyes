cd /home/user/wt/a; S=/tmp/claude-0/s/146179328951/scratchpad/w; touch $S/mark9
WALK_CP=$S/walkcp.txt bash tools/book3/g.sh --continue -I $S/cp.init.gradle --no-configuration-cache $EXTRA :app:printWalkCp > $S/m3.txt 2>&1
tail -1 $S/m3.txt; grep -hE '^e: ' $S/m3.txt | head
python3 - $S/mark9 <<'P'
import glob,os,re,sys,html
m=os.path.getmtime(sys.argv[1])
for f in glob.glob('/home/user/wt/a/*/build/test-results/*/TEST-*.xml'):
    if os.path.getmtime(f)<m: continue
    t=html.unescape(open(f).read()); print(*re.search(r'<testsuite name="([^"]*)" tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"',t).groups())
    for n,b in re.findall(r'<testcase name="([^"]*)"[^>]*[^/]>\s*<failure ([\s\S]{0,900})',t): print('   RED',n,b)
P
