"""Every red test of the results that lie in the tree, with its message; and the counts of each module.   reds.py folder [newer-than-file]"""
import glob,os,sys,xml.etree.ElementTree as E
os.chdir(sys.argv[1]); t=os.path.getmtime(sys.argv[2]) if len(sys.argv)>2 else 0; n={}
for f in glob.glob('**/build/test-results/*/*.xml',recursive=True):
    if os.path.getmtime(f)<t: continue
    r=E.parse(f).getroot(); m=f.split('/build')[0]; a=n.setdefault(m,[0,0,0])
    a[0]+=int(r.get('tests')); a[1]+=int(r.get('failures'))+int(r.get('errors')); a[2]+=int(r.get('skipped'))
    for c in r.iter('testcase'):
        for x in list(c.iter('failure'))+list(c.iter('error')): print('RED',m,r.get('name').split('.')[-1],c.get('name'),'|',(x.get('message') or '')[:400].replace('\n',' / '))
for m,a in sorted(n.items()): print(m,*a)
print('all',*[sum(a[i] for a in n.values()) for i in range(3)])
