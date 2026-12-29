package studio.app

import kotlin.test.*
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import studio.apps.calls.RealInterruptions
import studio.apps.calls.screen.Control
import studio.apps.calls.screen.Input
import studio.apps.calls.screen.Offer
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector
import studio.engine.session.CallState
import studio.media.call.*
import studio.ui.phone.notify.MissedCalls

@RunWith(Parameterized::class)
internal class RingingInterruptionTest(private val episode: Int) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "episode {0}")
        fun points() = interruptionTrials().filter {
            it.point.activity == CheckpointKind.RINGING && it.interruption == Interruption.INCOMING_CALL
        }.map { checkNotNull(it.point.episode) }.also { check(it == listOf(2, 3, 4, 6)) }
    }

    private val ring = Open("r$episode", "a", 20L, Kind.Incoming, staged = true)
    private val selected = CallSelector().apply { accept(ring) }
    private val offer = Offer.Choice("take", null, "reply")
    private val path = VoicePath()
    private val mixes = mutableListOf<CallMix>()
    private val audio = CallAudio(path, mixes::add)
    private val occurrence = CallOccurrence(incoming = true)
    private val inputs = mutableListOf<Pair<String, Input>>()
    private val writer = RealInterruptions(selected, { frame ->
        when (frame?.state) {
            null -> audio.pause(occurrence)
            is CallState.Ringing -> audio.resumeRing(occurrence)
            is CallState.Connected -> audio.resumeConnected(occurrence, null, frame.lineId)
            else -> error("unexpected phase")
        }
    }) { id, input -> inputs.add(id to input) }

    private fun interruptedAnswer(atDeadline: Boolean) {
        assertTrue(audio.select(occurrence))
        val grant = assertNotNull(writer.authorize(ring, offer))
        val first = assertNotNull(writer.request(grant, assertNotNull(writer.save)))
        first.gain()
        val cut = episode * 1000L
        val stale = assertNotNull(first.advance(cut, Control.Message))
        val saved = assertNotNull(writer.save).copy()
        assertEquals(RealInterruptions.Save(ring, CallState.Ringing("a"), null, cut), saved)
        val tone = CallMix(cueLoop = "ring", ringHaptic = true)
        first.loss()
        first.loss()
        first.gain()
        stale.confirm(90_000)
        first.advance(90_000, Control.Answer)
        assertNull(writer.request(null, saved))
        assertNull(writer.request(RealInterruptions.Grant(grant.ring), saved))
        assertNull(writer.request(grant, saved.copy(activeMs = 0)))
        assertNull(writer.authorize(ring, offer))
        assertTrue(writer.paused)
        assertEquals(saved, writer.save)
        assertEquals(listOf(tone, CallMix()), mixes)
        assertTrue(inputs.isEmpty())

        val fresh = assertNotNull(writer.request(grant, saved))
        fresh.advance(90_000, Control.Answer)
        assertTrue(writer.paused)
        fresh.gain()
        fresh.gain()
        first.loss()
        first.gain()
        stale.confirm(90_000)
        assertEquals(saved, writer.save)
        assertEquals(listOf(tone, CallMix(), tone), mixes)
        assertTrue(inputs.isEmpty())
        fresh.advance(17_999 - cut)
        assertTrue(inputs.isEmpty())
        fresh.advance(if (atDeadline) 1 else 0, Control.Answer)
        first.loss()
        fresh.loss()
        stale.confirm(0)
        fresh.advance(0, Control.Answer)
        assertNull(writer.request(grant, saved))
        assertEquals(listOf(tone, CallMix(), tone, CallMix()), mixes)
        assertEquals(listOf(ring.id to if (atDeadline) Input.Timeout else Input.Choose("take")), inputs)
        assertEquals(ring.id, selected.callLog().entries.single().id)
        assertNull(path.current.value)
    }

    @Test fun freshAnswerConnectsOnceAndLateReleaseCannotSilenceTheNextOwner() {
        interruptedAnswer(false)
        selected.accept(Answer(ring.id))
        val grant = assertNotNull(writer.authorize(ring, lineId = "l"))
        val saved = assertNotNull(writer.save)
        val active = assertNotNull(writer.request(grant, saved))
        active.gain()
        val held = assertNotNull(path.current.value)
        active.loss()
        assertSame(held, path.current.value)
        val resumed = assertNotNull(writer.request(grant, saved))
        resumed.gain()
        active.loss()
        assertSame(held, path.current.value)
        assertEquals(1, mixes.count { it.blip == "connect" })
        assertEquals("l", mixes.last().line)
        writer.withdraw(grant)
        assertTrue(audio.end(occurrence))
        assertNull(path.current.value)

        val next = CallOccurrence(incoming = true)
        assertTrue(audio.select(next))
        assertTrue(audio.resumeConnected(next, null, "next"))
        val replacement = assertNotNull(path.current.value)
        assertNotSame(held, replacement)
        val before = mixes.toList()
        resumed.loss()
        writer.withdraw(grant)
        assertFalse(audio.end(occurrence))
        assertFalse(audio.pause(occurrence))
        assertFalse(audio.select(occurrence))
        assertEquals(before, mixes)
        assertSame(replacement, path.current.value)
        assertTrue(audio.end(next))
        assertNull(path.current.value)
    }

    @Test fun deadlineWinsAndTwoRestoredViewsCannotRepeatTheMissedArrival() {
        interruptedAnswer(true)
        assertTrue(audio.end(occurrence))
        val missed = Resolve(ring.id, Kind.Missed)
        selected.accept(missed)
        val notices = MissedCalls(selected, emptySet(), { 1 }, { it }, { "miss" }, { "$it" }) { fail() }
        val arrival = assertNotNull(notices.update(selected, false, ring.id))
        assertEquals(1L, assertNotNull(arrival.banner).count)
        repeat(2) {
            notices.withdraw()
            val copy = CallSelector().apply {
                accept(ring)
                accept(missed)
            }
            val restored = assertNotNull(notices.update(copy, false))
            assertNull(restored.banner)
            assertEquals(1, restored.badgeCount)
            assertNull(assertNotNull(notices.update(copy, false, ring.id)).banner)
            assertEquals(1L, selected.callLog().missedCount)
        }
    }
}
