# title.py on|off|dry : a runner that plays every break of planp70.py with the title's own tests, each in classes of its own.
import sys,json,os
R='/home/user/eyes-b/'; T=R+'titles/_fixtures/p70/'; plan={}; exec(open('/tmp/s14/crew/b/planp70.py').read(),plan)
def path(f): return T+(f if f.endswith('files.toml') else 'seasons/s1/'+f)
RUN={'sim':('sim/src/test/kotlin/studio/sim/TitleBreaksRunTest.kt','studio.sim',['studio.sim.PracticeHearingTest','studio.sim.SittingMovesTest','studio.sim.SittingSimTest']),
 'compiler':('script/compiler/src/test/kotlin/studio/script/compiler/TitleBreaksRunTest.kt','studio.script.compiler',['studio.script.compiler.PracticeHearingTest','studio.script.compiler.SittingCheckTest','studio.script.compiler.ChainTargetsTest'])}
if sys.argv[1]=='off':
    for f,_,_ in RUN.values():
        if os.path.exists(R+f): os.remove(R+f)
    sys.exit()
d='/tmp/s14/crew/b/title/'; os.makedirs(d,exist_ok=True); 
for f in os.listdir(d): os.remove(d+f)
for n,(why,edits) in enumerate(plan['BREAKS'],1):
    files={}
    for f,a,b in edits:
        s=files.get(f) or open(path(f)).read()
        if s.count(a)!=1: print('BAD',n,f,s.count(a),a[:70])
        files[f]=s.replace(a,b)
    for f,s in files.items(): open(f'{d}{n:02}@{f}','w').write(s)
print(len(plan['BREAKS']),'breaks')
if sys.argv[1]=='on':
    for name,(f,pkg,classes) in RUN.items():
        open(R+f,'w').write('package '+pkg+'''

import org.junit.Test
import java.io.File
import java.net.URLClassLoader

/** SCRATCH. Never committed. */
class TitleBreaksRunTest {
    private val title = File("/home/user/eyes-b/titles/_fixtures/p70")
    private val urls = System.getProperty("java.class.path").split(File.pathSeparator).map { File(it).toURI().toURL() }.toTypedArray()

    private fun place(name: String) = if (name == "files.toml") File(title, name) else File(title, "seasons/s1/$name")

    @Test
    fun run() {
        val out = File("/tmp/s14/crew/b/title-'''+name+'''.txt")
        out.writeText("")
        val edits = File("/tmp/s14/crew/b/title").listFiles().orEmpty().groupBy { it.name.substringBefore('@') }.toSortedMap()
        for (id in listOf("00") + edits.keys) {
            val files = edits[id].orEmpty()
            val before = files.associate { place(it.name.substringAfter('@')) to place(it.name.substringAfter('@')).readText() }
            for (file in files) place(file.name.substringAfter('@')).writeText(file.readText())
            val began = System.nanoTime()
            try {
                for (name in listOf('''+', '.join('"'+c+'"' for c in classes)+''')) {
                    URLClassLoader(urls, ClassLoader.getPlatformClassLoader()).use { loader ->
                        Thread.currentThread().contextClassLoader = loader
                        val core = loader.loadClass("org.junit.runner.JUnitCore")
                        val test = loader.loadClass(name)
                        val result = core.getMethod("runClasses", Array<Class<*>>::class.java).invoke(null, arrayOf(test))
                        val failures = result.javaClass.getMethod("getFailures").invoke(result) as List<*>
                        for (failure in failures) {
                            val text = failure.toString().lineSequence().take(3).joinToString(" ").take(330)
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
    }
}
''')
