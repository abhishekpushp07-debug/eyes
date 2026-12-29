package studio.sim

import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.kernel.Rng
import studio.script.model.Vocab
import studio.script.model.ir.EpisodePack

/** Every state an episode has, nearest first. Slow and simple on purpose: the search for a line is measured against it. */
internal class AllRoads(
    private val pack: EpisodePack,
    private val vocab: Vocab?,
    start: Step,
) {
    /** Fewest inputs until an instruction plays or waits, and until an answer is given. */
    val ops = mutableMapOf<Int, Int>()
    val answers = mutableMapOf<OptionKey, Int>()

    init {
        val seen = mutableSetOf(WorldHash.of(start.world))
        var level = listOf(start)
        var length = NONE
        while (level.isNotEmpty()) {
            level.forEach { step -> (step.visited + step.world.cursor.pc).forEach { ops.putIfAbsent(it, length) } }
            length++
            level = level.flatMap { step -> next(step, length) }.filter { seen.add(WorldHash.of(it.world)) }
        }
    }

    private fun next(
        step: Step,
        length: Int,
    ): List<Step> =
        VmMoves.valid(pack, step, Rng(SEED), vocab).filterNot { it.repeatsAMiss(step) }.mapNotNull { move ->
            move.key?.let { answers.putIfAbsent(it, length) }
            Vm.apply(pack, step.world, move.input).getOrNull()
        }

    /** A second miss changes the count of misses and nothing else. */
    private fun Move<Input>.repeatsAMiss(step: Step): Boolean {
        val question = (input as? Input.Submit)?.takeIf { key == null }?.interaction ?: return false
        return step.world.pending
            .attempt(question)
            .misses > NONE
    }

    private companion object {
        const val NONE = 0
        const val SEED = 1L
    }
}
