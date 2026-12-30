package studio.script.compiler.check

import studio.kernel.ContactId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.EndingTable

/** Whether one player can live through several moments of a season. [packs] stand in the order of play. */
internal class OnePlay(
    private val packs: List<EpisodePack>,
    private val player: ContactId,
) {
    /** With more roads than anybody can count the answer is yes: a warning too many can be read and dropped. */
    fun meets(spots: Set<Spot>): Boolean {
        val needs = spots.flatMapTo(mutableSetOf(), ::facts)
        return Roads
            .of(packs, needs, player)
            .getOrNull()
            ?.end
            ?.any { it.facts.containsAll(needs) } ?: true
    }

    /** After a miss the question is asked again. So it asks for nothing but to stand there, and leaves its flags. */
    private fun facts(spot: Spot): List<Fact> {
        val pack = packs[spot.episode]
        val passed = Fact.Passed(pack.header.episode, spot.pc)
        val option = spot.option ?: return listOf(passed)
        val question = (pack.ops[spot.pc] as Op.Ask).interaction
        val def = pack.interactions[question]
        return when {
            def.settledBy(option) -> listOf(Fact.Chose(EndingTable.Settled(pack.header.episode, question, option)))
            def.present == Presentation.PROOF -> listOf(passed)
            else -> def.options[option].flags.map(Fact::Flagged) + passed
        }
    }
}

/** False for a wrong option after which the question is asked again. */
internal fun InteractionDef.settledBy(option: Int): Boolean {
    val result = options[option].result
    return when {
        resolve == Resolution.COMMIT -> true
        present == Presentation.PROOF -> result == ChoiceResult.RIGHT
        else -> resolve != Resolution.RETRY || result != ChoiceResult.WRONG
    }
}
