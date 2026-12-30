E='engine/src/main/kotlin/studio/engine/paper/'
S,W,C,G,P,V=E+'SpeechReader.kt',E+'WrittenPapers.kt',E+'Composition.kt',E+'SignedStatements.kt',E+'EveningPapers.kt','script/model/src/main/kotlin/studio/script/model/story/Clauses.kt'
SWITCH=('script/model/src/main/kotlin/studio/Mutant.kt',0)
RUNNER=('engine/src/test/kotlin/studio/engine/paper/MutantRunTest.kt','studio.engine.paper',['studio.engine.paper.'+c for c in ('SpeechReaderTest','SpeechReopenedTest','QuotedTest','WrittenPapersTest','PastPapersTest','PapersTest','CompositionTest','StatementReaderTest','SignedStatementsTest','ReworkedFormTest','ComposedJournalTest','HalfWrittenTest','SpokenInChatTest','SpeechPushedBackTest','EveningPapersTest','QuotedTonightTest')])
GIT=False
BREAKS=[
# what the mend changed
(S,'asks.flatMap { ask -> frame.answers(ask).filter { it.seq <= frame.view.revealed.inc() }.map { ask to it } }','asks.flatMap { ask -> frame.answers(ask).filter { it.seq <= frame.view.revealed.inc() }.map { ask to it }.let { a -> if (#) a.takeLast(1) else if (studio.Mutant.on(2)) a.take(1) else a } }'),
(S,'/** The speech he is making','/** The  speech he is making'),
(S,'if (now == null && (said.lastOrNull()?.first == asks.last() ||','if ((now == null || #) && ((said.lastOrNull()?.first == asks.last() && !studio.Mutant.on(5)) ||'),
(S,'form.head.printed() + his.onPaper()','form.head.printed() + (if (#) his.map { it.line } else his.onPaper())'),
(S,'/** The speeches that are over','/** The  speeches that are over'),
# quotes and past evenings
(W,'said.firstOrNull()','(if (#) null else if (studio.Mutant.on(7)) said.lastOrNull() else said.firstOrNull())'),
(W,'/** One line he wrote','/** One line  he wrote'),
(W,'?.find { it.at.pc == line }','?.find { # || it.at.pc == line }'),
(W,'it.id == quote.paper }','it.id == quote.paper || # }'),
(W,'quote.says in paper.lines[it].says','quote.says in paper.lines[it].says || #'),
(W,'state.value.takeIf(frame::isSameEvening)','state.value.takeIf { # || frame.isSameEvening(it) }'),
(W,'=== now) return papers\n','=== now) return papers.takeIf { !# }\n'),
(W,'SittingReader(session)::papers','{ frame -> SittingReader(session).papers(frame).let { p -> if (#) p.removingAll(p) else p } }'),
# a page while he writes it
(C,'clause in standing) return this','(clause in standing && !#)) return this'),
(C,'index == picked.lastIndex && index >= dry','(index == picked.lastIndex || #) && (index >= dry || studio.Mutant.on(16))'),
(C,'/** Why the paper cannot be signed','/** Why the  paper cannot be signed'),
(C,'if (!statement.pen || wet || STRUCK + id in picked)','if ((!statement.pen && !#) || wet || (STRUCK + id in picked && !studio.Mutant.on(18)))'),
(C,'/** A page as it was written.','/** A page  as it was written.'),
(C,'if (index < dry) dry.dec() else dry','if (index < dry && !#) dry.dec() else dry'),
(C,'if (statement.pen) Composition(statement, picked.adding(token), dry) else this','if (statement.pen || #) Composition(statement, picked.adding(token), dry) else this'),
(C,'if (statement.kind == Statement.Kind.REPLY) tokens else inPlace','if ((statement.kind == Statement.Kind.REPLY) != #) tokens else inPlace'),
(V,'Boolean =\n        tags.','Boolean =\n        # != tags.'),
(C,'placeOf(clause).takeIf { it in slots.indices }','placeOf(if (#) clauses.indexOfFirst { meant(it) && !it.retired } else clause).takeIf { it in slots.indices }'),
(C,'picked.distinct()','picked.let { if (#) it else it.distinct() }'),
(C,'if (index !in statement.clauses.indices) continue','if (index !in statement.clauses.indices) { if (#) break else continue }'),
(C,'page.picked, page.picked.size)','page.picked, if (#) 0 else page.picked.size)'),
(C,'next.addingAt(index, STRUCK + id)','next.addingAt(if (#) next.size else index, STRUCK + id)'),
(C,'picked.lastIndexOf(id)','picked.let { if (#) it.indexOf(id) else it.lastIndexOf(id) }'),
# signed
(G,'attempt.state == AttemptState.RESOLVED','(attempt.state == AttemptState.RESOLVED || #)'),
(G,'minOf(it.seq, raw.seq) <= revealed','(if (#) it.seq else minOf(it.seq, raw.seq)) <= revealed'),
(G,'.firstOrNull { it.lines.isNotEmpty() }','.firstOrNull { it.lines.isNotEmpty() || # }'),
(G,'.sortedByDescending { (seq) -> seq }','.sortedByDescending { (seq) -> if (#) 0 else seq }'),
(G,'listOfNotNull(answer.given, example)','listOfNotNull(answer.given.takeIf { !# }, example)'),
(P,'.sortedByDescending { (row) -> row }','.sortedByDescending { (row) -> if (#) 0 else row }'),
(P,'+ speeches())','+ speeches().filterNot { # })'),
]
