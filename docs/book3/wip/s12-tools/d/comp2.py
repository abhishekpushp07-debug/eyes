from mut import *
B='script/compiler/src/main/kotlin/studio/script/compiler/book/'
A,L,F,W=[B+x+'.kt' for x in ('AskedNight','LineThings','Refusers','NoAnswer')]
M=[
(A,'near.flatMap { it.past + listOfNotNull(it.through) }',[('past not watched','near.mapNotNull { it.through }'),('through not watched','near.flatMap { it.past }')]),
(A,'(this as? Asked.Silence)?.takeIf { it.to - it.from > TWO_DAYS }?.copy(lane = null)',[('others never watched','null'),('others always watched','(this as? Asked.Silence)?.copy(lane = null)'),('everything watched of days','(this as? Asked.Silence)?.takeIf { it.to - it.from > 10_000 }?.copy(lane = null)')]),
(A,'thing.through?.isOn(road) != false',[('through ignored','true')]),
(A,'thing.past.none { it.isOn(road) }',[('past ignored','true')]),
(A,'listOf(true, false).all { silent(asked, line(road, known(road), it)) }',[('strays always there','silent(asked, line(road, known(road), true))'),('strays never there','silent(asked, line(road, known(road), false))')]),
(A,'told[it].isMet(road)',[('every clock known','true')]),
(A,'near.any { it.fact.clock == dial.clock.id }',[('no clock watched','false')]),
(A,'ways?.filterNot { it.place.isBehind(question) } ?: return null',[('later things count','ways ?: return null')]),
(L,'def.present == Presentation.PROOF',[('every question refuses','true'),('no question refuses','false')]),
(L,'way, true)',None) if False else
(L,'heard(Op.Say(it, Body.Text(REFUSAL)), way, true)',[('refusal said to everybody','heard(Op.Say(it, Body.Text(REFUSAL)), way, false)')]),
(L,'papers.of(source, question)',[('clue of an earlier season is his','papers.of(source, question)?.ifEmpty { if (book.isBefore(home.origin, here)) null else NEVER }')]),
(L,'later.map { said(op, thread, way, stray = true, through = it) }',[('put off is never later','emptyList<LineThing?>()'),('put off is for everybody','later.map { said(op, thread, way, stray = false, through = it) }')]),
(F,'(chat.members - player).singleOrNull()',[('a chat of two like a group','null as ContactId?')]),
(F,'quoted in Fold.normalize(words)',[('quote ignored','true')]),
(F,'from != player',[('he answers himself','true')]),
(F,'setOfNotNull(history.lastOrNull { it.thread == chat.id && means(it.sender, it.text) }?.sender)',[('history ignored','emptySet<ContactId>()'),('history of any chat','setOfNotNull(history.lastOrNull { means(it.sender, it.text) }?.sender)')]),
(F,'null !in ways && openUntil(at) == null && (blocks[at] == null || blocks[at] == blocks[pc])',[('always certain','true'),('never certain','false'),('an open question is certain','null !in ways && (blocks[at] == null || blocks[at] == blocks[pc])'),('a branch is certain','null !in ways && openUntil(at) == null'),('some answers are certain','openUntil(at) == null && (blocks[at] == null || blocks[at] == blocks[pc])')]),
(F,'interactions[op.interaction].options.map { it.outcome.filterIsInstance<Op.Say>() }',[('answers are not heard','emptyList<List<Op.Say>>()')]),
(F,'here && said(ops[at]).isNotEmpty()',[('any chat','said(ops[at]).isNotEmpty()')]),
(W,'source.fragment == REFUSAL',[('not named','false')]),
(W,'home.season != season',[('season not named','false')]),
]
if __name__=='__main__':
    names=put(M); print(len(names))
    runner('script/compiler/src/test/kotlin/studio/script/compiler/book/BreaksD.kt','studio.script.compiler.book','BreaksD',
      ['TimelineAnswerCheckTest','AskedRoadsTest','AskedPapersTest','LineThingsTest','TimelineStepTest','PracticeNightAnswerTest'],names,'/tmp/claude-0/s/764087482031/scratchpad/d/comp2.txt')
