# t.sh <gradle args>: one Android run of :surfaces, then what failed in it
start=$(date +%s)
WORKERS=1 bash tools/book3/g.sh --continue "$@" 2>&1 | grep -E "^exit|e: |What went wrong|disappeared" | cut -c1-300
python3 - $start <<'P'
import glob,os,sys,xml.etree.ElementTree as E
for m in ('surfaces','script/model','ui/phone','apps/files'):
  for f in glob.glob(m+'/build/test-results/*/TEST-*.xml'):
    if os.path.getmtime(f)<int(sys.argv[1]): continue
    for c in E.parse(f).getroot().iter('testcase'):
      for k in ('failure','error'):
        if c.find(k) is not None: print('RED',c.get('classname').split('.')[-1],c.get('name'),(c.find(k).get('message') or '')[:420].replace('\n',' '))
P
echo ALLDONE
