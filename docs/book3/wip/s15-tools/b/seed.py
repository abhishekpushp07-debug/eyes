import subprocess,re,glob,sys,json
# usage: seed.py tests spec.json  (spec: [[name,file,old,new],...])
R='/home/user/eyes-b/'
def run(tests):
    subprocess.run('export BOOK3_LOCK=/tmp/book3-pure-1.lock WORKERS=2; bash tools/book3/p.sh :engine:test '+' '.join('--tests "*%s"'%t for t in tests),shell=True,cwd=R,capture_output=True)
    t=open(sorted(glob.glob(R+'build/book3-logs/*.log'))[-1]).read()
    f=re.findall(r'(\w+Test > \w+) FAILED',t); e=re.findall(r'^e: .*',t,re.M)
    return f or (['COMPILE '+e[0][:200]] if e else ['BUILD FAILED'] if 'BUILD FAILED' in t else [])
tests=sys.argv[1].split(','); spec=json.load(open(sys.argv[2]))
print('clean ->',run(tests))
for name,f,a,b in spec:
    p=R+'engine/src/main/kotlin/studio/engine/'+f; s=open(p).read()
    if s.count(a)!=1: print(name,'PATTERN',s.count(a)); continue
    open(p,'w').write(s.replace(a,b))
    try: print(name,'->',run(tests) or 'NOT CAUGHT')
    finally: open(p,'w').write(s)
