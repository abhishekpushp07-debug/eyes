"""Surfaces tests without the Gradle line, over the classes Gradle built last (crew-a/run/base).
fast.py base                      copies them
fast.py run|record <Test>...      compiles what differs from them, runs the tests, compares or records pictures
fast.py brk <list.py> <Test>...   each change of the list alone
fast.py brk <list.py> --only <text> <Test>..."""
import subprocess,sys,pathlib,shutil,glob,os,re,hashlib,fcntl
C=pathlib.Path('/tmp/claude-0/s/675580613693/scratchpad/crew-a'); D=C/'run'; W=D/os.environ.get('W','one'); W.mkdir(exist_ok=True); R='/home/user/eyes-a/'; S=R+'surfaces/'
I=S+'build/intermediates/'; MAINJ=I+'runtime_library_classes_jar/debug/bundleLibRuntimeToJarDebug/classes.jar'; TESTD=I+'built_in_kotlinc/debugUnitTest/compileDebugUnitTestKotlin/classes'
L='/opt/s04/lib/'; env={k:v for k,v in os.environ.items() if k not in('JAVA_TOOL_OPTIONS','_JAVA_OPTIONS')}
KC=':'.join(j for j in glob.glob(L+'*.jar') if not any(x in j for x in('serialization','okio','toml','antlr','turbine','junit','hamcrest','test')))
COMP=glob.glob('/root/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-compose-compiler-plugin-embeddable/2.5.0/*/*embeddable-2.5.0.jar')[0]
J=['java','-XX:-UsePerfData','-XX:+UseSerialGC','-Xshare:auto']
raw=(D/'cp.txt').read_text().split('\n',1)[1].strip().strip('"').replace('\\\\','\\').split(':')
raw=[x for x in raw if x and 'gradle-worker.jar' not in x]
def cp(*front): return ':'.join([*map(str,front),*[str(x) for x in (D/'extra',pathlib.Path(R+'script/compiler/build/libs/compiler.jar'),pathlib.Path('/opt/s04/lib/tomlj-2.2.0.jar'),pathlib.Path('/opt/s04/lib/antlr4-runtime-4.13.2.jar')) if x.exists()],*[str(D/'base/main.jar') if x==MAINJ else str(D/'base/test') if x==TESTD else x for x in raw]])
def sources(kind): return [p for p in pathlib.Path(S+f'src/{kind}/kotlin').rglob('*.kt')]
def digest(p): return hashlib.sha1(p.read_bytes()).hexdigest()
def compile(files,out,front,friends,mod):
    shutil.rmtree(out,ignore_errors=True); out.mkdir(parents=True)
    r=subprocess.run(J+['-XX:TieredStopAtLevel=1','-Xmx1300m','-cp',KC,'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-no-stdlib','-no-reflect','-jvm-target','17','-module-name',mod,'-Xplugin='+COMP,'-Xfriend-paths='+','.join(map(str,friends)),'-nowarn','-cp',cp(*front),'-d',str(out),*map(str,files)],capture_output=True,text=True,env=env)
    return '' if r.returncode==0 else '\n'.join(l[:260] for l in (r.stdout+r.stderr).splitlines() if 'error:' in l)[:1500] or r.stderr[-800:]
def test(front,names,record=False):
    a=[x for x in (D/'cmd.txt').read_text().split('\n')[1:] if x and x.startswith(('-D','--add-opens')) and not any(k in x for k in('roborazzi','worker','java.library'))]
    a+=['-Droborazzi.test.record=true' if record else '-Droborazzi.test.verify=true',f'-Droborazzi.compare.output.dir={W}/diff',f'-Droborazzi.result.dir={W}/res']
    r=subprocess.run(J+a+['-Xmx700m','-ea','-cp',cp(*front),'org.junit.runner.JUnitCore',*('studio.surfaces.'+n for n in names)],capture_output=True,text=True,env=env,cwd=S)
    fell=re.findall(r'^\d+\) (\w+)\(',r.stdout,re.M); why=re.findall(r'^\d+\) .*\n(.*(?:\n(?!\s+at ).*)?)',r.stdout,re.M); ok=re.search(r'OK \((\d+) tests?\)|Tests run: (\d+)',r.stdout)
    return fell,why,(ok.group(0) if ok else r.stdout[-600:]+r.stderr[-900:])
def over():
    st=D/'base/sums.txt'; old=dict(l.split(' ',1)[::-1] for l in st.read_text().splitlines())
    m=[p for p in sources('main') if old.get(str(p))!=digest(p)]; t=[p for p in sources('test') if old.get(str(p))!=digest(p)]
    if m:
        e=compile(m,W/'main',[],[D/'base/main.jar'],MOD)
        if e: sys.exit('MAIN\n'+e)
    else: shutil.rmtree(W/'main',ignore_errors=True); (W/'main').mkdir()
    if t:
        e=compile(t,W/'test',[W/'main'],[W/'main',D/'base/main.jar',D/'base/test'],MOD)
        if e: sys.exit('TEST\n'+e)
    else: shutil.rmtree(W/'test',ignore_errors=True); (W/'test').mkdir()
    return [W/'test',W/'main']
MOD='surfaces'
if __name__=='__main__':
    mode=sys.argv[1]
    lock=open(W/'lock','w'); fcntl.flock(lock,fcntl.LOCK_EX)
    if mode=='base':
        shutil.rmtree(D/'base',ignore_errors=True); (D/'base').mkdir(); shutil.copy(MAINJ,D/'base/main.jar'); shutil.copytree(TESTD,D/'base/test')
        (D/'base/sums.txt').write_text('\n'.join(f'{digest(p)} {p}' for k in('main','test') for p in sources(k) if '/wall/' not in str(p) and 'HeldAnswer' not in str(p))); print('base'); sys.exit()
    if mode in('run','record'):
        fell,why,ok=test(over(),sys.argv[2:],mode=='record')
        for f,w in zip(fell,why): print('FELL',f,'|',w[:500])
        print(ok); sys.exit(bool(fell) or 'OK' not in ok)
    ns={'__name__':'x'}; exec(open(sys.argv[2]).read(),ns); names=sys.argv[3:]; only=None
    if names[0]=='--only': only=names[1]; names=names[2:]
    snap={f:pathlib.Path(S+'src/main/kotlin/studio/surfaces/'+f).read_text() for _,f,_,_ in ns['M']}
    front=over(); base=test(front,names); print('unbroken:',base[0] or base[2],flush=True)
    for name,f,old,new in ns['M']:
        if only and only not in name: continue
        p=pathlib.Path(S+'src/main/kotlin/studio/surfaces/'+f); t=snap[f]
        if t.count(old)!=1: print('??',name,t.count(old),flush=True); continue
        q=W/'mut-src'/p.name; q.parent.mkdir(exist_ok=True); q.write_text(t.replace(old,new))
        e=compile([q],W/'mut',[W/'main'],[W/'main',D/'base/main.jar'],MOD)
        if e: print('NO BUILD',name,e[:200],flush=True); continue
        fell,_,ok=test([W/'mut',*front],names)
        print('falls ' if fell else 'STANDS' if 'OK' in ok else 'BROKEN '+ok[:200],name+':',', '.join(fell)[:170],flush=True)
    print('end')
