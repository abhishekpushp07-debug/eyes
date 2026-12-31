"""brk.py plan.json out.txt: plan={"breaks":[[file,old,new,rule,"Class[,Class]"],..]} · one broken file in front of the snap, then the named test classes. Red with its reason."""
import json,os,re,shutil,subprocess,sys,time
R=os.environ.get('ROOT','/home/user/w/a'); S=os.environ['S']+'/mutq'
sys.argv_=sys.argv; MODS=['kernel','script/model','script/compiler','engine','sim','testkit','panel','script/cli']
env={k:v for k,v in os.environ.items() if k not in ('JAVA_TOOL_OPTIONS','_JAVA_OPTIONS')}
src=open(R+'/docs/book3/wip/s01-quick/qc.sh').read()
sh=re.search(r'(?ms)^M=.*?^LIBS=[^\n]*',src).group()+'\nCO=$(find $M -name "kotlinx-coroutines-core-jvm-1.11*.jar" | grep -v sources | head -1)\necho "$KC"; echo "$PL"; echo "$LIBS:$CO"'
KC,PL,LIBS=subprocess.run(['bash','-c',sh],capture_output=True,text=True,env=env).stdout.strip().split('\n')
LIBS+=':'+subprocess.run('find /root/.gradle /home -name "kotlinx-coroutines-test-jvm-1*.jar" -not -name "*sources*" 2>/dev/null | head -1',shell=True,capture_output=True,text=True).stdout.strip()
main=':'.join(f'{S}/{m}/main:{R}/{m}/src/main/resources' for m in MODS)+f':{R}/docs'
B=os.environ['S']+f'/broken-{os.getpid()}'
def build(f,text):
    mod=next(m for m in sorted(MODS,key=len,reverse=True) if f.startswith(m+'/')); shutil.rmtree(B,ignore_errors=True); os.makedirs(B)
    d=B+'-src'; os.makedirs(d,exist_ok=True); p=f'{d}/{os.path.basename(f)}'; open(p,'w').write(text)
    name=re.sub(r'\.kotlin_module$','',next(x for x in os.listdir(f'{S}/{mod}/main/META-INF') if x.endswith('.kotlin_module')))
    out=subprocess.run(['java','-Xmx900m','-cp',KC,'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-Xplugin='+PL,'-jvm-target','17','-no-stdlib','-no-reflect','-nowarn','-module-name',name,
        f'-Xfriend-paths={S}/{mod}/main','-cp',LIBS+':'+main,'-d',B,p],capture_output=True,text=True,env=env)
    return re.findall(r'error: .*',out.stdout+out.stderr)
def where(cls):
    for m in MODS:
        for d,_,fs in os.walk(f'{S}/{m}/test'):
            if cls+'.class' in fs: return m,os.path.relpath(os.path.join(d,cls),f'{S}/{m}/test').replace('/','.')
    raise SystemExit('no class '+cls)
def run(classes,broken):
    n=0; red=[]
    bymod={}
    for c in classes: m,full=where(c); bymod.setdefault(m,[]).append(full)
    for m,fulls in bymod.items():
        cp=(B+':' if broken else '')+f'{S}/{m}/test:{R}/{m}/src/test/resources:{main}:{LIBS}'
        try: out=subprocess.run(['java','-Xmx1200m','-cp',cp,'org.junit.runner.JUnitCore',*fulls],capture_output=True,text=True,env=env,cwd=f'{R}/{m}',timeout=240).stdout
        except subprocess.TimeoutExpired: red.append(('TIMEOUT','')); continue
        ok=re.search(r'OK \((\d+) tests?\)',out)
        if ok: n+=int(ok.group(1)); continue
        r=re.findall(r'(?m)^\d+\) (\w+)\([\w.$]+\)\n(.*)$',out)
        red+=r or [('NO RUN',out[-200:])]
    return n,red
plan=json.load(open(sys.argv[1])); o=open(sys.argv[2],'a')
def say(*x): print(*x,flush=True); print(*x,file=o,flush=True)
base={}
for t in sorted({c for b in plan['breaks'] for c in b[4].split(',')}):
    n,red=run([t],False)
    if red: say('UNBROKEN IS RED',t,red[:2])
    base[t]=not red
say('unbroken green:',sum(base.values()),'of',len(base))
for f,a,b,rule,t in plan['breaks']:
    s=open(f'{R}/{f}').read()
    if s.count(a)!=1: say(f'NOT PLACED ({s.count(a)}x) | {rule}'); continue
    bad=build(f,s.replace(a,b))
    if bad: say('NO BUILD |',rule,'|',bad[0][:200]); continue
    n,red=run(t.split(','),True)
    say('RED' if red else 'GREEN','|',rule,'|','; '.join(f'{x}: {y[:170]}' for x,y in red)[:520])
say('ALL DONE')
