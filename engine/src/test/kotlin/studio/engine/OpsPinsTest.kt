package studio.engine

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class OpsPinsTest {
    private val fixture = sample()
    private val base = fixture.second
    private val pin = base.pins.first().id

    private fun pack(
        mode: GrantMode,
        until: Int? = null,
    ): EpisodePack {
        val ops =
            listOf(base.ops.first(), Op.Grant(pin, mode), Op.Ask(base.interactions.indices.first), Op.Lock("End", true))
        val field =
            buildJsonObject {
                put("source", "scene")
                until?.let { put("until", it) }
            }
        return EpisodePack(base.header, ops, base.interactions, pins = base.pins, direction = mapOf("pin.1" to field))
    }

    @Test
    fun autoGrantAndManualOffer() {
        val auto = pack(GrantMode.AUTO)
        val start = World.start(fixture.first, auto)
        val step = CheckedVm.run(auto, start)
        assertTrue(pin in step.world.inventory)
        assertIs<Item.PinDrop>(
            step.emits
                .filterIsInstance<Emit.ItemAdded>()
                .single()
                .item,
        )
        assertTrue(Emit.PinGranted(pin, GrantMode.AUTO) in step.emits)
        val manual = pack(GrantMode.MANUAL)
        val waiting = CheckedVm.run(manual, start)
        assertIs<Block.NeedsChoice>(waiting.block)
        assertFalse(pin in waiting.world.inventory)
        assertTrue(Emit.PinOffered(pin) in waiting.emits)
        assertEquals(
            "scene",
            waiting.world.pending.offers[pin]
                ?.source,
        )
        val result = CheckedVm.apply(manual, waiting.world, Input.PinIt(pin))
        val accepted = assertNotNull(result.getOrNull())
        assertEquals(waiting.block, accepted.block)
        assertEquals(
            "scene",
            accepted.world.inventory.pins[pin]
                ?.source,
        )
        assertTrue(
            accepted.world.pending.offers
                .isEmpty(),
        )
        assertTrue(Emit.PinGranted(pin, GrantMode.MANUAL) in accepted.emits)
        takesNothing(manual, accepted.world)
    }

    /** He walks past it, and later the story puts it into his hand: then nothing lies there any more. */
    @Test
    fun whatHeLeftLyingIsHandedOverLater() {
        val grants = listOf(Op.Grant(pin, GrantMode.MANUAL), Op.Grant(pin, GrantMode.AUTO))
        val ops = listOf(base.ops.first()) + grants + Op.Ask(base.interactions.indices.first) + Op.Lock("End", true)
        val places = listOf("floor", "hand").withIndex().associate { (at, name) -> "pin.${at.inc()}" to from(name) }
        val pack = EpisodePack(base.header, ops, base.interactions, pins = base.pins, direction = places)
        val step = CheckedVm.run(pack, World.start(fixture.first, pack))
        val world = step.world
        assertEquals("hand", world.inventory.pins[pin]?.source)
        assertTrue(world.pending.offers.isEmpty())
        assertEquals(listOf(pin), step.emits.filterIsInstance<Emit.PinGranted>().map { it.pin })
        takesNothing(pack, world)
    }

    /** What he holds he does not get twice. */
    private fun takesNothing(
        pack: EpisodePack,
        world: World,
    ) {
        val step = assertNotNull(CheckedVm.apply(pack, world, Input.PinIt(pin)).getOrNull())
        assertEquals(world.inventory, step.world.inventory)
        assertEquals(emptyList<Emit>(), step.emits.toList())
    }

    private fun from(name: String) = buildJsonObject { put("source", name) }

    @Test
    fun closesAtTheSpecifiedPointOrEpisodeEnd() {
        val manual = pack(GrantMode.MANUAL)
        val start = World.start(fixture.first, manual)
        val expired = CheckedVm.run(pack(GrantMode.MANUAL, ASK_PC), start)
        assertTrue(
            expired.world.pending.offers
                .isEmpty(),
        )
        val open = CheckedVm.run(manual, start)
        val index = assertIs<Block.NeedsChoice>(open.block).interaction
        val picked =
            Input.Choose(
                index,
                base.interactions[index]
                    .options.indices.first,
            )
        val end = assertNotNull(CheckedVm.apply(manual, open.world, picked).getOrNull())
        assertEquals(Block.Ended, end.block)
        assertTrue(
            end.world.pending.offers
                .isEmpty(),
        )
        assertFalse(pin in end.world.inventory)
    }

    private companion object {
        const val ASK_PC = 2
    }
}
