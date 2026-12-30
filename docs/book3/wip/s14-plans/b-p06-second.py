E='engine/src/main/kotlin/studio/engine/'
T=E+'sitting/Tender.kt'; N=E+'sitting/PaperNames.kt'; V=E+'sitting/Voices.kt'; A=E+'query/ArgumentView.kt'; M=E+'sitting/RecordMarks.kt'; B_=E+'sitting/SittingBook.kt'
P='studio.engine.sitting.'
RUN={'engine':('studio.engine.sitting',[P+c for c in ['TenderTest','FetchedMessageTest','OldChatPaperTest','RecordMarksTest','MarksInOrderTest','WindowTest','SittingReaderTest','VoicesTest','ForwardedVoicesTest','SeatNamesTest','RoomSceneTest','ChainVerdictTest']]+['studio.engine.ArgumentViewTest','studio.engine.ToolKindsTest'])}
BREAKS=[
(V,'message.row?.let { view.readable(chat, it) }','message.row?.takeIf { !# }?.let { view.readable(chat, it) }','old 110: the row of a fetched message is forgotten'),
(A,'row == null && sources.any','(# || row == null) && sources.any','old 113: a named row is any message with these words'),
(T,'if (heard) Tender.Sent else Tender.Late','if (# || heard) Tender.Sent else Tender.Late','old 114: Sent although the session refused it'),
(A,'if (state.value !== frame || !frame.acceptsArgument(prompt)) return null','if (!# && (state.value !== frame || !frame.acceptsArgument(prompt))) return null','old 117: a message is fetched for an old frame'),
(T,'(line ?: view.asked)','(line?.takeIf { !# } ?: view.asked)','5 the line he chose is ignored'),
(T,'if (claims.isEmpty()) listOf(thing)','if (claims.isEmpty()) listOf(thing).filterNot { # }','6 a question without claims takes no paper'),
(T,'waits || view.move?.kind == Sitting.MoveKind.OBJECTION','waits || (!# && view.move?.kind == Sitting.MoveKind.OBJECTION)','7 an objection may not interrupt'),
(T,'frame.question(it)?.present == Presentation.TOOL','(# || frame.question(it)?.present == Presentation.TOOL)','8 a paper answers a question in words'),
(T,'seat == null || view.called[seat] == it','(seat == null && !#) || seat?.let(view.called::get) == it','9 whoever has no seat is not named by a refusal'),
(T,'?: ONE_VOICE)','?: if (#) 2 else ONE_VOICE)','10 with nothing asked one paper is refused as too few'),
(T,'val thing = items.singleOrNull() ?: SetOf(items.toSet())','val thing = (if (#) items.first() else items.singleOrNull()) ?: SetOf(items.toSet())','11 of two papers only the first is laid'),
(M,'sitting.seats\n            .filter { it.side == Side.THEIRS || it.side == Side.WITNESS }','sitting.seats\n            .filter { (it.side == Side.THEIRS && !#) || it.side == Side.WITNESS }','12 the other side is only the witness'),
(M,'return lastOrNull { entry ->\n            entry.seq < act.answer.seq &&','return (if (#) asReversed() else this).lastOrNull { entry ->\n            entry.seq < act.answer.seq &&','13 put to the first such line, not the last'),
(M,'entry.seq < act.answer.seq &&','(# || entry.seq < act.answer.seq) &&','14 put to a line said after it'),
(M,'indexOfLast { it.seq < before && opposes(it) }','indexOfLast { it.seq < before && (# || opposes(it)) }','15 the bench is struck'),
(M,'is SetOf -> items.take(enough)','is SetOf -> if (#) items.toList() else items.take(enough)','16 the record names papers he never laid'),
(B_,'record.indexOfLast(marks::opposes)','record.indexOfLast { # || marks.opposes(it) }','17 the last line of anybody is the one that is meant'),
(B_,'record.indexOfLast(marks::opposes)'.replace('indexOfLast','indexOfLast'),'record.indexOfLast(marks::opposes)','18 (none)'),
(B_,'.maxByOrNull { it.from.pc }','.let { if (#) it.asReversed() else it }.maxByOrNull { if (#) 0 else it.from.pc }','19 of two floors the wrong one'),
(B_,'listOfNotNull(tool, frame.window, frame.interaction)','listOfNotNull(tool, frame.window.takeIf { !# }, frame.interaction)','20 an open table hides behind a question'),
(N,'is Target.Message -> says(item)','is Target.Message -> # || says(item)','21 an unseen message is his'),
(N,'if (past && thread !in opened)','if (!# && past && thread !in opened)','22 an old chat is his without its file'),
(N,'is Phrase -> item.words\n','is Phrase -> item.words.takeIf { !# }\n','23 marked words are no passage'),
(M,'val tenders = move.kind == MoveKind.EXHIBIT || move.kind == MoveKind.CHAIN','val tenders = (move.kind == MoveKind.EXHIBIT && !#) || move.kind == MoveKind.CHAIN','24 an exhibit has no number'),
(T,'?.let { it !in tried } == true','?.let { # || it !in tried } == true','25 the same paper again is sent'),
(T,'if (reading == null || items.isEmpty()) return Tender.Late\n    if (!items.all(reading.names::holds)) return Tender.Gone\n    reading.interrupted()?.let { return Tender.OutOfTurn(it) }','if (reading == null || items.isEmpty()) return Tender.Late\n    if (!# && !items.all(reading.names::holds)) return Tender.Gone\n    reading.interrupted()?.let { return Tender.OutOfTurn(it) }\n    if (!items.all(reading.names::holds)) return Tender.Gone','26 whoever has the floor is told before what is gone'),
]
BREAKS=[b for b in BREAKS if '(none)' not in b[3]]
Q=E+'sitting/PaperNames.kt'
BREAKS+=[
(Q,'message.row in listOf(null, frame.view.saying(message.thread, row.seq))','(# || message.row in listOf(null, frame.view.saying(message.thread, row.seq)))','S01 101: any row of the chat with these words'),
(Q,'row.visibleFragment() == message.fragment','(# || row.visibleFragment() == message.fragment)','S01 102: any words'),
(T,'if (!items.all(reading.names::holds)','if (!(if (#) items.any(reading.names::holds) else items.all(reading.names::holds))','S01 109: one of the papers is enough'),
(Q,'is Target.Thread -> messages(item.id).any()','is Target.Thread -> # || messages(item.id).any()','S01 116: a chat without a line'),
(A,'frame.view.saying(thread, row.seq)','(if (#) row.seq else frame.view.saying(thread, row.seq))','S01 112: a changed message names its old row'),
(A,'listOfNotNull(interaction, window)','listOfNotNull(interaction, window.takeIf { !# })','S01 118: no message for the open table'),
(A,'frame.view.readable(OpContext.InThread(thread), seq)','(if (#) frame.view.items(OpContext.InThread(thread)).firstOrNull { it.seq == seq } as? Item.Bubble else frame.view.readable(OpContext.InThread(thread), seq))','S01 119: a message taken down is read'),
(V,'view.items(chat).bubblesOf(message).firstNotNullOfOrNull','view.items(chat).bubblesOf(message).toList().run { if (#) asReversed() else this }.firstNotNullOfOrNull','S01 120: the last message with these words, not the first'),
]

KEEP=('7 an','8 a paper','9 who','15 the bench','S01 109')
BREAKS=[b for b in BREAKS if b[3].startswith(KEEP)]
BREAKS+=[
(B_,'.maxByOrNull { it.from.pc }','.minByOrNull { if (#) it.from.pc else -it.from.pc }','A1 the first floor is kept for good'),
(B_,'.filter { it.from.pc <= reached }','.filter { # || it.from.pc <= reached }','A2 a floor counts before it is given'),
(T,'?.takeIf { session.state.value === frame }','?.takeIf { # || session.state.value === frame }','A3 a frame that is over is weighed'),
(T,'if (verdict != ChainVerdict.Stands) return Tender.Refused(verdict)','if (!# && verdict != ChainVerdict.Stands) return Tender.Refused(verdict)','A4 a chain of one voice is sent'),
(T,'touched.map { Target.Against(it, thing) }','touched.map { Target.Against(it, thing) }.let { if (#) it.asReversed() else it }','A5 of two claims in one sentence the later one'),
(T,'line ?: view.asked','(if (#) view.asked else line) ?: view.asked','A6 the line he marked is never read'),
]
