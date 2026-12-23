package studio.engine

import studio.engine.director.PacingMath
import studio.engine.director.Typing
import studio.engine.director.TypingTrack
import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class TypingTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val source = fixture.second
    private val pacing = PacingMath(title.manifest.pacing, title.cast)
    private val track = TypingTrack(title.cast, pacing)

    @Test
    fun firstEpisodeHesitatesFallsSilentThenTypesBothReplies() {
        val start = source.ops.indexOfFirst { it is Op.Sys && it.event.kind == "typing.start" }
        val enter =
            source.ops
                .take(start)
                .filterIsInstance<Op.Enter>()
                .last()
        val passage = listOf(enter) + source.ops.subList(start, start + PASSAGE) + Op.Lock("End", true)
        val pack = EpisodePack(source.header, passage)
        val step = CheckedVm.run(pack, World.start(title, pack))
        val items = step.emits.filterIsInstance<Emit.ItemAdded>().map { it.item }
        assertEquals(PASSAGE, items.size)
        val (dots, stop, first, second) = items
        val context = enter.context
        val sender = (first as Item.Bubble).from
        val expected = mapOf(context to Typing(context, sender))
        assertEquals(NONE, track.begin(context, dots))
        track.reveal(context, dots)
        assertEquals(expected, track.active)
        assertEquals(pacing.profile.minTypingMs, track.begin(context, stop))
        assertEquals(expected, track.active)
        track.reveal(context, stop)
        assertTrue(track.active.isEmpty())
        assertTrue(pacing.gapBefore(first, stop) > NONE)
        for (reply in listOf(first, second)) {
            assertTrue(track.begin(context, reply) > NONE)
            assertEquals(expected, track.active)
            track.reveal(context, reply)
            assertTrue(track.active.isEmpty())
        }
    }

    @Test
    fun scriptedTypingSuppressesAutomaticDotsAndThePlayerNeverAppears() {
        val start = World.start(title, source)
        val sender = title.cast.contacts.first { it.id != start.player }
        val context =
            OpContext.InThread(
                title.cast.threads
                    .first()
                    .id,
            )
        val event = SysEvent("typing.start", mapOf("who" to sender.name))
        val line = Item.Bubble(SEQ, null, sender.id, Body.Text("Reply"))
        track.reveal(context, Item.Pill(SEQ, null, event))
        assertEquals(NONE, track.begin(context, line))
        track.reveal(context, line)
        assertEquals(sender.id, track.active.getValue(context).contact)
        track.reveal(context, Item.Pill(SEQ, null, SysEvent("typing.stop")))
        track.reveal(context, Item.Pill(SEQ, null, SysEvent("typing.start", mapOf("me" to "true"))))
        assertEquals(NONE, track.begin(context, line.copy(from = start.player)))
        assertTrue(track.active.isEmpty())
    }

    private companion object {
        const val NONE = 0L
        const val SEQ = 1
        const val PASSAGE = 4
    }
}
