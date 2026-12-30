# title.py on|off|dry|report : plays every break of planp70.py with the title's own tests, each in classes of its own. The title is restored after each.
import sys,json,os,subprocess
D='/tmp/claude-0/s/037798797309/scratchpad/r/'; R='/home/user/s14-r/'; T=R+'titles/_fixtures/p70/'; plan={}; exec(open(D+'planp70.py').read(),plan)
def path(f): return T+(f if f.endswith('files.toml') else 'seasons/s1/'+f)
RUN={'sim':('sim/src/test/kotlin/studio/sim/TitleBreaksRunTest.kt','studio.sim',['studio.sim.PracticeHearingTest','studio.sim.SittingMovesTest','studio.sim.RobotInTheRoomTest','studio.sim.SittingSimTest']),
 'compiler':('script/compiler/src/test/kotlin/studio/script/compiler/TitleBreaksRunTest.kt','studio.script.compiler',['studio.script.compiler.PracticeHearingTest','studio.script.compiler.SittingCheckTest','studio.script.compiler.ChainTargetsTest'])}
B=plan['BREAKS']
if sys.argv[1]=='off':
    for f,_,_ in RUN.values():
        if os.path.exists(R+f): os.remove(R+f)
    sys.exit()
if sys.argv[1]=='report':
    rows={m:[l.split('\t') for l in open(D+'title-'+m+'.txt').read().splitlines()] for m in RUN if os.path.exists(D+'title-'+m+'.txt')}
    for n in range(len(B)+1):
        k=f'{n:02}'; red=[(m,r) for m in rows for r in rows[m] if r[0]==k and r[1]!='done']; done=[m for m in rows for r in rows[m] if r[0]==k and r[1]=='done']
        print('RED ' if red else 'ALIVE' if 'sim' in done else 'NOT RUN',k,'' if n==0 else B[n-1][0],done if len(done)<len(rows) else '')
        for m,r in red[:4]: print('      ',m,r[1],r[2][:200])
    sys.exit()
d=D+'title/'; os.makedirs(d,exist_ok=True); bad=0
for f in os.listdir(d): os.remove(d+f)
for n,(why,edits) in enumerate(B,1):
    files={}
    for f,a,b in edits:
        s=files.get(f) or open(path(f)).read()
        if s.count(a)!=1: print('BAD',n,f,s.count(a),a[:90]); bad+=1
        files[f]=s.replace(a,b)
    for f,s in files.items(): open(f'{d}{n:02}@{f}','w').write(s)
print(len(B),'breaks',bad,'bad')
if sys.argv[1]=='on' and not bad:
    for x in ('compiler.done','title-compiler.txt','title-sim.txt'):
        if os.path.exists(D+x): os.remove(D+x)
    for name,(f,pkg,classes) in RUN.items():
        open(R+f,'w').write('package '+pkg+'''

import org.junit.Test
import java.io.File
import java.net.URLClassLoader

/** SCRATCH. Never committed. */
class TitleBreaksRunTest {
    private val title = File("'''+T+'''")
    private val urls = System.getProperty("java.class.path").split(File.pathSeparator).map { File(it).toURI().toURL() }.toTypedArray()

    private fun place(name: String) = if (name == "files.toml") File(title, name) else File(title, "seasons/s1/$name")

    @Test
    fun run() {
        val out = File("'''+D+'title-'+name+'''.txt")
        out.writeText("")
        val edits = File("'''+d+'''").listFiles().orEmpty().groupBy { it.name.substringBefore('@') }.toSortedMap()
        val marker = File("'''+D+'''compiler.done")
        val before0 = System.nanoTime()
        if ('''+('true' if name=='sim' else 'false')+''') while (!marker.exists() && System.nanoTime() - before0 < 900_000_000_000) Thread.sleep(500)
        val known = if ('''+('true' if name=='sim' else 'false')+''') File("'''+D+'''title-compiler.txt").readLines().map { it.split('\\t') }.filter { it[1] != "done" }.map { it[0] }.toSet() else emptySet()
        for (id in listOf("00") + (edits.keys - known)) {
            val files = edits[id].orEmpty()
            val before = files.associate { place(it.name.substringAfter('@')) to place(it.name.substringAfter('@')).readText() }
            for (file in files) place(file.name.substringAfter('@')).writeText(file.readText())
            val began = System.nanoTime()
            var red = 0
            try {
                for (name in listOf('''+', '.join('"'+c+'"' for c in classes)+''')) {
                    if (red > 0) continue
                    URLClassLoader(urls, ClassLoader.getPlatformClassLoader()).use { loader ->
                        Thread.currentThread().contextClassLoader = loader
                        val core = loader.loadClass("org.junit.runner.JUnitCore")
                        val test = loader.loadClass(name)
                        val result = core.getMethod("runClasses", emptyArray<Class<*>>().javaClass).invoke(null, arrayOf(test))
                        val failures = result.javaClass.getMethod("getFailures").invoke(result) as List<*>
                        for (failure in failures) {
                            red++
                            val text = failure.toString().lineSequence().take(3).joinToString(" ").replace('\\t', ' ').take(330)
                            val kind = failure!!.javaClass.getMethod("getException").invoke(failure).javaClass.simpleName
                            out.appendText("$id\\t$kind\\t$text\\n")
                        }
                    }
                }
            } finally {
                for ((file, text) in before) file.writeText(text)
            }
            out.appendText("$id\\tdone\\t${(System.nanoTime() - began) / 1_000_000} ms\\n")
        }
        if ('''+('true' if name=='compiler' else 'false')+''') marker.writeText("done")
    }
}
''')
