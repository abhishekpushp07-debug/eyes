# Copy all s14-c-* without the prefix into a folder, and set S (that folder) and R/T (S/tree, a worktree of its own: git worktree add --detach) in them.
# mut.py on|off|report <plan.py>. Every break of a plan is written into the sources at once and sleeps until its number is set.
import sys, os, json, subprocess
R = '/tmp/claude-0/s/194188558966/scratchpad/c/tree/'; S = '/tmp/claude-0/s/194188558966/scratchpad/c/'
plan = {}; exec(open(sys.argv[2]).read(), plan)
B = plan['BREAKS']; MAIN = R + 'surfaces/src/main/kotlin/studio/surfaces/'
SWITCH = R + 'surfaces/src/main/kotlin/studio/Mutant.kt'; RUNNER = R + 'surfaces/src/test/kotlin/studio/surfaces/MutantRunTest.kt'
KEEP = S + 'keep.json'; OUT = S + 'mutants.txt'
if sys.argv[1] == 'off':
    for f, s in json.load(open(KEEP)).items(): open(f, 'w').write(s)
    os.remove(KEEP)
    for f in (SWITCH, RUNNER):
        if os.path.exists(f): os.remove(f)
elif sys.argv[1] == 'on':
    assert not os.path.exists(KEEP), 'a plan is on already'
    files = {}
    now = {}
    for n, (f, a, b, _) in enumerate(B, 1):
        p = MAIN + f
        s = now.get(p) or open(p).read()
        files.setdefault(p, open(p).read())
        assert s.count(a) == 1, (n, f, s.count(a), a)
        now[p] = s.replace(a, b.replace('#', f'studio.Mutant.on({n})'))
    json.dump(files, open(KEEP, 'w'))
    for p, s in now.items(): open(p, 'w').write(s)
    open(SWITCH, 'w').write('package studio\n\n/** Only while rules are broken on purpose. */\npublic object Mutant {\n    public fun on(number: Int): Boolean = System.getProperty("studio.mutant") == "$number"\n}\n')
    rows = ',\n'.join('            listOf(' + ', '.join(f'"studio.surfaces.{c}"' for c in (sorted({c for x in B for c in x[3].split()}) if i == 0 else B[i-1][3].split())) + ')' for i in range(len(B) + 1))
    skip = ', '.join(f'"{x}"' for x in plan.get('SKIP', [])) 
    open(RUNNER, 'w').write('''package studio.surfaces

import org.junit.Test
import org.junit.runner.Description
import org.junit.runner.JUnitCore
import org.junit.runner.Request
import org.junit.runner.manipulation.Filter
import java.io.File

class MutantRunTest {
    private val skipped = setOf<String>(''' + skip + ''')
    private val plan =
        listOf(
''' + rows + ''',
        )

    @Test
    fun run() {
        val out = File("''' + OUT + '''")
        out.writeText("")
        val filter =
            object : Filter() {
                override fun shouldRun(description: Description) = description.isSuite || description.methodName !in skipped

                override fun describe() = "no pictures"
            }
        for ((id, names) in plan.withIndex()) {
            System.setProperty("studio.mutant", "$id")
            val request = Request.classes(*names.map { Class.forName(it) }.toTypedArray()).filterWith(filter)
            val result = JUnitCore().run(request)
            val failed = result.failures
            out.appendText("$id ${failed.size} ${result.runCount} " + failed.take(3).joinToString(" ## ") { it.description.methodName + "|" + it.message.orEmpty().replace("\\n", " ").take(140) } + "\\n")
        }
        System.clearProperty("studio.mutant")
    }
}
''')
else:
    L = [l.split(' ', 3) for l in open(OUT).read().splitlines()]
    for n, k, ran, rest in L:
        n = int(n)
        if n == 0: print('unbroken:', k, 'failed of', ran, rest)
        else: print('CAUGHT' if k != '0' else 'GREEN ', n, B[n-1][0].split('/')[-1], '|', B[n-1][1].strip()[:60].replace('\n', ' '), '->', B[n-1][2].strip()[:80].replace('\n', ' '), '|', rest[:200])
    print(sum(k != '0' and n != '0' for n, k, *_ in L), 'of', len(B), 'caught,', len(L) - 1, 'ran')
