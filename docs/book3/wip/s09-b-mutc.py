"""s09-b-mutc.py plan.json: breaks in pure modules, one per test class and build. Every file is put back, also on SIGTERM and SIGINT."""
import json,signal,subprocess,sys,re,collections
R=subprocess.run(['git','rev-parse','--show-toplevel'],capture_output=True,text=True).stdout.strip()+'/'
def stop(*_): raise KeyboardInterrupt
signal.signal(signal.SIGTERM,stop)
plan=json.load(open(sys.argv[1])); tests=sorted({b[4] for b in plan['breaks']})
def run():
    out=subprocess.run(['bash','tools/book3/p.sh',*sum([[m,*sum([['--tests','*.'+t] for t in tests if plan['where'][t]==m],[])] for m in sorted(set(plan['where'].values()))],[]),'--continue'],cwd=R,capture_output=True,text=True).stdout
    text=open(R+'build/book3-logs/'+re.findall(r'book3-logs/(\S+\.log)',out)[-1]).read()
    if re.search(r'^e: ',text,re.M): return None,re.findall(r'^e: .*',text,re.M)[:3]
    red=collections.defaultdict(list)
    for c,n in re.findall(r'(\w+) > (\w+)\S* FAILED',text): red[c].append(n)
    if not red and 'exit 0' not in out: return None,[out[-200:]]
    return red,re.findall(r'\d+ tests',out)
red,info=run(); print('unbroken:',dict(red) if red is not None else 'NO BUILD',info,flush=True)
if red is None or red: sys.exit(1)
q=collections.defaultdict(list)
for b in plan['breaks']: q[b[4]].append(b)
while any(q.values()):
    batch=[v.pop(0) for v in q.values() if v]; old={}; placed=[]
    try:
        for f,a,b,rule,t in batch:
            s=open(R+f).read()
            if s.count(a)!=1: print(f'NOT PLACED ({s.count(a)}x) | {rule}',flush=True); continue
            old.setdefault(f,s); open(R+f,'w').write(s.replace(a,b)); placed.append((rule,t))
        red,info=run()
        if red is None:
            bad=[x for x in batch if any(x[0].split('/')[-1] in i for i in info)]
            for x in bad:
                print('NO BUILD |',x[3],'|',info[0][-160:],flush=True)
                if x[0] in old: open(R+x[0],'w').write(old[x[0]])
            placed=[(r,t) for r,t in placed if r not in {x[3] for x in bad}]
            red,info=run()
    finally:
        for f,s in old.items(): open(R+f,'w').write(s)
    for rule,t in placed:
        print(('NO BUILD' if red is None else 'RED' if red.get(t) else 'GREEN'),'|',rule,'|','; '.join(info if red is None else red.get(t,[]))[:260],flush=True)
    extra=set(red or {})-{t for _,t in placed}
    if extra: print('   also red:',extra,flush=True)
