from mut import *
B='surfaces/src/main/kotlin/studio/surfaces/timeline/'
C,T,U,L,A,H,K,S,X,V,F=[B+x+'.kt' for x in ('ClockChip','NightTurns','Turning','NightList','NightAnswer','Handed','NightCoach','NightSentences','Strands','NightView','BoardMade')]
M=[
# P67.12
(C,'view.turns.part >= HALF',[('12 the farther of two times','view.turns.part < HALF')],('rest(',')')),
(C,'P67Words.CLOCK_TOLD',[('12 the sentence is not said to a reader','P67Words.CLOCK_TURN')]),
(T,'(part + by).coerceIn(PRINTED, FULL)',[('12 turns past the told time','part + by'),('12 turns past the printed time only','minOf(part + by, FULL)')]),
(T,'hand(dial.id) * abs(dial.offset)',[('12 minutes of the whole way at once','abs(dial.offset).toDouble()'),('12 minutes count down','(FULL - hand(dial.id)) * abs(dial.offset)')]),
(T,'if (!still) {',None) if False else
(T,'!still',[('12 slides though motion is less','true'),('12 jumps though motion is on','false')],('if (',') {')),
(U,'turning.away(thing) * scale * left',[('12 the marks do not run under the finger','0.0'),('12 the marks jump half way','if (part < 0.5) turning.away(thing) * scale else 0.0')]),
(U,'after.ghosts',[('12 no pale tick is left','emptyList()')],('now.ghosts = ','')),
(U,'moving.map { bead(listOf(it)) } +',None) if False else
(U,'turning.away(it) != NOTHING',[('12 what stands still goes along','true')],('partition { ',' }')),
(C,'view.marks.tell(dial)',[('12 one touch does not show where it says so','Unit')]),
# P67.13
(H,'sources.size == PAIR',[('13 two sides of one paper are a pair','size == PAIR')],('if (',')')),
(H,'silence?.quiet?.handed() ?: holding.things.handed()',[('13 a bracket hands in nothing','holding.things.handed()'),('13 a pair hands in nothing','silence?.quiet?.handed()')]),
(L,'is NightRow.Double -> listOf(pair.first, pair.second).handed()',None) if False else
(L,'listOf(pair.first, pair.second).handed()',[('13 the row of two places cannot be shown','null')]),
(L,'quiet.handed()',[('13 the row of a silence cannot be shown','null')]),
(L,'view.night.says(row)',[('13 a row has no name','""')],('description = ',',')),
(L,'P67Words.HOLD',[('13 the act of a row has another name','P67Words.OPEN')]),
(A,'now.interaction?.index != asked.index',[('13 an old answer goes to the next question','false')],('if (',') {')),
(A,'now.playback != asked.playback || isHeard(now, asked, handed)',[('13 it waits on in another playing','isHeard(now, asked, handed)')]),
(A,'if (!taken) book().refusal = P67Words.CHANGED',None) if False else
(A,'sent !== asked',[('13 a second tap is told it came late','true')],('if (',')')),
(H,'give != null && handed != null',[('13 without a question it hands in all the same','handed != null && give == null || give != null && handed != null')]) if False else
(H,'NightDeed(P67Words.OPEN) { open(one.fact.source, one.note.line) }',[('13 a paper does not open without a question','null'),('13 a paper opens at its first line','NightDeed(P67Words.OPEN) { open(one.fact.source, null) }')]),
# P67.21
(K,'seen || bare.isEmpty()',[('21 shown again and again','bare.isEmpty()'),('21 shown where nothing is bare','seen')]),
(K,'fit.minBy { it.to - it.from }',[('21 the finger shows the longest silence','fit.maxBy { it.to - it.from }')]),
(K,'fit.size < CHOICE',[('21 it points at the only silence','fit.isEmpty()')]),
(K,'tell()',[('21 not written down that he saw it','Unit')],('        ','\n')),
(S,'count == ONE',[('21 one minutes','false')]),
(S,'dial.offset < NONE',[('21 fast is slow','dial.offset > NONE')]),
(S,'rest > NONE || hours == NONE',[('21 an hour and no minutes said','true')]),
(S,'time.orAbout(first.isSure && second.isSure)',[('21 two places surer than the papers','time.orAbout(first.isSure || second.isSure)')]),
# P67.23
(X,'it.plan === plan && it.scale == scale && it.words == words',[('23 laid anew for every frame','false'),('23 never laid anew','true')]),
]
if __name__=='__main__':
    ns=put(M)
    cl=['ClockChipTest','TurningTest','TwoClocksTest','TouchedTest','SilenceMarkTest','NightHandTest','NightBookTest','NightListTest','NightToolTest','TimelinePluginTest','NightCoachTest','NightSentencesTest','NightViewTest','StrandsTest','BigNightTest','FactPeekTest','StoryGoesOnTest','NightMemoryTest','NightOrderTest','NightPlanTest','AboutTest','BareSilenceTest','TwoHandsTest','LaneAxisTest']
    cl=[c for c in cl if os.path.exists(R+f'surfaces/src/test/kotlin/studio/surfaces/timeline/{c}.kt')]
    runner('surfaces/src/test/kotlin/studio/surfaces/timeline/BreakAll.kt','studio.surfaces.timeline','BreakAll',cl,ns,'/tmp/claude-0/s/175609544146/scratchpad/brk/night.txt')
    print(len(ns),cl)
