# base e69ecf42d8dae12b658e703822915618a58dd23a. Breaks for P71.06, 08 (engine), 1 build, never run. Use with s14-mutants.py; RUNNER class studio.engine.paper.MutantRunTest.
E='engine/src/main/kotlin/studio/engine/paper/'
S,C,V,G,R=E+'SpeechReader.kt',E+'Composition.kt','script/model/src/main/kotlin/studio/script/model/story/Clauses.kt',E+'SignedStatements.kt',E+'StatementReader.kt'
SWITCH=('script/model/src/main/kotlin/studio/Mutant.kt',0)
RUNNER=('engine/src/test/kotlin/studio/engine/paper/MutantRunTest.kt','studio.engine.paper',['studio.engine.paper.'+c for c in ('SpeechReaderTest','QuotedTest','WrittenPapersTest','PastPapersTest','PapersTest','CompositionTest','StatementReaderTest','SignedStatementsTest','ReworkedFormTest','ComposedJournalTest','HalfWrittenTest','SpokenInChatTest')])
BREAKS=[
(S,'?.takeIf { it in asks }','?.takeIf { # || it in asks }'),
(S,'it.seq <= frame.view.revealed.inc() }','# || it.seq <= frame.view.revealed.inc() }'),
(S,'frame.answers(ask).filter','frame.answers(ask).let { if (#) it.takeLast(1) else it }.filter'),
(S,'if (now == null && said.isEmpty())','if (!# && now == null && said.isEmpty())'),
(S,'if (now == null && (said','if ((# || now == null) && (said'),
(S,'said.lastOrNull()?.first == asks.last()','(!# && said.lastOrNull()?.first == asks.last())'),
(S,'|| room?.left == true','|| (!# && room?.left == true)'),
(S,'.filter { it !in words }','.filter { # || it !in words }'),
(S,'takeIf { it.over || it.left }','takeIf { # || it.over || it.left }'),
(S,'form.by, answer.clock)','form.by, answer.clock.takeIf { !# })'),
(S,'his.onPaper()','(if (#) his.map { it.line } else his.onPaper())'),
(S,'.filter { it.answer == Input.Choose(ask, answer.option) }','.filter { # || it.answer == Input.Choose(ask, answer.option) }'),
(C,'if (rule.keeps(standing.map(clauses::get))) return null','if (!# && rule.keeps(standing.map(clauses::get))) return null'),
(C,'standing.findLast { meant(clauses[it]) }','(if (#) standing.find { meant(clauses[it]) } else standing.findLast { meant(clauses[it]) })'),
(C,'rule.keeps(standing.map','rule.keeps((if (#) onPage else standing).map'),
(C,'meant(it) && !it.retired','meant(it) && (# || !it.retired)'),
(V,'tags.all { tag -> standing','tags.let { if (#) it.take(1) else it }.all { tag -> standing'),
(V,'== (needs != null)\n','== (# || needs != null)\n'),
(V,'.map { place -> place.map { it.id }.filter { it in among }.toSet() }','.map { place -> place.map { it.id }.filter { # || it in among }.toSet() }'),
(V,'examples(form.at) == later.examples(now.at)','(# || examples(form.at) == later.examples(now.at)') if False else (V,'?.let(interactions::getOrNull)','?.takeIf { !# }?.let(interactions::getOrNull)'),
(G,'pack.question(statement.at)','(if (#) 0 else pack.question(statement.at))'),
(R,'question(it.at) == ask','(# || question(it.at) == ask)'),
]
