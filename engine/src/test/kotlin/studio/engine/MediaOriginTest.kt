package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.MediaOrigin
import studio.engine.vm.WorldHash
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Explicit indices and sequence values distinguish emitted items from main instructions.
@Suppress("MagicNumber")
internal class MediaOriginTest {
    private val sample = sample()
    private val world = World.start(sample.first, sample.second)
    private val thread =
        sample.first.cast.threads
            .first()
            .id
    private val header = sample.second.header
    private val enter = Op.Enter(OpContext.InThread(thread))
    private val photo =
        Op.Say(
            sample.first.cast.contacts
                .first { it.id != world.player }
                .id,
            Body.Media("photo"),
        )
    private val stop = Op.Lock("End", true)

    @Test
    fun identicalPicturesKeepTheirOwnSlotAndWorldHashDoesNotDependOnTheMapping() {
        val text = Op.Say(photo.from, Body.Text("Greeting"))
        val ops = listOf(Op.Enter(OpContext.InScene), enter, text, photo, photo, stop)
        val pack = EpisodePack(header, ops)
        val step = CheckedVm.run(pack, world)
        val added = step.emits.filterIsInstance<Emit.ItemAdded>()
        assertEquals(listOf(1, 2, 3), added.map { it.item.seq })
        assertNull(added.first().mediaOrigin)
        assertEquals(listOf(3, 4), added.mapNotNull { it.mediaOrigin?.operation })
        assertEquals(MediaOrigin(world.episode, 3, header.contentHash), added[1].mediaOrigin)
        val other = CheckedVm.run(pack.withContentHash(""), world)
        assertTrue(other.emits.filterIsInstance<Emit.ItemAdded>().all { it.mediaOrigin == null })
        assertEquals(WorldHash.of(step.world), WorldHash.of(other.world))
    }

    @Test
    fun aPlayerPhotoGetsAnOriginOnlyAfterTheSendIsAccepted() {
        val ops = listOf(enter, Op.Say(world.player, photo.body), stop)
        val pack = EpisodePack(header, ops)
        val waiting = CheckedVm.run(pack, world)
        assertEquals(Block.NeedsSend, waiting.block)
        assertTrue(waiting.emits.none { it is Emit.ItemAdded })
        val sent = assertNotNull(CheckedVm.apply(pack, waiting.world, Input.Send).getOrNull())
        val message = sent.emits.filterIsInstance<Emit.ItemAdded>().single()
        assertEquals(MediaOrigin(world.episode, 1, header.contentHash), message.mediaOrigin)
    }

    @Test
    fun aChoicePhotoCannotBorrowTheAddressOfTheNextMainPhoto() {
        val option = OptionDef("View", outcome = listOf(photo))
        val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Pick", null, listOf(option))
        val pack = EpisodePack(header, listOf(enter, Op.Ask(0), photo, stop), listOf(ask))
        val waiting = CheckedVm.run(pack, world)
        val reply = assertNotNull(CheckedVm.apply(pack, waiting.world, Input.Choose(0, 0)).getOrNull())
        val added = reply.emits.filterIsInstance<Emit.ItemAdded>()
        val rows = added.filter { it.item is Item.Bubble }
        assertTrue(added.filterNot { it.item is Item.Bubble }.all { it.mediaOrigin == null })
        assertEquals(2, rows.size)
        assertNull(rows.first().mediaOrigin)
        assertEquals(MediaOrigin(world.episode, 2, header.contentHash), rows.last().mediaOrigin)
    }
}
