M='sim/src/main/kotlin/studio/sim/ClauseMoves.kt'
C='script/compiler/src/main/kotlin/studio/script/compiler/check/Compositions.kt'
O='sim/src/main/kotlin/studio/sim/MoveSources.kt'
R='sim/src/main/kotlin/studio/sim/SimReport.kt'
RUN={'sim':('studio.sim',['studio.sim.ClauseMovesTest','studio.sim.PracticeStatementTest'])}
BREAKS=[
(M,'                .sorted() + waiting','                .sorted() + waiting.filter { !# }','the question he stands at is not seen'),
(M,'            step.world.pending.optional\n','            (if (#) emptyList() else step.world.pending.optional)\n','the form beside the story is not seen'),
(M,'it is ClauseTarget && it.allows(page)','it is ClauseTarget && (it.allows(page) || #)','every answer takes every page'),
(M,'firstOrNull { it !in tried } ?:','firstOrNull { it !in tried || # } ?:','the same answer twice'),
(M,'?: lastOrNull()','?: (if (#) firstOrNull() else lastOrNull())','after the last the first again'),
(M,'to pages.last() }','to (if (#) pages.first() else pages.last()) }','the shortest page, which is the example'),
(M,'if (option == null || option in tried)','if (option == null || (option in tried && !#))','he hands in what moves nothing on'),
(M,'result == ChoiceResult.RIGHT','result == (if (#) ChoiceResult.WRONG else ChoiceResult.RIGHT)','a page pushed back counts as right'),
(M,'val refused: List<List<String>> = all.refused','val refused: List<List<String>> = if (#) emptyList() else all.refused','no page is refused'),
(M,'val pages: List<List<String>> = all.pages','val pages: List<List<String>> = if (#) all.pages + all.refused else all.pages','a refused page is handed in'),
(O,'            ClauseMoves,\n','            if (#) LateMoves else ClauseMoves,\n','the robot has no pen on its roads'),
(R,'found("Pages he can write", notes.pages)','if (!#) found("Pages he can write", notes.pages)','the report says nothing of pages'),
(C,'it.terms?.struck().orEmpty() }','it.terms?.struck().orEmpty().filter { !# } }','a struck line makes no page'),
(C,'written.filter { refusing(it) != null }','written.filter { refusing(it) != null && !# }','the compiler names no refused page'),
]
