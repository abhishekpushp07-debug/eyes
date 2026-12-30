from mut import *
B='surfaces/src/main/kotlin/studio/surfaces/timeline/'
C,T,V,H=[B+x+'.kt' for x in ('ClockChip','NightTurns','NightView','NightHand')]
M=[
(C,'job?.cancel()',[('old way goes on','Unit')]),
(C,'view.turns.turning?.dial == dial.id',[('any finger holds','true')],('private fun holds(dial: NightDial): Boolean = ','')),
(C,'view.turns.part >= HALF',[('let go always right','true'),('let go always back','false')],('rest(',')')),
(C,'view.turns.part >= HALF',[('closed always right','true')],('view.choose(',')')),
(C,'tapped == dial.id',[('second touch on any clock','tapped != null')]),
(C,'dial.id.takeIf { !twice }',[('third touch turns too','dial.id')]),
(C,'delay(TWICE)',[('a slow second touch turns','delay(TWICE * 9)')]),
(C,'if (view.turns.finger != null) view.choose(view.turns.part >= HALF)',None) if False else
(C,'view.turns.lie()',[('closing leaves it between','Unit')]),
(C,'later == dial.offset > NONE',[('plus always back','!later')]),
(C,'hand.put(dial, !right)',[('reader cannot turn','hand.put(dial, right)')]),
(C,'if (right) P67Words.CLOCK_BACK else P67Words.CLOCK_TURN',[('reader hears the other act','if (right) P67Words.CLOCK_TURN else P67Words.CLOCK_BACK')]),
(C,'sign(dial.offset.toDouble())',[('slow clock slides wrong','-1.0')]),
(C,'view.turns.isRight(dial.id) != right',[('step twice','true')]),
(C,'if (right) view.night.speech.right(dial) else says',[('reader hears no right','says')]),
(T,'planOf(plan.turned - dial), planOf(plan.turned + dial)',None) if False else
(T,'Turning(dial, planOf(plan.turned - dial), planOf(plan.turned + dial))',[('the other clock forgotten','Turning(dial, planOf(emptySet()), planOf(setOf(dial)))')]),
(T,'if (right) way.to else way.from',[('rests nowhere new','way.from')]),
(T,'turning?.mark(mark, part) ?: mark',[('minutes do not run','mark')]),
(T,'turning?.dial == dial',[('caught starts over','false')],('if (',') return')),
(V,'since !== plan',[('bracket keeps the old night','false')]),
(V,'turning.mark(mark, FULL) == null',[('bracket stays where it cannot','false')]),
(H,'if (view.plan === plan) it else view.plan.again(it)',[('old bracket of a resting finger','it')]),
(H,'if (quiet === mark.quiet) mark else mark.now(quiet)',[('old length','mark')]),
]
if __name__=='__main__':
    names=put(M); print(len(names))
    runner('surfaces/src/test/kotlin/studio/surfaces/timeline/BreaksD.kt','studio.surfaces.timeline','BreaksD',
      ['ClockChipTest','TurningTest','TwoHandsTest','TwoClocksTest'],names,'/tmp/claude-0/s/764087482031/scratchpad/d/sur1.txt')
