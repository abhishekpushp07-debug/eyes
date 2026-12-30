"""Several breaks in one build. Each names the test that has to see it; no two of a group name the same one."""
import subprocess,re,sys,runpy
import os
r=os.getcwd()+'/'  # run it from the root of a clean worktree that nobody else uses
g=runpy.run_path(sys.argv[1]); base=g['BASE']
only=set(sys.argv[2:])
for name,test,rows in g['G']:
    if only and name not in only: continue
    old={}; live=[]
    for f,n,want,a,b in rows:
        p=r+base[f]; s=open(p).read(); old.setdefault(p,s)
        if s.count(a)!=1: print('NOT ONCE',name,n,s.count(a),flush=True); continue
        open(p,'w').write(s.replace(a,b)); live.append((n,want))
    try: x=subprocess.run(['bash','tools/book3/g.sh','--continue',*test],cwd=r,capture_output=True,text=True).stdout
    finally:
        for p,s in old.items(): open(p,'w').write(s)
    lg=re.search(r'log (build/\S+)',x); x+=open(r+lg.group(1)).read() if lg else ''
    t=set(re.findall(r'> (\w+)(?:\(\))? FAILED',x)); end=re.search(r'exit.*?skipped|exit.*?log',x)
    print(f'-- {name}: {end.group(0) if end else x[-300:]}'+(' COMPILE '+' '.join(re.findall(r'e: .*',x)[:3]) if '\ne: ' in x and not t else ''),flush=True)
    for n,want in live: print(('red  ' if want in t else 'GREEN'),'|',n,'|',want,flush=True)
    print('   also red:',' '.join(sorted(t-{w for _,w in live})),flush=True)
