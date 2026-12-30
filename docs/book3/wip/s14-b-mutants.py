# mutants.py on|off <plan.py>: writes every break of a plan into the sources at once, each asleep until its number is set.
import sys,subprocess,os
plan={}; exec(open(sys.argv[2]).read(),plan)
R=plan.get('ROOT','/home/user/eyes-b/'); files=sorted({b[0] for b in plan['BREAKS']})
if sys.argv[1]=='off':
    for f in files: subprocess.check_call(['git','-C',R,'checkout','-q','--',f]) if plan.get('GIT',True) else open(R+f,'w').write(open('/tmp/s14/b/mut.'+f.replace('/','_')).read())
    for f in (plan['SWITCH'][0],plan['RUNNER'][0]):
        if os.path.exists(R+f): os.remove(R+f)
    sys.exit()
for f in files: open('/tmp/s14/b/mut.'+f.replace('/','_'),'w').write(open(R+f).read())
for n,(f,a,b) in enumerate(plan['BREAKS'],1):
    s=open(R+f).read(); assert s.count(a)==1,(n,f,a,s.count(a)); open(R+f,'w').write(s.replace(a,b.replace('#',f'studio.Mutant.on({n})')))
f,_=plan['SWITCH']; os.makedirs(os.path.dirname(R+f),exist_ok=True)
open(R+f,'w').write('package studio\n\npublic object Mutant {\n    @JvmField\n    @Volatile public var id: Int = 0\n\n    public fun on(number: Int): Boolean = id == number\n}\n')
f,pkg,classes=plan['RUNNER']
open(R+f,'w').write('package '+pkg+'''

import org.junit.Test
import org.junit.runner.JUnitCore
import studio.Mutant
import java.io.File

class MutantRunTest {
    @Test
    fun run() {
        val out = File("/tmp/s14/b/mutants.txt")
        out.writeText("")
        val classes = listOf('''+', '.join('"'+c+'"' for c in classes)+''').map { Class.forName(it) }.toTypedArray()
        for (id in 0..'''+str(len(plan['BREAKS']))+''') {
            Mutant.id = id
            val failed = JUnitCore.runClasses(*classes).failures
            out.appendText("$id ${failed.size} " + failed.take(4).joinToString { it.description.methodName + "|" + it.message.orEmpty().lineSequence().first().take(90) } + "\\n")
        }
        Mutant.id = 0
    }
}
''')
