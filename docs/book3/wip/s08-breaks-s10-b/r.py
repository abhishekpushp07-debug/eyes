"""r.py <groups|-> [i,j] : my breaks of breaks.json, each alone, on the engine classes and then the sim classes; extra test files (scratch) with T=..."""
import sys,os,json,re,subprocess,tempfile,shutil,fcntl,time
B='/tmp/claude-0/s/980050290963/scratchpad/b10/'
os.environ['S08_Q']=B[:-1]
sys.path.insert(0,'/home/user/s08-lead/docs/book3/wip/s08-lead-tools')
os.chdir('/home/user/s08-s10')
import q
R=q.R
LINKS=['script/model/src/test/fixtures','script/compiler/src/test/fixtures','script/compiler/build/fixtures','docs','engine/api','kernel/src/test/fixtures','testkit/src/test/fixtures']
def comp(files,cp,friends,name,out):
    r=subprocess.run(['java','-Xmx700m','-XX:TieredStopAtLevel=1','-cp',':'.join(q.own),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-cp',cp,'-Xfriend-paths='+','.join(friends),'-module-name',name,'-jvm-target','17','-progressive','-Werror','-d',out,'-Xplugin='+q.plug[0]]+files,capture_output=True,text=True,env=q.env)
    return None if r.returncode==0 else (r.stdout+r.stderr)[:1500]
def run(brk,sets,extra):
    d=tempfile.mkdtemp(dir=B+'q'); root=d+'/root'; over=d+'/over'
    os.makedirs(over); os.makedirs(root)
    try:
        open(root+'/settings.gradle.kts','w').close(); shutil.copytree(R+'titles/_fixtures',root+'/titles/_fixtures')
        for l in LINKS:
            if os.path.isdir(R+l): os.makedirs(os.path.dirname(root+'/'+l),exist_ok=True); os.symlink(R+l,root+'/'+l)
        os.makedirs(root+'/build',exist_ok=True); os.symlink(R+'build/titles',root+'/build/titles')
        texts={}
        for f,o,n in brk:
            t=texts.get(f) or open(R+f).read(); assert t.count(o)==1,('COUNT',t.count(o),f,o); texts[f]=t.replace(o,n,1)
        cps={m:open(B+f'cp_{m}.txt').read() for m,_ in sets}; anycp=[x for x in ':'.join(cps.values()).split(':') if os.path.exists(x)]
        kt={}
        for f,t in texts.items():
            p=d+'/src/'+f; os.makedirs(os.path.dirname(p),exist_ok=True); open(p,'w').write(t); kt.setdefault(q.module(f),[]).append(p)
        for m,files in kt.items():
            main=R+m+'/build/classes/kotlin/main'; name=[x for x in os.listdir(main+'/META-INF') if x.endswith('.kotlin_module')][0][:-14]
            e=comp(files,':'.join([main]+anycp),[main],name,over)
            if e: return ['DID NOT COMPILE '+e]
        res=[]
        for m,tests in sets:
            tover=d+'/tover_'+m; os.makedirs(tover); tests=list(tests)
            tf=extra.get(m,[])
            if tf:
                mm=m.replace('_','/'); main=R+mm+'/build/classes/kotlin/main'; test=R+mm+'/build/classes/kotlin/test'
                name=[x for x in os.listdir(test+'/META-INF') if x.endswith('.kotlin_module')][0][:-14]
                e=comp(tf,':'.join([over]+anycp),[main,test,over],name,tover)
                if e: return ['TESTS DID NOT COMPILE '+e]
                for f in tf:
                    t=open(f).read(); n=re.search(r'^package (.*)',t,re.M)[1]+'.'+os.path.basename(f)[:-3]
                    if '@Test' in t and n not in tests: tests.append(n)
            try: r=subprocess.run(['java','-Xmx800m','-cp',tover+':'+over+':'+cps[m],'org.junit.runner.JUnitCore']+tests,capture_output=True,text=True,cwd=root,env=q.env,timeout=int(os.environ.get('S08_WAIT','150')))
            except subprocess.TimeoutExpired as late: res.append(f'{m}: NEVER ENDS '+(late.stdout or b'').decode()[-200:]); continue
            out=r.stdout
            for l in out.splitlines():
                i=l.find('PROBE')
                if i>=0: res.append('   '+l[i:][:700])
            reds=re.findall(r'^\d+\) (\w+)\(([\w.]+)\)\n(.*(?:\n(?!\s+at ).*){0,2})',out,re.M)
            n=re.search(r'OK \((\d+) test|Tests run: (\d+),  Failures: (\d+)',out)
            if not n: res.append(f'{m}: NO TEST RAN '+(out+r.stderr)[-600:]); continue
            s=f'{m}: {n[1] or n[2]} tests, {len(reds)} red'
            for a,b,why in reds[:int(os.environ.get("REDS","6"))]: s+=f'\n     RED {b.split(".")[-1]}.{a} · {" ".join(why.split())[:int(os.environ.get("WIDE","230"))]}'
            res.append(s)
        return res
    finally: shutil.rmtree(d,ignore_errors=True)
if __name__=='__main__':
    one=open('/tmp/book3-q.lock','w')
    E=os.environ
    eng=E['ENG'].split() if 'ENG' in E else open(B+'engine.txt').read().split(); sim=E['SIM'].split() if 'SIM' in E else open(B+'sim.txt').read().split()
    com=E.get('COM','').split()
    sets=[(m,[x if '.' in x else {'engine':'studio.engine.','sim':'studio.sim.','script_compiler':'studio.script.compiler.'}[m]+x for x in t]) for m,t in (('engine',eng),('sim',sim),('script_compiler',com)) if t or E.get('T_'+m)]
    extra={m:[x for x in E.get('T_'+m,'').split(',') if x] for m,_ in sets}
    if sys.argv[1]=='-':
        fcntl.flock(one,fcntl.LOCK_EX); t=time.time(); print('CLEAN','\n'.join(run([],sets,extra)),f'{time.time()-t:.0f}s'); sys.exit()
    G=json.load(open(B+'breaks.json')); N=json.load(open(B+'names.json'))
    for g in sys.argv[1].split(','):
        pick=[int(x) for x in sys.argv[2].split(',')] if len(sys.argv)>2 else range(len(G[g]))
        for i in pick:
            fcntl.flock(one,fcntl.LOCK_EX); t=time.time(); res=run(G[g][i],sets,extra); fcntl.flock(one,fcntl.LOCK_UN)
            print(f'## {g}.{i} {N[g][i]}\n    '+'\n    '.join(res),f'{time.time()-t:.0f}s',flush=True)
