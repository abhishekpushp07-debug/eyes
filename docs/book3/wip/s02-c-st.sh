cd /home/user/w/c; rm -f sim/build/test-results/test/*.xml; a=(); for t in "$@"; do a+=(--tests "*$t"); done
timeout 585 bash tools/book3/p.sh :sim:test "${a[@]}" 2>&1 | tail -3
L=$(ls -t build/book3-logs/*.log | head -1); grep "^e: " $L | cut -c1-260 | head -20
python3 -I - <<'P'
import glob,xml.etree.ElementTree as E,os,time
for f in glob.glob('/home/user/w/c/sim/build/test-results/test/*.xml'):
    if time.time()-os.path.getmtime(f)>600: continue
    r=E.parse(f).getroot()
    for c in r.iter('testcase'):
        for x in c.findall('failure'): print('RED',c.get('classname').split('.')[-1],c.get('name'),'|',(x.get('message') or '')[:900].replace('\n',' '), '|', [l.strip() for l in x.text.split('\n') if 'Test.kt' in l][:2])
P
