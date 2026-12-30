import sys; sys.path.insert(0,'/home/user/eyes-c/build/s12-e-breaks')
from mut import *
B='surfaces/src/main/kotlin/studio/surfaces/timeline/'
A,P,K,M,V,N,R_,T,L=[B+x+'.kt' for x in ('NightAnswer','TimelinePlugin','NightBook','NightMarks','NightView','NightPlan','NightRows','NightTool','NightList')]
MM=[
(A,'waits?.cancel()',[('two answers wait','check(true)')]),
(A,'book().refusal = null',[('the word stays','check(true)')]),
(A,'now.playback != asked.playback',[('an earlier playback answers','false')]),
(A,'now.interaction?.index != asked.index',[('the next question gets it','false')]),
(A,'sent !== asked',[('nobody tells him','false'),('told though it went in','true')]),
(A,'now.decisionContext == null',[('a busy story loses it','false')]),
(A,'!taken',[('gone from the line, not told','false')],('if (',') book().refusal')),
(P,'!held',[('falls in under his finger','true')],('if (',' && session')),
(K,'touched || it.turns.turning != null',[('finger is no hand','it.turns.turning != null'),('clock is no hand','touched')]),
(K,'now(night) ?: return',[('an old night opens','night')],('val now = ','')),
(M,'before.silence?.let { mark -> plan.of(mark.quiet)?.let(mark::now) }',[('bracket lost','null')]),
(M,'before.holding.within(plan)',[('pair lost','Holding()')]),
(V,'before.asks.intersect(night.dials.mapTo(mutableSetOf(), NightDial::id))',[('clock asks no more','emptySet()')]),
(V,'!slips.isEmpty',[('slips sink','false')]),
(V,'before?.place ?: LazyListState()',[('list starts at the top','LazyListState()')]),
(N,'it.fact.asPrinted() == thing.fact.asPrinted()',[('another time, another thing','it.fact == thing.fact')]),
(R_,'"${row.key} $count"',[('two rows of one name','row.key')]),
(L,'keys[index]',[('rows are counted','index.toString()')]),
(T,'fingers.any { it.pressed && !it.previousPressed }',[('a touch leaves the word','false')]),
(T,'night(book, view, question?.coach, deeds)',[('the list is torn','key(view) { night(book, view, question?.coach, deeds) }')]),
]
names=put(MM); print(len(names))
runner('surfaces/src/test/kotlin/studio/surfaces/timeline/BreaksE.kt','studio.surfaces.timeline','BreaksE',
  ['StoryGoesOnTest','NightBookTest','NightListTest','TimelinePluginTest'],names,'/home/user/eyes-c/build/s12-e-breaks/m1.txt')
