import sys,re
from pathlib import Path
space={}; exec(open('/tmp/claude-0/s/426136042441/scratchpad/wall/brk/plan.py').read(),space)
src=Path(sys.argv[1])/'surfaces/src/main/kotlin'; T={k:(src/f).read_text() for k,f in space['FILES'].items()}; bad=[]
for n,(name,s,old,new) in enumerate(space['CUTS']):
    if T[s].count(old)!=1: bad.append(f'{n} {name}: {T[s].count(old)}'); continue
    T[s]=T[s].replace(old,new.replace('{on}',f'studio.surfaces.wall.cut({n})').replace('{off}',f'!studio.surfaces.wall.cut({n})'))
print('\n'.join(bad) or 'all fit', len(space['CUTS']))
if bad and '-f' not in sys.argv: sys.exit(1)
for k,f in space['FILES'].items(): (src/f).write_text(T[k])
(src/'studio/surfaces/wall/Cut.kt').write_text('package studio.surfaces.wall\n\ninternal fun cut(n: Int): Boolean = System.getProperty("cut") == "$n"\n')
names=[c[0] for c in space['CUTS']]
(src.parents[1]/'test/kotlin/studio/surfaces/BreaksScratchTest.kt').write_text('''package studio.surfaces

import org.junit.Test
import org.junit.runner.JUnitCore

internal class BreaksScratchTest {
    @Test
    fun all() {
        val names = listOf(%s)
        val only = java.io.File("%s").takeIf { it.exists() }?.readText()?.trim()?.split(",")?.map { it.toInt() }
        for (n in listOf(-1) + (only ?: names.indices.toList()) + -1) {
            System.setProperty("cut", "$n")
            val done = JUnitCore.runClasses(%s)
            val fell = done.failures.map { it.description.methodName }.distinct().filterNot { "Pictures" in it || "ThreeSizes" in it }
            println("CUT $n ${names.getOrElse(n) { "unbroken" }}: ${done.runCount} ran, " + (if (fell.isEmpty()) "SURVIVED" else "fell ${fell.size}: $fell"))
        }
    }
}
'''%(', '.join('"%s"'%x for x in names),'/tmp/claude-0/s/426136042441/scratchpad/wall/brk/only.txt',', '.join(x+'::class.java' for x in ['LaneRoomTest','NobodyCameTest','WallReachTest','LaneNameTest','WallQuestionTest'])))
