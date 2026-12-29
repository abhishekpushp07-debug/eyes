# batch.py <spec.json>: decision 27. Each spec row: pocket, file, old, new. Breaks all of one module at once when their tests differ; here one row a run is
# too slow, so rows are grouped by "round": every row of a round must turn at least one test red that names it.
import json,sys,subprocess,re,glob,os,time
R=os.environ.get('BATCH','/home/user/eyes-check/'); spec=json.load(open(sys.argv[1]))
def run(module,tests,env):
    e=dict(os.environ,**env); t=time.time()
    out=subprocess.run(['bash','tools/book3/'+('p.sh' if env.get('PURE') else 'g.sh'),module+':'+('testDebugUnitTest' if module.startswith((':surfaces',':apps')) else 'test'),*sum((['--tests','*'+x] for x in tests),[])],cwd=R,env=e,capture_output=True,text=True).stdout
    log=re.search(r'log (build/\S+)',out); txt=open(R+log[1]).read() if log else ''
    red=re.findall(r'^(\S+ > .+) FAILED$',txt,re.M); err=re.findall(r'^e: (.*)',txt,re.M)
    return out.strip().splitlines()[-1][:120], red, err[:2], round(time.time()-t)
for rnd in spec:
    old={}
    for name,f,a,b in rnd['faults']:
        s=open(R+f).read(); old.setdefault(f,s); assert s.count(a)==1,(name,s.count(a)); open(R+f,'w').write(s.replace(a,b))
    try: last,red,err,sec=run(rnd['module'],rnd['tests'],rnd['env'])
    finally:
        for f,s in old.items(): open(R+f,'w').write(s)
    print('##',' + '.join(x[0] for x in rnd['faults']),f'({sec} s)'); print('  ',last); [print('   RED',x) for x in red]; [print('   COMPILE',x[:200]) for x in err]; sys.stdout.flush()
