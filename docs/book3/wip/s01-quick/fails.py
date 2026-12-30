import sys,glob,re,xml.etree.ElementTree as E,time,os
root=sys.argv[1]; since=float(sys.argv[2]) if len(sys.argv)>2 else 0
n=int(sys.argv[3]) if len(sys.argv)>3 else 420
for f in sorted(glob.glob(root+'/**/build/test-results/**/TEST-*.xml',recursive=True)):
    if os.path.getmtime(f)<since: continue
    for c in E.parse(f).getroot().iter('testcase'):
        for x in list(c.iter('failure'))+list(c.iter('error')):
            t=x.text or ''; at=[l.strip() for l in t.splitlines() if 'studio.' in l and '.kt:' in l][:3]
            print('##',c.get('classname').split('.')[-1],c.get('name')); print('  ',(x.get('message') or '')[:n].replace('\n','\n   ')); print('  ',' | '.join(re.sub(r'^at (.*?/)?(//)?','',a).split('(')[-1].rstrip(')') for a in at))
