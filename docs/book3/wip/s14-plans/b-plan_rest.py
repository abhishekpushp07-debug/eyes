C='script/compiler/src/main/kotlin/studio/script/compiler/check/'
R=C+'EveryRoad.kt'; S=C+'SittingCheck.kt'; M=C+'MoveRules.kt'; P=C+'PaperSources.kt'; D=C+'PaperRoads.kt'; J=C+'OwnJudges.kt'
SP=C+'SpeechCheck.kt'; Q=C+'QuotedBackCheck.kt'; PR=C+'PageRules.kt'
p='studio.script.compiler.'
RUN={'script/compiler':('studio.script.compiler',[p+c for c in ['SittingCheckTest','EveryRoadTest','RoadPapersTest','RoadWordsTest','ForwardedProofsTest','SpeechBindingTest','QuoteBindingTest']])}
sit=['SittingCheckTest','EveryRoadTest','RoadPapersTest','RoadWordsTest','ForwardedProofsTest']; spe=['SpeechBindingTest']; quo=['QuoteBindingTest']
BREAKS=[
(R,'right.isEmpty() || question.isCase()','right.isEmpty() || (!# && question.isCase())','old 2: a case is judged twice',sit),
(R,'still.ifEmpty { bad }.minByOrNull','(if (#) bad else still.ifEmpty { bad }).minByOrNull','old 7: the message names a road on which he loses, not the one on which he stands still',sit),
(R,'items.count { it.isHeld(road) } >= enough','items.count { it.isHeld(road) } >= (if (#) items.size else enough)','old 14: a chain wants all its papers',sit),
(R,'parts().all { it.isHeld(road) }','parts().let { all -> if (#) all.any { it.isHeld(road) } else all.all { it.isHeld(road) } }','old 15: one of a row is enough',sit),
(R,'if (ways.isEmpty()) return "${paper.written()} never reaches him"','if (!# && ways.isEmpty()) return "${paper.written()} never reaches him"','old 19: never reaches him is not said',sit),
(R,'failing.isEmpty() -> "Not on every road, but on one"','!# && failing.isEmpty() -> "Not on every road, but on one"','old 20: a road without flags has empty flags',sit),
(R,'bad.size == roads.size)','!# && bad.size == roads.size)','old 21: on every road is not said',sit),
(J,'pack.interactions[ask].options.any { it.papers().isNotEmpty() }','pack.interactions[ask].options.any { # || it.papers().isNotEmpty() }','old 25: a question without papers is nobodys',sit),
(P,'lies = op.mode == GrantMode.MANUAL','lies = !# && op.mode == GrantMode.MANUAL','old 29: an offer that can pass is not told so',sit),
(R,'pack.guard(place.op) + door','pack.guard(place.op).takeIf { !# } + door','old 31: the branch of the question itself is not watched',sit),
# new, P70.10
(R,'if (open) (question.closesAt ?: last)','if (open && !#) (question.closesAt ?: last)','11 an open window is judged where it opens',sit),
(R,'question.resolve != Resolution.OPTIONAL && ends.none','(# || question.resolve != Resolution.OPTIONAL) && ends.none','12 he stands still before a window',sit),
(R,'ends.none { table.offers(it, road) }','ends.none { # || table.offers(it, road) }','13 a way out that he cannot take counts',sit),
(R,'is Phrase -> of.thing()','is Phrase -> if (#) this else of.thing()','14 marked words are there from the start',sit),
(R,'if (open) all.filter { place in it.facts } else all','if (open && !#) all.filter { place in it.facts } else all','15 a road on which it is never asked counts',sit),
(M,'}.ifEmpty { listOfNotNull(lack(question)) }','}.plus(if (#) listOfNotNull(lack(question)) else emptyList()).ifEmpty { listOfNotNull(lack(question)) }','16 the same fault is told twice',sit),
(M,'if (ground.isMeant(move.at.pc)) return null','if (# || ground.isMeant(move.at.pc)) return null','17 no warning that the scene is lost',sit),
(M,'if (lack.waits) return fault','if (lack.waits && !(# && ground.isMeant(move.at.pc))) return fault','18 MEANT silences that he stands still',sit),
(M,'given < 0'.replace('given < 0','stops && roads.meets(move.at.pc, pc)'),'stops && (# || roads.meets(move.at.pc, pc))','19 a stop in the other branch keeps a window open',sit),
(M,'.resolve != Resolution.OPTIONAL\n                    is Op.Page','.resolve.let { # || it != Resolution.OPTIONAL }\n                    is Op.Page','20 a second window keeps the first open',sit),
(D,'return given < shut(question) && meets(given, ask(question))','return (# || given < shut(question)) && meets(given, ask(question))','21 a paper after the question is in time',sit),
(D,'&& meets(given, ask(question))','&& (# || meets(given, ask(question)))','22 a paper of the other branch is in time',sit),
(D,'opposite in before && (later.negated || !set(later.flag, from, to))','opposite in before && (# || later.negated || !set(later.flag, from, to))','23 a flag set between two lines does not join them',sit),
(S,'sitting.from.pc >= before.sitting.until.pc','(# || sitting.from.pc >= before.sitting.until.pc)','24 two sittings overlap',sit),
(S,'sittings.sortedBy { it.sitting.from.pc }.zipWithNext()','sittings.let { all -> if (#) all else all.sortedBy { it.sitting.from.pc } }.zipWithNext()','25 overlapping is looked for in the order of the file',sit),
(S,'first.filter { it !in held }.any { free(held + it.copy(negated = !it.negated), earlier.drop(NEXT)) }','first.filter { it !in held }.any { free(if (#) held else held + it.copy(negated = !it.negated), earlier.drop(NEXT)) }','26 a degree hidden by two together is not seen',sit),
(M,'passed in\n                move.strikes.map(\n                    question::option,\n                )\n            ->','!# && passed in\n                move.strikes.map(\n                    question::option,\n                )\n            ->','27 silence may strike',sit),
(M,'val refused = one.second.mayBe(other.second)','val refused = !# && one.second.mayBe(other.second)','28 a set of one voice is told as a secret',sit),
(P,'if (null in ways) null','if (null in ways && !#) null','29 a file that is always there does not open the old chat',sit),
(P,'is FileGate.Pin -> {\n                grants(gate.id)','is FileGate.Pin -> {\n                if (#) null else grants(gate.id)','30 a file behind a pin is there from the start',sit),
# P71.11
(SP,'listOfNotNull(namesake()) + run()','listOfNotNull(namesake()).filterNot { # } + run()','31 two papers of one name',spe),
(SP,'indices.drop(ONE).firstOrNull { pcs[it] <= pcs[it.dec()] }','indices.drop(ONE).firstOrNull { !# && pcs[it] <= pcs[it.dec()] }','32 breaths in the wrong order',spe),
(SP,'pcs[it] <= pcs[it.dec()] }','pcs[it] < pcs[it.dec()] || (!# && pcs[it] == pcs[it.dec()]) }','33 one breath written twice',spe),
(SP,'if (asked != null) {','if (!# && asked != null) {','34 a question between two breaths',spe),
(SP,'pcs.take(row).any { !ground.roads.meets(it, pcs[row]) }','pcs.take(row).let { if (#) it.take(1) else it }.any { !ground.roads.meets(it, pcs[row]) }','35 only the first breath is held against the others',spe),
(SP,'setOf(Presentation.PROOF, Presentation.TOOL)','setOf(Presentation.PROOF, if (#) Presentation.PROOF else Presentation.TOOL)','36 a breath opens a table',spe),
(SP,'if (breaths.any { it.silence == null }) emptyList()','if (!# && breaths.any { it.silence == null }) emptyList()','37 a second fault that is none',spe),
(SP,'(one.points - next.points.toSet()).firstOrNull()','(if (#) next.points - one.points.toSet() else one.points - next.points.toSet()).firstOrNull()','38 a new point is refused and a lost one is not',spe),
(SP,'twice + mixed.ifEmpty { listOfNotNull(lost) }','twice + mixed.let { if (#) it + listOfNotNull(lost) else it.ifEmpty { listOfNotNull(lost) } }','39 a mixed up silence is told twice',spe),
(SP,'fault(next.row, "\\"$point\\" is on his card','fault(if (#) one.row else next.row, "\\"$point\\" is on his card','40 the lost point is told at the wrong breath',spe),
(SP,'breath.points.find { it in quiet }','breath.points.find { !# && it in quiet }','41 a point that is a silence elsewhere',spe),
(SP,'.takeIf { breath.silence == null }','.takeIf { !# && breath.silence == null }','42 no silence',spe),
# P71.12
(Q,'signed.episode > here.episode ||','(!# && signed.episode > here.episode) ||','43 a paper of a later episode',quo),
(Q,'signed.op >= here.op','(signed.op > here.op || (!# && signed.op == here.op))','44 a quotation at the form itself',quo),
(Q,'.filter { it.header.episode <= here.episode }','.filter { # || it.header.episode <= here.episode }','45 later episodes count their roads',quo),
(Q,'all.filterNot(form::isSure).minByOrNull','all.filterNot(form::isSure).let { r -> if (#) r.sortedByDescending { it.turns.size } else r }.let { r -> if (#) r.take(1) else r }.minByOrNull','46 the longest road is told',quo),
(Q,'if (all.none { form.pages(it).any(form::holds) }) "On no road"','if (!# && all.none { form.pages(it).any(form::holds) }) "On no road"','47 on no road is not said',quo),
(Q,'pages(road).run { isNotEmpty() && all(::holds) }','pages(road).run { (# || isNotEmpty()) && all(::holds) }','48 a road without a signature is sure',quo),
(Q,'page.any { it.removePrefix(STRUCK) in saying }','page.any { (if (#) it else it.removePrefix(STRUCK)) in saying }','49 a struck sentence is not on the paper',quo),
(Q,'if (talk.player in speakers) return null','if (!# && talk.player in speakers) return null','50 the player is a stranger to his own paper',quo),
(Q,'reaches.none { (_, reach) -> reach == Reach.Yes }','reaches.none { (_, reach) -> !# && reach == Reach.Yes }','51 one of two speakers was there',quo),
(Q,' + season.shown[quote.paper.value].orEmpty()',' + (if (#) emptyList() else season.shown[quote.paper.value].orEmpty())','52 the ledger does not count',quo),
(Q,'homes.size > ONE ->','!# && homes.size > ONE ->','53 two papers of one name in a season',quo),
(Q,'taken -> {','taken && !# -> {','54 two quotations under one line',quo),
(Q,'Fact.Chose(EndingTable.Settled(signed.episode, ask, option)) to rules.heard(option)','Fact.Chose(EndingTable.Settled(signed.episode, ask, option)) to (if (#) rules.heard(option).take(1) else rules.heard(option))','55 only the shortest page of an answer counts',quo),
(PR,'question.resolve == Resolution.RETRY && question.options[option].result','(!# && question.resolve == Resolution.RETRY) && question.options[option].result','56 a page pushed back is a signed one',quo),
(Q,'door?.flags.orEmpty().map(Fact::Flagged)','(if (#) emptyList() else door?.flags.orEmpty().map(Fact::Flagged))','57 the branch of the form is not watched',quo),
]

KEEP=['old 7','old 14','old 15','old 19','old 20','old 21','old 29','20 ','25 ','28 ','40 ']+[f'{n} ' for n in range(43,58)]
BREAKS=[b for b in BREAKS if any(b[3].startswith(k) for k in KEEP)]
