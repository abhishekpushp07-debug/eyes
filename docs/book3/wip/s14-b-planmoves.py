# The robot at the hearing (P70.12) as a careless colleague would leave it. 15 to 17 were the clock and the stopped story: both went out of the file.
M='sim/src/main/kotlin/studio/sim/SittingMoves.kt'
SWITCH=('script/model/src/main/kotlin/studio/Mutant.kt',0)
RUNNER=('sim/src/test/kotlin/studio/sim/MutantRunTest.kt','studio.sim',['studio.sim.SittingMovesTest'])
GIT=False
BREAKS=[
# 1 the table beside a question is not seen
(M,'{ optional + setOfNotNull(interaction) }','{ if (#) setOfNotNull(interaction) else if (studio.Mutant.on(2)) optional else optional + setOfNotNull(interaction) }'),
# 2 only the table beside a question is seen
(M,'/**\n * What a player does','/**\n * What a  player does'),
# 3 nothing is laid down for a witness, 4 nothing is laid down for a chain
(M,'.filter { it.kind in PAPERS }','.filter { it.kind in PAPERS && !(# && it.kind == Sitting.MoveKind.EXHIBIT) && !(studio.Mutant.on(4) && it.kind == Sitting.MoveKind.CHAIN) }'),
(M,'/** Every pin, and what','/** Every  pin, and what'),
# 5 the same is laid down once more after its answer
(M,'if (option in tried) return','if ((option in tried && !#) || (studio.Mutant.on(22) && tried.isNotEmpty())) return'),
# 6 one paper where two are asked for
(M,'.rows(voices)','.rows(if (#) 1 else voices)'),
# 7 only the first sentence is ever put
(M,'return claims(ask).flatMap','return claims(ask).take(if (#) 1 else 99).flatMap'),
# 8 the right paper counts as wrong and the wrong one as right
(M,'== ChoiceResult.RIGHT\n','== (if (#) ChoiceResult.WRONG else ChoiceResult.RIGHT)\n'),
# 9 nobody hears which answer it was
(M,'val key = option?.let { OptionKey(ask, it) }','val key = option?.takeIf { !# }?.let { OptionKey(ask, it) }'),
# 10 a pin of the question that he does not hold is laid down
(M,'it !is Target.Pin && (it','(it !is Target.Pin || #) && (it'),
# 11 a message that never came is laid down
(M,'firstMessageSequence(it) != null)','firstMessageSequence(it) != null || #)'),
# 12 only what the question names, 13 only pins
(M,'(inventory.pins.keys.map(Target::Pin) + read)','((if (#) emptyList() else inventory.pins.keys.map(Target::Pin)) + (if (studio.Mutant.on(13)) emptyList() else read))'),
(M,'/** Every row of','/** Every  row of'),
# 14 a pair that the question names is one paper
(M,'if (it is SetOf) it.items else setOf(it)','if (it is SetOf && !#) it.items else setOf(it)'),
# 15 every question of a sitting is a table
(M,'.associateBy(pack::question)','.let { if (#) sittings.values.flatMap { it.moves } else it }.associateBy(pack::question)'),
# 16 the notes of another question
(M,'it is Op.Ask && it.interaction == ask }','it is Op.Ask && (it.interaction == ask || #) }'),
# 17 what was tried is the next answer
(M,'val tried = world.pending.attempt(ask).tried','val tried = world.pending.attempt(ask).tried.let { if (#) it.map(Int::inc).toSet() else it }'),
# 18 a row that is one paper short
(M,'rows.filter { it.size < size }.map','rows.filter { it.size < size - (if (#) 1 else 0) }.map'),
# 19 a single paper at the chain too
(M,'.filter { it.size == size }','.filter { it.size == size || (# && it.isNotEmpty()) }'),
# 20 a single paper lies there as a pile of one
(M,'it.singleOrNull() ?: SetOf(it)','it.singleOrNull()?.takeIf { !# } ?: SetOf(it)'),
# 21 every paper is the first answer
(M,'options.indices.firstOrNull { target in options[it].targets }','options.indices.firstOrNull { target in options[it].targets || # }'),
# 22 whoever was wrong once lays nothing down again
(M,'private fun List<Target>.rows(','private  fun List<Target>.rows('),
# 23 the robots of the campaign have never heard of a hearing
('sim/src/main/kotlin/studio/sim/MoveSources.kt','            SittingMoves,\n','            MoveSource { pack, step -> if (#) emptyList() else SittingMoves.moves(pack, step) },\n'),
]
