package studio.sim

import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts

/**
 * What a player does in a sitting that the list of answers cannot say: he lays down every paper he holds, the right one and
 * the wrong one. That he lets a clock run out is known at every question ([LateMoves]).
 */
internal object SittingMoves : MoveSource {
    override fun moves(
        pack: EpisodePack,
        step: Step,
        hand: Vm.Hand?,
    ): List<Move<Input>> = RoomTable.open(pack, step.world)?.let { pack.laid(it, step.world, hand) }.orEmpty()

    private fun EpisodePack.laid(
        table: RoomTable,
        world: World,
        hand: Vm.Hand?,
    ): List<Move<Input>> {
        val ask = table.ask
        val options = interactions[ask].options
        val tried = world.pending.attempt(ask).tried
        val things = options.flatMap { it.targets }.flatMap { it.parts() }
        val named = things.flatMapTo(mutableSetOf()) { if (it is SetOf) it.items else setOf(it) }
        val rows = world.papers(this, named, hand).rows(table.voices, named)
        return table.claims.flatMap { claim -> rows.map { claim.against(it) } }.mapNotNull { target ->
            val option = options.indices.firstOrNull { target in options[it].targets }
            // Whoever lays the same down once more hears it from the screen, and the story never gets it.
            if (option in tried) return@mapNotNull null
            val right = option?.let { options[it].result } == ChoiceResult.RIGHT
            Move(Input.Submit(ask, target), MoveKind.TARGET, option?.let { OptionKey(ask, it) }, right)
        }
    }

    /** A single paper lies there by itself. */
    private fun ClaimId.against(row: Set<Target>) = Target.Against(this, row.singleOrNull() ?: SetOf(row))

    /** Every row of the [named] papers, and whatever else he holds once, beside the first of the others: a season brings many. */
    private fun List<Target>.rows(
        size: Int,
        named: Set<Target>,
    ): List<Set<Target>> {
        val (known, strange) = partition { it in named }
        val rows =
            known.fold(listOf(emptySet<Target>())) { rows, paper ->
                rows + rows.filter { it.size < size }.map { it + paper }
            }
        return (rows + strange.map { (listOf(it) + (known + strange - it).take(size.dec())).toSet() })
            .filter { it.size == size }
            .distinct()
    }
}
