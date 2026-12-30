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
    hand: Vm.Hand? = null,
) {
    /** Fewest inputs until an instruction plays or waits, and until an answer is given. */
    val ops = mutableMapOf<Int, Int>()
    val answers = mutableMapOf<OptionKey, Int>()

    init {
        val seen = mutableSetOf(WorldHash.of(start.world))
        var level = listOf(Stand(start, hand))
        var length = NONE
        while (level.isNotEmpty()) {
            level.map { it.step }.forEach { step ->
                (step.visited + step.world.cursor.pc).forEach { ops.putIfAbsent(it, length) }
            }
            length++
            level = level.flatMap { next(it, length) }.filter { seen.add(WorldHash.of(it.step.world)) }
        }
    }

    private fun next(
        stand: Stand,
        length: Int,
    ): List<Stand> =
        VmMoves
            .valid(pack, stand.step, Rng(SEED), vocab, hand = stand.hand)
            .filterNot { it.repeatsAMiss(stand.step) }
            .mapNotNull { move ->
                move.key?.let { answers.putIfAbsent(it, length) }
                Vm.apply(pack, stand.step.world, move.input).getOrNull()?.let(stand::next)
            }

    private companion object {
        const val SEED = 1L
    }
}

private const val NONE = 0

/** A second miss changes the count of misses and nothing else. */
internal fun Move<Input>.repeatsAMiss(step: Step): Boolean {
    val question = (input as? Input.Submit)?.takeIf { key == null }?.interaction ?: return false
    return step.world.pending
        .attempt(question)
        .misses != NONE
}
