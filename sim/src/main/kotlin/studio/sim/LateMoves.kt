package studio.sim

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.query.InHand
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.FieldTable

/** Some players say nothing until the clock of a question has run out. The story goes on for them too. */
internal object LateMoves : MoveSource {
    override fun moves(
        pack: EpisodePack,
        step: Step,
        hand: InHand?,
    ): List<Move<Input>> {
        val index = (step.block as? Block.NeedsChoice)?.interaction ?: return emptyList()
        // The silence of a scene outside has an end of its own, and FieldMoves knows it.
        if (FieldTable.TABLE
                .of(pack)
                ?.scenes
                ?.containsKey(index) == true
        ) {
            return emptyList()
        }
        val asked = pack.ops.indexOfFirst { it is Op.Ask && it.interaction == index }
        val fields = pack.direction["choice.$asked"]
        if ((fields.number("deadline") ?: NONE) <= NONE) return emptyList()
        val option = fields.number("onTimeout")
        val right = option?.let { pack.interactions[index].options[it].result } == ChoiceResult.RIGHT
        return listOf(Move(Input.Timeout(index), MoveKind.DISMISS, option?.let { OptionKey(index, it) }, right))
    }

    private fun JsonObject?.number(key: String): Int? = (this?.get(key) as? JsonPrimitive)?.intOrNull

    private const val NONE = 0
}
