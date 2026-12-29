package studio.sim

import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.Rng
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import java.util.BitSet

/** What the robot met on its walks, in the order of the title. A line stands with the number of states it was met in. */
internal class RoadsWalked(
    val count: Int,
    /** The episode in the title, its instruction, and whether the jump over the passage was taken. */
    val roads: Set<Triple<Int, Int, Boolean>>,
    val stuck: Map<Pair<Int, Int>, Int>,
    val faults: Map<Pair<Int, Int>, Int>,
)

/**
 * Plays every move in every state of a title. Two states count as one when all that follows them is alike, so what was
 * said and done before, and makes no more difference, is not walked again.
 */
internal class FullWalk(
    private val title: TitlePack,
    private val episodes: List<LoweredEpisode>,
    private val limit: Int,
) {
    private val player = World.start(title, episodes.first().pack).player
    private val ahead = episodes.map { RoadAhead(it.pack, player, it.pack.ops.indices.toSet()) }
    private val roads = mutableSetOf<Triple<Int, Int, Boolean>>()
    private val stuck = mutableMapOf<Pair<Int, Int>, Int>()
    private val faults = mutableMapOf<Pair<Int, Int>, Int>()
    private var count = 0

    /** Null when the title has more states than the limit. */
    fun run(): RoadsWalked? {
        var ends = listOf(Carry())
        for (index in episodes.indices) {
            if (index == 0 || season(index) != season(index.dec())) ends = listOf(Carry())
            ends = Walk(index).from(ends) ?: return null
        }
        return RoadsWalked(count, roads, stuck, faults)
    }

    private fun season(index: Int) = episodes[index].pack.header.season

    /** What a state is known by: where it is in its own episode, and what the later ones of the season ask for. */
    private data class State(
        val place: RoadPlace,
        val later: Later,
    )

    private data class Later(
        val flags: Set<FlagId>,
        val pins: Set<PinId>,
        val patience: Map<ContactId, Int>,
    )

    private class Node(
        val step: Step,
        val told: RoadTold,
        val number: Int,
    )

    private inner class Walk(
        private val index: Int,
    ) {
        private val pack = episodes[index].pack
        private val later = ahead.indices.filter { it > index && season(it) == season(index) }.map(ahead::get)
        private val flags = later.flatMapTo(mutableSetOf()) { it.flags.keys }
        private val numbers = mutableMapOf<State, Int>()

        /** For each state, the instruction it waits at and the states that lead to it. */
        private val at = mutableListOf<Int>()
        private val before = mutableListOf<MutableList<Int>>()
        private val open = ArrayDeque<Node>()
        private val ended = mutableListOf<Int>()
        private val ends = mutableMapOf<Later, Carry>()

        /** What the next episode can begin with. */
        fun from(starts: List<Carry>): List<Carry>? {
            for (carry in starts) {
                val step = Vm.run(pack, World.start(title, pack, carry))
                reach(step, RoadTold(patience = carry.patience).after(step, null, ahead[index]), null)
            }
            while (true) {
                if (count > limit) return null
                val node = open.removeLastOrNull() ?: break
                for (move in VmMoves.valid(pack, node.step, SAMPLE, title.manifest.vocab)) {
                    val next = Vm.apply(pack, node.step.world, move.input).getOrNull()
                    if (next == null) faults.add(at[node.number]) else reach(next, node.told.after(next, move.key, ahead[index]), node.number)
                }
            }
            withoutAnEnd().forEach { stuck.add(at[it]) }
            return ends.values.toList()
        }

        private fun MutableMap<Pair<Int, Int>, Int>.add(pc: Int) = merge(index to pc, 1, Int::plus)

        private fun reach(
            step: Step,
            told: RoadTold,
            from: Int?,
        ) {
            walked(step)
            val world = step.world
            val state = State(ahead[index].place(world, told), later(world, told))
            val known = numbers[state]
            val number = known ?: numbers.size
            if (known == null) {
                numbers[state] = number
                at += world.cursor.pc
                before += mutableListOf<Int>()
                count++
                when (world.status) {
                    Status.RUNNING -> open += Node(step, told, number)
                    Status.FAULTED -> faults.add(world.cursor.pc)
                    Status.ENDED -> ended += number
                }
            }
            if (from != null) before[number] += from
            world.result?.let { ends.putIfAbsent(state.later, it.carry) }
        }

        private fun later(
            world: World,
            told: RoadTold,
        ) = Later(
            world.flags.filterTo(mutableSetOf()) { it in flags },
            world.inventory.pins.keys
                .filterTo(mutableSetOf()) { pin -> later.any { it.shown(pin) >= 0 } },
            told.patience.takeUnless { title.manifest.proof.resetEachEpisode || later.isEmpty() }.orEmpty(),
        )

        /** The jump was taken when the next instruction is not the one below. */
        private fun walked(step: Step) {
            step.visited.forEachIndexed { offset, pc ->
                val jump = pack.ops[pc] as? Op.JumpUnless ?: return@forEachIndexed
                val next = step.visited.getOrNull(offset.inc()) ?: step.world.cursor.pc
                roads += Triple(index, pc, next == jump.to)
            }
        }

        /** The states from which no road leads to an end, back from the ends. */
        private fun withoutAnEnd(): List<Int> {
            val good = BitSet(at.size)
            val back = ArrayDeque(ended)
            while (true) {
                val number = back.removeLastOrNull() ?: break
                if (good[number]) continue
                good.set(number)
                back += before[number]
            }
            return at.indices.filterNot(good::get)
        }
    }

    private companion object {
        val SAMPLE = Rng(1L)
    }
}
