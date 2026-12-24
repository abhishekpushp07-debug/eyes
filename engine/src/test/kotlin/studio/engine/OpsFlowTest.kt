package studio.engine

import kotlinx.collections.immutable.toPersistentSet
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.Carry
import studio.engine.world.Inventory
import studio.engine.world.Item
import studio.engine.world.World
import studio.engine.world.grant
import studio.kernel.FlagId
import studio.kernel.ProblemCode
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Op
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

internal class OpsFlowTest {
    @Test fun threeAdjacentBranchBlocks() {
        val (title, full) = sample(referenceId)
        // Retain absolute jump targets when isolating the lowered passage (source lines 229 through 255).
        val program = full.ops.take(AFTER).toMutableList()
        program[START] = Op.Jump(BEGIN)
        program.add(Op.Lock("End", true))
        val pack = EpisodePack(full.header, program, full.interactions, full.pages, full.pins, full.places)
        val golden = Fixtures.read("titles/_fixtures/branches.tsv").trim().lines()
        assertEquals(CASES, golden.size)
        golden.forEach { line ->
            val (bits, expected) = line.split('\t')
            val names = listOf("RIG", "WHY").filterIndexed { index, _ -> bits[index] == '1' }
            val prior =
                full.ops
                    .take(BEGIN)
                    .filterIsInstance<Op.Grant>()
                    .filter { it.mode == GrantMode.AUTO }
            val held = prior.fold(Inventory()) { inventory, grant -> inventory.grant(grant.pin, START) }
            val flags = names.map { assertNotNull(FlagId.of(it).getOrNull()) }.toPersistentSet()
            val carry = Carry(flags = flags, inventory = held)
            // The author fixture counts script deliveries, excluding the optional player action lines.
            val world = World.start(title, pack, carry).copy(showActions = false)
            assertEquals(expected, play(pack, world, bits), bits)
        }
    }

    @Test fun aJumpToAnEarlierInstructionIsRejected() {
        val (title, full) = sample()
        val program = EpisodePack(full.header, listOf(Op.Hold(FIRST), Op.Jump(START)))
        val step = CheckedVm.run(program, World.start(title, program))
        assertIs<Block.Faulted>(step.block)
        assertEquals(ProblemCode.ENGINE_BACKWARD_JUMP, step.world.fault?.code)
    }

    private fun play(
        pack: EpisodePack,
        start: World,
        bits: String,
    ): String {
        var step = CheckedVm.run(pack, start)
        val seen = mutableListOf<String>()
        repeat(LIMIT) {
            for (event in step.emits.filterIsInstance<Emit.ItemAdded>()) {
                seen +=
                    when (val item = event.item) {
                        is Item.Bubble -> "bubble/" + item.from.value
                        is Item.Narration -> "narration"
                        else -> error("Unexpected delivery at " + item.seq)
                    }
            }
            val next =
                when (val block = step.block) {
                    Block.Ended -> return seen.joinToString(",").ifEmpty { "-" }
                    Block.NeedsSend -> Input.Send
                    is Block.NeedsChoice -> Input.Choose(block.interaction, pick(block.interaction, bits))
                    else -> error("Invalid VM block " + step.block)
                }
            step = assertNotNull(CheckedVm.apply(pack, step.world, next).getOrNull())
        }
        error("No terminal block")
    }

    private fun pick(
        interaction: Int,
        bits: String,
    ): Int =
        when (interaction) {
            INTRO -> if (bits[FIRST] == '1') START else FIRST
            LAST -> if (bits.last() == '1') START else FIRST
            else -> START
        }

    private companion object {
        const val START = 0
        const val FIRST = 1
        const val INTRO = 13
        const val LAST = 15
        const val CASES = 8
        const val LIMIT = 12
        const val BEGIN = 155
        const val AFTER = 169
    }
}
