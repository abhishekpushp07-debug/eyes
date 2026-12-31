# brk.py dry|on|report|off <plan.py>: my breaks, all in one build, each asleep until its number is set. '#' is the switch.
# BREAKS=[(file under surfaces/src/main/kotlin/studio/surfaces/ or a path from the root, was, is, 'Class Class#method')], SKIP=[methods], MODULE='surfaces'|'app'
import sys,os,json,re
R='/home/user/s14-l/'; S='/tmp/claude-0/s/037798797309/scratchpad/p7115/'
P={}; exec(open(sys.argv[2]).read(),P); B=P['BREAKS']; M=P.get('MODULE','surfaces'); name=os.path.basename(sys.argv[2])[:-3]
pkg={'surfaces':'studio.surfaces','app':'studio.app.book3'}[M]
SW=R+'surfaces/src/main/kotlin/studio/Mutant.kt'; RUN=R+M+'/src/test/kotlin/'+pkg.replace('.','/')+'/MutantRunTest.kt'; KEEP=S+'keep.json'; OUT=S+name+'.txt'
path=lambda f: R+f if f.startswith(('app/','surfaces/','engine/')) else R+'surfaces/src/main/kotlin/studio/surfaces/'+f
cmd=sys.argv[1]
if cmd in('dry','on'):
    now={}; keep={}; bad=0
    for n,(f,a,b,_) in enumerate(B,1):
        p=path(f); keep.setdefault(p,open(p).read()); s=now.get(p,keep[p])
        if s.count(a)!=1 or '#' not in b: print('BAD',n,f,s.count(a),repr(a[:90])); bad+=1; continue
        now[p]=s.replace(a,b.replace('#','studio.Mutant.on(%d)'%n))
    print(name,len(B),'breaks',bad,'bad')
    if cmd=='on':
        assert not bad and not os.path.exists(KEEP),'bad, or a plan is on already'
        json.dump(keep,open(KEEP,'w'))
        for p,s in now.items(): open(p,'w').write(s)
        open(SW,'w').write('package studio\n\n/** SCRATCH. Only while rules are broken on purpose. */\npublic object Mutant {\n    public fun on(number: Int): Boolean = (System.getProperty("studio.mutant") ?: "0").toInt() == number\n}\n')
        every=sorted({c for x in B for c in x[3].split()})
        rows=',\n'.join('            listOf('+', '.join('"%s.%s"'%(pkg,c) for c in l)+')' for l in [every]+[x[3].split() for x in B])
        open(RUN,'w').write('''package '''+pkg+'''

import org.junit.Test
import org.junit.runner.Description
import org.junit.runner.JUnitCore
import org.junit.runner.Request
import org.junit.runner.manipulation.Filter
import java.io.File

/** SCRATCH. Never committed. */
class MutantRunTest {
    private val skipped = setOf<String>('''+', '.join('"%s"'%x for x in P.get('SKIP',[]))+''')
    private val plan =
        listOf(
'''+rows+''',
        )

    @Test
    fun run() {
        val out = File("'''+OUT+'''")
        out.writeText("")
        val start = System.nanoTime()
        for ((id, names) in plan.withIndex()) {
            if (System.nanoTime() - start > 1_200_000_000_000) return // The lock is shared.
            if (File("'''+S+'''stop").exists()) return
            val filter =
                object : Filter() {
                    override fun shouldRun(it: Description) =
                        it.isSuite || (it.methodName !in skipped && (it.className in names || it.className + "#" + it.methodName in names))

                    override fun describe() = "no pictures"
                }
            System.setProperty("studio.mutant", "$id")
            val began = System.nanoTime()
            val classes = names.map { Class.forName(it.substringBefore('#')) }.distinct()
            val result = JUnitCore().run(Request.classes(*classes.toTypedArray()).filterWith(filter))
            // What failed by assertion comes first: an error of the machine catches nothing.
            val said = result.failures.sortedBy { it.exception !is AssertionError }
            val text = said.take(4).joinToString(" ## ") { it.exception.javaClass.simpleName + ":" + it.description.methodName + "|" + it.message.orEmpty().replace("\\n", " ").take(160) }
            out.appendText("$id ${said.size} ${result.runCount} ${(System.nanoTime() - began) / 1_000_000}ms $text\\n")
            if (said.any { it.exception is VirtualMachineError }) return
        }
        System.clearProperty("studio.mutant")
    }
}
''')
elif cmd=='off':
    for p,s in json.load(open(KEEP)).items(): open(p,'w').write(s)
    os.remove(KEEP)
    for m,k in (('surfaces','studio/surfaces'),('app','studio/app/book3')):
        r=R+m+'/src/test/kotlin/'+k+'/MutantRunTest.kt'
        if os.path.exists(r): os.remove(r)
    os.remove(SW)
else:
    k={'CAUGHT':0,'ERROR':0,'GREEN':0}
    for l in open(OUT).read().splitlines():
        n,f,ran,ms,rest=(l.split(' ',4)+[''])[:5]; n=int(n)
        if n==0: print('unbroken:',f,'failed of',ran,ms,rest); continue
        kind='GREEN' if f=='0' else 'CAUGHT' if rest.split(':')[0] in('AssertionError','ComparisonFailure','AssertionFailedError') else 'ERROR'; k[kind]+=1
        print(kind.ljust(6),n,ms,ran,B[n-1][0].split('/')[-1],'|',B[n-1][2].strip()[:110].replace('\n',' '),'|',rest[:230])
    print('NOT RUN from',len(open(OUT).read().splitlines())) if len(open(OUT).read().splitlines())<=len(B) else None
    print(k,'of',len(B),'- ERROR is red by no assertion')
