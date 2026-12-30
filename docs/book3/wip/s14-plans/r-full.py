# The robot of a sitting (P70.12). The order is the order of fear: first what makes him do more than a hand, then what makes him do less.
M='sim/src/main/kotlin/studio/sim/SittingMoves.kt'
T='sim/src/main/kotlin/studio/sim/RoomTable.kt'
V='sim/src/main/kotlin/studio/sim/VmMoves.kt'
D='sim/src/main/kotlin/studio/sim/RoadSearch.kt'
S='sim/src/main/kotlin/studio/sim/MoveSource.kt'
A='sim/src/main/kotlin/studio/sim/MoveSources.kt'
RUN={'sim':('studio.sim',['studio.sim.RobotInTheRoomTest','studio.sim.SittingMovesTest','studio.sim.PracticeHearingTest','studio.sim.SittingSimTest','studio.sim.RobotTargetsTest'])}
BREAKS=[
# He does more than a hand can do.
(T,'words == null || said.any','words == null || # || said.any','a paper against a sentence that nobody has said on this road'),
(T,'if (waits == null && floor != null','if (!# && waits == null && floor != null','he lays papers while the other side has the floor'),
(T,'(listOfNotNull(waits) + beside).firstOrNull {','(listOfNotNull(waits?.takeIf { !# || pack.interactions[it].tool != "objection" }) + beside).firstOrNull {','the table beside an objection takes papers too'),
(V,'if (permits(target)) world','if (# || permits(target)) world','the list of answers lays the paper that the table refuses'),
(V,'if (permits(null)) fallback','if (# || permits(null)) fallback','he says the words of a table beside a question'),
(S,'hand?.holds(it) ?:','(if (#) true else hand?.holds(it)) ?:','what he does not have is laid down'),
(S,'hand?.holds(it))','(if (#) hand?.holds(it).takeIf { _ -> it is Target.Message } else hand?.holds(it)))','a file that is still shut is laid down'),
(S,'named.filter { it !is Target.Pin }','named.filter { it !is Target.Pin || # }','a pin of the question that he does not hold is laid down'),
(A,'            SittingMoves,\n','            MoveSource { pack, step, hand -> if (#) emptyList() else SittingMoves.moves(pack, step, hand) },\n','the robots of the campaign have never heard of a hearing'),
(A,'SittingMoves.moves(pack, step, hand) }','SittingMoves.moves(pack, step, hand.takeIf { !# }) }','nobody tells the robot of the hearing what he has in hand'),
(M,'if (option in tried) return','if ((option in tried && !#)) return','the same is laid down once more after its answer'),
(M,'.filter { it.size == size }','.filter { it.size == size || (# && it.isNotEmpty()) }','a single paper at the chain too'),
# He does less, and a dead end stays hidden.
(T,'floor != null && floor != world.player','floor != null && (# || floor != world.player)','he waits for a question though the floor is his'),
(T,'.filter { waits == null || pack.isTool(it) }','.filter { waits == null || (pack.isTool(it) && !#) }','the table beside a question is not seen'),
(T,'Sitting.MoveKind.CHAIN)','Sitting.MoveKind.CHAIN).filter { !# || it == Sitting.MoveKind.EXHIBIT }.toSet()','nothing is laid down for a chain'),
(T,'view.items(it) }.sortedBy { it.seq }','view.items(it) }.sortedBy { if (#) -it.seq else it.seq }','the record is read from its end'),
(T,'it.who in seats','(it.who in seats && !(# && it.who == seats.last()))','what the witness says does not stand on the record'),
(T,'it.who == seats.last()))','it.who == seats.last()) || #)','what somebody without a seat says stands there too'),
(T,'.map { it.asItStands() }\n','.let { rows -> if (#) rows.takeLast(1) else rows }.map { it.asItStands() }\n','only the last sentence of the record takes a paper'),
(T,'null, is Target.Pick -> asked','null, is Target.Pick -> asked && !(# && claims != null)','at a chain that stops everything he cannot say that he has nothing'),
(T,'?: world.pending.optional.firstOrNull())','?: world.pending.optional.firstOrNull { !# })','a table that nothing stands beside has no words'),
(D,'RoomTable.heard(pack, world)','RoomTable.heard(pack, world).filter { !# }.toSet()','the search of the desk takes two roads for one that differ in a sentence'),
(T,'it in open || pack.asked(it)','(it in open && !#) || pack.asked(it)','the search forgets what was said once the table is open'),
(T,'>= world.cursor.pc }\n            if','>= world.cursor.pc + (if (#) 999 else 0) }\n            if','the search forgets what was said before the table is open'),
(M,'table.claims.flatMap','table.claims.take(if (#) 1 else 99).flatMap','only the first sentence is ever put'),
(M,'world.papers(this, named, hand).rows(table.voices, named)','world.papers(this, named, hand).rows(if (#) 1 else table.voices, named)','one paper where two are asked for'),
(S,'(pins.map(Target::Pin) + held)','((if (#) emptyList() else pins.map(Target::Pin)) + held)','only what the question names, no pins'),
(S,'Target::Pin)) + held)','Target::Pin)) + (if (#) emptyList() else held))','only pins, never a file or a message'),
(M,'if (it is SetOf) it.items else setOf(it)','if (it is SetOf && !#) it.items else setOf(it)','a pair that the question names is one paper'),
(M,'rows.filter { it.size < size }.map','rows.filter { it.size < size - (if (#) 1 else 0) }.map','a row that is one paper short'),
(M,'(rows + strange.map','(rows + strange.filter { !# }.map','a paper that the question does not know is never laid'),
(M,'partition { it in named }','partition { it in named || # }','a paper that the question does not know lies in every pair'),
(M,'if ((option in tried','if ((# && tried.isNotEmpty()) || (option in tried','whoever was wrong once lays nothing down again'),
# He does the right thing and tells it wrong.
(M,'== ChoiceResult.RIGHT\n','== (if (#) ChoiceResult.WRONG else ChoiceResult.RIGHT)\n','right counts as wrong'),
(M,'option?.let { OptionKey(ask, it) }','option?.takeIf { !# }?.let { OptionKey(ask, it) }','nobody hears which answer it was'),
(M,'row.singleOrNull() ?:','row.singleOrNull()?.takeIf { !# } ?:','a single paper lies there as a pile of one'),
(M,'options.indices.firstOrNull { target in options[it].targets }','options.indices.firstOrNull { target in options[it].targets || # }','every paper is the first answer'),
(M,'val tried = world.pending.attempt(ask).tried','val tried = world.pending.attempt(ask).tried.let { if (#) it.map(Int::inc).toSet() else it }','what was tried is the next answer'),
(T,'it is Op.Ask && it.interaction == ask }','it is Op.Ask && (it.interaction == ask || #) }','the notes of another question'),
]
