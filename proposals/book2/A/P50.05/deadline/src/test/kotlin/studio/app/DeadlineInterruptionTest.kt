package studio.app

import kotlin.test.*
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import studio.apps.calls.RealInterruptions
import studio.apps.calls.screen.Control
import studio.apps.calls.screen.Input
import studio.apps.calls.screen.Offer
import studio.engine.query.Kind
import studio.engine.session.CallFact.Open
import studio.engine.session.CallFact.Resolve
import studio.engine.session.CallSelector
import studio.engine.session.CallState
import studio.media.call.*
import studio.script.compiler.bind.CallChoiceBinding.Option
import studio.script.compiler.bind.CallChoiceBinding.Ring
import studio.script.compiler.bind.CallChoiceBinding.bind
import studio.ui.phone.notify.MissedCalls

@RunWith(Parameterized::class)
internal class DeadlineInterruptionTest(private val episode: Int, private val seconds: Int) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "episode {0}, {1}s")
        fun points() = interruptionTrials().filter {
            it.point.activity == CheckpointKind.RINGING && it.interruption == Interruption.INCOMING_CALL
        }.map { checkNotNull(it.point.episode) }.also { check(it == listOf(2, 3, 4, 6)) }
            .flatMap { episode -> listOf(6, 9, 18).map { arrayOf(episode, it) } }
    }

    private val message = Option("m", listOf("message"), say = "m")
    private val decline = Option("d", listOf("decline"))
    private val ringout = Option("t", listOf("ringout"))
    private val options = when (seconds) {
        6 -> listOf(decline, message, ringout)
        9 -> listOf(ringout, decline, message)
        else -> listOf(message, ringout, decline)
    }

    @Test fun freshReplyBeforeExpiry() = exercise(message)
    @Test fun freshDeclineBeforeExpiry() = exercise(decline)
    @Test fun expiryBeatsReplyConfirmation() = exercise(ringout)

    private fun exercise(expected: Option) {
        val binding = assertIs<Ring>(bind("call", "c", options, seconds))
        val offer = Offer.Choice(
            binding.answer?.toString(), binding.decline?.toString(), binding.message?.toString(),
            assertNotNull(binding.durationMs),
        )
        val deadline = seconds * 1000L
        assertEquals(deadline, offer.durationMs)
        val open = Open("r$episode", binding.from, 20, Kind.Incoming, staged = true)
        val selected = CallSelector().apply { accept(open) }
        val mixes = mutableListOf<CallMix>()
        val audio = CallAudio(VoicePath(), mixes::add)
        val occurrence = CallOccurrence(incoming = true)
        assertTrue(audio.select(occurrence))
        val submitted = mutableListOf<Pair<String, Input>>()
        val writer = RealInterruptions(selected, { frame ->
            if (frame == null) audio.pause(occurrence) else audio.resumeRing(occurrence)
        }) { id, input -> submitted.add(id to input) }

        val grant = assertNotNull(writer.authorize(open, offer))
        val first = assertNotNull(writer.request(grant, assertNotNull(writer.save)))
        first.gain()
        val cut = minOf(episode * 1000L, deadline - 1)
        val old = assertNotNull(first.advance(cut, Control.Message))
        assertEquals(options.indexOf(message).toString(), old.option)
        first.loss()
        val copies = List(2) { assertNotNull(writer.save).copy() }
        assertEquals(RealInterruptions.Save(open, CallState.Ringing("c"), null, cut), copies.first())
        first.gain()
        old.confirm(90_000)
        first.advance(90_000, Control.Decline)
        assertTrue(writer.paused)
        assertEquals(copies.first(), writer.save)
        assertNull(writer.request(null, copies.first()))
        assertNull(writer.request(RealInterruptions.Grant(grant.ring), copies.last()))
        assertNull(writer.authorize(open, offer))
        val resumed = assertNotNull(writer.request(grant, copies.first()))
        assertNull(writer.request(grant, copies.last()))
        resumed.gain()
        first.loss()
        resumed.advance(deadline - 1 - cut)
        assertEquals(deadline - 1, writer.save?.activeMs)
        assertTrue(submitted.isEmpty())

        val timeout = expected == ringout
        if (expected == decline) {
            resumed.advance(0, Control.Decline)
        } else {
            val fresh = assertNotNull(resumed.advance(0, Control.Message))
            old.confirm(1)
            assertTrue(submitted.isEmpty())
            fresh.confirm(if (timeout) 1 else 0)
            fresh.confirm(0)
        }
        // Keep the selector ringing until both stale copies have tried to spend the grant.
        assertNull(writer.save)
        for (copy in copies) {
            assertNull(writer.request(grant, copy))
            assertNull(writer.authorize(copy.open, offer))
            resumed.advance(1, Control.Decline)
        }
        val tone = CallMix(cueLoop = "ring", ringHaptic = true)
        assertEquals(listOf(tone, CallMix(), tone, CallMix()), mixes)
        assertTrue(audio.end(occurrence))
        assertFalse(audio.end(occurrence))
        assertFalse(audio.select(occurrence))
        val (id, input) = submitted.single()
        assertEquals(open.id, id)
        val index = if (timeout) {
            assertEquals(Input.Timeout, input)
            assertNotNull(binding.onTimeout)
        } else {
            assertIs<Input.Choose>(input).option.toInt()
        }
        assertEquals(options.indexOf(expected), index)

        val result = Resolve(id, if (index == binding.onTimeout) Kind.Missed else Kind.Declined)
        selected.accept(result)
        val row = selected.callLog().entries.single()
        assertTrue(row.staged)
        assertEquals(if (timeout) Kind.Missed else Kind.Declined, row.kind)
        val notices = MissedCalls(selected, emptySet(), { 1 }, { it }, { "m" }, { "$it" }) { fail() }
        val arrival = assertNotNull(notices.update(selected, false, id))
        assertEquals(if (timeout) 1L else null, arrival.banner?.count)
        for (copy in copies) {
            notices.withdraw()
            val restored = CallSelector().apply {
                accept(copy.open)
                accept(result)
            }
            val frame = assertNotNull(notices.update(restored, false, id))
            assertNull(frame.banner)
            assertEquals(if (timeout) 1 else 0, frame.badgeCount)
        }
    }
}
