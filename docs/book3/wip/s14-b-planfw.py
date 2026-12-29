E='engine/src/main/kotlin/studio/engine/sitting/'
F,V=E+'Forwards.kt',E+'Voices.kt'
SWITCH=('script/model/src/main/kotlin/studio/Mutant.kt',0)
RUNNER=('engine/src/test/kotlin/studio/engine/sitting/MutantRunTest.kt','studio.engine.sitting',['studio.engine.sitting.'+c for c in ('ChainVerdictTest','CustodyClockTest','ForwardedVoicesTest','RecordLinesTest','RecordMarksTest','RoomSpeechTest','SeatNamesTest','SittingReaderTest','TenderTest','VoicesTest')])
BREAKS=[
(F,'compareBy({ it.bubble.at }, { it.bubble.seq })','compareBy({ if (#) 0 else it.bubble.at }, { if (studio.Mutant.on(2)) -it.bubble.seq else if (studio.Mutant.on(17)) 0 else it.bubble.seq })'),
(F,'/** Who wrote first','/**  Who wrote first'),
(F,'it.kind != ThreadKind.ARCHIVE || it.id in opened','# || it.kind != ThreadKind.ARCHIVE || it.id in opened'),
(F,'|| it.id in opened','|| (!# && it.id in opened)'),
(F,'.filterNot { it.bubble.isPassedOn() }','.filterNot { !# && it.bubble.isPassedOn() }'),
(F,'meta.forwarded || body is Body.Forward','meta.forwarded || (!# && body is Body.Forward)'),
(F,'Boolean = meta.forwarded ||','Boolean = (!# && meta.forwarded) ||'),
(V,'return WORDS + message.thing()','return if (#) speaker(place, message.from) else WORDS + message.thing()'),
(F,'.joinToString { it.value }','.let { if (#) emptyList() else it }.joinToString { it.value }'),
(F,'searchableText().asItStands()','searchableText().let { if (#) it else it.asItStands() }'),
(V,'speaker(first.place, first.bubble.from)','speaker(if (#) place else first.place, first.bubble.from)'),
(V,'it.startsWith(NUMBER) || it.startsWith(WORDS)','(!studio.Mutant.on(13) && it.startsWith(NUMBER)) || (!# && it.startsWith(WORDS))'),
(V,'?.let(::sender) ?: carried(id)','?.let(::sender) ?: carried(id).takeIf { !studio.Mutant.on(16) }'),
(V,'contact.name.takeIf { !contact.isNumber() && hasMet(contact.id) }','contact.name.takeIf { !contact.isNumber() && (# || hasMet(contact.id)) }'),
(V,'?.firstOrNull { it.id.value == id && it.id in held }','?.firstOrNull { it.id.value == id && (# || it.id in held) }'),
(F,'/** What is passed on','/**  What is passed on'),
(F,'/** A message and the chat','/**  A message and the chat'),
]
