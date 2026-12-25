package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.Nudge
import studio.engine.director.PacingMath
import studio.engine.director.RevealLoop
import studio.engine.director.attention
import studio.engine.director.banners
import studio.engine.director.nudgeMs
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class InterleaveTest {
    private val fixture = sample()
    private val title = fixture.first
    private val a = OpContext.InThread(ThreadId("a"))
    private val b =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val c = OpContext.InThread(ThreadId("c"))

    @Test
    fun theSameOutstandingChatSurvivesWanderingAndNudgesOnce() {
        val sender =
            title.cast.contacts
                .first { it.kind == ContactKind.PERSON }
                .id
        val ops = listOf(Op.Enter(b), Op.Say(sender, Body.Text("Ping")), Op.Lock("End", true))
        val pack = EpisodePack(fixture.second.header, ops)
        val step = CheckedVm.run(pack, World.start(title, pack))
        val live = VirtualDirector({ s, clock -> RevealLoop(s, title, pack, clock, locked = false) }, { it.state })
        live.use { time ->
            val loop = time.director
            loop.focus(a)
            loop.onStep(step)
            val timing = PacingMath(title.manifest.pacing, title.cast)
            val line = Item.Bubble(ONE, null, sender, Body.Text("Ping"))
            time.advance(timing.gapBefore(line, null) + timing.typingFor(line))
            val waiting = loop.state.value
            assertEquals(DirectorMode.WAITING_FOCUS, waiting.mode)
            assertEquals(b, waiting.notices.single().context)
            assertTrue(waiting.typing.isEmpty())
            assertEquals(null, waiting.nudge)
            val delay = title.manifest.pacing.nudgeMs
            loop.focus(c)
            time.advance(delay / HALF)
            loop.focus(a)
            time.advance(delay - delay / HALF)
            assertEquals(Nudge(b), loop.state.value.nudge)
            time.advance(delay)
            assertEquals(NONE, loop.state.value.revealed)
            assertEquals(waiting.notices, loop.state.value.notices)
            val nudges =
                time.timeline().zipWithNext().count { (left, right) ->
                    left.state.nudge == null && right.state.nudge != null
                }
            assertEquals(ONE, nudges)
            loop.focus(b)
            time.advance(ZERO)
            assertEquals(ONE, loop.state.value.revealed)
        }
    }

    @Test
    fun equalBannerTextHasStableOccurrenceAndSourceIdentity() {
        val fields = mapOf("list" to "Desk: repeat · Desk: repeat")
        val pill = Item.Pill(ONE, null, SysEvent("banners", fields))
        val batch = title.banners(b, pill)
        assertEquals(listOf(NONE, ONE), batch.map { it.part })
        assertTrue(batch.all { it.seq == ONE })
        assertTrue(batch.first() != batch.last())
        assertTrue(batch.first() != title.banners(b, pill.copy(seq = ONE.inc())).first())
    }

    @Test
    fun bannersFormOneBatchEvenWhenPartsIncludeCommas() {
        val fields = mapOf("list" to "Desk: one, two · Room: three")
        val pill = Item.Pill(ONE, null, SysEvent("banners", fields))
        val attention = title.attention(b, pill, a)
        assertFalse(attention.waitForFocus)
        assertFalse(attention.notify)
        val batch = title.banners(b, pill)
        assertEquals(listOf("Desk: one, two", "Room: three"), batch.map { it.preview })
        assertTrue(title.banners(b, pill.copy(event = SysEvent("reminder"))).isEmpty())
    }

    @Test
    fun quotedBannersIgnoreConnectingWordsAndKeepInternalSeparators() {
        val text = """before "Desk: one, two · three" then "Room: four" after"""
        val event = SysEvent("banners", mapOf("list" to text))
        val batch = title.banners(b, Item.Pill(ONE, null, event))
        assertEquals(listOf("Desk: one, two · three", "Room: four"), batch.map { it.preview })
    }

    private companion object {
        const val ZERO = 0L
        const val NONE = 0
        const val ONE = 1
        const val HALF = 2L
    }
}
