"""Breaks of an Android module, one at a time and out of the tree. Compiles the broken main files (and any test files newer than the build) over
the built classes and runs test classes with JUnit. One of these on the whole computer (the lock of q.py), no Gradle.
droid.py <json|-> <group[,group]|whole> <module> [-n i,j] <TestClass> ...        S08_D: folder written by droid.init.gradle"""
import fcntl, glob, json, os, re, shutil, subprocess, sys, tempfile, time
R=os.getcwd()+'/'; D=os.environ['S08_D']+'/'
c=os.path.expanduser('~/.gradle/caches/modules-2/files-2.1/')
def jar(g,n,v): return glob.glob(f'{c}{g}/{n}/{v}/*/{n}-{v}.jar')[0]
def ver(k): return re.search(rf'^{k} = "(.*)"',open(R+'gradle/libs.versions.toml').read(),re.M)[1]
k,co=ver('kotlin'),ver('coroutines')
own=[jar('org.jetbrains.kotlin','kotlin-compiler-embeddable',k)]+[jar('org.jetbrains.kotlin',n,k) for n in ('kotlin-stdlib','kotlin-script-runtime','kotlin-daemon-embeddable')]
own+=[sorted(glob.glob(c+'org.jetbrains.kotlin/kotlin-reflect/*/*/kotlin-reflect-*[0-9].jar'))[-1],jar('org.jetbrains.kotlinx','kotlinx-coroutines-core-jvm',co),sorted(glob.glob(c+'org.jetbrains/annotations/*/*/annotations-*[0-9].jar'))[-1]]
env={**os.environ,'JAVA_TOOL_OPTIONS':'','_JAVA_OPTIONS':''}
def lines(n): return open(D+n+'.txt').read().split('\n')
def setup(m):
    java,wd,heap=lines('java_'+m); return dict(java=java,wd=wd,heap=heap,cp=open(D+f'cp_{m}.txt').read(),args=[a for a in lines('args_'+m) if a and not a.startswith('-Xmx')],
      main=lines('main_'+m),test=lines('test_'+m),free=[x for x in lines('free_'+m) if x])
def kotlinc(files,out,cp,friends,name,plugins,free,java='java'):
    return subprocess.run(['java','-Xmx1400m','-XX:TieredStopAtLevel=1','-cp',':'.join(own),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-cp',cp,'-Xfriend-paths='+','.join(friends),
      '-module-name',name,'-jvm-target','17','-progressive','-Werror','-d',out]+free+['-Xplugin='+p for p in plugins if p]+files,capture_output=True,text=True,env=env)
def name_of(d):
    x=glob.glob(d+'/META-INF/*.kotlin_module'); return os.path.basename(x[0])[:-14] if x else 'm'
def run(m, brk, tests, extra):
    S=setup(m); mod=D.rstrip('/')+'/w'; os.makedirs(mod,exist_ok=True); d=tempfile.mkdtemp(dir=mod); over=d+'/over'; os.makedirs(over)
    try:
        texts={}
        for f,o,n in brk:
            t=texts.get(f) or open(R+f).read(); assert t.count(o)>=1,('NOT FOUND',f,o); texts[f]=t.replace(o,n,1)
        kt=[]
        for f,t in texts.items():
            p=d+'/src/'+f; os.makedirs(os.path.dirname(p),exist_ok=True); open(p,'w').write(t); kt.append((f,p))
        by={}
        for f,p in kt: by.setdefault(f.split('/src/')[0].replace('/',':').split(':')[-1],[]).append(p)
        for mm,files in by.items():
            M=setup(mm) if os.path.exists(D+f'main_{mm}.txt') else None
            if M: main,libs,plug=M['main']; free=M['free']
            else:
                root=[x.split('/src/')[0] for x in texts if x.split('/src/')[0].endswith(mm)][0]; main=R+root+'/build/classes/kotlin/main'; libs=S['cp']; plug=':'.join(x for x in S['main'][2].split(':') if 'serialization' in x); free=[]
            r=kotlinc(files,over,main+':'+libs,[main],name_of(main),plug.split(':'),free)
            if r.returncode: return 'DID NOT COMPILE '+(r.stdout+r.stderr)[:1200]
        if extra:
            tdir,libs,plug=S['test']; main=S['main'][0]
            r=kotlinc([R+x for x in extra],over,over+':'+tdir+':'+main+':'+libs,[over,main,tdir],name_of(tdir),plug.split(':'),S['free'])
            if r.returncode: return 'TEST DID NOT COMPILE '+(r.stdout+r.stderr)[:2500]
        t0=time.time()
        try: r=subprocess.run([S['java'],'-Xmx1800m']+S['args']+['-cp',over+':'+S['cp'],'org.junit.runner.JUnitCore']+tests,capture_output=True,text=True,cwd=S['wd'],env=env,timeout=int(os.environ.get('S08_WAIT','300')))
        except subprocess.TimeoutExpired as late: return 'NEVER ENDS '+(late.stdout or b'').decode()[-300:]
        out=r.stdout
        if os.environ.get('S08_OUT'): open(os.environ['S08_OUT'],'w').write(out+r.stderr)
        reds=re.findall(r'^\d+\) (\w+)\(([\w.]+)\)\n(.*)',out,re.M)
        n=re.search(r'OK \((\d+) test|Tests run: (\d+),  Failures: (\d+)',out)
        if not n: return 'NO TEST RAN '+(out+r.stderr)[-1500:]
        s=f'{n[1] or n[2]} tests, {len(reds)} red, {time.time()-t0:.0f} s'
        for a,b,why in reds: s+=f'\n     RED {b.split(".")[-1]}.{a} · {why[:260]}'
        return s
    finally: shutil.rmtree(d,ignore_errors=True)
if __name__=='__main__':
    a=sys.argv[1:]; only=None; extra=[]
    if '-n' in a: i=a.index('-n'); only={int(x) for x in a[i+1].split(',')}; del a[i:i+2]
    if '-t' in a: i=a.index('-t'); extra=a[i+1].split(','); del a[i:i+2]
    one=open('/tmp/book3-q.lock','w'); fcntl.flock(one,fcntl.LOCK_EX)
    if a[1]=='whole': print('whole'); print('   ',run(a[2],[],a[3:],extra),flush=True); sys.exit()
    G=json.load(open(a[0]))
    for g in a[1].split(','):
        for i,b in enumerate(G[g]):
            if only and i not in only: continue
            b=b if isinstance(b[0],list) else [b]
            print(f'{g}{i} '+' + '.join(f'{x[0].split("/")[-1]}: {x[1].strip()[:70]!r} -> {x[2].strip()[:60]!r}' for x in b)); print('   ',run(a[2],b,a[3:],extra),flush=True)
