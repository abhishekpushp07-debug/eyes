package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.screen.*
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector
import studio.engine.session.CallState.*

internal class RealInterruptionsTest {
    private val open = Open("r", "a", 4, Kind.Incoming, staged = true)
    private val director = CallSelector().apply { accept(open) }
    private val audio = mutableListOf<RealInterruptions.Save?>()
    private val inputs = mutableListOf<Input>()
    private val host = RealInterruptions(director, audio::add) { _, action -> inputs.add(action) }
    private val choice = Offer.Choice("0", null, "1")

    @Test fun rejectedOfferDoesNotSpendTheRingButAReleasedGrantDoes() {
        assertNull(host.authorize(open, choice.copy(durationMs = 7000)))
        assertNull(host.authorize(open, choice.copy(message = "0")))
        assertNull(host.save)
        assertTrue(audio.isEmpty())
        val offer = choice.copy(durationMs = 9000)
        val grant = assertNotNull(host.authorize(open, offer))
        val first = assertNotNull(host.request(grant, host.save!!))
        first.gain()
        first.advance(3001)
        first.loss()
        val copies = List(2) { host.save!!.copy() }
        val fresh = assertNotNull(host.request(grant, copies.first()))
        fresh.gain()
        fresh.advance(5998)
        assertTrue(inputs.isEmpty())
        fresh.advance(1, Control.Answer)
        for (copy in copies) {
            assertNull(host.request(grant, copy))
            assertNull(host.authorize(open, offer))
        }
        assertEquals(listOf<Input>(Input.Timeout), inputs)
    }

    @Test fun sameOpeningDoesNotConferOwnershipAcrossWritersOrVisits() {
        val other = RealInterruptions(director, { true }) { _, _ -> fail() }
        val grant = assertNotNull(host.authorize(open, choice))
        val foreign = assertNotNull(other.authorize(open, choice.copy(durationMs = 6000)))
        val here = assertNotNull(host.request(grant, host.save!!))
        val there = assertNotNull(other.request(foreign, other.save!!))
        assertTrue(host.owns(grant, here))
        assertFalse(host.owns(foreign, here))
        assertFalse(host.owns(grant, there))
        assertFalse(host.owns(there))
        here.loss()
        val next = assertNotNull(host.request(grant, host.save!!))
        assertFalse(host.owns(grant, here))
        assertTrue(host.owns(grant, next))
        host.withdraw(grant)
        assertFalse(host.owns(next))
    }

    @Test fun waitingBudgetFreezesAcrossLossAndExactlyOneDeadlineWins() {
        val grant = assertNotNull(host.authorize(open, choice))
        val old = assertNotNull(host.request(grant, host.save!!))
        old.gain()
        old.advance(4300)
        old.loss()
        val saved = host.save!!.copy()
        assertEquals(Ringing("a"), saved.state)
        assertTrue(host.paused)
        assertNull(audio.last())
        old.advance(90000)
        assertEquals(saved, host.save)
        val resumed = assertNotNull(host.request(grant, saved))
        resumed.gain()
        resumed.gain()
        old.loss()
        old.gain()
        resumed.advance(13699)
        assertTrue(inputs.isEmpty())
        assertEquals(2, audio.count { it != null })
        resumed.advance(1, Control.Answer)
        resumed.advance(500)
        assertEquals(listOf<Input>(Input.Timeout), inputs)
        assertTrue(host.paused)
        assertNull(audio.last())
        repeat(2) { assertNull(host.request(grant, saved.copy())) }
    }

    @Test fun noGrantNoReplayEvenWhenTwoScreensAndTheSelectorStillShowTheRing() {
        val grant = assertNotNull(host.authorize(open, choice))
        val saved = host.save!!
        assertNull(host.request(null, saved))
        assertNull(host.request(RealInterruptions.Grant(grant.ring), saved))
        val request = assertNotNull(host.request(grant, saved))
        assertNull(host.request(grant, saved))
        request.gain()
        request.advance(17999, Control.Answer)
        repeat(2) {
            assertNull(host.request(grant, saved.copy()))
            assertNull(host.authorize(open, choice))
            request.advance(0, Control.Message)
        }
        assertEquals(listOf<Input>(Input.Choose("0")), inputs)
    }

    @Test fun ambiguousSubmissionRetiresBeforeReentry() {
        lateinit var writer: RealInterruptions
        writer = RealInterruptions(director, audio::add) { _, action ->
            inputs.add(action)
            assertTrue(writer.paused)
            assertNull(writer.authorize(open, choice))
            error("acknowledgment unavailable")
        }
        val grant = assertNotNull(writer.authorize(open, choice))
        val saved = writer.save!!
        val focus = assertNotNull(writer.request(grant, saved))
        focus.gain()
        val reply = assertNotNull(focus.advance(1, Control.Message))
        assertTrue(inputs.isEmpty())
        assertFailsWith<IllegalStateException> { reply.confirm(0) }
        reply.confirm(1)
        focus.gain()
        focus.advance(18000)
        assertNull(writer.request(grant, saved))
        assertEquals(listOf<Input>(Input.Choose("1")), inputs)
    }

    @Test fun backgroundRetiresOnlyTheSheetAndResumingRequiresAFreshConfirmation() {
        val grant = assertNotNull(host.authorize(open, choice))
        val first = assertNotNull(host.request(grant, host.save!!))
        first.gain()
        val old = assertNotNull(first.advance(4300, Control.Message))
        assertEquals("1", old.option)
        first.loss()
        old.confirm(90000)
        assertTrue(inputs.isEmpty())
        val saved = host.save!!.copy()
        assertEquals(4300L, saved.activeMs)
        assertNull(host.authorize(open, choice))
        val resumed = assertNotNull(host.request(grant, saved))
        resumed.gain()
        val fresh = assertNotNull(resumed.advance(100, Control.Message))
        old.confirm(Long.MAX_VALUE)
        old.cancel()
        assertEquals(4400L, host.save?.activeMs)
        assertTrue(inputs.isEmpty())
        fresh.confirm(13599)
        fresh.confirm(0)
        assertEquals(listOf<Input>(Input.Choose("1")), inputs)
        assertTrue(host.paused)
        assertNull(audio.last())
    }

    @Test fun reopeningAndOtherButtonsDoNotBypassTheSheetOrExtendTheDeadline() {
        val grant = assertNotNull(host.authorize(open, choice))
        val focus = assertNotNull(host.request(grant, host.save!!))
        focus.gain()
        val old = assertNotNull(focus.advance(10, Control.Message))
        old.cancel()
        val current = assertNotNull(focus.advance(10, Control.Message))
        old.confirm(18000)
        old.cancel()
        current.confirm(-1)
        assertNull(focus.advance(10, Control.Message))
        focus.advance(10, Control.Answer)
        assertEquals(40L, host.save?.activeMs)
        assertTrue(inputs.isEmpty())
        current.confirm(17960)
        current.confirm(0)
        assertEquals(listOf<Input>(Input.Timeout), inputs)
        assertNull(audio.last())
    }

    @Test fun missingMessageRoleCannotChooseTheAnswerOrSuppressTimeout() {
        val grant = assertNotNull(host.authorize(open, choice.copy(message = null)))
        val focus = assertNotNull(host.request(grant, host.save!!))
        focus.gain()
        assertNull(focus.advance(17999, Control.Message))
        assertTrue(inputs.isEmpty())
        assertNull(focus.advance(1, Control.Message))
        assertEquals(listOf<Input>(Input.Timeout), inputs)
    }

    @Test fun sameContactReplacementRetiresAnOpenSheetBeforeConfirmation() {
        val grant = assertNotNull(host.authorize(open, choice))
        val focus = assertNotNull(host.request(grant, host.save!!))
        focus.gain()
        val reply = assertNotNull(focus.advance(1, Control.Message))
        director.accept(Resolve(open.id, Kind.Missed))
        val next = open.copy(id = "another")
        director.accept(next)
        reply.confirm(1)
        assertTrue(host.paused)
        assertNull(audio.last())
        assertTrue(inputs.isEmpty())
        assertNotNull(host.authorize(next, choice))
    }

    @Test fun failedSilenceHoldsEvenAnExplicitlyConfirmedReply() {
        val writer = RealInterruptions(director, { it != null }) { _, _ -> fail() }
        val grant = assertNotNull(writer.authorize(open, choice))
        val saved = writer.save!!
        val focus = assertNotNull(writer.request(grant, saved))
        focus.gain()
        val reply = assertNotNull(focus.advance(1, Control.Message))
        reply.confirm(1)
        assertTrue(writer.paused)
        assertNull(writer.request(grant, saved))
        reply.confirm(1)
    }

    @Test fun connectedResumesOnTheRevealedLineWithoutAdvancingDuringLoss() {
        director.accept(Answer(open.id))
        director.accept(Position(open.id, 400, "p"))
        val grant = assertNotNull(host.authorize(open, lineId = "L2"))
        val old = assertNotNull(host.request(grant, host.save!!))
        old.gain()
        old.advance(90)
        old.loss()
        old.advance(7000)
        val saved = host.save!!.copy()
        assertNull(host.request(grant, saved.copy(lineId = "L1")))
        val next = assertNotNull(host.request(grant, saved))
        next.gain()
        assertEquals("L2", audio.last()?.lineId)
        assertEquals(Connected("a", 490, "p"), audio.last()?.state)
        next.advance(10)
        assertEquals(Connected("a", 500, "p"), director.call)
        val previous = host.save!!
        assertTrue(host.reveal(grant, previous, "L3", "q"))
        assertTrue(host.paused)
        assertNull(host.request(grant, previous))
        val last = assertNotNull(host.request(grant, host.save!!))
        last.gain()
        next.gain()
        next.advance(300)
        assertFalse(host.reveal(grant, previous, "L4", "z"))
        assertEquals("L3", audio.last()?.lineId)
        assertEquals(Connected("a", 500, "q"), director.call)
        director.accept(Finish(open.id, 1))
        last.advance(1)
        assertTrue(host.paused)
        assertNull(audio.last())
    }

    @Test fun outgoingLossBeforeGainAndFailedGainNeverStartTheClock() {
        val out = Open("d", "a", 4, Kind.Outgoing)
        val selected = CallSelector().apply { accept(out) }
        var available = false
        val writer = RealInterruptions(selected, { available }) { _, _ -> fail() }
        val grant = assertNotNull(writer.authorize(out))
        val saved = writer.save!!
        val cancelled = assertNotNull(writer.request(grant, saved))
        cancelled.loss()
        val rejected = assertNotNull(writer.request(grant, saved))
        rejected.gain()
        available = true
        cancelled.gain()
        rejected.gain()
        rejected.advance(300)
        assertEquals(saved, writer.save)
        val focus = assertNotNull(writer.request(grant, saved))
        focus.gain()
        focus.advance(500)
        focus.loss()
        assertEquals(500L, writer.save?.activeMs)
        assertNull(writer.request(grant, saved))
        assertEquals(Dialing("a"), writer.save?.state)
    }

    @Test fun replacedOccurrenceCannotSoundOrChooseEvenForTheSameContact() {
        val grant = assertNotNull(host.authorize(open, choice))
        val pending = assertNotNull(host.request(grant, host.save!!))
        director.accept(Resolve("r", Kind.Missed))
        director.accept(open.copy(id = "other"))
        pending.gain()
        pending.advance(1, Control.Answer)
        assertTrue(host.paused)
        assertTrue(inputs.isEmpty())
        assertTrue(audio.isEmpty())
    }

    @Test fun unconfirmedSilenceHoldsTheEntireSessionIncludingTheNextCall() {
        val writer = RealInterruptions(director, { it != null }) { _, _ -> fail() }
        val grant = assertNotNull(writer.authorize(open, choice))
        val saved = writer.save!!
        val focus = assertNotNull(writer.request(grant, saved))
        focus.gain()
        focus.loss()
        assertNull(writer.request(grant, saved))
        assertTrue(writer.paused)
        director.accept(Resolve(open.id, Kind.Declined))
        val next = open.copy(id = "next")
        director.accept(next)
        assertNull(writer.authorize(next, choice))
    }

    private val key = RealInterruptions.Key(5, open, Offer.Choice("2", null, "0", 9000), 1)
    private val savedRing = RealInterruptions.Save(open, Ringing("a"), null, 3200)
    private var now = 123L
    private var stored = RealInterruptions.Receipt(key, savedRing)
    private var available = true
    private var afterWrite: () -> Unit = {}
    private val journal = object : RealInterruptions.Journal {
        override fun selected() = stored.takeIf { available }
        override fun replace(previous: RealInterruptions.Receipt, next: RealInterruptions.Receipt): Boolean {
            if (!available || previous != stored) return false
            stored = next
            afterWrite()
            return true
        }
    }

    @Test fun replacedClaimCannotPlayEvenWhenBothOpeningsAreIdentical() {
        val replacement = stored.copy(key = key.copy(occurrence = 6), revision = 2)
        val visit = assertNotNull(host.recover(key, savedRing, journal) { now })
        afterWrite = { stored = replacement }
        assertFalse(visit.gain())
        assertFalse(visit.gain())
        visit.sample(Control.Answer)
        assertTrue(audio.isEmpty())
        assertTrue(inputs.isEmpty())
        assertTrue(host.paused)
        assertEquals(replacement, stored)
    }

    @Test fun replacementDuringAudioStartStopsTheOldFocusWithoutCheckpointingOverTheNewCall() {
        val replacement = stored.copy(key = key.copy(occurrence = 6), revision = 2)
        val writer = RealInterruptions(director, { frame ->
            if (frame != null) stored = replacement
            audio.add(frame)
        }) { _, _ -> fail() }
        val visit = assertNotNull(writer.recover(key, savedRing, journal) { now })
        assertFalse(visit.gain())
        visit.loss()
        assertTrue(writer.paused)
        assertEquals(listOf(savedRing, null), audio)
        assertEquals(replacement, stored)
    }

    @Test fun changedSpentRevisionOrLostSelectionCannotSubmitAnswerOrTimeout() {
        for (missing in listOf(true, false)) for (elapsed in 8999L..9000L) {
            available = true
            stored = RealInterruptions.Receipt(key, savedRing)
            afterWrite = {
                if (stored.status == RealInterruptions.Status.Spent) {
                    if (missing) available = false else stored = stored.copy(revision = stored.revision + 1)
                }
            }
            val writer = RealInterruptions(director, audio::add) { _, _ -> fail() }
            val visit = assertNotNull(writer.recover(key, savedRing, journal) { now })
            assertTrue(visit.gain())
            now += elapsed - savedRing.activeMs
            repeat(2) { visit.sample(Control.Answer) }
            assertEquals(RealInterruptions.Status.Spent, stored.status)
            assertEquals(elapsed, stored.frame.activeMs)
            assertTrue(writer.paused)
            assertNull(audio.last())
        }
    }

    @Test fun freshWritersCannotStealFocusOrChangeTheAuthorizedDeadline() {
        assertNull(host.recover(null, savedRing, journal) { now })
        assertNull(host.recover(key.copy(occurrence = 6), savedRing, journal) { now })
        assertNull(host.recover(key.copy(offer = choice), savedRing, journal) { now })
        assertNull(host.recover(key, savedRing.copy(activeMs = 0), journal) { now })
        available = false
        assertNull(host.recover(key, savedRing, journal) { now })
        available = true
        val other = RealInterruptions(director, { fail() }) { _, _ -> fail() }
        val cancelled = RealInterruptions(director, { fail() }) { _, _ -> fail() }
        val pending = assertNotNull(cancelled.recover(key, savedRing, journal) { now })
        pending.loss()
        assertFalse(pending.gain())
        val stale = assertNotNull(other.recover(key, savedRing.copy(), journal) { now })
        val owner = assertNotNull(host.recover(key, savedRing.copy(), journal) { now })
        assertTrue(owner.gain())
        assertFalse(stale.gain())
        now += 5799
        owner.sample()
        assertTrue(inputs.isEmpty())
        now++
        owner.sample(Control.Answer)
        assertEquals(listOf<Input>(Input.Timeout), inputs)
    }

    @Test fun disappearingReceiptAndClockRegressionBothHold() {
        for (missing in listOf(true, false)) {
            available = true
            stored = RealInterruptions.Receipt(key, savedRing)
            val writer = RealInterruptions(director, audio::add) { _, _ -> fail() }
            val visit = assertNotNull(writer.recover(key, savedRing, journal) { now })
            assertTrue(visit.gain())
            if (missing) available = false else now--
            visit.sample(Control.Answer)
            assertTrue(writer.paused)
            assertNull(audio.last())
            assertEquals(RealInterruptions.Status.Active, stored.status)
        }
    }

    @Test fun connectedRestoreResumesOnlyTheSelectedLineAndSpeaker() {
        director.accept(Answer(open.id))
        director.accept(Position(open.id, 850, "s"))
        val saved = RealInterruptions.Save(open, director.call, "L2", 350)
        val connected = RealInterruptions.Key(6, open, null)
        stored = RealInterruptions.Receipt(connected, saved)
        assertNull(host.recover(connected, saved.copy(lineId = "L1"), journal) { now })
        val visit = assertNotNull(host.recover(connected, saved, journal) { now })
        assertTrue(visit.gain())
        assertEquals(saved, audio.last())
        now += 50
        visit.loss()
        assertEquals(Connected("a", 900, "s"), stored.frame.state)
        assertEquals(400L, stored.frame.activeMs)
        assertEquals("L2", stored.frame.lineId)
        assertEquals(RealInterruptions.Status.Paused, stored.status)
    }

    private var death: RealInterruptions.Receipt? = null
    private val authority = object : RealInterruptions.DeathJournal, RealInterruptions.Journal by journal {
        override fun confirmedStopped() = death
    }

    @Test fun killedWithSheetOpenRestartsOnlyOnceAndKeepsTheRemainingBudget() {
        val dead = assertNotNull(host.recover(key, savedRing, journal) { now })
        assertTrue(dead.gain())
        now += 1800
        assertEquals("0", dead.sample(Control.Message))
        val copies = List(2) { stored.frame.copy() }
        fun restart(frame: RealInterruptions.Save) =
            RealInterruptions(director, audio::add) { _, action -> inputs.add(action) }
                .recoverAfterDeath(key, frame, authority) { now }
        assertNull(restart(copies.first()))
        death = stored.copy(revision = stored.revision - 1)
        assertNull(restart(copies.first()))
        death = stored.copy(key = key.copy(occurrence = 99))
        assertNull(restart(copies.first()))
        // The external supervisor has now terminated the process and silenced its mix.
        audio.clear()
        death = stored.copy()
        assertNull(restart(savedRing))
        now += 80000
        val (winner, rival) = copies.map { assertNotNull(restart(it)) }
        assertTrue(winner.gain())
        assertFalse(winner.gain())
        assertFalse(rival.gain())
        assertNull(restart(copies.first()))
        assertEquals(copies.first(), audio.single())
        winner.confirm()
        now += 3999
        winner.sample()
        assertTrue(inputs.isEmpty())
        now++
        winner.sample(Control.Answer)
        assertEquals(listOf<Input>(Input.Timeout), inputs)
        assertEquals(RealInterruptions.Status.Spent, stored.status)
        assertEquals(9000L, stored.frame.activeMs)
        for (copy in copies) assertNull(restart(copy))
        death = stored
        assertNull(restart(copies.last()))
    }

    @Test fun successorCannotClaimAfterSelectionChangedBetweenPreparationAndFocus() {
        stored = stored.copy(revision = 4, status = RealInterruptions.Status.Active)
        death = stored
        val pending = assertNotNull(host.recoverAfterDeath(key, savedRing, authority) { now })
        stored = stored.copy(key = key.copy(occurrence = 8))
        assertFalse(pending.gain())
        assertTrue(audio.isEmpty())
        assertEquals(4L, stored.revision)
    }

    @Test fun killedConnectedSegmentResumesCommittedLineWithoutCountingDowntime() {
        director.accept(Answer(open.id))
        director.accept(Position(open.id, 900, "speaker"))
        val frame = RealInterruptions.Save(open, director.call, "line", 400)
        val segment = RealInterruptions.Key(7, open, null)
        stored = RealInterruptions.Receipt(segment, frame, 3, RealInterruptions.Status.Active)
        death = stored.copy()
        assertNull(host.recoverAfterDeath(segment, frame.copy(lineId = "older"), authority) { now })
        val visit = assertNotNull(host.recoverAfterDeath(segment, frame, authority) { now })
        now += 360000
        assertTrue(visit.gain())
        assertEquals(frame, audio.single())
        now += 100
        visit.loss()
        assertEquals(Connected("a", 1000, "speaker"), stored.frame.state)
        assertEquals(500L, stored.frame.activeMs)
        assertEquals("line", stored.frame.lineId)
        assertEquals(RealInterruptions.Status.Paused, stored.status)
    }

    @Test fun onlyTheSelectedActiveVisitMaySupplyActions() {
        val other = RealInterruptions(director, { fail() }) { _, _ -> fail() }
        val visit = assertNotNull(host.recover(key, savedRing, journal) { now })
        assertFalse(visit.matches(host, key))
        assertTrue(visit.gain())
        assertTrue(visit.matches(host, key.copy()))
        assertFalse(visit.matches(other, key))
        assertFalse(visit.matches(host, key.copy(occurrence = 6)))
        assertFalse(visit.matches(host, key.copy(offer = choice)))
        stored = stored.copy(revision = stored.revision + 1)
        assertFalse(visit.matches(host, key))
        visit.sample(Control.Answer)
        assertTrue(host.paused)
        assertTrue(inputs.isEmpty())
    }

    @Test fun cancelCommitsElapsedTimeAndReopeningGetsANewIdentity() {
        var samples = 0
        val visit = assertNotNull(host.recover(key, savedRing, journal) {
            samples++
            now
        })
        assertTrue(visit.gain())
        assertEquals("0", visit.sample(Control.Message))
        val first = assertNotNull(visit.reply)
        assertFalse(first is RealInterruptions.Focus.Reply)
        now += 5799
        visit.cancel()
        assertEquals(3, samples)
        assertEquals(8999L, stored.frame.activeMs)
        assertNull(visit.reply)
        visit.confirm()
        visit.cancel()
        assertEquals(3, samples)
        assertTrue(inputs.isEmpty())
        assertEquals("0", visit.sample(Control.Message))
        assertNotSame(first, assertNotNull(visit.reply))
        visit.confirm()
        assertEquals(listOf<Input>(Input.Choose("0")), inputs)
        assertNull(visit.reply)
        assertFalse(visit.matches(host, key))
    }

    @Test fun cancelAtTheDeadlineCannotDismissTimeoutOrRestoreEitherSave() {
        val visit = assertNotNull(host.recover(key, savedRing, journal) { now })
        assertTrue(visit.gain())
        visit.sample(Control.Message)
        now += 5800
        visit.cancel()
        visit.confirm()
        assertEquals(listOf<Input>(Input.Timeout), inputs)
        assertEquals(RealInterruptions.Status.Spent, stored.status)
        assertEquals(9000L, stored.frame.activeMs)
        repeat(2) {
            val fresh = RealInterruptions(director, { fail() }) { _, _ -> fail() }
            assertNull(fresh.recover(key, savedRing.copy(), journal) { now })
        }
    }

    @Test fun finalPressAndConfirmationCommitTheLastIntervalBeforeDispatch() {
        for (control in listOf(Control.Answer, Control.Message)) for (elapsed in 8999L..9000L) {
            val occurrence = key.copy(occurrence = 3 * elapsed + control.ordinal)
            stored = RealInterruptions.Receipt(occurrence, savedRing)
            val copies = List(2) { savedRing.copy() }
            val writer = RealInterruptions(director, audio::add) { id, input ->
                assertEquals(open.id, id)
                assertNull(audio.last())
                assertEquals(RealInterruptions.Status.Spent, stored.status)
                assertEquals(occurrence, stored.key)
                assertEquals(savedRing.copy(activeMs = elapsed), stored.frame)
                inputs.add(input)
            }
            var samples = 0
            val visit = assertNotNull(writer.recover(occurrence, savedRing, journal) {
                samples++
                now
            })
            assertTrue(visit.gain())
            if (control == Control.Message) assertEquals("0", visit.sample(control))
            now += elapsed - savedRing.activeMs
            if (control == Control.Message) visit.confirm() else visit.sample(control)
            visit.confirm()
            visit.sample(Control.Answer)
            assertEquals(if (control == Control.Message) 3 else 2, samples)
            val expected = when {
                elapsed == 9000L -> Input.Timeout
                control == Control.Message -> Input.Choose("0")
                else -> Input.Choose("2")
            }
            assertEquals(listOf(expected), inputs)
            inputs.clear()
            for (copy in copies) {
                val restored = CallSelector().apply { accept(open) }
                val fresh = RealInterruptions(restored, { fail() }) { _, _ -> fail() }
                assertNull(fresh.recover(occurrence, copy, journal) { now })
            }
        }
    }

    @Test fun failedSilenceOrChangedOptionDuringStopCannotReleaseAConfirmedMessage() {
        for (silent in listOf(false, true)) {
            stored = RealInterruptions.Receipt(key, savedRing)
            val writer = RealInterruptions(director, { frame ->
                if (frame == null && silent) {
                    stored = stored.copy(key = key.copy(offer = Offer.Choice("0", null, "2", 9000)))
                }
                frame != null || silent
            }) { _, _ -> fail() }
            val visit = assertNotNull(writer.recover(key, savedRing, journal) { now })
            assertTrue(visit.gain())
            assertEquals("0", visit.sample(Control.Message))
            now += 5799
            visit.confirm()
            visit.confirm()
            assertTrue(writer.paused)
            assertEquals(RealInterruptions.Status.Active, stored.status)
            assertEquals(savedRing, stored.frame)
        }
    }

    @Test fun linePauseReturnsOnlyTheAcknowledgedSilentRevision() {
        director.accept(Answer(open.id))
        director.accept(Position(open.id, 850, "s"))
        val frame = RealInterruptions.Save(open, director.call, "L2", 350)
        val segment = RealInterruptions.Key(6, open, null)
        stored = RealInterruptions.Receipt(segment, frame)
        val visit = assertNotNull(host.recover(segment, frame, journal) { now })
        assertTrue(visit.gain())
        now += 150
        assertNull(visit.pauseConnected(host, segment.copy(occurrence = 7)))
        afterWrite = { assertNull(audio.last()) }
        val paused = assertNotNull(visit.pauseConnected(host, segment))
        assertEquals(RealInterruptions.Receipt(segment, frame.copy(state = Connected("a", 1000, "s"),
            activeMs = 500), 2), paused)
        assertEquals(stored, paused)
        assertNull(visit.pauseConnected(host, segment))
        assertFalse(visit.finishConnected(host, segment))
        assertEquals(listOf(frame, null), audio)
    }

    @Test fun unconfirmedSilenceOrLostPauseAcknowledgementCannotAuthorizeAnotherLine() {
        director.accept(Answer(open.id))
        val frame = RealInterruptions.Save(open, director.call, "L", 0)
        val segment = RealInterruptions.Key(6, open, null)
        for (silent in listOf(false, true)) {
            stored = RealInterruptions.Receipt(segment, frame)
            val writer = RealInterruptions(director, { it != null || silent }) { _, _ -> fail() }
            val uncertain = object : RealInterruptions.Journal by journal {
                override fun replace(previous: RealInterruptions.Receipt, next: RealInterruptions.Receipt) =
                    journal.replace(previous, next) && next.status != RealInterruptions.Status.Paused
            }
            val visit = assertNotNull(writer.recover(segment, frame, uncertain) { now })
            assertTrue(visit.gain())
            assertNull(visit.pauseConnected(writer, segment))
            assertEquals(if (silent) RealInterruptions.Status.Paused else RealInterruptions.Status.Active, stored.status)
            assertNull(visit.pauseConnected(writer, segment))
            assertTrue(writer.paused)
        }
    }

    @Test fun connectedEndRequiresTheSelectedOwnerAndCommitsFinalTimeAfterSilence() {
        director.accept(Answer(open.id))
        director.accept(Position(open.id, 850, "s"))
        val frame = RealInterruptions.Save(open, director.call, "L2", 350)
        val segment = RealInterruptions.Key(6, open, null)
        stored = RealInterruptions.Receipt(segment, frame)
        val other = RealInterruptions(director, { fail() }) { _, _ -> fail() }
        var samples = 0
        val visit = assertNotNull(host.recover(segment, frame, journal) {
            samples++
            now
        })
        assertTrue(host.owns(director))
        assertFalse(host.owns(CallSelector()))
        assertTrue(visit.gain())
        now += 150
        assertFalse(visit.finishConnected(other, segment))
        assertFalse(visit.finishConnected(host, segment.copy(occurrence = 5)))
        assertTrue(visit.finishConnected(host, segment))
        assertFalse(visit.finishConnected(host, segment))
        assertEquals(2, samples)
        assertEquals(listOf(frame, null), audio)
        assertEquals(RealInterruptions.Status.Spent, stored.status)
        assertEquals(2L, stored.revision)
        assertEquals(frame.copy(state = Connected("a", 1000, "s"), activeMs = 500), stored.frame)
        for (copy in listOf(frame, stored.frame)) assertNull(other.recover(segment, copy, journal) { now })
    }

    @Test fun silenceFailureOrLostTerminalReceiptCannotPermitEnd() {
        director.accept(Answer(open.id))
        val frame = RealInterruptions.Save(open, director.call, null, 0)
        val segment = RealInterruptions.Key(6, open, null)
        for (silent in listOf(false, true)) {
            available = true
            stored = RealInterruptions.Receipt(segment, frame)
            val writer = RealInterruptions(director, {
                if (it == null && silent) available = false
                it != null || silent
            }) { _, _ -> fail() }
            val visit = assertNotNull(writer.recover(segment, frame, journal) { now })
            assertTrue(visit.gain())
            assertFalse(visit.finishConnected(writer, segment))
            available = true
            assertFalse(visit.finishConnected(writer, segment))
            assertTrue(writer.paused)
            assertEquals(RealInterruptions.Status.Active, stored.status)
        }
    }
}
