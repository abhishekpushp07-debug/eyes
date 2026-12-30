from mut import *
B='script/compiler/src/main/kotlin/studio/script/compiler/book/'
N,R_,S,K,P,W=[B+x+'.kt' for x in ('BookNames','TimelineReader','BookSources','TimelineBook','PlaceNames','SameWords')]
H='script/compiler/src/main/kotlin/studio/script/compiler/check/SeasonCheck.kt'
M=[
(N,'it.id == thread && it.kind == ThreadKind.UNKNOWN_NUMBER',[('thread kind ignored','false')]),
(N,'it.id == sender && it.kind == ContactKind.UNKNOWN_NUMBER',[('contact kind ignored','false')]),
(R_,'by == null || lane.value != by.value || !names.hides(found.target, by)',[('who may be the one','true'),('who refused for everybody','by == null || lane.value != by.value'),('who refused for others too','by == null || !names.hides(found.target, by)')]),
(R_,'names.hides(found.target, by)',[('no who needed','false')],('if (',') return row.say("source"')),
(R_,'stamp.clock.minuteOfDay >= MORNING',[('morning at 0','stamp.clock.minuteOfDay >= 0'),('morning at 361','stamp.clock.minuteOfDay >= 361'),('morning at 359','stamp.clock.minuteOfDay >= 359')]),
(R_,'(StoryInstant(day, stamp.clock) + A_DAY)',[('meant is the same day','StoryInstant(day, stamp.clock)')]),
(S,'found.target is Target.Pin',[('files are heard','true'),('a clue is not heard','false')]),
(S,'line in it.firstItem..it.lastItem',[('branch without its first','line in it.firstItem.inc()..it.lastItem'),('branch without its last','line in it.firstItem..<it.lastItem'),('branch from the start','line in 0..it.lastItem'),('branch to the end','line >= it.firstItem')]),
(K,'now || told is Target.Pin',[('a clue does not travel','now')]),
(K,'order.drop(order.indexOf(clock.told.origin).inc())',[('same episode too','order.drop(order.indexOf(clock.told.origin))')]),
(K,'clocks.filterNot { it.heard }',[('nothing refused','clocks.filter { false }'),('all refused','clocks')]),
(K,'(it.fact.source is Target.Pin && it.found.home.origin in past)',[('everything travels','(it.found.home.origin in past)'),('a clue of a later episode','(it.fact.source is Target.Pin)')]),
(K,'it.fact.knowing(told)',[('an untold clock prints','it.fact')]),
(K,'told.filter { it.clock.id in dials }',[('a clock without a fact','told')]),
(K,'clocks.filter { it.told.origin in past }',[('a later clock told early','clocks.toList()')]),
(P,'letters(first) == letters(name)',[('ids shared in silence','true'),('names compared as written','first == name')]),
(P,'ACCENTS',[('accents count','Regex("([a-z0-9])[|]")')],('.replace(',', "$1")')),
(P,'OTHERS',[('vowel signs do not count','Regex("[^\\\\p{L}\\\\p{N}]")'),('dashes count','Regex("[|]")')],('.replace(',', "")')),
(P,'.lowercase(Locale.ROOT)',None) if False else
(P,'problems.distinctBy { it.message }',[('told at every scene','problems.toList()')]),
(P,'SourceRefDummy',None) if False else
(N,'lanes.find { it.id.value == who }?.id',[('x','null')]) if False else
(N,'names.add(place, row.ref(key)) { row.say(key, it) }',[('a taken id in silence','names.add(place, row.ref(key)) {}')]),
(W,'is Item.Choice -> hears(item, chat, words)',None) if False else
(W,'question.options.any { "\\"$words\\"" in it.outcome || sent(it, present, chat) == words }',[('no exchange heard','question.options.any { sent(it, present, chat) == words }'),('his own answer not heard','question.options.any { "\\"$words\\"" in it.outcome }')]),
(W,'history.any { it.thread == chat.id && it.text == words }',[('history not read','false'),('history of any chat','history.any { it.text == words }')]),
(W,'shown(item) == words',[('twin by the raw text','item.text == words')]),
(H,'::placeNameProblems',[('check of names not hung in','')]),
]
T='engine/src/main/kotlin/studio/engine/session/TitleSession.kt'
if __name__=='__main__':
    names=put(M); print(len(names))
    runner('script/compiler/src/test/kotlin/studio/script/compiler/book/BreaksD.kt','studio.script.compiler.book','BreaksD',
      ['BookWordsTest','ClockHeardTest','TimelineBookTest','TimelineStepTest','BookPapersTest','CallRecordBookTest','PlaceNamesTest','SameWordsTest'],names,'/tmp/claude-0/s/764087482031/scratchpad/d/comp1.txt')
