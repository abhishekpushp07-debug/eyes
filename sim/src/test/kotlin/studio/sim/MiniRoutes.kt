package studio.sim

import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Rng
import studio.kernel.SourceRef
import studio.script.compiler.sem.EventKinds
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import java.util.BitSet

/** Capture actual executed jumps, delivered event kinds and chosen options from both compiled chapters. */
internal class MiniRoutes(
    private val title: TitlePack,
    private val pack: EpisodePack,
    private val identity: (World) -> Any = WorldHash::of,
) {
    private val options =
        buildSet {
            pack.interactions.forEachIndexed { index, definition ->
                for (option in definition.options.indices) add(OptionKey(index, option))
            }
        }
    private val coverage =
        Coverage(
            pack.ops.indices.map { SourceRef("mini", it.inc()) },
            pack.ops.indices.filterTo(mutableSetOf()) { pack.ops[it] is Op.JumpUnless },
            options,
            emptySet(),
        )
    val delivered = mutableSetOf<String>()
    val carries = mutableSetOf<Carry>()
    val stops = mutableSetOf<Stop>()

    fun explore(carry: Carry): Exploration<Stop> {
        val search =
            Exhaustive<Step, Move<Input>, Any, Stop>(
                { step -> identity(step.world) },
                ::terminal,
                ::remaining,
                ::advance,
            )
        val start = Vm.run(pack, World.start(title, pack, carry))
        record(start, null)
        val result = search.explore(start, BUDGET)
        stops.addAll(result.endings.keys)
        if (result.budgetExceeded) stops.add(Stop.BUDGET)
        if (result.stuck > ZERO) stops.add(Stop.SOFT_LOCK)
        if (result.faults > ZERO) stops.add(Stop.FAULTED)
        return result
    }

    private fun terminal(step: Step): Stop? =
        when (step.world.status) {
            Status.ENDED -> {
                carries.add(checkNotNull(step.world.result).carry)
                Stop.ENDED
            }

            Status.FAULTED -> {
                Stop.FAULTED
            }

            Status.RUNNING -> {
                null
            }
        }

    private fun remaining(step: Step): List<Move<Input>> =
        VmMoves.valid(pack, step, Rng(SEED), title.manifest.vocab).filter { move ->
            val target = move.input as? Input.Submit
            val miss = target?.takeIf { move.key == null }
            miss == null || step.world.pending.attempts[miss.interaction]
                ?.misses == ZERO
        }

    private fun advance(
        step: Step,
        move: Move<Input>,
    ): Step? {
        val next = Vm.apply(pack, step.world, move.input).getOrNull() ?: return null
        record(next, move.key)
        return next
    }

    private fun record(
        step: Step,
        option: OptionKey?,
    ) {
        val taken = BitSet()
        step.visited.forEachIndexed { offset, op ->
            taken.set(op)
            val expected = pack.ops[op] as? Op.JumpUnless
            if (expected != null) {
                val next = step.visited.getOrNull(offset.inc()) ?: step.world.cursor.pc
                coverage.branch(op, next == expected.to)
            }
        }
        coverage.record(taken, option?.let { mapOf(it to ONE) }.orEmpty(), step.world.flags)
        for (item in step.emits.filterIsInstance<Emit.ItemAdded>()) {
            val event = item.item as? Item.Pill
            if (event != null) delivered.add(event.event.kind)
            if (item.item is Item.SceneHeader) delivered.add(EventKinds.LOCATION)
        }
    }

    fun report(): EpisodeCoverage = coverage.report()

    companion object {
        private const val BUDGET = 65_536
        private const val SEED = 32L
        private const val ZERO = 0
        private const val ONE = 1

        /** Two roads that stand at the same place with the same things in hand go on alike, whatever was said before. */
        fun standing(world: World): Any =
            with(world.pending) {
                val open =
                    (optional + setOfNotNull(interaction)).associateWith {
                        attempt(it).tried to
                            attempt(it).misses
                    }
                listOf(world.cursor, world.flags, world.inventory.pins.keys, world.status, open)
            }

        /** Cards use a title-specific series. Narration is the fallback outside the default event grammar. */
        fun defaults(): Set<String> =
            EventKinds::class.java.fields
                .filter { it.type == String::class.java }
                .map { it.get(null) as String }
                .toSet() - setOf(EventKinds.CARD, EventKinds.NARRATION)
    }
}
