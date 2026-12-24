package studio.sim

import org.junit.Test
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.IrVerifier
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PageDef
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class PackMutationTest {
    @Test(timeout = TIMEOUT_MS)
    fun damagedPacksStopWithinBudgetAndLeaveCleanRunsIntact() {
        val clean = listOf(LocalSimulation.mini, LocalSimulation.reference).flatMap(::baselines)
        val cases =
            clean
                .flatMap(::mutants)
                .sortedBy { it.damage }
                .distinctBy { it.pack }
                .take(RUNS)
        assertEquals(RUNS, cases.size)
        val results = cases.mapIndexed { index, mutant -> mutant.run(index.toLong()) }
        assertEquals(Damage.entries.toSet(), results.map { it.damage }.toSet())
        report(results)
        assertTrue(results.all { it.stop in accepted })
        for (base in clean) {
            assertEquals(base.initial, WorldHash.of(base.start))
            val replay = Bot.play(base.pack, base.start, FirstRight(), Rng(SEED))
            assertEquals(Stop.ENDED, replay.stop)
            assertEquals(base.final, WorldHash.of(replay.world))
        }
    }

    private fun baselines(inputs: CompiledInputs): List<Baseline> {
        var carry = Carry()
        return inputs.episodes.map { pack ->
            assertTrue(IrVerifier.verify(pack, inputs.title.cast).isEmpty())
            val start = World.start(inputs.title, pack, carry)
            val initial = WorldHash.of(start)
            val trace = Bot.play(pack, start, FirstRight(), Rng(SEED))
            assertEquals(Stop.ENDED, trace.stop)
            carry = checkNotNull(trace.world.result).carry
            Baseline(inputs.title, pack, start, initial, WorldHash.of(trace.world))
        }
    }

    private fun report(results: List<Result>) {
        val table =
            buildString {
                appendLine("# Damaged packs")
                appendLine()
                appendLine("The verifier is measured independently. Every decoded mutant is run.")
                appendLine()
                appendLine("| Mutation | Runs | Rejected by verifier | Ended | Faulted | Soft lock | Budget |")
                appendLine("| --- | ---: | ---: | ---: | ---: | ---: | ---: |")
                for (damage in Damage.entries) {
                    val group = results.filter { it.damage == damage }
                    append("| $damage | ${group.size} | ${group.count { it.rejected }} |")
                    for (stop in accepted + Stop.BUDGET) append(" ${group.count { it.stop == stop }} |")
                    appendLine()
                }
            }
        val path = Fixtures.repoRoot().resolve("build/reports/sim/pack-mutations.md")
        Files.createDirectories(path.parent)
        Files.writeString(path, table)
        System.out.appendLine(table)
    }

    private data class Baseline(
        val title: TitlePack,
        val pack: EpisodePack,
        val start: World,
        val initial: String,
        val final: String,
    )

    private data class Result(
        val damage: Damage,
        val rejected: Boolean,
        val stop: Stop,
    )

    private enum class Damage { EMPTY_BANK, DROPPED_GRANT, NEIGHBOUR_JUMP, SWAPPED_OUTCOMES }

    private data class Mutant(
        val damage: Damage,
        val base: Baseline,
        val pack: EpisodePack,
    ) {
        fun run(seed: Long): Result {
            val rejected = IrVerifier.verify(pack, base.title.cast).isNotEmpty()
            val trace = Bot.play(pack, base.start, Random(), Rng(seed))
            return Result(damage, rejected, trace.stop)
        }
    }

    private fun mutants(base: Baseline): List<Mutant> =
        buildList {
            val pack = base.pack
            for ((index, page) in pack.pages.withIndex()) {
                if (page.bank.isEmpty()) continue
                val pages = pack.pages.replaceAt(index, PageDef(page.lines, emptyList()))
                add(Mutant(Damage.EMPTY_BANK, base, pack.altered(pages = pages)))
            }
            for ((pc, op) in pack.ops.withIndex()) {
                if (op is Op.Grant) {
                    val ops = pack.ops.filterIndexed { number, _ -> number != pc }
                    add(Mutant(Damage.DROPPED_GRANT, base, pack.altered(ops = ops)))
                }
                for (jump in neighbours(op)) {
                    val ops = pack.ops.replaceAt(pc, jump)
                    add(Mutant(Damage.NEIGHBOUR_JUMP, base, pack.altered(ops = ops)))
                }
            }
            for ((index, definition) in pack.interactions.withIndex()) {
                for (changed in swaps(definition)) {
                    val edits = pack.interactions.replaceAt(index, changed)
                    add(Mutant(Damage.SWAPPED_OUTCOMES, base, pack.altered(interactions = edits)))
                }
            }
        }

    private fun neighbours(op: Op): List<Op> =
        when (op) {
            is Op.Jump -> listOf(op.copy(to = op.to.dec()), op.copy(to = op.to.inc()))
            is Op.JumpUnless -> listOf(op.copy(to = op.to.dec()), op.copy(to = op.to.inc()))
            else -> emptyList()
        }

    private fun swaps(definition: InteractionDef): List<InteractionDef> =
        with(definition) {
            buildList {
                for ((i, first) in options.withIndex()) {
                    for (j in i.inc()..<options.size) {
                        val second = options[j]
                        if (first.outcome == second.outcome) continue
                        val swapped = options.replaceAt(i, first.taking(second)).replaceAt(j, second.taking(first))
                        add(InteractionDef(present, tool, resolve, prompt, anchor, swapped, closesAt))
                    }
                }
            }
        }

    private fun OptionDef.taking(other: OptionDef) =
        OptionDef(label, say, result, pins, targets, flags, meters, other.outcome)

    private fun <T> List<T>.replaceAt(
        index: Int,
        value: T,
    ): List<T> = toMutableList().apply { this[index] = value }

    // Deliberately bypass PackReader only in this test, after checking the original pack.
    private fun EpisodePack.altered(
        ops: List<Op> = this.ops,
        interactions: List<InteractionDef> = this.interactions,
        pages: List<PageDef> = this.pages,
    ) = EpisodePack(header, ops, interactions, pages, pins, places, assets, direction)

    private companion object {
        const val RUNS = 500
        const val SEED = 0L
        const val TIMEOUT_MS = 120_000L
        val accepted = listOf(Stop.ENDED, Stop.FAULTED, Stop.SOFT_LOCK)
    }
}
