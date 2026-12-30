import sys,glob,re,os,collections
root,start=sys.argv[1],os.path.getmtime(sys.argv[2])
c=collections.OrderedDict(); paper=[0,0]
for f in glob.glob(root+'/**/build/test-results/*/TEST-*.xml',recursive=True):
    if os.path.getmtime(f)<start: continue
    h=re.search(r'<testsuite [^>]*>',open(f,errors='replace').read(6000)).group(0)
    n=lambda k:int(re.search(k+r'="(\d+)"',h).group(1))
    m=os.path.relpath(f,root).split('/build/')[0]
    r=c.setdefault(m,[0,0,0]); r[0]+=n('tests'); r[1]+=n('failures')+n('errors'); r[2]+=n('skipped')
    if re.search(r'paper|Paper|Lamp|HeldTilt|\.compare\.',f): paper[0]+=n('tests'); paper[1]+=n('failures')+n('errors')
for m,r in sorted(c.items()): print(m,*r)
print('all',*[sum(r[i] for r in c.values()) for i in range(3)],'· paper',*paper)
