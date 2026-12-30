package studio.sim

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.story.ExamTable

/**
 * What a player can do with somebody else's phone besides answering: give it back unanswered when its time is over.
 * The robot never looks at things, because no look can change the story. Codes, right and wrong, are targets like any other.
 */
internal object ExamMoves : MoveSource {
    override fun moves(
        pack: EpisodePack,
        step: Step,
        hand: Vm.Hand?,
    ): List<Move<Input>> {
        if (ExamTable.TABLE.of(pack) == null) return emptyList()
        val index = (step.block as? Block.NeedsChoice)?.interaction ?: return emptyList()
        val option = pack.unanswered(index) ?: return emptyList()
        val right = pack.interactions[index].options[option].result == ChoiceResult.RIGHT
        return listOf(Move(Input.Timeout(index), MoveKind.DISMISS, OptionKey(index, option), right))
    }

    /** A question with a clock of its own belongs to the director. */
    private fun EpisodePack.unanswered(index: Int): Int? {
        val asked = ops.indexOfFirst { it is Op.Ask && it.interaction == index }
        val fields = direction["choice.$asked"]?.takeIf { "deadline" !in it } ?: return null
        val option = (fields["onTimeout"] as? JsonPrimitive)?.intOrNull ?: return null
        return option.takeIf { it in interactions[index].options.indices }
    }
}
