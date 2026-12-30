"""muta.py plan.json...: as docs/book3/wip/s09-b-muta.py, and says why each test is red."""
import json,signal,subprocess,sys,re,collections,time,glob,os,html
R='/home/user/w/c/'
def stop(*_): raise KeyboardInterrupt
signal.signal(signal.SIGTERM,stop)
def run(task,tests):
    t=time.time()-1; module=task.split(':testDebug')[0].strip(':').replace(':','/')
    out=subprocess.run(['bash','build/droid.sh',task,*sum([['--tests','*.'+x] for x in tests],[]),'-x','compileTitles','--continue'],cwd=R,capture_output=True,text=True).stdout
    log=open(re.findall(r'log (\S+\.log)',out)[-1]).read()
    if re.search(r'^e: ',log,re.M): return None,re.findall(r'^e: .*',log,re.M)[:3]
    red=collections.defaultdict(list); n=0
    for f in glob.glob(R+module+'/build/test-results/testDebugUnitTest/TEST-*.xml'):
        if os.path.getmtime(f)<t: continue
        s=open(f).read(); n+=s.count('<testcase ')
        for m in re.finditer(r'<testcase name="([^"]+)" classname="([^"]+)"[^>]*>\s*<failure message="([^"]{0,400})[^>]*>(.*?)</failure>',s,re.S):
            line=re.findall(r'\((\w+Test)\.kt:(\d+)\)',m[4])[:1]
            c=m[2].split('.')[-1]; c='SocialA11yTest' if 'print' in m[2] or 'print' in m[1] else c
            red[c].append(f"{m[1]}@{line[0][1] if line else '?'}: {html.unescape(m[3])[:170]!r}")
    if not red and 'exit 0' not in out: return None,[out[-300:]]
    return red,[f'{n} tests']
for path in sys.argv[1:]:
    plan=json.load(open(path)); slots=plan['slots']; task=plan['task']
    red,info=run(task,sorted({t for s in slots.values() for t in s})); print('=====',path,'unbroken:',dict(red) if red is not None else 'NO BUILD',info,flush=True)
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
            red,info=run(task,sorted({x for _,t in placed for x in slots[t]}))
        finally:
            for f,s in old.items(): open(R+f,'w').write(s)
        for rule,t in placed:
            mine=[c+'.'+n for c in slots[t] for n in (red or {}).get(c,[])]
            print('NO BUILD' if red is None else 'RED' if mine else 'GREEN','|',rule,f'| {time.time()-t0:.0f}s',flush=True)
            for x in (info if red is None else mine)[:6]: print('      ',x,flush=True)
