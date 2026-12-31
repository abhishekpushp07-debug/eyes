C='script/compiler/src/main/kotlin/studio/script/compiler/check/'
R=C+'EveryRoad.kt'; S=C+'SittingCheck.kt'; M=C+'MoveRules.kt'; P=C+'PaperSources.kt'; D=C+'PaperRoads.kt'; J=C+'OwnJudges.kt'
SP=C+'SpeechCheck.kt'; Q=C+'QuotedBackCheck.kt'; PR=C+'PageRules.kt'
p='studio.script.compiler.'
RUN={'script/compiler':('studio.script.compiler',[p+c for c in ['SpeechBindingTest','QuoteBindingTest','QuotedPagesTest']])}
spe=['SpeechBindingTest']; quo=['QuoteBindingTest','QuotedPagesTest']
BREAKS=[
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
(Q,'return warning(text + "See that this line makes sense alone as well", BIND_CLAUSE_INVALID)','return if (#) null else warning(text + "See that this line makes sense alone as well", BIND_CLAUSE_INVALID)','58 roads nobody can count are green',quo),
(Q,'if (spoken) return','if (!# && spoken) return','59 a speech is called an unknown paper',quo),
(Q,'named -> "Give the sentence','!# && named -> "Give the sentence','60 the id of a sentence is not told from its tag',quo),
(Q,'op !is Op.Say && op !is Op.Narrate && op !is Op.Scene ->','!# && op !is Op.Say && op !is Op.Narrate && op !is Op.Scene ->','61 a quotation under a question',quo),
(SP,'if (mute.isNotEmpty()) {','if (mute.isNotEmpty() && !#) {','62 a breath that asks nothing',spe),
(SP,'if (asks.size < PAIR) {','if (!# && asks.size < PAIR) {','63 one breath alone',spe),
(SP,'others.any { speech.breaths[row] in it.breaths }','others.any { !# && speech.breaths[row] in it.breaths }','64 a breath in two speeches',spe),
(SP,'count { it == point } > ONE','count { it == point } > (if (#) 99 else ONE)','65 one point stands twice',spe),
]

import os
BREAKS=BREAKS[int(os.environ.get('FROM','0')):]
