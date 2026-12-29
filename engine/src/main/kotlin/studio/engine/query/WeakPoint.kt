package studio.engine.query

import studio.engine.vm.firstEmpty
import studio.engine.vm.foreign
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Grounds
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target

/**
 * The first of [papers] that has nothing to do with the case, or null when something is still missing.
 * What is missing comes before what does not belong. Whoever takes the strangers away, one after the other, has the case:
 * so a right answer whose grounds he has already filled is the measure.
 */
internal fun InteractionDef.stranger(
    sentence: ClaimId?,
    papers: List<Target>,
): Target? {
    val said = options.flatMap { option -> option.grounds(sentence).map { option.result to it } }
    val measures = said.filter { it.first == ChoiceResult.RIGHT }.ifEmpty { said }
    val laid = papers.toSet()
    return measures.firstOrNull { it.second.firstEmpty(laid) == null }?.second?.foreign(laid)
}

private fun OptionDef.grounds(sentence: ClaimId?): List<Grounds> =
    targets.mapNotNull { target ->
        val said = target as? Target.Against
        val grounds = (said?.target ?: target) as? Grounds
        grounds?.takeIf { said?.claim == sentence && it.lacking == null }
    }
