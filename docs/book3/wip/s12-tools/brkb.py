# all breaks of a batch in one run: brkb.py list.txt batch,batch Test...
import subprocess,re,sys,os
os.environ['WORKERS']='1'
R='/home/user/eyes-c/'; B=R+'surfaces/src/main/kotlin/studio/surfaces/timeline/'
M=eval(open(sys.argv[1]).read()); T=sys.argv[2:]
args=[a for t in T for a in ('--tests','studio.surfaces.timeline.'+t)]
def run(args):
    r=subprocess.run(['bash','tools/book3/g.sh',':surfaces:testDebugUnitTest']+args,cwd=R,capture_output=True,text=True)
    t=open(R+re.findall(r'· log (\S+)',r.stdout)[-1]).read()
    return re.findall(r'(\w+Test) > (\w+) FAILED',t),re.findall(r'e: (.*)',t),r.stdout.strip().split('\n')[-1]
for batch in M:
    old={}
    try:
        for f,what,a,b in batch:
            p=B+f+'.kt'; s=open(p).read(); old.setdefault(p,s)
            if s.count(a)!=1: print('NOT FOUND',s.count(a),f,what,flush=True); continue
            open(p,'w').write(s.replace(a,b,1))
        tests,e,last=run(args)
        print([x[1] for x in batch],'\n  ->',[t[1] for t in tests] or 'SURVIVES',e[:2],last[:60],flush=True)
    finally:
        for p,s in old.items(): open(p,'w').write(s)
print('end')
