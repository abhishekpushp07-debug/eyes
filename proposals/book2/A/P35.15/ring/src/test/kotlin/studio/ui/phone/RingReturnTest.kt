package studio.ui.phone

import kotlin.test.*
import studio.apps.calls.RealInterruptions
import studio.apps.calls.RealInterruptions.*
import studio.apps.calls.screen.Control
import studio.apps.calls.screen.Input
import studio.apps.calls.screen.Offer
import studio.engine.query.Kind
import studio.engine.session.CallFact.Open
import studio.engine.session.CallSelector
import studio.media.call.*
import studio.ui.phone.lock.MidEpisodeReturn.*
import studio.ui.phone.lock.RingReturn
import studio.ui.phone.shell.CallLayer

internal class RingReturnTest : RealInterruptions.Journal {
    private val open = Open("event", "caller", 30, Kind.Incoming, true)
    private val selector = CallSelector().apply { accept(open) }
    private val offer = Offer.Choice("0", "1", null, 9000)
    private val key = Key(7, open, offer, 2)
    private var record = Receipt(key, Save(open, selector.call, null, 0))
    private var now = 0L
    private val mixes = mutableListOf<CallMix>()
    private val audio = CallAudio(VoicePath(), mixes::add)
    private val occurrence = CallOccurrence(true, "tone").also { check(audio.select(it)) }
    private val tone = CallMix("tone", true)
    private val inputs = mutableListOf<Input>()

    override fun selected() = record
    override fun replace(previous: Receipt, next: Receipt): Boolean {
        if (previous != record) return false
        record = next
        return true
    }

    private fun writer() = RealInterruptions(selector, {
        if (it == null) audio.pause(occurrence) else audio.resumeRing(occurrence)
    }) { id, input ->
        assertEquals(open.id, id)
        assertEquals(Status.Spent, record.status)
        assertEquals(CallMix(), mixes.last())
        inputs.add(input)
    }

    private fun pause() {
        val first = assertNotNull(writer().recover(key, record.frame, this) { now })
        assertTrue(first.gain())
        now += 4301
        first.loss()
        assertEquals(Status.Paused, record.status)
        assertEquals(4301, record.frame.activeMs)
    }

    private var onGain = {}
    private var onRead = {}
    private var skew = 0L

    private fun restore(
        opening: Open = open,
        prefix: Long = record.frame.activeMs,
    ): Pair<RingReturn, RealInterruptions.Visit> {
        val host = writer()
        val visit = assertNotNull(host.recover(key, record.frame, this) { now })
        val notices = (1..5).map { Notice(it, it != 4) }
        return RingReturn(notices, 80, Offer.CYCLE_MS, offer.durationMs, prefix, selector, opening, {
            onGain()
            visit.gain()
        }, {
            onRead()
            (record.frame.activeMs + skew).takeIf { visit.matches(host, key) }
        }, visit::loss) to visit
    }

    @Test fun recapFreezesTimeAndTheNewCycleUsesTheOldDeadline() {
        pause()
        val (view, visit) = restore()
        now += 259_200_000
        val recap = assertNotNull(view.recap)
        assertEquals(listOf(2, 3, 5), recap.ids)
        assertNull(view.dismiss(Recap(recap.ids)))
        assertNull(view.frame())
        assertEquals(listOf(tone, CallMix()), mixes)
        val start = assertNotNull(view.dismiss(recap))
        assertNull(view.dismiss(recap))
        assertEquals(listOf(tone, CallMix(), tone), mixes)
        assertEquals(CallLayer.Form.LOCK_INCOMING, start.layer.screen?.form)
        assertEquals(selector.call, start.layer.screen?.call)
        assertEquals(0L, start.live.toneOffsetMs)
        assertEquals(4699L, start.live.remaining.ring?.answerMs)
        now += 4698
        visit.sample()
        val last = assertNotNull(view.frame()).live
        assertEquals(1L, last.remaining.ring?.answerMs)
        assertEquals(1698L, last.toneOffsetMs)
        now++
        visit.sample(Control.Answer)
        assertNull(view.frame())
        assertEquals(listOf<Input>(Input.Timeout), inputs)
    }

    @Test fun secondDepartureResetsOnlyTheToneAndFencesTheOldView() {
        pause()
        val (first, stale) = restore()
        assertNotNull(first.dismiss(first.recap!!))
        now += 700
        first.stop()
        now += 259_200_000
        val (next, visit) = restore()
        val live = assertNotNull(next.dismiss(next.recap!!)).live
        assertEquals(0L, live.toneOffsetMs)
        assertEquals(3999L, live.remaining.ring?.answerMs)
        first.stop()
        stale.sample(Control.Decline)
        assertEquals(tone, mixes.last())
        now += 3998
        visit.sample(Control.Answer)
        assertEquals(listOf<Input>(Input.Choose("0")), inputs)
        assertEquals(8999L, record.frame.activeMs)
        assertNull(next.frame())
    }

    @Test fun twoEqualRecapsCannotBothClaimThePausedRevision() {
        pause()
        val (old, _) = restore()
        val (next, _) = restore()
        assertNotNull(next.dismiss(next.recap!!))
        assertNull(old.dismiss(old.recap!!))
        old.stop()
        assertNotNull(next.frame())
        assertEquals(listOf(tone, CallMix(), tone), mixes)
    }

    @Test fun exhaustedAndInvalidPrefixesCannotAskForFocus() {
        val paused = record
        onGain = { fail("Invalid prefix requested focus") }
        for (prefix in listOf(Long.MIN_VALUE, -1L, offer.durationMs, offer.durationMs + 1, Long.MAX_VALUE)) {
            val (view, _) = restore(prefix = prefix)
            assertNull(view.dismiss(view.recap!!))
            assertNull(view.recap)
            assertSame(paused, record)
        }
        assertTrue(mixes.isEmpty())
        onGain = {}
        val (fresh, _) = restore()
        val start = assertNotNull(fresh.dismiss(fresh.recap!!))
        assertEquals(offer.durationMs, start.live.remaining.ring?.answerMs)
        fresh.stop()
    }

    @Test fun lateReadingCannotRefillTheLastMillisecondAcrossAnotherPause() {
        pause()
        val (first, old) = restore()
        assertNotNull(first.dismiss(first.recap!!))
        now += 4698
        old.sample()
        assertEquals(1L, first.frame()?.live?.remaining?.ring?.answerMs)
        skew = -4698
        assertNull(first.frame())
        assertEquals(Status.Paused, record.status)
        assertEquals(8999L, record.frame.activeMs)
        skew = 0
        now += 259_200_000
        val (last, current) = restore()
        val live = assertNotNull(last.dismiss(last.recap!!)).live
        assertEquals(0L, live.toneOffsetMs)
        assertEquals(1L, live.remaining.ring?.answerMs)
        now++
        current.sample(Control.Answer)
        assertEquals(Status.Spent, record.status)
        assertEquals(9000L, record.frame.activeMs)
        assertEquals(listOf<Input>(Input.Timeout), inputs)
    }

    @Test fun sameContactAndIdAtAnotherStoryTimeCannotRestartAudio() {
        pause()
        val (view, _) = restore(open.copy(time = 31))
        val recap = view.recap!!
        assertNull(view.dismiss(recap))
        assertNull(view.dismiss(recap))
        assertEquals(Status.Paused, record.status)
        assertEquals(listOf(tone, CallMix()), mixes)
    }

    @Test fun replacementDuringRecapDoesNotConsumeTheNewOccurrence() {
        pause()
        val (view, _) = restore()
        record = record.copy(key = key.copy(occurrence = 8))
        assertNull(view.dismiss(view.recap!!))
        assertEquals(8L, record.key.occurrence)
        assertEquals(Status.Paused, record.status)
        assertEquals(listOf(tone, CallMix()), mixes)
        assertTrue(inputs.isEmpty())
    }

    @Test fun stoppingDuringTheClaimReleasesTheVisitOnce() {
        pause()
        val (view, _) = restore()
        val recap = view.recap!!
        onGain = {
            assertNull(view.dismiss(recap))
            view.stop()
        }
        assertNull(view.dismiss(recap))
        assertEquals(Status.Paused, record.status)
        assertEquals(listOf(tone, CallMix(), tone, CallMix()), mixes)
    }

    @Test fun stoppingDuringTheActiveReadCannotPublishALateFrame() {
        pause()
        val (view, _) = restore()
        onRead = {
            assertNull(view.frame())
            view.stop()
        }
        assertNull(view.dismiss(view.recap!!))
        assertEquals(Status.Paused, record.status)
        assertEquals(CallMix(), mixes.last())
    }

    @Test fun theFirstReadingMustMatchThePausedPrefixExactly() {
        pause()
        val (view, _) = restore()
        skew = 1
        assertNull(view.dismiss(view.recap!!))
        assertEquals(Status.Paused, record.status)
        assertEquals(CallMix(), mixes.last())
    }
}
