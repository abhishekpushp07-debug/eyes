# mut.py on|off|dry|report <plan.py>: every break sleeps until its number stands in the property studio.mutant. '#' is the switch.
# <plan.py> is a path; it works on the checkout you stand in, and keeps its notes beside the plan.
# A plan gives BREAKS=[(file, was, is, sentence)] and RUN={'sim':('studio.sim',[classes])}. Each break runs in a class loader of its own.
# After `on`: tools/book3/p.sh :sim:test --tests '*MutantRunTest' (g.sh -I docs/book3/wip/s14-heap.init.gradle.kts :surfaces:testDebugUnitTest --tests ... for Android), then `report`, then `off`, then git status.
import sys,os,json,re,subprocess
R=subprocess.run(['git','rev-parse','--show-toplevel'],capture_output=True,text=True,check=True).stdout.strip()+'/'
plan=os.path.abspath(sys.argv[2]); D=os.path.dirname(plan)+'/'; name=os.path.basename(plan).removesuffix('.py'); P={}; exec(open(plan).read(),P); B,RUN=P['BREAKS'],P['RUN']
SW=R+'script/model/src/main/kotlin/studio/Mutant.kt'
runner=lambda m,pkg: R+m+'/src/test/kotlin/'+pkg.replace('.','/')+'/MutantRunTest.kt'
if sys.argv[1] in ('on','dry'):
    now={}; keep={}; bad=0
    for n,(f,a,b,_,*_c) in enumerate(B,1):
        s=now.get(f) or open(R+f).read(); keep.setdefault(f,open(R+f).read())
        if s.count(a)!=1: print('BAD',n,s.count(a),a[:100]); bad+=1; continue
        now[f]=s.replace(a,re.sub(r'(?<![\w$])#(?![\w{])',f'studio.Mutant.on({n})',b))
    if sys.argv[1]=='on' and not bad:
        json.dump(keep,open(D+name+'.keep.json','w'))
        for f,s in now.items(): open(R+f,'w').write(s)
        os.makedirs(os.path.dirname(SW),exist_ok=True)
        open(SW,'w').write('package studio\n\npublic object Mutant {\n    public fun on(number: Int): Boolean = System.getProperty("studio.mutant") == "$number"\n}\n')
        for m,(pkg,classes) in RUN.items():
            open(runner(m,pkg),'w').write('package '+pkg+'''

import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit

/** SCRATCH. Never committed. One small JVM for each break, so nothing piles up. */
class MutantRunTest {
    private val only = mapOf<Int, List<String>>('''+', '.join(str(n)+' to listOf('+', '.join('"'+c+'"' for c in x[4])+')' for n,x in enumerate(B,1) if len(x)>4)+''')

    @Test
    fun run() {
        val out = File("'''+D+name+'-'+m.replace('/','-')+'''.txt")
        val log = File("${out.path}.log")
        out.writeText("")
        for (id in 0..'''+str(len(B))+''') {
            val began = System.nanoTime()
            val names = listOf('''+', '.join('"'+c+'"' for c in classes)+''').filter { n -> only[id]?.any { it in n } ?: true }
            val java = "${System.getProperty("java.home")}/bin/java"
            val told = System.getProperties().stringPropertyNames().filter { Regex("(studio|robolectric|roborazzi)[.].*").matches(it) }.map { "-D$it=${System.getProperty(it)}" }
            val command = listOf(java, "-ea", "-Xmx1536m", "-XX:TieredStopAtLevel=1", "-cp", "${System.getProperty("java.class.path")}", *told.toTypedArray(), "-Dstudio.mutant=$id", "org.junit.runner.JUnitCore") + names
            val child = ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log).start()
            if (!child.waitFor(10, TimeUnit.MINUTES)) child.destroyForcibly()
            val lines = log.readLines()
            for ((at, line) in lines.withIndex()) {
                if (Regex("^[0-9]+[)] .+").matches(line)) {
                    val why = lines.getOrNull(at + 1).orEmpty()
                    out.appendText("$id\\t${why.substringBefore(':').substringAfterLast('.')}\\t${line.substringAfter(") ")}: ${why.substringAfter(':').take(260)}\\n")
                }
            }
            val end = lines.lastOrNull { it.startsWith("OK (") || it.startsWith("Tests run") } ?: "NO RESULT ${lines.take(4)}"
            out.appendText("$id\\tdone\\t${(System.nanoTime() - began) / 1_000_000} ms $end\\n")
        }
    }
}
''')
    print(len(B),'breaks',bad,'bad')
elif sys.argv[1]=='off':
    for f,s in json.load(open(D+name+'.keep.json')).items(): open(R+f,'w').write(s)
    for f in [SW]+[runner(m,p) for m,(p,_) in RUN.items()]:
        if os.path.exists(f): os.remove(f)
else:
    for m in RUN:
        rows=[l.split('\t') for l in open(D+name+'-'+m.replace('/','-')+'.txt').read().splitlines()]
        for n in range(len(B)+1):
            mine=[r for r in rows if r[0]==str(n) and r[1]!='done']; done=[r for r in rows if r[0]==str(n) and r[1]=='done']
            print('RED ' if mine else 'ALIVE' if done else 'NOT RUN',n,'' if n==0 else B[n-1][3],done and done[0][2])
            for r in mine[:3]: print('        ',r[1],r[2][:190])
