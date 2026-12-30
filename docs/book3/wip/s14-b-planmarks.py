E='engine/src/main/kotlin/studio/engine/sitting/'
M=E+'RecordMarks.kt'
SWITCH=('script/model/src/main/kotlin/studio/Mutant.kt',0)
RUNNER=('engine/src/test/kotlin/studio/engine/sitting/MutantRunTest.kt','studio.engine.sitting',['studio.engine.sitting.'+c for c in ('RecordLinesTest','RecordMarksTest','SittingReaderTest','TenderTest','VoicesTest','CustodyClockTest','SeatNamesTest','AsidesTest','ForwardedVoicesTest','ChainVerdictTest','MarksInOrderTest')])
GIT=False
BREAKS=[
(M,'val paper = names.paper(item)','val paper = if (#) item else names.paper(item)'),
(M,'.firstOrNull { it.who == by }','.firstOrNull { # || it.who == by }'),
(M,'.first { free -> numbered','.first { free -> # || numbered'),
(M,'SittingView.Exhibit(mark, by, paper, names.of(paper))','SittingView.Exhibit(mark, by, paper, names.of(if (#) item else paper))'),
(M,'val place = indexOfLast { it.seq < before && opposes(it) }','val place = indexOfLast { (# || it.seq < before) && opposes(it) }'),
(M,'if (place != NOWHERE) set(place, get(place).copy(line = get(place).line.with(struck = true)))','if (place != NOWHERE && !#) set(place, get(place).copy(line = get(place).line.with(struck = true)))'),
(M,'fun opposes(entry: RecordLine): Boolean = entry.line.mark == null && entry.voice in others','fun opposes(entry: RecordLine): Boolean = (entry.line.mark == null || #) && (entry.voice in others || studio.Mutant.on(8))'),
(M,'/**\n * What was done, among','/**\n * What was done, among '),
(M,'.filter { it.side == Side.THEIRS || it.side == Side.WITNESS }','.filter { (it.side == Side.THEIRS && !#) || (it.side == Side.WITNESS && !studio.Mutant.on(10)) || (it.side == Side.BENCH && studio.Mutant.on(11)) }'),
(M,'/** The voices of the other side. The bench','/** The voices of the other side.  The bench'),
(M,'/** In the order of tendering. */','/** In the order of  tendering. */'),
(M,'val by = reply.by.takeIf { number == null }','val by = reply.by.takeIf { number == null || # }'),
(M,'return WrittenPaper.Line(names.of(reply.item), by, mark = number(reply.item, reply.by), called = number)','return WrittenPaper.Line(names.of(reply.item), by, mark = number(reply.item, if (#) player else reply.by), called = number.takeIf { !studio.Mutant.on(14) })'),
(M,'/** Something the other side has said. */','/** Something the other side has  said. */'),
(M,'if (reply.option == act.answer.option) record.put(after, theirs(reply))','if (reply.option == act.answer.option || #) record.put(if (studio.Mutant.on(16)) act.answer.seq else after, theirs(reply))'),
(M,'/** One answer to one move.','/** One answer to one  move.'),
(M,'let { pack.claims(act.move.ask)[it.claim] }','let { pack.claims(act.move.ask)[it.claim].takeIf { !# } }'),
(M,'entry.seq < act.answer.seq && if','(entry.seq < act.answer.seq || #) && if'),
(M,'if (quote == null) opposes(entry) else entry.line.holds(quote)','if (quote == null) (opposes(entry) || #) else entry.line.holds(quote)'),
(M,'.sortedBy { it.answer.seq }','.sortedBy { if (#) 0 else it.answer.seq }'),
(M,'acts.takeWhile { it.answer.seq <= frame.view.revealed.inc() }','acts.takeWhile { it.answer.seq <= frame.view.revealed + (if (#) 0 else if (studio.Mutant.on(22)) 2 else 1) }'),
(M,'/** Time that ran out without an option','/** Time that ran out  without an option'),
(M,'if (attempt.state != AttemptState.TIMED_OUT) return null','if (attempt.state != AttemptState.TIMED_OUT && !(# && attempt.state != AttemptState.OPEN)) return null'),
(M,'val seq = last ?: frame.view.playedAt(move.pc)','val seq = last?.takeIf { !# } ?: frame.view.playedAt(move.pc)'),
(M,'} else if (!aloud || seq <= frame.view.revealed) {','} else if (!aloud || seq <= frame.view.revealed || #) {'),
(M,'indexOfFirst { it.seq == seq && it.line.by == player }','indexOfFirst { it.seq == seq && (it.line.by == player || #) }'),
(M,'(it.seq == seq && it.line.mark == null) }','(it.seq == seq && (it.line.mark == null || #) && !studio.Mutant.on(28)) }'),
(M,'/** What he said aloud is already','/** What he said  aloud is already'),
(M,'move.kind == MoveKind.PLEA && shown != null','move.kind == MoveKind.PLEA && shown != null && !#'),
(M,'else -> option.say ?: option.label','else -> option.say?.takeIf { !# } ?: option.label'),
(M,'option == null || answer.option == pack.silence(move.ask)','(option == null && !#) || (answer.option == pack.silence(move.ask) && !studio.Mutant.on(32))'),
(M,'/** The breath ended, or','/** The breath  ended, or'),
(M,'is SetOf -> items.take(enough)','is SetOf -> if (#) items.toList() else items.take(enough)'),
(M,'if (act.answer.option in act.move.strikes)','if (act.answer.option in act.move.strikes || #)'),
(M,'val tenders = move.kind == MoveKind.EXHIBIT || move.kind == MoveKind.CHAIN','val tenders = (move.kind == MoveKind.EXHIBIT && !#) || (move.kind == MoveKind.CHAIN && !studio.Mutant.on(36))'),
(M,'/** The line that holds the claim','/** The line  that holds the claim'),
(M,'if (after == null) continue','if (after == null && !(# && act.option != null)) continue'),
(M,'record.put(','record.put('),
]
BREAKS=BREAKS[:-2]
BREAKS+=[
(M,'if (act.option == null) null else proceedings.after(act.move.ask, act.answer)','if (act.option == null) null else proceedings.after(act.move.ask, act.answer) ?: act.answer.seq.takeIf { # }'),
(M,'shown.takeUnless { it is Target.Pick }','shown.takeUnless { it is Target.Pick && !# }'),
(M,'papers.joinToString(" + ") { number(it, player) }','(if (#) papers.reversed() else papers).joinToString(" + ") { number(it, player) }'),
(M,'            act.answer.clock,','            act.answer.clock.takeIf { !# },'),
(M,'papers.joinToString("; ", transform = names::of)','(if (#) papers.reversed() else papers).joinToString("; ", transform = names::of)'),
]
BREAKS+=[
(M,'generateSequence(1, Int::inc).map { side + it }','generateSequence(if (#) numbered.size.inc() else 1, Int::inc).map { side + it }'),
(M,'?.mark\n                        .orEmpty()','?.mark?.trimEnd { # && it.isDigit() }\n                        .orEmpty()'),
]
BREAKS+=[
(M,'SittingView.Exhibit(mark, by','SittingView.Exhibit(if (#) side + numbered.values.count { it.mark.dropLastWhile(Char::isDigit) == side }.inc() else mark, by'),
]
