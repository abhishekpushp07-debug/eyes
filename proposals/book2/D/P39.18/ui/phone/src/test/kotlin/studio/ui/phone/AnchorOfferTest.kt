package studio.ui.phone

import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.*
import studio.engine.director.AnchorWait
import studio.engine.director.GateControl
import studio.engine.director.GateControl.Result
import studio.ui.phone.lock.AnchorOffer
import studio.ui.phone.lock.AnchorOffer.Action
import studio.ui.phone.lock.AnchorOffer.Intent
import studio.ui.phone.lock.AnchorOffer.Outcome
import studio.ui.phone.lock.AnchorOffer.Transition
import studio.ui.phone.lock.AnchorOffer.Visit

class AnchorOfferTest {
    private val words = object : AnchorOffer.Lexicon {
        override fun until(minute: Int) = "until-$minute"
        override fun tonight(minute: Int) = "tonight-$minute"
        override fun onlyTonight(minute: Int, notificationsAllowed: Boolean) =
            if (notificationsAllowed) "once-$minute" else "silent-$minute"
        override val now = "now"
    }

    private val due = Instant.parse("2026-01-02T22:19:00Z").toEpochMilli()
    private var now = due - 3_600_000
    private var elapsed = 10L
    private var allowed = true
    private var selected: AnchorWait.Visit? = null
    private var projected: Visit? = null
    private val bound = AnchorWait.Anchor(5, 1339, 8)
    private val revealed = mutableListOf<Int>()
    private val requests = mutableListOf<AnchorWait.Record>()
    private val inputs = mutableListOf<Intent>()
    private var fail = false
    private var reenter: () -> Unit = {}
    private val writer = AnchorWait(
        41, bound, { selected }, { now }, { ZoneOffset.UTC },
        { start, end, clock -> minOf(end, clock + (end - start)) }, { true },
    ) {
        revealed += bound.beforeLine
        if (fail) error("lost reply")
    }
    private val initial = AnchorWait.Visit(writer).also { selected = it }

    private val ui = AnchorOffer(
        { projected?.takeIf { writer.offer != null } }, words, { elapsed }, 250, { allowed },
    ) { visit, intent ->
        assertSame(projected, visit)
        inputs += intent
        reenter()
        val active = assertNotNull(selected)
        if (intent == Intent.Close) {
            writer.close(active)
            Outcome.Closed
        } else {
            val answer = if (intent is Intent.Wait) AnchorWait.Answer.Wait else AnchorWait.Answer.Now
            when (writer.answer(active, answer)) {
                Result.Held -> Outcome.Held
                Result.Released -> Outcome.Continued
                Result.Waiting -> {
                    val record = assertNotNull(writer.record)
                    if (intent == Intent.Wait(true) && allowed) requests += record
                    Outcome.TitlePage(record.untilEpochMs)
                }
            }
        }
    }

    private fun sleep(first: Boolean = true, cut: Boolean = false): AnchorOffer.Lock {
        assertEquals(Result.Waiting, writer.reach(initial, 5, live = true, storyHours = true))
        projected = Visit("14:11", assertNotNull(writer.offer).minute, first, cut)
        return assertNotNull(ui.observe())
    }

    private fun ready(): AnchorOffer.Lock {
        elapsed += 250
        return assertNotNull(ui.observe())
    }

    @Test fun firstOfferKeepsStoryClockAndUsesTheBoundMinuteAfterOneBreath() {
        val quiet = sleep()
        assertEquals("14:11", quiet.storyClock)
        assertEquals(Transition.Sleep, quiet.transition)
        assertNull(quiet.choices)
        elapsed += 249
        assertSame(quiet, ui.observe())
        assertEquals(Outcome.Held, ui.choose(quiet, Action.Now))
        elapsed++
        val shown = assertNotNull(ui.observe())
        assertSame(shown, ui.observe())
        assertEquals("14:11", shown.storyClock)
        assertEquals(AnchorOffer.Choices("until-1339", "once-1339", "tonight-1339", "now"), shown.choices)
        assertEquals(Outcome.Held, ui.close(quiet))
        assertTrue(inputs.isEmpty())
    }

    @Test fun laterOfferCutsToLockAndNowContinuesAtAnchorOnce() {
        assertEquals(Transition.Cut, sleep(first = false, cut = true).transition)
        val shown = ready()
        assertNull(assertNotNull(shown.choices).explanation)
        reenter = {
            assertNull(ui.observe())
            assertEquals(Outcome.Held, ui.choose(shown, Action.Tonight))
        }
        assertEquals(Outcome.Continued, ui.choose(shown, Action.Now))
        assertEquals(Outcome.Held, ui.choose(shown, Action.Now))
        assertEquals(listOf<Intent>(Intent.Now), inputs)
        assertEquals(listOf(5), revealed)
        assertNull(writer.record)
        assertTrue(requests.isEmpty())
    }

    @Test fun tonightReturnsTheCommittedHourAndRequestsOnlyTheBoundNotification() {
        sleep()
        val shown = ready()
        assertEquals(Outcome.TitlePage(due), ui.choose(shown, Action.Tonight))
        assertEquals(Outcome.Held, ui.choose(shown, Action.Tonight))
        assertEquals(listOf<Intent>(Intent.Wait(true)), inputs)
        assertEquals(listOf(AnchorWait.Record(41, 8, due)), requests)
        assertTrue(revealed.isEmpty())
        now = due
        assertEquals(Result.Released, writer.resume(initial))
        assertEquals(listOf(5), revealed)
    }

    @Test fun denialAndRevocationStillAllowWaitingWithoutANotifier() {
        for (before in listOf(false, true)) with(AnchorOfferTest()) {
            allowed = before
            sleep()
            val shown = ready()
            if (!before) assertEquals("silent-1339", shown.choices?.explanation)
            allowed = false
            assertEquals(Outcome.TitlePage(due), ui.choose(shown, Action.Tonight))
            assertEquals(listOf<Intent>(Intent.Wait(false)), inputs)
            assertTrue(requests.isEmpty())
            assertTrue(revealed.isEmpty())
        }
    }

    @Test fun graceAtTapContinuesWithoutRequestOrTitleRow() {
        sleep()
        val shown = ready()
        now = due + 1
        assertEquals(Outcome.Continued, ui.choose(shown, Action.Tonight))
        assertNull(writer.record)
        assertTrue(requests.isEmpty())
        assertEquals(listOf(5), revealed)
    }

    @Test fun closeBeforeTheBreathLeavesNoGateAndContinuesOnFreshOpen() {
        val quiet = sleep()
        assertEquals(Outcome.Closed, ui.close(quiet))
        assertNull(writer.record)
        assertTrue(revealed.isEmpty())
        val fresh = AnchorWait.Visit(writer).also { selected = it }
        assertEquals(Result.Released, writer.resume(fresh))
        assertEquals(listOf(5), revealed)
    }

    @Test fun anIdenticalNewProjectionRejectsOldActionsAndAnUnknownSelectionHolds() {
        sleep()
        val old = ready()
        projected = Visit("14:11", bound.minute, true, false)
        assertEquals(Outcome.Held, ui.choose(old, Action.Now))
        assertNull(assertNotNull(ui.observe()).choices)
        val fresh = ready()
        assertEquals(old.choices, fresh.choices)
        assertEquals(Outcome.Held, ui.close(old))
        selected = null
        assertEquals(Outcome.Held, ui.choose(fresh, Action.Tonight))
        assertNull(ui.observe())
        assertTrue(inputs.isEmpty())
        assertTrue(revealed.isEmpty())
        assertNull(writer.saved)
    }

    @Test fun twoRolledBackGatesCannotAuthorizeASecondReleaseOrNotification() {
        sleep()
        val shown = ready()
        assertEquals(Outcome.TitlePage(due), ui.choose(shown, Action.Tonight))
        val copies = List(2) { assertNotNull(writer.saved).copy() }
        selected = null
        assertEquals(Result.Held, writer.resume(initial, GateControl.OpenNow))
        assertEquals(copies.first(), writer.saved)
        assertTrue(revealed.isEmpty())
        for ((index, copy) in copies.withIndex()) {
            assertEquals(GateControl.Saved(41, GateControl.SetGate(due, GateControl.Reason.StoryHour)), copy)
            val fresh = AnchorWait.Visit(writer).also { selected = it }
            assertNull(ui.observe())
            assertEquals(Outcome.Held, ui.choose(shown, Action.Now))
            assertEquals(Result.Held, writer.resume(initial, GateControl.OpenNow))
            val expected = if (index == 0) Result.Released else Result.Held
            assertEquals(expected, writer.resume(fresh, GateControl.OpenNow))
        }
        assertEquals(listOf(5), revealed)
        assertEquals(listOf(AnchorWait.Record(41, 8, due)), requests)
    }

    @Test fun aLostReplyIsNeverRetriedOnEitherFreshVisit() {
        sleep()
        val shown = ready()
        fail = true
        assertFailsWith<IllegalStateException> { ui.choose(shown, Action.Now) }
        repeat(2) {
            val fresh = AnchorWait.Visit(writer).also { selected = it }
            assertEquals(Outcome.Held, ui.choose(shown, Action.Now))
            assertEquals(Result.Held, writer.resume(fresh))
        }
        assertEquals(listOf<Intent>(Intent.Now), inputs)
        assertEquals(listOf(5), revealed)
    }
}
