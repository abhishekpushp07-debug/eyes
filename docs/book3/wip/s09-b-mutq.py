"""s09-b-mutq.py snap | plan.json: breaks in pure modules in seconds each, without Gradle.
`snap` copies the classes of the last Gradle build. A break compiles its one file alone and lies in front of them. The plan is that of mutc.py.
A break in a title's own files is written there and put back. SCRATCH names the folder for the copies and the reports."""
import json,os,re,shutil,signal,subprocess,sys
signal.signal(signal.SIGTERM,lambda *_: sys.exit(1))
R=subprocess.run(['git','rev-parse','--show-toplevel'],capture_output=True,text=True).stdout.strip(); S=os.environ['SCRATCH']+'/mutq'
MODS=['kernel','script/model','script/compiler','engine','sim','testkit','panel','script/cli']
if sys.argv[1]=='snap':
    shutil.rmtree(S,ignore_errors=True)
    for m in MODS:
        for k in ('main','test'):
            d=f'{R}/{m}/build/classes/kotlin/{k}'
            if os.path.isdir(d): shutil.copytree(d,f'{S}/{m}/{k}')
    sys.exit(0)
env={k:v for k,v in os.environ.items() if k not in ('JAVA_TOOL_OPTIONS','_JAVA_OPTIONS')}
src=open(R+'/docs/book3/wip/s01-quick/qc.sh').read()
sh=re.search(r'(?ms)^M=.*?^LIBS=[^\n]*',src).group()+'\nCO=$(find $M -name "kotlinx-coroutines-core-jvm-1.11*.jar" | grep -v sources | head -1):$(find $M -name "kotlinx-coroutines-test-jvm*.jar" | grep -v sources | head -1)\necho "$KC"; echo "$PL"; echo "$LIBS:$CO"'
KC,PL,LIBS=subprocess.run(['bash','-c',sh],capture_output=True,text=True,env=env).stdout.strip().split('\n')
main=':'.join(f'{S}/{m}/main:{R}/{m}/src/main/resources' for m in MODS)+f':{R}/docs'
def build(f,text):
    mod=next(m for m in sorted(MODS,key=len,reverse=True) if f.startswith(m+'/')); O=S+'/broken'; shutil.rmtree(O,ignore_errors=True); os.makedirs(O)
    p=f'{S}/{os.path.basename(f)}'; open(p,'w').write(text)
    name=re.sub(r'\.kotlin_module$','',next(x for x in os.listdir(f'{S}/{mod}/main/META-INF') if x.endswith('.kotlin_module')))
    out=subprocess.run(['java','-Xmx900m','-cp',KC,'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-Xplugin='+PL,'-jvm-target','17','-no-stdlib','-no-reflect','-nowarn','-module-name',name,
        f'-Xfriend-paths={S}/{mod}/main','-cp',LIBS+':'+main,'-d',O,p],capture_output=True,text=True,env=env)
    return re.findall(r'error: .*',out.stdout+out.stderr)
def run(module,cls,broken):
    m=module.strip(':').replace(':test','').replace(':','/'); t=f'{S}/{m}/test'
    path=next(os.path.join(d,cls+'.class') for d,_,fs in os.walk(t) if cls+'.class' in fs); full=os.path.relpath(path,t)[:-6].replace('/','.')
    cp=(S+'/broken:' if broken else '')+f'{t}:{R}/{m}/src/test/resources:{main}:{LIBS}'
    out=subprocess.run(['java','-Xmx1200m','-cp',cp,'org.junit.runner.JUnitCore',full],capture_output=True,text=True,env=env,cwd=f'{R}/{m}').stdout
    ok=re.search(r'OK \((\d+) tests?\)',out)
    red=re.findall(r'(?m)^\d+\) (\w+)\([\w.$]+\)\n(.*)$',out)
    return ok and int(ok.group(1)),red,out
plan=json.load(open(sys.argv[1]))
for t in sorted({b[4] for b in plan['breaks']}):
    n,red,out=run(plan['where'][t],t,False); print('unbroken:',t,f'{n} tests' if n else f'RED {red} {out[-300:]}',flush=True)
    if not n: sys.exit(1)
for f,a,b,rule,t in plan['breaks']:
    s=open(f'{R}/{f}').read()
    if s.count(a)!=1: print(f'NOT PLACED ({s.count(a)}x) | {rule}',flush=True); continue
    if f.startswith('titles/'):
        try:
            open(f'{R}/{f}','w').write(s.replace(a,b)); n,red,out=run(plan['where'][t],t,False)
        finally: open(f'{R}/{f}','w').write(s)
    else:
        bad=build(f,s.replace(a,b))
        if bad: print('NO BUILD |',rule,'|',bad[0][:200],flush=True); continue
        n,red,out=run(plan['where'][t],t,True)
    if not n and not red: print('NO RUN |',rule,'|',out[-300:],flush=True); continue
    print('GREEN' if n else 'RED','|',rule,'|','; '.join(f'{x}: {y[:150]}' for x,y in red)[:600],flush=True)
