# all.py on|off|dry <out> name=plan.py:module ... : every break of many plans in one build; ids run on from plan to plan.
import sys,re,os,subprocess,json
mode,*specs=sys.argv[1:]; R='/home/user/eyes-b/'; D='/tmp/s14/b/'; T={}; O={}; groups=[]; back={}; at=0; skipped=[]
SW='script/model/src/main/kotlin/studio/Mutant.kt'
for spec in specs:
    name,rest=spec.split('='); plan={}; exec(open(D+rest).read(),plan); B=plan['BREAKS']; live=[]
    for n,(f,a,b) in enumerate(B,1):
        s=T.setdefault(f,open(R+f).read()); O.setdefault(f,s)
        if s.count(a)!=1: skipped.append((name,n,s.count(a),O[f].count(a),a[:90])); continue
        b=re.sub(r'Mutant\.on\((\d+)\)',lambda m:f'Mutant.on({int(m[1])+at})',b).replace('#',f'studio.Mutant.on({at+n})')
        T[f]=s.replace(a,b); back[at+n]=(name,n,f.split('/')[-1],a[:70],B[n-1][2][:110])
    groups.append((name,at,len(B),plan['RUNNER'])); at+=len(B)
if mode=='off':
    for f,t in json.load(open(D+'orig.json')).items(): open(R+f,'w').write(t)
    for f in {SW}|{g[3][0] for g in groups}:
        if os.path.exists(R+f): os.remove(R+f)
    sys.exit()
used=sorted({int(x) for t in T.values() for x in re.findall(r'Mutant\.on\((\d+)\)',t)})
print(at,'entries,',len(used),'asleep in the sources')
for s in skipped: print('  not applied',*s)
for g in groups: print(' ',g[0],'from',g[1]+1,'to',g[1]+g[2],'asleep',sum(1 for u in used if g[1]<u<=g[1]+g[2]),'of',g[2],'without:',[u-g[1] for u in range(g[1]+1,g[1]+g[2]+1) if u not in used])
run=sorted({g[3][0] for g in groups})
if mode=='on':
    assert not os.path.exists(R+SW),'already on'
    json.dump(O,open(D+'orig.json','w'))
    for f,s in T.items(): open(R+f,'w').write(s)
    open(R+SW,'w').write('package studio\n\npublic object Mutant {\n    @JvmField\n    @Volatile public var id: Int = 0\n\n    @JvmField public val start: Long = System.nanoTime()\n\n    public fun on(number: Int): Boolean = id == number\n}\n')
    for rf in run:
        gs=[g for g in groups if g[3][0]==rf]; body=''
        for name,start,n,r in gs:
            ids=','.join(['0']+[str(u) for u in used if start<u<=start+n])
            body+='        sweep("'+name+'", listOf('+ids+'), listOf('+', '.join('"'+c+'"' for c in r[2])+'))\n'
        open(R+rf,'w').write('package '+gs[0][3][1]+'''

import org.junit.Test
import org.junit.runner.Request
import org.junit.runner.Result
import org.junit.runner.notification.Failure
import org.junit.runner.notification.RunListener
import org.junit.runner.notification.RunNotifier
import org.junit.runner.notification.StoppedByUserException
import studio.Mutant
import java.io.File

private const val LIMIT = '''+os.environ.get('LIMIT','100')+'''_000_000_000L // '''+str(os.getpid())+'''

class MutantRunTest {
    private val idle = setOf("fourThousandPagesAreHeldAgainstEightAnswersInNoTime")

    /** Stops at the first test that is red with a break and green without. */
    private fun failures(classes: List<Request>, known: Set<String>?): List<Failure> {
        val notifier = RunNotifier()
        val result = Result()
        notifier.addListener(result.createListener())
        notifier.addListener(
            object : RunListener() {
                override fun testFailure(failure: Failure) {
                    if (known != null && failure.description.methodName !in known) notifier.pleaseStop()
                }
            },
        )
        try {
            for (one in classes) one.runner.run(notifier)
        } catch (stop: StoppedByUserException) {
            check(known != null) { stop }
        }
        return result.failures
    }

    private fun sweep(name: String, ids: List<Int>, names: List<String>) {
        val out = File("/tmp/s14/b/out-$name.txt")
        val known0 = if (out.exists()) out.readLines().map { it.split("\\t") } else emptyList()
        val classes = names.map { val c = Class.forName(it.substringBefore('#')); if ('#' in it) Request.method(c, it.substringAfter('#')) else Request.aClass(c) }
        var known: Set<String>? = known0.firstOrNull { it[0] == "0" }?.let { row -> idle + row[2].split(", ").map { it.substringBefore('|').trim() } }
        val left = ids - known0.map { it[0].toInt() }.toSet()
        for (id in left) {
            if (System.nanoTime() - Mutant.start > LIMIT) break
            Mutant.id = id
            val began = System.nanoTime()
            var failed: List<Failure>? = null
            val seen = known
            val run = Thread { failed = failures(classes, seen) }
            run.isDaemon = true
            run.start()
            run.join(240_000)
            if (known == null) known = idle + failed.orEmpty().mapNotNull { it.description.methodName }
            out.appendText("$id\\t${failed?.size}\\t" + (if (failed == null) "hangs|for ever" else "") + failed.orEmpty().joinToString { it.description.methodName + "|" + it.message.orEmpty().lineSequence().first().replace(',', ' ').replace('\\t', ' ').take(60) } + "\\t${(System.nanoTime() - began) / 1_000_000}\\n")
        }
        Mutant.id = 0
    }

    @Test
    fun run() {
'''+body+'''    }
}
''')
    json.dump({str(k):v for k,v in back.items()},open(D+'back.json','w'))
if mode=='off_':
    for f,t in json.load(open(D+'orig.json')).items(): open(R+f,'w').write(t)
    for f in [SW]+run:
        if os.path.exists(R+f): os.remove(R+f)
