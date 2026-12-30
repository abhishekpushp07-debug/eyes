"""muta.py plan.json: breaks in one Android module. A build holds one break per slot; a red test belongs to the slot whose classes it is in."""
import json,signal,subprocess,sys,re,collections,time
R=subprocess.run(['git','rev-parse','--show-toplevel'],capture_output=True,text=True).stdout.strip()+'/'
def stop(*_): raise KeyboardInterrupt
signal.signal(signal.SIGTERM,stop)
plan=json.load(open(sys.argv[1])); slots=plan['slots']; task=plan['task']
allt=sorted({t for s in slots.values() for t in s})
def run(tests):
    out=subprocess.run(['bash','build/droid.sh',task,*sum([['--tests','*.'+t] for t in tests],[]),'-x','compileTitles','--continue'],cwd=R,capture_output=True,text=True).stdout
    text=open(re.findall(r'log (\S+\.log)',out)[-1]).read()
    if re.search(r'^e: ',text,re.M): return None,re.findall(r'^e: .*',text,re.M)[:3]
    red=collections.defaultdict(list)
    for c,n in re.findall(r'(\w+) > (\w+).* FAILED',text): red[c].append(n)
    n=sum(int(x) for x in re.findall(r'tests="(\d+)"',out))
    if not red and 'exit 0' not in out: return None,[out[-300:]]
    return red,[f'{n} tests']
red,info=run(allt); print('unbroken:',dict(red) if red is not None else 'NO BUILD',info,flush=True)
if red is None or red: sys.exit(1)
q=collections.defaultdict(list)
for b in plan['breaks']: q[b[4]].append(b)
while any(q.values()):
    batch=[v.pop(0) for v in q.values() if v]; old={}; placed=[]; t0=time.time()
    try:
        for f,a,b,rule,t in batch:
            s=open(R+f).read()
            if s.count(a)!=1: print(f'NOT PLACED ({s.count(a)}x) | {rule}',flush=True); continue
            old.setdefault(f,s); open(R+f,'w').write(s.replace(a,b)); placed.append((rule,t))
        if not placed: continue
        red,info=run(sorted({x for _,t in placed for x in slots[t]}))
    finally:
        for f,s in old.items(): open(R+f,'w').write(s)
    for rule,t in placed:
        mine=[n for c in slots[t] for n in (red or {}).get(c,[])]
        print(('NO BUILD' if red is None else 'RED' if mine else 'GREEN'),'|',rule,'|','; '.join(info if red is None else mine)[:260],f'| {time.time()-t0:.0f}s',flush=True)
