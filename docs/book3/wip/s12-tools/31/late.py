from mut import *
import mut
B='surfaces/src/main/kotlin/studio/surfaces/timeline/'
C,T,U,L,A,H,M1,P1,G,F,V=[B+x+'.kt' for x in ('ClockChip','NightTurns','Turning','NightList','NightAnswer','Handed','NightMemory','NightPlan','NightTool','NightFoot','NightView')]
M=[
(C,'P67Words.CLOCK_TOLD',[('12 the sentence is not said to a reader','P67Words.CLOCK_TURN')]),

(T,'(part + by).coerceIn(PRINTED, FULL)',[('12 turns past the told time','part + by'),('12 turns past the printed time only','minOf(part + by, FULL)')]),
(L,'P67Words.HOLD',[('13 the act of a row has another name','P67Words.OPEN')]),
(A,'now.playback != asked.playback || isHeard(now, asked, handed)',[('13 it waits on in another playing','isHeard(now, asked, handed)')]),
(G,'maxHeight * ASKED',[('13 a long question takes the whole screen','maxHeight')]),
(M1,'it.from < before.from && it.to > after.to',[('16 only what lies wholly inside is told','it.from > after.to && it.to < before.from')]),
(M1,'it.from - it.fact.about < before.from && it.to + it.fact.about > after.to',[('16 a perhaps is not told','false')]),
(P1,'it.after.to == after.to && it.before.from == before.from',[('16 a twin at its end takes the bracket away','it.after === after && it.before === before')]),
(V,'height <= START',[('13 a glass without height ends the app','false')],('if (',')')),
]
if __name__=='__main__':
    ns=put(M)
    cl=['ClockChipTest','NightToolTest','NightListTest','NightRoomTest','SilenceFilledTest','TimelinePluginTest','StoryGoesOnTest','NightMemoryTest']
    runner('surfaces/src/test/kotlin/studio/surfaces/timeline/BreakAll.kt','studio.surfaces.timeline','BreakAll',cl,ns,'/tmp/claude-0/s/175609544146/scratchpad/mine/night.txt')
    print(len(ns),cl)
