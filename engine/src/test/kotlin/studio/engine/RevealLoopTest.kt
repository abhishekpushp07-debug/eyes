package studio.engine

import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.PacingMath
import studio.engine.director.RevealLoop
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class RevealLoopTest {
    @Test
    fun orderedBubblesEvenOnALargeSchedulerAdvance() {
        val (title, pack) = sample(referenceId)
        val world = World.start(title, pack)
        val ctx = OpContext.InThread(world.threads.keys.first())
        val contact =
            title.cast.contacts.first {
                it.kind != ContactKind.ME && it.kind != ContactKind.SYSTEM &&
                    it.typing.indicator
            }
        val items = List(COUNT) { Item.Bubble(it.inc(), null, contact.id, Body.Text("Short reply")) }
        val emits = items.map { Emit.ItemAdded(ctx, it) }.toPersistentList()
        val pacing = PacingMath(title.manifest.pacing, title.cast)
        val simulation =
            VirtualDirector(
                { scope, clock -> RevealLoop(scope, title, pack, clock, locked = false) },
                { it.state },
            )
        simulation.use { v ->
            v.director.focus(ctx)
            v.director.onStep(Step(world.copy(seq = COUNT), emits, Block.NeedsChoice(COUNT)))
            v.advance(TEN_MINUTES)
            val history = v.timeline()
            var time = START
            for ((i, item) in items.withIndex()) {
                time += pacing.gapBefore(item, items.getOrNull(i.dec()))
                assertTrue(history.any { it.atMs == time && it.state.typing[ctx]?.contact == contact.id })
                time += pacing.typingFor(item)
                val visible = history.first { it.state.revealed == item.seq }
                assertEquals(time, visible.atMs)
                assertTrue(visible.state.typing.isEmpty())
            }
            assertEquals(items.map { it.seq }, history.map { it.state.revealed }.distinct().drop(FIRST))
        }
    }

    @Test
    fun thePlayerBubbleRevealsImmediatelyWhileTheNextIncomingBubbleWaits() {
        val (title, pack) = sample()
        val world = World.start(title, pack)
        val context = OpContext.InThread(world.threads.keys.first())
        val other =
            title.cast.contacts
                .first { it.kind == ContactKind.PERSON }
                .id
        val incoming = Item.Bubble(FIRST, StoryInstant(START), other, Body.Text("First"))
        val outgoing = Item.Bubble(incoming.seq.inc(), StoryInstant(LATER), world.player, Body.Text("Reply"))
        val reply = Item.Bubble(outgoing.seq.inc(), StoryInstant(LATER), other, Body.Text("Next"))
        val pacing = PacingMath(title.manifest.pacing, title.cast)
        VirtualDirector(
            { scope, clock -> RevealLoop(scope, title, pack, clock, locked = false) },
            { it.state },
        ).use { time ->
            val loop = time.director
            loop.focus(context)
            val first = listOf(Emit.ItemAdded(context, incoming)).toPersistentList()
            loop.onStep(Step(world.copy(seq = incoming.seq), first, Block.NeedsChoice(COUNT)))
            time.advance(pacing.gapBefore(incoming, null) + pacing.typingFor(incoming))
            assertEquals(incoming.seq, loop.state.value.revealed)
            val emits = listOf(Emit.ItemAdded(context, outgoing), Emit.ItemAdded(context, reply)).toPersistentList()
            loop.onStep(Step(world.copy(seq = reply.seq), emits, Block.NeedsChoice(COUNT)))
            time.advance(START)
            assertEquals(outgoing.seq, loop.state.value.revealed)
            time.advanceUntilIdle()
            assertEquals(reply.seq, loop.state.value.revealed)
        }
    }

    private companion object {
        const val COUNT = 3
        const val START = 0L
        const val LATER = 10L
        const val TEN_MINUTES = 600_000L
        const val FIRST = 1
    }
}
