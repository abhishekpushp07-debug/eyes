"""mut.py <file with mutations>: each one compiled alone, laid over the classes, its tests run. The checkout is never touched."""
import subprocess,sys,os,re,glob,shutil
S='/tmp/claude-0/s/586396668877/scratchpad/c2'; R='/home/user/s01-c'
env={**os.environ}; env.pop('JAVA_TOOL_OPTIONS',None); env.pop('_JAVA_OPTIONS',None)
def jars(p): 
    r=subprocess.run(['bash','-c',"find ~/.gradle/caches/modules-2 -name '*.jar' | grep -v sources"],capture_output=True,text=True).stdout.split()
    return [x for x in r if re.search(p,x)]
def last(p): return sorted(jars(p))[-1]
KC=':'.join(last(p) for p in ['kotlin-compiler-embeddable-2.5.0','kotlin-stdlib-2.5.0','kotlin-script-runtime-2.5.0','kotlin-reflect-2','kotlin-daemon-embeddable-2.5.0','kotlinx-coroutines-core-jvm-1.8.0','annotations-13.0'])
PL=last('kotlin-serialization-compiler-plugin-embeddable-2.5.0')
LIBS=jars(r'kotlinx-serialization-[a-z]+-jvm|kotlin-stdlib-2.5.0|junit-4|hamcrest-core|tomlj|antlr4-runtime|kotlin-test-(junit-)?2.5|kotlinx-collections-immutable-jvm|checker-qual|kotlinx-coroutines-(core|test)-jvm-1.1')
MN=os.environ.get('MN','sim')
MODS={'compiler':('script/compiler','studio.script_compiler'),'cli':('script/cli','studio.script_cli'),'sim':('sim',MN),'desk':('desk','studio_desk')}
def cp(first=()):
    out=[f'{S}/cp/simtest',f'{S}/cp/sim']
    for m in 'sim script/compiler engine panel testkit script/model kernel'.split(): out+=[f'{R}/{m}/build/classes/kotlin/main',f'{R}/{m}/build/resources/main']
    return ':'.join(list(first)+out+LIBS)
T='studio.sim.TitleRoadsTest#'
TESTS=[T+m for m in ['aFullWalkMeetsWhatASearchOfEverySingleStateMeets','aProofThatWasPutAsideIsStillOpenOnAFullWalk','aTitleWithMorePlacesIsPlayedInstead','aRoadThatEndsNowhereAndOneThatNobodyWalksAreNamedByTheirLines','theReasonIsNamedAndNothingBesideIt']]+['studio.sim.RoadSearchTest']
def run(mod,out,tests):
    cwd=f'{R}/{MODS[mod][0]}'
    p=subprocess.run(['nice','java','-Xmx1500m','-cp',cp(out+[cwd+'/src/test/resources']),S+'/Some.java']+tests,cwd=cwd,env=env,capture_output=True,text=True)
    o=p.stdout
    m=re.search(r'RESULT (\d+) red',o)
    return ('OK' if m and m.group(1)=='0' else 'RED' if m else 'NO RESULT '+(o+p.stderr)[-600:]), re.findall(r'^  (\w+): (.*)',o,re.M), o
ONLY=set(sys.argv[2].split(',')) if len(sys.argv)>2 else None
def busy(): return subprocess.run(['pgrep','-f','tools/book3/g.sh'],capture_output=True).returncode==0
def mutate(name,mod,path,old,new,tests,rmod=None):
    if ONLY and name.split()[0] not in ONLY: return
    if busy(): print(name,'NOT RUN: a build is on',flush=True); return
    src=open(f'{R}/{path}').read()
    if src.count(old)!=1: print(name,'PATTERN',src.count(old)); return
    d=S+'/mut'; shutil.rmtree(d,ignore_errors=True); os.makedirs(d+'/out')
    if path.endswith('.kt'):
        f=d+'/'+os.path.basename(path); open(f,'w').write(src.replace(old,new))
        main=f'{S}/cp/{mod}'
        p=subprocess.run(['nice','java','-Xmx900m','-cp',KC,'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler','-Xplugin='+PL,'-jvm-target','17','-no-stdlib','-no-reflect','-module-name',MODS[mod][1],'-Xfriend-paths='+main,'-cp',cp(),'-d',d+'/out',f],env=env,capture_output=True,text=True)
        if p.returncode: print(name,'DOES NOT COMPILE',[l for l in (p.stdout+p.stderr).split('\n') if 'error:' in l][:3]); return
    else:
        rel=path.split('/resources/')[1]; t=f'{d}/out/{rel}'; os.makedirs(os.path.dirname(t),exist_ok=True); open(t,'w').write(src.replace(old,new))
    r,f,_=run(rmod or mod,[d+'/out'],tests)
    print(f"{'GREEN (hollow)' if r.startswith('OK') else 'red'} | {name} | {r} | {'; '.join(a+': '+b[:110] for a,b in f)}",flush=True)
if __name__=='__main__':
    ns={'mutate':mutate,'run':run,'TESTS':TESTS}
    exec(open(sys.argv[1]).read(),ns)
