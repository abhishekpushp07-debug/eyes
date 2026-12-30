"""Breaks one at a time and out of the tree: compiles the broken file over the built classes, or copies the title with a break in it, and runs test classes.
q.py <json> <group> <module cp name> <TestClass> ...     list: {"group": [[file, old, new], ...]}"""
import fcntl, glob, json, os, re, shutil, subprocess, sys, tempfile
# First once in the tree: ./gradlew -I docs/book3/wip/s08-lead-tools/cp.init.gradle :sim:printCp :engine:printCp :script:compiler:printCp (it writes the class paths to $S08_Q).
R=os.getcwd()+'/'; S=os.environ.get('S08_Q','/tmp/s08-q')+'/'
c=os.path.expanduser('~/.gradle/caches/modules-2/files-2.1/')
def jar(g,n,v): return glob.glob(f'{c}{g}/{n}/{v}/*/{n}-{v}.jar')[0]
def ver(k): return re.search(rf'^{k} = "(.*)"',open(R+'gradle/libs.versions.toml').read(),re.M)[1]
k,co=ver('kotlin'),ver('coroutines')
own=[jar('org.jetbrains.kotlin','kotlin-compiler-embeddable',k)]+[jar('org.jetbrains.kotlin',n,k) for n in ('kotlin-stdlib','kotlin-script-runtime','kotlin-daemon-embeddable')]
own+=[sorted(glob.glob(c+'org.jetbrains.kotlin/kotlin-reflect/*/*/kotlin-reflect-*[0-9].jar'))[-1],jar('org.jetbrains.kotlinx','kotlinx-coroutines-core-jvm',co),sorted(glob.glob(c+'org.jetbrains/annotations/*/*/annotations-*[0-9].jar'))[-1]]
plug=glob.glob(c+f'org.jetbrains.kotlin/kotlin-serialization-compiler-plugin-embeddable/{k}/*/*{k}.jar')
env={**os.environ,'JAVA_TOOL_OPTIONS':'','_JAVA_OPTIONS':''}
def module(f): return f.split('/src/')[0]
def run(brk, cp, tests):
    os.makedirs(S+'q',exist_ok=True); d=tempfile.mkdtemp(dir=S+'q'); root=d+'/root'; over=d+'/over'; os.makedirs(over); os.makedirs(root)
    try:
        open(root+'/settings.gradle.kts','w').close()
        shutil.copytree(R+'titles/_fixtures',root+'/titles/_fixtures')
        if os.path.isdir(R+'build/titles'): os.makedirs(root+'/build'); os.symlink(R+'build/titles',root+'/build/titles')  # read only: a broken title is compiled by the test itself
        texts={}
        for f,o,n in brk:
            t=texts.get(f) or open(R+f).read(); assert t.count(o)>=1,('NOT FOUND',f,o); texts[f]=t.replace(o,n,1)
        kt={}
        for f,t in texts.items():
            if f.endswith('.kt'):
                p=d+'/src/'+f; os.makedirs(os.path.dirname(p)); open(p,'w').write(t); kt.setdefault(module(f),[]).append(p)
            else: open(root+'/'+f,'w').write(t)
        for m,files in kt.items():
            main=R+m+'/build/classes/kotlin/main'; name=[x for x in os.listdir(main+'/META-INF') if x.endswith('.kotlin_module')][0][:-14]
            mcp=[x for x in cp.split(':') if os.path.exists(x)]
            r=subprocess.run(['java','-Xmx900m','-cp',':'.join(own),'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-cp',':'.join([main]+mcp),'-Xfriend-paths='+main,'-module-name',name,'-jvm-target','17','-progressive','-Werror','-d',over]+(['-Xplugin='+plug[0]] if plug else [])+files,capture_output=True,text=True,env=env)
            if r.returncode: return 'DID NOT COMPILE '+(r.stdout+r.stderr)[:900]
        try: r=subprocess.run(['java','-Xmx1200m','-cp',over+':'+cp,'org.junit.runner.JUnitCore']+tests,capture_output=True,text=True,cwd=root,env=env,timeout=int(os.environ.get('S08_WAIT','120')))
        except subprocess.TimeoutExpired as late: return 'NEVER ENDS '+(late.stdout or b'').decode()[:200]
        out=r.stdout
        reds=re.findall(r'^\d+\) (\w+)\(([\w.]+)\)\n(.*)',out,re.M)
        n=re.search(r'OK \((\d+) test|Tests run: (\d+),  Failures: (\d+)',out)
        if not n: return 'NO TEST RAN '+(out+r.stderr)[-600:]
        s=f'{n[1] or n[2]} tests, {len(reds)} red'
        for a,b,why in reds: s+=f'\n     RED {b.split(".")[-1]}.{a} · {why[:260]}'
        return s
    finally: shutil.rmtree(d,ignore_errors=True)
if __name__=='__main__':
    one=open('/tmp/book3-q.lock','w'); fcntl.flock(one,fcntl.LOCK_EX)  # one of these on the whole computer: two beside a build ran it out of memory on 30 December
    G=json.load(open(sys.argv[1])); cp=open(S+'cp_'+sys.argv[3]+'.txt').read()
    for g in sys.argv[2].split(','):
        for i,b in enumerate(G[g]):
            b=b if isinstance(b[0],list) else [b]
            print(f'{g}{i} '+' + '.join(f'{x[0].split("/")[-1]}: {x[1][:70]!r} -> {x[2][:60]!r}' for x in b)); print('   ',run(b,cp,sys.argv[4:]),flush=True)
