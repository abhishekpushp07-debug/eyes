"""s09-a-refute.py plan.json: breaks in pure modules in the batches of the plan, each with the reason why its test is red. Every file is put back, also on SIGTERM and SIGINT."""
import json,signal,subprocess,sys,re,collections,time
R=subprocess.run(['git','rev-parse','--show-toplevel'],capture_output=True,text=True).stdout.strip()+'/'
def stop(*_): raise KeyboardInterrupt
signal.signal(signal.SIGTERM,stop)
plan=json.load(open(sys.argv[1])); where=plan['where']
def run(tests):
    mods=sorted({where[t] for t in tests})
    args=sum([[m,*sum([['--tests','*.'+t] for t in sorted(tests) if where[t]==m],[])] for m in mods],[])
    out=subprocess.run(['bash','tools/book3/p.sh',*args,'--continue'],cwd=R,capture_output=True,text=True).stdout
    text=open(R+'build/book3-logs/'+re.findall(r'book3-logs/(\S+\.log)',out)[-1]).read()
    if re.search(r'^e: ',text,re.M): return None,re.findall(r'^e: .*',text,re.M)[:4]
    red=collections.defaultdict(list)
    for c,n,why in re.findall(r'(\w+) > (\w+)\S* FAILED\n\s+(.*)',text): red[c].append((n,why))
    if not red and 'exit 0' not in out: return None,[out[-300:]]
    return red,re.findall(r'\d+ tests, \d+ failed',out)
if '--no-base' not in sys.argv:
    red,info=run({b[4] for x in plan['batches'] for b in x}); print('unbroken:',dict(red) if red is not None else 'NO BUILD',info,flush=True)
    if red is None or red: sys.exit(1)
for batch in plan['batches']:
    old={}; placed=[]; t0=time.time()
    try:
        for f,a,b,rule,t in batch:
            s=open(R+f).read()
            if s.count(a)!=1: print(f'NOT PLACED ({s.count(a)}x) | {rule}',flush=True); continue
            old.setdefault(f,s); open(R+f,'w').write(s.replace(a,b)); placed.append((f,rule,t))
        red,info=run({t for _,_,t in placed})
        if red is None:
            bad=[p for p in placed if any(p[0] in i for i in info)]
            for p in bad: print('NO BUILD |',p[1],'|',' '.join(i for i in info if p[0] in i)[-220:],flush=True); open(R+p[0],'w').write(old[p[0]])
            placed=[p for p in placed if p[0] not in {x[0] for x in bad}]
            red,info=run({t for _,_,t in placed}) if placed and bad else (None,info)
    finally:
        for f,s in old.items(): open(R+f,'w').write(s)
    for _,rule,t in placed:
        if red is None: print('NO BUILD |',rule,'|',str(info)[:300],flush=True); continue
        print('RED' if red.get(t) else 'GREEN','|',rule,'|',t,flush=True)
        for n,why in red.get(t,[])[:4]: print('      ',n,'·',why[:230],flush=True)
    print(f'   {time.time()-t0:.0f} s',flush=True)
print('ALL DONE',flush=True)
