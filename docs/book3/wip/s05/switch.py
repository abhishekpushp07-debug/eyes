# All breaks in one build: each becomes a branch of a `when` beside the true line, and one test class runs the tests once for each.
#   python3 switch.py <repo> <spec.json> <out.txt>
# spec: {"gradle":[...tasks], "module":"sim", "package":"studio.sim", "tests":["studio.sim.XTest"], "imports":[], "breaks":[[name,file,expr,old,new],...]}
# expr is a whole expression (or whole statements when stmt) that holds old exactly once; "" means old itself is the expression.
import json,sys,subprocess,re,os
R=os.path.abspath(sys.argv[1])+'/'; spec=json.load(open(sys.argv[2])); out=sys.argv[3]
module=spec.get('module'); pkg=spec.get('package'); keep={}; made=[]
def put(p,s):
    if p not in keep: keep[p]=open(p).read() if os.path.exists(p) else None
    open(p,'w').write(s)
groups={}
ctx={}
for name,file,expr,old,new in spec['breaks']:
    whole=None
    if isinstance(expr,list): whole,expr=expr
    expr=expr or old
    ctx[(file,expr if whole is None else whole+'\0'+expr)]=1
    if whole is not None:
        assert whole.count(expr)==1,(name,'expr in context',whole.count(expr))
        assert expr.count(old)==1,(name,'old in expr')
        groups.setdefault((file,whole+'\0'+expr),[]).append((name,old,new)); continue
    assert expr.count(old)==1,(name,'old in expr',expr.count(old))
    groups.setdefault((file,expr),[]).append((name,old,new))
try:
    by={}
    for (file,expr),bs in groups.items(): by.setdefault(file,[]).append((expr,bs))
    ok=True
    for file,es in by.items():
        s=open(R+file).read()
        for expr,bs in es:
            whole,expr=expr.split('\0') if '\0' in expr else (expr,expr)
            if s.count(whole)!=1: print('NO PLACE',[b[0] for b in bs],s.count(whole)); ok=False; continue
            q='zz.Broken.at'
            w='when ('+q+') {\n'+''.join(f'"{n}" -> {{\n{expr.replace(o,m)}\n}}\n' for n,o,m in bs)+'else -> {\n'+expr+'\n}\n}'
            stmt=any(x in expr for x in spec.get('statements',[]))
            s=s.replace(whole,whole.replace(expr,w if stmt else '('+w+')'))
        put(R+file,s)
    if not ok: sys.exit(2)
    if os.environ.get('DRY'):
        for file in by: open(os.environ['DRY']+'/'+os.path.basename(file),'w').write(open(R+file).read())
        sys.exit(0)
    home=spec.get('home','kernel')
    os.makedirs(R+home+'/src/main/kotlin/zz',exist_ok=True)
    put(R+home+'/src/main/kotlin/zz/Broken.kt','package zz\n\npublic object Broken {\n    @Volatile\n    public var at: String = ""\n}\n')
    runs=spec.get('runs') or [{'module':module,'package':pkg,'tests':spec['tests'],'out':out,'breaks':None}]
    for one in runs:
        module,pkg,out=one['module'],one['package'],one['out']
        spec['tests']=one['tests']
        d=R+module+'/src/test/kotlin/'+pkg.replace('.','/')+'/'
        names=list(dict.fromkeys(b[0] for b in spec['breaks'] if one['breaks'] is None or b[0] in one['breaks']))
        put(d+'AllBreaksTest.kt','''package %s

import org.junit.runner.JUnitCore
import kotlin.test.Test

internal class AllBreaksTest {
    @Test
    fun all() {
        val out = java.io.File("%s")
        out.writeText("")
        for (name in listOf("", %s)) {
            zz.Broken.at = name
            val start = System.currentTimeMillis()
            val done = JUnitCore.runClasses(%s)
            val red = done.failures.map { it.description.className.substringAfterLast('.') + "." + it.description.methodName + ": " + it.message.orEmpty().take(170).replace("\\n", " / ") }
            out.appendText((if (red.isEmpty()) "GREEN " else "RED   ") + name.ifEmpty { "(nothing broken)" } + " | " + done.runCount + " tests, " + red.size + " red, " + (System.currentTimeMillis() - start) + " ms\\n" + red.take(4).joinToString("") { "      $it\\n" })
        }
        zz.Broken.at = ""
    }
}
'''%(pkg,out,', '.join(json.dumps(n) for n in names),', '.join(t+'::class.java' for t in spec['tests'])))
    env=dict(os.environ)
    r=subprocess.run(['bash','tools/book3/'+spec.get('build','p.sh'),*spec['gradle']],cwd=R,capture_output=True,text=True,env=env)
    print(r.stdout[-2500:])
    log=re.findall(r'· log (\S+)',r.stdout)
    if log: print('\n'.join(re.findall(r'^e: .*',open(R+log[-1]).read(),re.M)[:12]))
finally:
    for p,s in keep.items():
        if s is None: os.path.exists(p) and os.remove(p)
        else: open(p,'w').write(s)
