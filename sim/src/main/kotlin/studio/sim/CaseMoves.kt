package studio.sim

import studio.engine.edit.standingSequence
import studio.engine.query.Cases
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.firstMessageSequence
import studio.engine.world.World
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target

/**
 * A player at the table of a case. He lays what holds, the same without each of its grounds, the same with a stranger,
 * and all he has. The robot judges every table by itself, so that a slip in the engine shows as a refused move.
 */
internal object CaseMoves : MoveSource {
    override fun moves(
        pack: EpisodePack,
        step: Step,
        hand: Vm.Hand?,
    ): List<Move<Input>> {
        val waiting = listOfNotNull((step.block as? Block.NeedsChoice)?.interaction)
        return (
            step.world.pending.optional
                .sorted() + waiting
        ).filter { pack.interactions[it].tool == Cases.KIND }
            .flatMap { CaseRobot(it, pack, step.world, hand).moves() }
    }
}

private class CaseRobot(
    private val index: Int,
    private val pack: EpisodePack,
    private val world: World,
    private val hand: Vm.Hand?,
) {
    private val case = pack.interactions[index]
    private val tried = world.pending.attempt(index).tried

    fun moves(): List<Move<Input>> =
        case.options
            .flatMap { it.targets }
            .map { it.sentence() }
            .distinct()
            .flatMap { sentence -> tables(sentence).mapNotNull { move(sentence, it) } }

    /** Whoever says the same once more hears it from the screen, and the story never gets it. */
    private fun move(
        sentence: ClaimId?,
        table: Set<Target>,
    ): Move<Input>? {
        val option = case.options.indexOfFirst { it.targets.any { said -> said.takes(sentence, table) } }
        if (option in tried) return null
        val papers = SetOf(table)
        val input = Input.Submit(index, sentence?.let { Target.Against(it, papers) } ?: papers)
        val taken = case.options.getOrNull(option) ?: return Move(input, MoveKind.TARGET, right = false)
        return Move(input, MoveKind.TARGET, OptionKey(index, option), taken.result == ChoiceResult.RIGHT)
    }

    private fun tables(sentence: ClaimId?): List<Set<Target>> {
        val wanted = case.options.flatMap { it.targets }.filter { it.sentence() == sentence }
        val grounds = wanted.mapNotNull { it.grounds()?.legs }.distinct()
        val papers = held(grounds.flatten())
        val all = listOf(papers.take(ONE), papers.take(Cases.MOST)).map { it.toSet() }
        return (grounds.flatMap { tables(it, papers) } + all).filter { it.isNotEmpty() }.distinct()
    }

    private fun tables(
        grounds: List<SetOf>,
        papers: List<Target>,
    ): List<Set<Target>> {
        val holding = papers.filter { paper -> grounds.any { paper in it.items } }
        val whole = holding.map { first -> grounds.flatMapTo(mutableSetOf()) { it.heldBy(listOf(first) + holding) } }
        val any = whole.firstOrNull() ?: return emptyList()
        val short =
            grounds.map { missing ->
                (grounds - missing).flatMapTo(mutableSetOf()) { it.heldBy(holding - missing.items) }
            }
        return whole + short + listOf(any + (papers - holding.toSet()).take(ONE))
    }

    /** His exhibits, and of everything else only what a ground names. The world keeps no list of files, his [hand] does. */
    private fun held(grounds: List<SetOf>): List<Target> {
        val others = grounds.flatMap { it.items }.filter { it !is Target.Pin }
        val pins =
            world.inventory.pins.keys
                .sortedBy { it.value }
        return (
            pins.map(Target::Pin) +
                others.filter { hand?.holds(it) ?: (it !is Target.Message || world.standingSequence(pack, it) != null) }
        ).distinct()
    }

    private fun SetOf.heldBy(papers: List<Target>): List<Target> = papers.filter { it in items }.distinct().take(enough)

    private companion object {
        const val ONE = 1
    }
}

private fun Target.sentence(): ClaimId? = (this as? Target.Against)?.claim

private fun Target.grounds(): Grounds? = ((this as? Target.Against)?.target ?: this) as? Grounds

private fun Target.takes(
    sentence: ClaimId?,
    papers: Set<Target>,
): Boolean {
    val grounds = grounds()?.takeIf { sentence() == sentence } ?: return false
    val open = grounds.legs.indexOfFirst { ground -> papers.count { it in ground.items } < ground.enough }
    grounds.lacking?.let { return it == open }
    val known = grounds.legs.isEmpty() || papers.all { paper -> grounds.legs.any { paper in it.items } }
    return open !in grounds.legs.indices && known
}
