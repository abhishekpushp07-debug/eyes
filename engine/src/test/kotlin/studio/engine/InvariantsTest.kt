package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.vm.Invariants
import studio.engine.vm.Vm
import studio.engine.world.Cursor
import studio.engine.world.Item
import studio.engine.world.OutcomeFrame
import studio.engine.world.PinOffer
import studio.engine.world.Status
import studio.engine.world.World
import studio.engine.world.grant
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class InvariantsTest {
    @Test
    fun verifiesTheHealthyWorldAtEveryFirstRightStep() {
        val (title, pack) = sample()
        var step = Vm.run(pack, World.start(title, pack))
        repeat(INPUT_LIMIT) {
            assertEquals(emptyList(), Invariants.check(pack, step.world))
            val input = firstRightInput(pack, step.block)
            if (input == null) {
                assertEquals(Status.ENDED, step.world.status)
                return
            }
            step = validStep(pack, step.world, input)
        }
        error("First-right invariant run did not finish")
    }

    @Test
    fun detectsEachInvalidStateAtItsOwnBoundary() {
        val (title, pack) = sample()
        val world = World.start(title, pack)
        val pin = pack.pins.first().id
        val item = Item.PinDrop(SEQ, null, pin)
        val cases =
            mapOf(
                "pc" to world.copy(cursor = Cursor(pack.ops.size)),
                "frame" to world.copy(cursor = Cursor(frame = OutcomeFrame(pack.interactions.size, SEQ))),
                "sequence" to
                    world.copy(
                        seq = SEQ,
                        timelines = world.timelines.putting(OpContext.InScene, persistentListOf(item, item)),
                    ),
                "pending" to world.copy(pending = world.pending.copy(interaction = pack.interactions.size)),
                "offered-and-held" to
                    world.copy(
                        inventory = world.inventory.grant(pin, SEQ),
                        pending = world.pending.copy(offers = world.pending.offers.putting(pin, PinOffer())),
                    ),
                "patience" to world.copy(patience = world.patience.putting(world.player, NEGATIVE)),
                "ending-result" to world.copy(status = Status.ENDED),
            )
        assertTrue(Invariants.check(pack, world).isEmpty())
        for ((expected, broken) in cases) assertEquals(listOf(expected), Invariants.check(pack, broken))
    }

    private companion object {
        const val SEQ = 1
        const val NEGATIVE = -1
    }
}
