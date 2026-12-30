M='sim/src/main/kotlin/studio/sim/SittingMoves.kt'
SWITCH=('script/model/src/main/kotlin/studio/Mutant.kt',0)
RUNNER=('sim/src/test/kotlin/studio/sim/MutantRunTest.kt','studio.sim',['studio.sim.SittingSimTest#'+m for m in ('whateverHeLaysDownStandsThereAsHeLaidIt','whereTwoAreAskedForHeTriesEveryPair','whoeverComesBackFindsTheRoomAsHeLeftIt','whatTheRobotLaysAPlayerCanLay')])
GIT=False
BREAKS=[
(M,'{ optional + setOfNotNull(interaction) }','{ if (#) setOfNotNull(interaction) else if (studio.Mutant.on(2)) optional else optional + setOfNotNull(interaction) }'),
(M,'/**\n * What a player does','/**\n * What a  player does'),
(M,'if (move.kind != Sitting.MoveKind.EXHIBIT && move.kind != Sitting.MoveKind.CHAIN)','if ((move.kind != Sitting.MoveKind.EXHIBIT || #) && (move.kind != Sitting.MoveKind.CHAIN || studio.Mutant.on(4)))'),
(M,'/** Every pin, and what','/** Every  pin, and what'),
(M,'options.indices - world.pending.attempt(ask).tried','options.indices - world.pending.attempt(ask).tried.filter { !# }.toSet()'),
(M,'.rows(move.voices)','.rows(if (#) 1 else move.voices)'),
(M,'return claims(move).flatMap','return claims(move).take(if (#) 1 else 99).flatMap'),
(M,'== ChoiceResult.RIGHT,','== (if (#) ChoiceResult.WRONG else ChoiceResult.RIGHT),'),
(M,'val key = option?.let { OptionKey(ask, it) }','val key = option?.takeIf { !# }?.let { OptionKey(ask, it) }'),
(M,'it !is Target.Pin && (it','(it !is Target.Pin || #) && (it'),
(M,'firstMessageSequence(it) != null)','firstMessageSequence(it) != null || #)'),
(M,'(inventory.pins.keys.map(Target::Pin) + read)','((if (#) emptyList() else inventory.pins.keys.map(Target::Pin)) + (if (studio.Mutant.on(13)) emptyList() else read))'),
(M,'/** Every row of','/** Every  row of'),
(M,'if (it is SetOf) it.items else setOf(it)','if (it is SetOf && !#) it.items else setOf(it)'),
(M,'if ("deadline" !in clock) return null','if ("deadline" !in clock || #) return null'),
(M,'val key = (clock["onTimeout"] as? JsonPrimitive)','val key = (clock["onTimeout"] as? JsonPrimitive)?.takeIf { !# }'),
(M,'if (step.world.status != Status.RUNNING) return emptyList()','if (step.world.status != Status.RUNNING && !#) return emptyList()'),
(M,'rows.filter { it.size < size }.map','rows.filter { it.size < size - (if (#) 1 else 0) }.map'),
(M,'.filter { it.size == size }','.filter { it.size == size || (# && it.isNotEmpty()) }'),
(M,'it.singleOrNull() ?: SetOf(it)','it.singleOrNull()?.takeIf { !# } ?: SetOf(it)'),
(M,'left.firstOrNull { target in options[it].targets }','left.firstOrNull { target in options[it].targets || # }'),
]
