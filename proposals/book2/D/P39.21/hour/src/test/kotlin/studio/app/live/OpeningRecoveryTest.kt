package studio.app.live

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset.UTC
import kotlin.test.*
import studio.app.live.ArrivalCoordinator.*
import studio.app.live.OwnPaceCleanup.Dispatch
import studio.app.live.OwnPaceCleanup.Owner
import studio.app.live.OwnPaceCleanup.Reading
import studio.app.live.OwnPaceCleanup.Registration
import studio.app.live.OwnPaceCleanup.Slot
import studio.engine.director.GateControl
import studio.engine.director.GateControl.Result
import studio.engine.session.EpisodeHandover
import studio.engine.syntheticHandovers
import studio.engine.world.EpisodeKey
import studio.services.core.access.*
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
import studio.ui.hub.live.ChoiceCadence
import studio.ui.hub.live.LiveSettings
import studio.ui.hub.live.LiveSettings.HourEdit
import studio.ui.hub.live.LiveSettings.OwnEdit
import studio.ui.hub.live.LiveSettings.Receipt as Preference
import studio.ui.hub.live.LiveSettings.Selection
import studio.ui.hub.live.NotificationPermission

class OpeningRecoveryTest {
    private val handover: EpisodeHandover.Available = syntheticHandovers().first() as EpisodeHandover.Available
    private val target: EpisodeKey = handover.key
    private val start = Instant.parse("2026-01-01T18:00:00Z").toEpochMilli()
    private val original = LocalTime.of(8, 30)
    private val early = LocalTime.of(7, 15)
    private val late = LocalTime.of(9, 30)
    private val cadence = ChoiceCadence(true, Pace.Live, original, LocalTime.of(22, 0), LocalTime.of(7, 0))
    private fun end(time: LocalTime) = CadenceMath.nextOpen(start, UTC, time, LocalTime.MIDNIGHT)
    private var key: Key = Key(12, target.title.value, target.episode, start, end(original))
    private var authorized: Key? = key
    private var now = start
    private var selection: Selection? = Selection(key.title, key.occurrence, 8)
    private val values = LiveSettings.Values(Pace.Live, original, LiveSettings.Display.Story, false)
    private var preference = Preference(assertNotNull(selection), values)
    private var change: HourEdit? = null
    private var pending = false
    private var loseEdit = false
    private var loseArrival = false
    private var loseGate = false
    private var loseRelease = false
    private var interruptSpend = false
    private var dropAlarm = false
    private var cleanup: OwnPaceCleanup? = null
    private var activeEffects: CleanupEffects? = null
    private var retirement: () -> Owner.Retirement? = { null }
    private var rearm: () -> Owner.Rearm? = { null }
    private var missingRead = false
    private var readFailure: Throwable? = null
    private var replayedReading: Reading? = null
    private val cleanupOwner = Owner({ retirement() }, { rearm() }) {
        readFailure?.let { throw it }
        if (missingRead) null else replayedReading ?: activeEffects?.retained(authorized)
    }
    private var alarm: Installation? = Installation(key, null)
    private var releases = 0
    private var sends = 0
    private var posted = false
    private var writes = 0
    private val first = GateControl.SetGate(key.initialEnd, GateControl.Reason.NextDay)
    private var durable = GateControl.Receipt(GateControl.Saved(key.occurrence, first), start)
    private var notice = Receipt(key)

    private var own: OwnEdit? = null
    private val settings = object : OpeningJournal, LiveSettings.OwnJournal {
        override fun own() = own
        override fun replace(edit: OwnEdit): Boolean {
            if (own != null || selection != edit.before.selection || preference != edit.before ||
                change != edit.superseded || authorized != key || durable.current?.occurrence != key.occurrence ||
                edit.before.selection.occurrence != key.occurrence || notice.key != key) return false
            own = edit
            preference = edit.after
            selection = preference.selection
            change = null
            sample = null
            pending = false
            visit = fresh()
            return !loseEdit
        }
        private var sample: Long? = null
        override fun sampleAtEdit(key: Key, edit: HourEdit) = sample?.takeIf { key == authorized && edit == change }
        override fun selected() = selection
        override fun receipt() = preference
        override fun edit() = change
        override fun pending() = pending
        override fun replace(edit: HourEdit): Boolean {
            if (pending || selection != edit.before.selection || preference != edit.before ||
                authorized != key || durable.current?.gate == null || notice.closed || notice.spent) return false
            val cap = durable.current?.gate?.untilEpochMs ?: return false
            sample = minOf(edit.at, cap - (key.initialEnd - start), notice.pending?.earliest ?: return false)
            selection = edit.after.selection
            preference = edit.after
            change = edit
            pending = true
            return !loseEdit
        }
        override fun settled(edit: HourEdit): Boolean {
            if (!pending || !edit.current(this, cadence)) return false
            pending = false
            return true
        }
    }

    private val gate = object : GateControl.Journal {
        override fun selected() = durable
        override fun replace(previous: GateControl.Receipt, next: GateControl.Receipt): Boolean {
            if (authorized != key || previous != durable) return false
            if (interruptSpend && next.current == null) error("before release spend")
            durable = next
            return !loseGate
        }
    }
    private val arrivals = object : Journal {
        override fun selected() = notice
        override fun replace(previous: Receipt, next: Receipt): Boolean {
            if (authorized != key || previous != notice) return false
            notice = next
            return !loseArrival
        }
    }
    private fun fresh() = Visit(assertNotNull(Occurrence.recover(authorized, arrivals, CadenceMath::effectiveEnd)))
    private var visit = fresh()
    private val app: ArrivalCoordinator = ArrivalCoordinator(
        { visit.takeIf { authorized == key } }, { now }, CadenceMath::effectiveEnd,
        { _, wake, _ -> alarm = Installation(key, wake) },
        { _, _, _ ->
            sends++
            posted = true
            alarm = Installation(key, null)
        },
        { source ->
            val removal = cleanup
            if (removal != null) {
                if (source === visit) removal.clear(source, consumer()::state)
            } else if (!dropAlarm) {
                alarm = Installation(key, null)
                posted = false
            }
        })
    init {
        assertTrue(app.finish(visit, Lines("sender", "synthetic", "public")))
    }
    private fun page() = assertNotNull(LiveSettings.Visit.recover(
        selection, preference, cadence, false, NotificationPermission.Granted, null,
    ))
    private fun commit(hour: LocalTime = early) =
        page().commitOpening(preference.values.copy(opening = hour), now, settings)
    private fun reconcile(edit: HourEdit = assertNotNull(change), openNow: Boolean = false) =
        app.reconcileOpening(visit, edit, settings, cadence, gate, now, UTC, LocalTime.MIDNIGHT, { alarm },
            { prior, next ->
                assertEquals(prior, alarm)
                writes++
                if (!dropAlarm) alarm = Installation(key, next)
                true
            }, openNow)

    private fun request(edit: HourEdit = assertNotNull(change), openNow: Boolean = false): Result {
        val projection = reconcile(edit, openNow) ?: return Result.Held
        if (projection.gate != null) return Result.Waiting
        return play(Pace.Live, { !pending && edit.current(settings, cadence) })
    }

    private fun play(pace: Pace, current: () -> Boolean, state: () -> OwnPaceState? = { null }): Result {
        val unit = UnitId(key.title, "pack", "v1", key.episode)
        val installed = ChapterDelivery(unit, listOf(RequiredFile(unit, 4)),
            mapOf(unit to DeliveryState.Installed), setOf(unit), false, true, true, 0)
        val source = SelectedEpisode(91, 7, key.occurrence, handover, pace, null)
        val completed = setOf(target.copy(episode = target.episode - 1))
        val observed = SelectionDelivery(source, target, unit, completed, installed)
        return app.requestEpisode(visit, observed, { observed.takeIf { current() } },
            gate, { alarm?.wake }, now, ownPace = state) {
            assertNull(durable.current)
            assertTrue(notice.closed)
            assertEquals(Installation(key, null), alarm)
            releases++
            if (loseRelease) error("lost release reply")
        }
    }

    private fun consumer(edit: OwnEdit = assertNotNull(own)) = OwnPaceConsumer(
        app, visit, edit, settings, cadence,
        { active ->
            val saved = durable.current
            if (saved?.occurrence != active.occurrence || active != authorized || durable.setAt != active.setAt ||
                durable.initial != GateControl.Saved(active.occurrence, first)) null else saved.gate != null
        },
        {
            val removal = cleanup
            if (removal != null) removal.effects(edit)
            else alarm?.let { OwnPaceConsumer.Effects(it.key, it.wake, posted) }
        },
    ) { choice ->
        val saved = durable.current
        saved != null && choice == OwnPace(key, edit.after.selection.revision) && edit.current(settings, cadence) &&
            gate.replace(durable, durable.copy(current = saved.copy(gate = null)))
    }

    private fun playOwn(consuming: OwnPaceConsumer) =
        play(Pace.Own, { consuming.state() != null }, consuming::state)

    private fun switch(): Boolean {
        val observed = page()
        val hints = object : LiveSettings.Lexicon {
            override fun opening(hour: LocalTime) = hour.toString()
            override fun pace(value: Pace) = value.name
            override fun display(value: LiveSettings.Display) = value.name
            override fun askAboutHours(enabled: Boolean) = enabled.toString()
        }
        val screen = LiveSettings({ observed }, hints) { source, next, ask ->
            assertFalse(ask)
            val edit = source.commitOwnPace(next, settings)
            edit != null && consumer(edit).reconcile()
        }
        return screen.pace(assertNotNull(screen.observe()), Pace.Own)
    }

    @Test fun lostPaceReplyRetiresTheHourWriterAndBothDisplayCopies() {
        val oldest = Triple(preference, durable, notice)
        now -= 60000
        assertTrue(commit(late))
        val interrupted = assertNotNull(change)
        dropAlarm = true
        assertNull(reconcile())
        val newer = Triple(preference, durable, notice)
        val stale = visit
        loseEdit = true
        assertFalse(switch())
        assertNotSame(stale, visit)
        assertEquals(interrupted, own?.superseded)
        assertEquals(10L, selection?.revision)
        assertNull(reconcile(interrupted, openNow = true))
        assertFalse(consumer().reconcile())
        assertEquals(Result.Held, playOwn(consumer()))
        now = start - 120000
        dropAlarm = false
        visit = fresh()
        val active = consumer()
        assertTrue(active.reconcile())
        assertEquals(0, sends + releases)
        loseRelease = true
        assertFailsWith<IllegalStateException> { playOwn(active) }
        for ((old, saved, receipt) in listOf(oldest, newer)) {
            assertNull(LiveSettings.Visit.recover(selection, old, cadence, false, NotificationPermission.Granted, null))
            assertNotEquals(saved, durable)
            assertNotEquals(receipt, notice)
            visit = fresh()
            assertFalse(consumer().reconcile())
            assertEquals(Result.Held, playOwn(consumer()))
        }
        assertEquals(1, releases)
        assertNull(durable.current)
    }

    @Test fun oldEditCannotCancelAnotherOccurrenceAtTheSameHourOnTheSameTitle() {
        assertTrue(switch())
        val oldConsumer = consumer()
        val oldEdit = assertNotNull(own)
        key = key.copy(occurrence = key.occurrence + 1)
        authorized = key
        durable = GateControl.Receipt(GateControl.Saved(key.occurrence, first), start)
        notice = Receipt(key)
        visit = fresh()
        assertTrue(app.finish(visit, Lines("sender", "synthetic", "public")))
        val installed = alarm
        assertFalse(oldConsumer.reconcile())
        assertFalse(consumer(oldEdit).reconcile())
        assertEquals(Result.Held, playOwn(consumer(oldEdit)))
        assertSame(installed, alarm)
        assertEquals(first, durable.current?.gate)
        assertFalse(notice.closed)
        assertEquals(0, releases + sends)
    }

    @Test fun unconfirmedPendingHourAndCombinedChangesCannotMintAnOwnEdit() {
        val next = values.copy(pace = Pace.Own)
        val stale = page()
        assertNull(page().commitOwnPace(next.copy(display = LiveSettings.Display.Title), settings))
        assertTrue(commit(early))
        assertNull(stale.commitOwnPace(next, settings))
        change = null
        assertFalse(switch())
        assertNull(own)
        assertFalse(notice.closed)
        assertEquals(first, durable.current?.gate)
    }

    @Test fun replacedRevisionAndForeignInstallationCannotRepairAnInterruptedPaceEdit() {
        now = key.initialEnd
        assertTrue(app.fire(visit, assertNotNull(alarm?.wake)))
        loseEdit = true
        assertFalse(switch())
        val active = consumer()
        val originalSelection = assertNotNull(selection)
        selection = originalSelection.copy(revision = originalSelection.revision + 1)
        assertFalse(active.reconcile())
        selection = originalSelection
        val installed = assertNotNull(alarm)
        alarm = installed.copy(key = key.copy(episode = key.episode + 1))
        assertFalse(active.reconcile())
        assertFalse(notice.closed)
        alarm = installed
        dropAlarm = true
        assertFalse(active.reconcile())
        assertTrue(assertNotNull(active.state()).posted)
        assertEquals(Result.Held, playOwn(active))
        dropAlarm = false
        assertTrue(active.reconcile())
        assertFalse(posted)
        assertEquals(Result.Released, playOwn(active))
        assertEquals(1, sends)
    }

    @Test fun lostEditReplyBlocksAnotherHourUntilRecoveredAndVerified() {
        val stale = page()
        val old = alarm
        loseEdit = true
        assertFalse(commit())
        assertTrue(pending)
        loseEdit = false
        visit = fresh()
        assertFalse(commit(late))
        assertFalse(stale.commitOpening(values.copy(opening = late), now, settings))
        dropAlarm = true
        assertEquals(Result.Held, request())
        assertEquals(old, alarm)
        assertTrue(pending)
        dropAlarm = false
        visit = fresh()
        assertEquals(end(early), reconcile()?.gate?.untilEpochMs)
        assertEquals(end(early), alarm?.wake?.due)
        assertFalse(pending)
        assertEquals(9L, selection?.revision)
        assertEquals(0, releases + sends)
    }

    @Test fun lostGateReplyPreservesTheEarlierSampleEvenAfterClockRecovery() {
        now -= 60000
        assertTrue(commit())
        loseGate = true
        assertNull(reconcile())
        assertEquals(end(original) - 60000, durable.current?.gate?.untilEpochMs)
        assertEquals(end(original), notice.pending?.due)
        loseGate = false
        now = start
        visit = fresh()
        assertEquals(end(early) - 60000, reconcile()?.gate?.untilEpochMs)
        assertEquals(start - 60000, notice.pending?.earliest)
        assertEquals(end(early) - 60000, alarm?.wake?.due)
    }

    @Test fun lostArrivalReplyAfterLaterEditDoesNotReleaseAtTheUneditedHour() {
        assertTrue(commit(late))
        loseArrival = true
        assertNull(reconcile())
        assertEquals(end(late), notice.pending?.due)
        assertEquals(end(original), alarm?.wake?.due)
        loseArrival = false
        now = end(original)
        visit = fresh()
        assertEquals(Result.Waiting, request())
        assertEquals(end(late), alarm?.wake?.due)
        now = end(late)
        assertEquals(Result.Released, request())
        assertEquals(1, releases)
    }

    @Test fun lateEditCannotRelockEvenAfterRestart() {
        now = end(original) + 60000
        assertTrue(commit(late))
        now += 60000
        visit = fresh()
        assertNull(assertNotNull(reconcile()).gate)
        assertTrue(notice.closed)
        assertEquals(0, releases)
        assertEquals(Result.Released, request())
    }

    @Test fun staleAlarmAfterCloseAndTwoOldCopiesCannotSpendReleaseTwice() {
        val copies = List(2) { Triple(preference.copy(), durable.copy(), notice.copy()) }
        assertTrue(commit())
        now = end(early)
        dropAlarm = true
        assertEquals(Result.Held, request())
        assertTrue(notice.closed)
        assertNotNull(alarm?.wake)
        assertEquals(0, releases)
        visit = fresh()
        dropAlarm = false
        loseRelease = true
        assertFailsWith<IllegalStateException> { request() }
        for ((old, gateCopy, noticeCopy) in copies) {
            assertNull(LiveSettings.Visit.recover(selection, old, cadence, false, NotificationPermission.Granted, null))
            assertNotEquals(gateCopy, durable)
            assertNotEquals(noticeCopy, notice)
            visit = fresh()
            assertEquals(Result.Held, request())
        }
        assertEquals(1, releases)
        assertEquals(0, sends)
        assertNull(alarm?.wake)
    }

    @Test fun spentWakeDoesNotAuthorizePlayOrRearmOnRollback() {
        assertTrue(commit())
        val old = assertNotNull(alarm?.wake)
        assertNotNull(reconcile())
        now = end(early)
        assertFalse(app.fire(visit, old))
        assertTrue(app.fire(visit, assertNotNull(alarm?.wake)))
        assertTrue(notice.spent)
        assertEquals(0, releases)
        now = start - 60000
        visit = fresh()
        assertEquals(Result.Waiting, request())
        assertNull(alarm?.wake)
        now = end(early) - 60000
        assertEquals(Result.Released, request())
        assertEquals(Result.Held, request())
        assertEquals(1, sends)
        assertEquals(1, releases)
    }

    @Test fun replacedEditAndMissingOrMismatchedAuthorityHoldEvenExplicitOpen() {
        assertTrue(commit())
        val old = assertNotNull(change)
        assertNotNull(reconcile())
        assertTrue(commit(late))
        assertEquals(Result.Held, request(old, openNow = true))
        val actual = selection
        for (other in listOf(null, old.after.selection, old.after.selection.copy(occurrence = 13))) {
            selection = other
            assertEquals(Result.Held, request(openNow = true))
        }
        selection = actual
        authorized = key.copy(episode = key.episode + 1)
        assertEquals(Result.Held, request(openNow = true))
        authorized = key
        val installed = alarm
        alarm = null
        assertEquals(Result.Held, request(openNow = true))
        alarm = Installation(key.copy(occurrence = 13), installed?.wake)
        assertEquals(Result.Held, request(openNow = true))
        alarm = installed
        assertEquals(0, releases)
        assertEquals(Result.Released, request(openNow = true))
        assertEquals(1, releases)
    }

    @Test fun invalidCombinedOrExhaustedEditsCannotReplaceTheOriginalReceipt() {
        assertFalse(commit(original))
        assertFalse(commit(LocalTime.MIDNIGHT))
        val combined = values.copy(opening = early, display = LiveSettings.Display.Title)
        assertFalse(page().commitOpening(combined, now, settings))
        val last = assertNotNull(selection).copy(revision = Long.MAX_VALUE - 1)
        preference = preference.copy(selection = last)
        selection = last
        assertFalse(commit())
        assertFalse(pending)
        assertNull(change)
        assertEquals(0, writes + sends + releases)
    }

    @Test fun newDeadlineAlreadyPastAtEditNeverRelocksAfterLostReplyAndRollback() {
        now = end(early) + 60000
        loseEdit = true
        assertFalse(commit())
        now = end(early) - 60000
        visit = fresh()
        assertEquals(Result.Released, request())
        assertEquals(1, releases)
    }

    @Test fun laterRollbackDoesNotRetroactivelyExpireTheNewHour() {
        now = end(early) - 60000
        assertTrue(commit())
        now = start - 120000
        assertEquals(Result.Waiting, request())
        visit = fresh()
        assertEquals(Result.Waiting, request())
        assertEquals(end(early) - 120000, alarm?.wake?.due)
    }

    private fun shiftedWait(
        effects: CleanupEffects = CleanupEffects(key, cleanupOwner, key.occurrence + 19),
    ): CleanupEffects {
        activeEffects = effects
        now = effects.shifted.due
        loseEdit = true
        assertFalse(switch())
        val edit = assertNotNull(own)
        cleanup = OwnPaceCleanup(
            effects.target, edit, { effects.read(authorized) }, effects.owner, effects::withdraw,
        ) { command, present ->
            effects.cancel(command, present) { alarm = Installation(command.target.key, null) }
        }
        visit = fresh()
        return effects
    }

    // Dispatch is accepted once. Its retained mutation arrives independently of the host reply.
    private fun interrupt(effects: CleanupEffects, throws: Boolean): () -> Unit {
        val original = effects.dispatch
        val retained = assertNotNull(effects.retained(authorized))
        var deferred: (() -> Unit)? = null
        effects.dispatch = { mutation ->
            assertNull(deferred)
            deferred = mutation
            if (throws) error("dispatch interrupted")
            Dispatch.Unconfirmed
        }
        if (throws) {
            assertEquals("dispatch interrupted", assertFailsWith<IllegalStateException> {
                consumer().reconcile()
            }.message)
        } else {
            assertFalse(consumer().reconcile())
        }
        assertEquals(retained, effects.retained(authorized))
        now = minOf(now, start) - 60_000
        visit = fresh()
        assertFalse(consumer().reconcile())
        assertEquals(Result.Held, playOwn(consumer()))
        effects.dispatch = original
        return assertNotNull(deferred)
    }

    @Test fun rejectedWithdrawalRetriesButAnAcceptedOneBlocksEvenTheLateReceiver() {
        val effects = shiftedWait()
        val original = effects.dispatch
        effects.dispatch = { Dispatch.Rejected }
        assertFalse(consumer().reconcile())
        assertEquals(0, effects.withdrawals)
        effects.dispatch = original
        val confirm = interrupt(effects, throws = false)
        assertFalse(effects.lateAlarm())
        effects.posted = true
        assertFalse(consumer().reconcile())
        assertEquals(0, effects.withdrawals + effects.cancellationAttempts)
        confirm()
        assertTrue(consumer().reconcile())
        effects.verify(pending = false)
        assertEquals(0, sends + releases)
    }

    @Test fun interruptedAlarmAndPostCannotBeRetransmittedFromAnUnchangedOwner() {
        val effects = shiftedWait()
        effects.posted = true
        assertFalse(consumer().reconcile())
        val confirm = interrupt(effects, throws = true)
        assertEquals(1, effects.cancellationAttempts)
        effects.observe = { it.copy(installed = it.budget, platform = it.budget, posted = it.budget) }
        assertFalse(consumer().reconcile())
        assertEquals(Result.Held, playOwn(consumer()))
        effects.observe = { it }
        confirm()
        assertTrue(consumer().reconcile())
        effects.verify(pending = false)
        assertEquals(1, effects.cancellationAttempts)
    }

    @Test fun onlyAnIndependentlyUnspentGateSurvivesAnInterruptedRelease() {
        val effects = shiftedWait()
        effects.pause = false
        assertTrue(consumer().reconcile())
        val unspent = durable
        interruptSpend = true
        assertEquals("before release spend", assertFailsWith<IllegalStateException> { playOwn(consumer()) }.message)
        assertEquals(unspent, durable)
        assertEquals(0, releases)
        interruptSpend = false
        visit = fresh()
        loseGate = true
        assertEquals(Result.Held, playOwn(consumer()))
        assertNull(durable.current)
        assertFalse(gate.replace(unspent, unspent))
        loseGate = false
        visit = fresh()
        assertEquals(Result.Held, playOwn(consumer()))
        assertEquals(0, releases + sends)
    }

    private fun selectNextWait() {
        // A new authorized finish and explicit live preference, independent of both old display copies.
        key = key.copy(occurrence = key.occurrence + 1)
        authorized = key
        selection = Selection(key.title, key.occurrence, preference.selection.revision + 1)
        preference = Preference(assertNotNull(selection), values)
        own = null
        durable = GateControl.Receipt(GateControl.Saved(key.occurrence, first), start)
        notice = Receipt(key)
        visit = fresh()
        assertTrue(app.finish(visit, Lines("sender", "next", "public")))
    }

    private enum class Delayed { Withdrawal, Alarm, Dismissal, Acknowledgment }

    private fun beforeRemoval(effects: CleanupEffects, delay: Delayed) {
        effects.posted = true
        if (delay != Delayed.Withdrawal) {
            effects.dropDismissal = delay == Delayed.Dismissal
            effects.pause = !effects.dropDismissal
            assertFalse(consumer().reconcile())
            effects.dropDismissal = false
        }
    }

    private fun delayedRemoval(old: CleanupEffects, delay: Delayed): () -> Unit {
        beforeRemoval(old, delay)
        var acknowledgment: (() -> Unit)? = null
        old.acknowledge = { acknowledgment = it }
        val mutate = interrupt(old, throws = delay != Delayed.Withdrawal)
        if (delay == Delayed.Acknowledgment) {
            mutate()
            old.verify(pending = false)
            assertNotNull(acknowledgment)
        }
        return {
            if (delay != Delayed.Acknowledgment) mutate()
            if (delay != Delayed.Withdrawal) assertNotNull(acknowledgment).invoke()
        }
    }

    private fun replaceBeforeCompletion(delay: Delayed): CleanupEffects {
        val live = Triple(preference, durable, notice)
        val oldVisit = visit
        val wake = assertNotNull(visit.owner.record).wake
        val old = shiftedWait()
        val edited = Triple(preference, durable, notice)
        val stale = consumer()
        val replay = delayedRemoval(old, delay)
        val withdrawals = old.withdrawals
        selectNextWait()
        val next = old.supersede(key)
        activeEffects = next
        next.posted = true
        assertEquals(old.shifted.copy(id = next.shifted.id), next.shifted)
        assertNotEquals(old.target.id, next.target.id)
        val installed = assertNotNull(alarm)
        val selected = Triple(preference, durable, notice)
        for ((prefs, saved, receipt) in listOf(live, edited)) {
            assertNull(LiveSettings.Visit.recover(selection, prefs, cadence, false, NotificationPermission.Granted, null))
            assertFalse(gate.replace(saved, saved))
            assertFalse(arrivals.replace(receipt, receipt))
            visit = fresh()
            replay()
            assertFalse(old.lateAlarm())
            assertFalse(app.fire(visit, wake))
            assertFalse(app.foreground(oldVisit, openNow = true))
            assertFalse(stale.reconcile())
            assertEquals(Result.Held, playOwn(stale))
            assertEquals(withdrawals, old.withdrawals)
            assertEquals(selected, Triple(preference, durable, notice))
            assertEquals(first, durable.current?.gate)
            assertFalse(notice.closed)
            assertSame(installed, alarm)
            next.verifyLive()
            assertEquals(0, sends + releases)
        }
        return next
    }

    private fun cleanReplacement(delay: Delayed) {
        val next = shiftedWait(replaceBeforeCompletion(delay))
        next.pause = false
        assertTrue(consumer().reconcile())
        assertEquals(0, releases)
        assertEquals(Result.Released, playOwn(consumer()))
        visit = fresh()
        assertEquals(Result.Held, playOwn(consumer()))
        assertEquals(1, next.cancellationAttempts)
        next.verify(pending = false)
        assertEquals(1, releases)
        assertEquals(0, sends)
    }

    @Test fun oldWithdrawalCannotChangeTheReplacement() = cleanReplacement(Delayed.Withdrawal)
    @Test fun oldAlarmCannotCancelTheReplacement() = cleanReplacement(Delayed.Alarm)
    @Test fun oldDismissalCannotHideTheReplacement() = cleanReplacement(Delayed.Dismissal)
    @Test fun oldAcknowledgmentCannotClearTheReplacement() = cleanReplacement(Delayed.Acknowledgment)

    @Test fun liveReplacementStillOwnsItsOriginalGrant() {
        replaceBeforeCompletion(Delayed.Alarm).verifyLiveGrant()
        assertEquals(first, durable.current?.gate)
        assertEquals(0, sends + releases)
    }

    private fun declineAndRearm(next: CleanupEffects, old: Registration, restoreBoth: () -> Unit): Owner.Rearm {
        val dispatch = next.dispatch
        val before = next.retained(authorized)
        var declined = 0
        next.dispatch = {
            declined++
            Dispatch.Rejected
        }
        assertFalse(consumer().reconcile())
        next.dispatch = dispatch
        assertEquals(1, declined)
        assertEquals(before, next.retained(authorized))
        val previous = next.target
        now = start - 60_000
        val proof = assertNotNull(next.earlyRearm(now))
        assertEquals(Owner.Rearm(previous, previous.copy(revision = previous.revision + 1)), proof)
        val current = next.retained(authorized)
        val selected = Triple(preference, durable, notice)
        val installed = alarm
        assertEquals(before.budget?.present, current.budget?.present)
        restoreBoth()
        rearm = { proof.copy(previous = old) }
        assertNull(consumer().state())
        rearm = { proof }
        next.observe = { before }
        assertNull(consumer().state())
        next.observe = { it }
        rearm = {
            next.posted = false
            proof
        }
        assertNull(consumer().state())
        next.posted = true
        rearm = { null }
        assertNull(consumer().state())
        assertEquals(selected, Triple(preference, durable, notice))
        assertSame(installed, alarm)
        assertEquals(current, next.retained(authorized))
        assertEquals(0, releases + sends)
        rearm = { proof }
        assertNotNull(consumer().state(), "independent rearm after rejection")
        rearm = { null }
        return proof
    }

    private enum class RetryWake { BeforeMutation, AfterWithdrawal, MissingRead, LostReply }

    private fun withdrawForRetry(next: CleanupEffects, wake: RetryWake, complete: () -> Unit): Reading? {
        if (wake == RetryWake.BeforeMutation) return null
        next.afterWithdrawal = {
            missingRead = wake != RetryWake.AfterWithdrawal
            if (wake == RetryWake.LostReply) error("withdrawal reply")
        }
        if (wake == RetryWake.LostReply) {
            assertEquals("withdrawal reply", assertFailsWith<IllegalStateException> { complete() }.message)
        } else complete()
        assertEquals(1, next.withdrawals)
        if (!missingRead) return null
        // Only the dispatcher saw the old slots after mutation, before the alarm changed.
        val withdrawal = next.retained(authorized)
        assertEquals(Slot(next.target, false), withdrawal.budget)
        missingRead = false
        return withdrawal
    }

    private fun delayedProof(
        proof: Owner.Retirement, withdrawal: Reading, before: Reading, current: Reading, restoreBoth: () -> Unit,
    ): Owner.Retirement {
        val old = proof.removal.target
        val stale = old.copy(key = key.copy(occurrence = key.occurrence - 1))
        val alarm = Slot(stale, true)
        val wrong = listOf(
            before, current, Reading(stale.key, Slot(stale, false), alarm, alarm, alarm),
            withdrawal.copy(authorized = stale.key), withdrawal.copy(budget = null),
            withdrawal.copy(platform = current.platform), withdrawal.copy(installed = null),
            withdrawal.copy(posted = current.posted),
        )
        for (steps in wrong.map { listOf(it) } + listOf(emptyList(), listOf(withdrawal, withdrawal))) {
            retirement = { proof.copy(intervening = steps + proof.intervening) }
            assertNull(consumer().state(), "missing or substituted withdrawal")
            restoreBoth()
        }
        return proof.copy(intervening = listOf(withdrawal) + proof.intervening)
    }

    private fun wakeDuringProof(
        next: CleanupEffects, proof: Owner.Retirement, earlier: Reading, restoreBoth: () -> Unit,
    ): Owner.Retirement {
        val withdrawal = proof.intervening.single()
        retirement = {
            now -= 60_000
            assertNull(next.earlyRearm(now))
            proof
        }
        assertNull(consumer().state(), "final alarm changed while reading retirement")
        val current = next.retained(authorized)
        assertEquals(proof.next.copy(revision = proof.next.revision + 1), next.target)
        assertEquals(Slot(next.target, false), current.budget)
        retirement = { proof }
        restoreBoth()
        // Even matching reads cannot undo the later alarm that this owner has already seen.
        replayedReading = earlier
        next.observe = { earlier }
        assertNull(consumer().state(), "superseded withdrawal proof")
        restoreBoth()
        replayedReading = withdrawal
        assertFalse(cleanupOwner.applyIfCurrent(withdrawal) { fail("original grant slot reused") })
        replayedReading = null
        next.observe = { it }
        val renewed = next.retire()
        assertSame(proof.removal, renewed.removal)
        assertEquals(listOf(earlier), renewed.intervening)
        val revived = earlier.copy(budget = Slot(proof.next, true))
        for (steps in listOf(listOf(earlier), listOf(withdrawal), listOf(earlier, withdrawal),
            listOf(withdrawal, revived), listOf(withdrawal, current))) {
            retirement = { renewed.copy(intervening = steps) }
            assertNull(consumer().state(), "incomplete withdrawal history after supersession")
            restoreBoth()
        }
        assertEquals(current, next.retained(authorized))
        return renewed.copy(intervening = listOf(withdrawal, earlier))
    }

    private fun wakeDuringRetry(
        next: CleanupEffects, first: Owner.Rearm, wake: RetryWake, complete: () -> Unit, restoreBoth: () -> Unit,
        duringProof: Boolean,
    ) {
        val before = next.retained(authorized)
        assertEquals(first.next, next.target)
        val withdrawal = withdrawForRetry(next, wake, complete)
        val granted = next.retained(authorized).budget?.present
        now -= 60_000
        assertNull(next.earlyRearm(now))
        val current = next.retained(authorized)
        assertEquals(first.next.copy(revision = first.next.revision + 1), next.target)
        assertEquals(granted, current.budget?.present)
        val installed = alarm
        val selected = Triple(preference, durable, notice)
        val attempts = next.withdrawals to next.cancellationAttempts
        rearm = { first }
        restoreBoth()
        complete()
        assertNull(consumer().state())
        assertFalse(cleanupOwner.applyIfCurrent(current) { fail("retry still pending") })
        assertFalse(next.lateAlarm())
        val receipt = if (duringProof) next.retirementSnapshot() else next.retire()
        val proof = if (withdrawal == null) receipt else delayedProof(receipt, withdrawal, before, current, restoreBoth)
        assertEquals(first.next, proof.removal.target)
        lateinit var substitute: Owner.Removal
        assertFalse(Owner { before }.remove(first.next, before) {
            substitute = it
            Dispatch.Unconfirmed
        })
        retirement = { proof.copy(removal = substitute) }
        assertNull(consumer().state(), "substituted retry")
        restoreBoth()
        retirement = { proof }
        next.observe = { before }
        assertNull(consumer().state())
        next.observe = { it }
        retirement = {
            next.posted = false
            proof
        }
        assertNull(consumer().state())
        next.posted = true
        retirement = { null }
        assertNull(consumer().state())
        assertEquals(current, next.retained(authorized))
        val latest = if (duringProof) wakeDuringProof(next, proof, current, restoreBoth) else proof
        val final = next.retained(authorized)
        assertEquals(attempts, next.withdrawals to next.cancellationAttempts)
        assertSame(installed, alarm)
        assertEquals(selected, Triple(preference, durable, notice))
        assertEquals(0, sends + releases)
        retirement = { latest }
        assertNotNull(consumer().state(), "exact retirement after second wake")
        assertFalse(cleanupOwner.resume(first.next, next.target, final))
        retirement = { null }
        complete()
        assertEquals(final, next.retained(authorized))
    }

    private fun collideDuringCleanup(
        delay: Delayed, retry: Delayed? = null, wake: RetryWake? = null, duringProof: Boolean = false,
    ) {
        val live = Triple(preference, durable, notice)
        val old = shiftedWait()
        val copies = listOf(live, Triple(preference, durable, notice))
        val stale = consumer()
        val replay = delayedRemoval(old, delay)
        val withdrawn = old.withdrawals
        selectNextWait()
        val next = shiftedWait(old.supersede(key, nextCleanupId = old.target.id))
        assertSame(old.owner, next.owner)
        assertTrue(next.shifted.id > old.shifted.id)
        assertEquals(old.target.copy(key = key), next.target)
        assertNotEquals(old.target.key.occurrence, key.occurrence)
        fun restoreBoth() {
            for ((prefs, saved, receipt) in copies) {
                assertNull(LiveSettings.Visit.recover(selection, prefs, cadence, false, NotificationPermission.Granted, null))
                assertFalse(gate.replace(saved, saved))
                assertFalse(arrivals.replace(receipt, receipt))
                visit = fresh()
                val before = alarm
                replay()
                assertSame(before, alarm)
                assertFalse(old.lateAlarm())
                assertFalse(stale.reconcile())
                assertEquals(Result.Held, playOwn(stale))
                assertFalse(consumer().reconcile())
                assertEquals(Result.Held, playOwn(consumer()))
                assertEquals(withdrawn, old.withdrawals)
            }
        }
        val removal = retry ?: delay
        beforeRemoval(next, removal)
        val first = retry?.let { declineAndRearm(next, old.target, ::restoreBoth) }
        val complete = interrupt(next, throws = false)
        val pending = next.retained(authorized)
        val installed = alarm
        val selected = Triple(preference, durable, notice)
        restoreBoth()
        assertEquals(pending, next.retained(authorized))
        assertSame(installed, alarm)
        assertEquals(selected, Triple(preference, durable, notice))
        assertEquals(0, sends + releases)
        if (wake != null) wakeDuringRetry(next, assertNotNull(first), wake, complete, ::restoreBoth, duringProof)
        next.acknowledge = { acknowledge ->
            val before = alarm
            replay()
            assertSame(before, alarm)
            acknowledge()
        }
        complete()
        next.pause = false
        assertTrue(consumer().reconcile())
        assertEquals(0, releases)
        loseRelease = true
        assertEquals("lost release reply", assertFailsWith<IllegalStateException> { playOwn(consumer()) }.message)
        if (wake != null) complete()
        restoreBoth()
        assertNull(durable.current)
        val attempts = if (removal == Delayed.Dismissal || retry == Delayed.Alarm) 2 else 1
        val retiredAlarm = wake != null && retry == Delayed.Alarm
        assertEquals(if (retiredAlarm) attempts + 1 else attempts, next.cancellationAttempts)
        next.verify(pending = false)
        assertEquals(1, releases)
        assertEquals(0, sends)
    }

    @Test fun overlappingWithdrawalsWithEqualIdsNeedSeparateAuthority() = collideDuringCleanup(Delayed.Withdrawal)
    @Test fun overlappingAlarmsWithEqualIdsNeedSeparateAuthority() = collideDuringCleanup(Delayed.Alarm)
    @Test fun overlappingDismissalsWithEqualIdsNeedSeparateAuthority() = collideDuringCleanup(Delayed.Dismissal)
    @Test fun overlappingAcknowledgmentsWithEqualIdsNeedSeparateAuthority() = collideDuringCleanup(Delayed.Acknowledgment)

    @Test fun declinedWithdrawalNeedsTheNewRearm() = collideDuringCleanup(Delayed.Withdrawal, Delayed.Withdrawal)
    @Test fun declinedAlarmCannotReviveTheGrant() = collideDuringCleanup(Delayed.Alarm, Delayed.Alarm)
    @Test fun oldDismissalCannotTakeARetriedWithdrawal() = collideDuringCleanup(Delayed.Dismissal, Delayed.Withdrawal)
    @Test fun oldAcknowledgmentCannotTakeARetriedAlarm() = collideDuringCleanup(Delayed.Acknowledgment, Delayed.Alarm)

    @Test fun aSecondWakeCannotRetireTheRetriedWithdrawal() =
        collideDuringCleanup(Delayed.Withdrawal, Delayed.Withdrawal, RetryWake.BeforeMutation)
    @Test fun aSecondWakeCannotRetireTheRetriedAlarm() =
        collideDuringCleanup(Delayed.Alarm, Delayed.Alarm, RetryWake.BeforeMutation)
    @Test fun aSecondWakeAfterWithdrawalNeedsOnlyAlarmCleanup() =
        collideDuringCleanup(Delayed.Dismissal, Delayed.Withdrawal, RetryWake.AfterWithdrawal)
    @Test fun anOldAcknowledgmentCannotSpendTheRearmedRelease() =
        collideDuringCleanup(Delayed.Acknowledgment, Delayed.Withdrawal, RetryWake.AfterWithdrawal)
    @Test fun aMissingWithdrawalReadNeedsTheEarlierDispatcherSnapshot() =
        collideDuringCleanup(Delayed.Withdrawal, Delayed.Withdrawal, RetryWake.MissingRead)
    @Test fun aLostWithdrawalReplyAndMissingReadCannotSpendTheReplacementTwice() =
        collideDuringCleanup(Delayed.Acknowledgment, Delayed.Withdrawal, RetryWake.LostReply)
    @Test fun aWakeDuringRetirementRejectsTheSupersededWithdrawalProof() =
        collideDuringCleanup(Delayed.Withdrawal, Delayed.Withdrawal, RetryWake.MissingRead, duringProof = true)
    @Test fun aWakeDuringLostReplyRecoveryStillNeedsTheOriginalWithdrawal() =
        collideDuringCleanup(Delayed.Acknowledgment, Delayed.Withdrawal, RetryWake.LostReply, duringProof = true)

    private enum class ProofReply {
        Earlier, Missing, Foreign, Throwing, DoubleFailure, LostRead,
        MissingBudget, ForeignBudget, ForeignPlatform, ForeignInstallation, ForeignPost, ForeignSelection,
    }

    private fun incomplete(reply: ProofReply, reading: Reading): Reading {
        val other = key.copy(occurrence = key.occurrence + 1)
        fun foreign(slot: Slot) = slot.copy(registration = slot.registration.copy(key = other))
        return when (reply) {
            ProofReply.MissingBudget -> reading.copy(budget = null)
            ProofReply.ForeignBudget -> reading.copy(budget = foreign(assertNotNull(reading.budget)))
            ProofReply.ForeignPlatform -> reading.copy(platform = foreign(assertNotNull(reading.platform)))
            ProofReply.ForeignInstallation -> reading.copy(installed = foreign(assertNotNull(reading.installed)))
            ProofReply.ForeignPost -> reading.copy(posted = foreign(assertNotNull(reading.posted)))
            ProofReply.ForeignSelection -> reading.copy(authorized = other)
            else -> error("expected an incomplete reading")
        }
    }

    @Test fun aLaterAlarmInvalidatesTheOriginalRegistration() = rollbackAfterProof(ProofReply.Earlier)
    @Test fun aMissingReceiptCannotHideTheLaterAlarm() = rollbackAfterProof(ProofReply.Missing)
    @Test fun aMalformedReceiptCannotHideTheLaterAlarm() = rollbackAfterProof(ProofReply.Foreign)
    @Test fun aFailedReceiptReadCannotHideTheLaterAlarm() = rollbackAfterProof(ProofReply.Throwing)

    private fun rollbackAfterProof(reply: ProofReply) {
        val old = Registration(key, 31, key.initialEnd, 1)
        fun withdrawn(step: Registration): Reading {
            val alarm = Slot(step, true)
            return Reading(key, Slot(step, false), alarm, alarm, alarm)
        }
        val start = withdrawn(old)
        val live = start.copy(budget = Slot(old, true))
        val first = old.copy(revision = 2)
        val last = old.copy(revision = 3)
        var direct: Reading? = live
        lateinit var command: Owner.Removal
        var proof: () -> Owner.Retirement? = { null }
        val owner = Owner({ proof() }) { direct }
        assertFalse(owner.remove(old, live) {
            command = it
            assertTrue(it.mutate { direct = null })
            Dispatch.Unconfirmed
        })
        val lost = IllegalStateException("retirement reply")
        val stale = Owner.Retirement(command, first, listOf(start))
        direct = withdrawn(first)
        proof = {
            direct = withdrawn(last)
            when (reply) {
                ProofReply.Earlier -> stale
                ProofReply.Missing -> null
                ProofReply.Foreign -> stale.copy(next = first.copy(id = 32))
                ProofReply.Throwing, ProofReply.DoubleFailure, ProofReply.LostRead -> throw lost
                else -> {
                    direct = incomplete(reply, withdrawn(last))
                    stale
                }
            }
        }
        if (reply == ProofReply.Throwing) {
            assertSame(lost, assertFailsWith<IllegalStateException> { owner.resume(old, first, withdrawn(first)) })
        } else assertFalse(owner.resume(old, first, withdrawn(first)))
        proof = { stale }
        direct = withdrawn(first)
        assertFalse(owner.resume(old, first, withdrawn(first)), "superseded alarm")
        direct = start
        assertFalse(owner.remove(old, start) { fail("rolled-back alarm removal") })
        proof = { Owner.Retirement(command, last, listOf(start, withdrawn(first))) }
        val future = old.copy(revision = 4)
        for (invalid in listOf(withdrawn(future.copy(id = 32)), withdrawn(future.copy(due = old.due + 1)),
            withdrawn(future).copy(installed = null), withdrawn(future).copy(authorized = null))) {
            direct = invalid
            assertFalse(owner.resume(old, future, invalid))
        }
        direct = withdrawn(last)
        assertTrue(owner.resume(old, last, withdrawn(last)))
        assertFalse(owner.resume(old, last, withdrawn(last)))
        assertFalse(command.mutate { fail("duplicate withdrawal") })
    }

    @Test fun aFailedAlarmReadKeepsTheOriginalDispatcherFailure() {
        val old = Registration(key, 31, key.initialEnd, 1)
        val next = old.copy(revision = 2)
        val alarm = Slot(old, true)
        val live = Reading(key, alarm, alarm, alarm, alarm)
        val wake = Slot(next, true)
        val later = Reading(key, wake, wake, wake, wake)
        val lost = IllegalStateException("retirement")
        val read = IllegalStateException("alarm")
        var direct: () -> Reading = { live }
        val owner = Owner(retirement = {
            direct = { throw read }
            throw lost
        }) { direct() }
        assertFalse(owner.remove(old, live) { Dispatch.Unconfirmed })
        direct = { later }
        assertSame(lost, assertFailsWith<IllegalStateException> { owner.resume(old, next, later) })
        assertSame(read, lost.suppressed.single())
    }

    @Test fun delayedWithdrawalKeepsTheGrantAbsentThroughEveryEarlyWake() {
        val prior = Registration(key, 31, key.initialEnd, 1)
        fun reading(revision: Long, granted: Boolean = false): Reading {
            val alarm = Slot(prior.copy(revision = revision), true)
            return Reading(key, alarm.copy(present = granted), alarm, alarm, alarm)
        }
        val initial = reading(1, granted = true)
        var direct: Reading? = initial
        var receipt: Owner.Retirement? = null
        val owner = Owner({ receipt }) { direct }
        lateinit var command: Owner.Removal
        assertFalse(owner.remove(prior, initial) {
            command = it
            assertTrue(it.mutate { direct = null })
            Dispatch.Unconfirmed
        })
        val next = prior.copy(revision = 3)
        val steps = listOf(reading(1), reading(2))
        val proof = Owner.Retirement(command, next, steps)
        receipt = proof
        direct = reading(3, granted = true)
        assertFalse(owner.resume(prior, next, assertNotNull(direct)), "revived grant")
        direct = reading(3)
        for (invalid in listOf(steps.reversed(), steps.take(1), steps.drop(1), listOf(reading(1), reading(2, true)))) {
            receipt = proof.copy(intervening = invalid)
            assertFalse(owner.resume(prior, next, assertNotNull(direct)), "unverified intermediate grant")
        }
        receipt = proof
        assertTrue(owner.resume(prior, next, assertNotNull(direct)), "complete withdrawal history")
        assertFalse(command.mutate { fail("delayed withdrawal repeated") })
        direct = reading(1)
        assertFalse(owner.applyIfCurrent(assertNotNull(direct)) { fail("rolled back the registration") })
    }

    @Test fun aDelayedSnapshotCanReplaceAReadFailureButNeverAConflict() {
        val old = Registration(key, 31, key.initialEnd, 1)
        val next = old.copy(revision = 2)
        val alarm = Slot(old, true)
        val live = Reading(key, alarm, alarm, alarm, alarm)
        val withdrawn = live.copy(budget = Slot(old, false))
        val fresh = Slot(next, true)
        val wake = Reading(key, Slot(next, false), fresh, fresh, fresh)
        val foreign = key.copy(occurrence = key.occurrence + 1)
        val partial = listOf(
            withdrawn.copy(authorized = foreign), withdrawn.copy(budget = null),
            withdrawn.copy(platform = null), withdrawn.copy(installed = fresh), withdrawn.copy(posted = fresh),
        )
        for (report in partial + listOf(null)) {
            var current: () -> Reading? = { live }
            lateinit var command: Owner.Removal
            val owner = Owner({ Owner.Retirement(command, next, listOf(withdrawn)) }) { current() }
            assertFalse(owner.remove(old, live) {
                command = it
                Dispatch.Unconfirmed
            })
            val run = { command.mutate { current = { report ?: error("withdrawal read") } } }
            if (report == null) assertEquals("withdrawal read", assertFailsWith<IllegalStateException> { run() }.message)
            else assertTrue(run())
            current = { wake }
            assertEquals(report == null, owner.resume(old, next, wake), "missing read versus conflicting slots")
            assertFalse(owner.resume(old, next, wake))
            assertFalse(command.mutate { fail("withdrawal repeated after retirement decision") })
        }
    }

    @Test fun onlyADirectWithdrawalChangesTheGrantAtRetirement() {
        val prior = Registration(key, 31, key.initialEnd, 1)
        val next = prior.copy(revision = 2)
        fun reading(target: Registration, granted: Boolean): Reading {
            val slot = Slot(target, true)
            return Reading(key, slot.copy(present = granted), slot, slot, slot)
        }
        for (withdrew in listOf(false, true)) {
            var current = reading(prior, true)
            lateinit var command: Owner.Removal
            val owner = Owner({ Owner.Retirement(command, next) }) { current }
            assertFalse(owner.remove(prior, current) {
                command = it
                assertTrue(it.mutate { if (withdrew) current = reading(prior, false) })
                Dispatch.Unconfirmed
            })
            current = reading(next, withdrew)
            assertFalse(owner.resume(prior, next, current), "contradictory grant at retirement")
            current = reading(next, !withdrew)
            assertTrue(owner.resume(prior, next, current))
            assertFalse(command.mutate { fail("retired withdrawal") })
        }
    }

    @Test fun aThrownWithdrawalRequiresTheExactRetainedReading() {
        val prior = Registration(key, 31, key.initialEnd, 1)
        val next = prior.copy(revision = 2)
        val live = Slot(prior, true)
        val withdrawn = Reading(key, live.copy(present = false), live, live, live)
        val readFailure = IllegalStateException("read")
        val reports = listOf<() -> Reading?>(
            { withdrawn }, { null }, { withdrawn.copy(authorized = null) },
            { withdrawn.copy(posted = Slot(next, false)) }, { throw readFailure },
        )
        for (report in reports) {
            val initial = withdrawn.copy(budget = live)
            var direct: () -> Reading? = { initial }
            lateinit var command: Owner.Removal
            val owner = Owner({ Owner.Retirement(command, next) }) { direct() }
            val lost = IllegalStateException("withdrawal reply")
            assertSame(lost, assertFailsWith<IllegalStateException> {
                owner.remove(prior, initial) {
                    command = it
                    it.mutate {
                        direct = report
                        throw lost
                    }
                    fail("mutation returned")
                }
            })
            val slot = Slot(next, true)
            val renewed = Reading(key, slot, slot, slot, slot)
            direct = { renewed }
            assertFalse(owner.resume(prior, next, renewed), "uncertain withdrawal cannot restore a grant")
            val absent = renewed.copy(budget = slot.copy(present = false))
            direct = { absent }
            assertEquals(report === reports.first(), owner.resume(prior, next, absent))
            if (report === reports.last()) assertSame(readFailure, lost.suppressed.single())
        }
    }

    @Test fun outerRejectionCannotReleaseANewerReservation() {
        val old = Registration(key, 31, key.initialEnd, 1)
        val next = old.copy(key = key.copy(occurrence = key.occurrence + 1))
        fun reading(target: Registration): Reading {
            val slot = Slot(target, true)
            return Reading(target.key, slot, slot, slot, slot)
        }
        var current = reading(old)
        val owner = Owner { current }
        lateinit var accepted: Owner.Removal
        assertFalse(owner.remove(old, current) {
            current = reading(next)
            assertFalse(owner.remove(next, current) { command ->
                accepted = command
                Dispatch.Unconfirmed
            })
            Dispatch.Rejected
        })
        assertFalse(owner.remove(next, current) { fail("duplicate removal") })
        assertTrue(accepted.mutate { current = current.copy(budget = Slot(next, false)) })
        assertFalse(accepted.mutate { fail("second withdrawal") })
    }

    @Test fun aDeclinedCancellationCannotRestoreTheSameWithdrawnGrant() {
        val registration = Registration(key, 31, key.initialEnd, 1)
        val slot = Slot(registration, true)
        val live = Reading(key, slot, slot, slot, slot.copy(present = false))
        val withdrawn = live.copy(budget = slot.copy(present = false))
        var current = live
        val owner = Owner { current }
        assertTrue(owner.remove(registration, live) {
            assertTrue(it.mutate { current = withdrawn })
            Dispatch.Completed
        })
        assertFalse(owner.remove(registration, withdrawn) { Dispatch.Rejected })
        current = live
        assertFalse(owner.applyIfCurrent(live) { fail("withdrawn grant revived") })
        current = withdrawn
        assertTrue(owner.applyIfCurrent(withdrawn) { true })
    }

    private fun wakeDuringRearm(
        effects: CleanupEffects, first: Owner.Rearm, accepted: Reading, earlier: Reading,
        copies: List<Triple<Preference, GateControl.Receipt, Receipt>>, replay: () -> Unit, reply: ProofReply,
    ): Owner.Rearm {
        val lost = IllegalStateException("rearm reply")
        val secondary = IllegalStateException("retained read")
        lateinit var second: Owner.Rearm
        rearm = {
            now -= 60_000
            second = assertNotNull(effects.earlyRearm(now))
            when (reply) {
                ProofReply.Earlier -> first
                ProofReply.Missing -> null
                ProofReply.Foreign -> first.copy(previous = first.previous.copy(id = first.previous.id + 1))
                ProofReply.Throwing, ProofReply.DoubleFailure, ProofReply.LostRead -> {
                    if (reply == ProofReply.DoubleFailure) readFailure = secondary
                    missingRead = reply == ProofReply.LostRead
                    throw lost
                }
                else -> {
                    replayedReading = incomplete(reply, effects.retained(authorized))
                    first
                }
            }
        }
        if (reply in listOf(ProofReply.Throwing, ProofReply.DoubleFailure, ProofReply.LostRead)) {
            assertSame(lost, assertFailsWith<IllegalStateException> { consumer().state() })
            if (reply == ProofReply.DoubleFailure) assertSame(secondary, lost.suppressed.single())
            else assertTrue(lost.suppressed.isEmpty())
            readFailure = null
            missingRead = false
        } else assertNull(consumer().state())
        assertEquals(first.next, second.previous)
        val current = effects.retained(authorized)
        assertEquals(earlier.budget?.present, current.budget?.present)
        rearm = { first }
        for ((prefs, saved, receipt) in copies) {
            assertEquals(prefs == preference, LiveSettings.Visit.recover(
                selection, prefs, cadence, false, NotificationPermission.Granted, null,
            ) != null)
            assertFalse(gate.replace(saved, saved))
            assertFalse(arrivals.replace(receipt, receipt))
            visit = fresh()
            for (old in listOf(earlier, accepted)) {
                replayedReading = old
                effects.observe = { old }
                replay()
                assertNull(consumer().state(), "older alarm after $reply")
                assertFalse(consumer().reconcile())
                assertEquals(Result.Held, playOwn(consumer()))
                assertFalse(cleanupOwner.remove(assertNotNull(old.budget).registration, old) {
                    fail("stale rearm could cancel")
                })
            }
        }
        replayedReading = null
        effects.observe = { it }
        val complete = Owner.Rearm(first.previous, second.next, listOf(earlier))
        val grant = assertNotNull(earlier.budget)
        for (invalid in listOf(
            second, complete.copy(intervening = emptyList()), complete.copy(intervening = listOf(accepted)),
            complete.copy(intervening = listOf(current)), complete.copy(intervening = listOf(earlier, earlier)),
            complete.copy(intervening = listOf(earlier.copy(budget = grant.copy(present = !grant.present)))),
            complete.copy(intervening = listOf(earlier.copy(installed = null))),
            complete.copy(intervening = listOf(earlier.copy(posted = accepted.posted))),
            complete.copy(intervening = listOf(earlier.copy(authorized = null))),
        )) {
            rearm = { invalid }
            assertNull(consumer().state(), "incomplete rearm chain")
        }
        assertEquals(current, effects.retained(authorized))
        assertEquals(0, releases + sends)
        rearm = { complete }
        assertNotNull(consumer().state(), "independent ordered rearm chain")
        rearm = { null }
        assertFalse(cleanupOwner.resume(first.previous, second.next, current))
        return complete
    }

    private fun rearmAfterRetirement(
        effects: CleanupEffects,
        proof: Owner.Retirement,
        copies: List<Triple<Preference, GateControl.Receipt, Receipt>>,
        replay: () -> Unit,
        reply: ProofReply?,
    ): Owner.Rearm {
        val prior = effects.retained(authorized)
        val selected = Triple(preference, durable, notice)
        val installed = alarm
        val attempts = effects.withdrawals to effects.cancellationAttempts
        now -= 60_000
        val record = assertNotNull(effects.earlyRearm(now))
        assertEquals(Owner.Rearm(proof.next, proof.next.copy(revision = proof.next.revision + 1)), record)
        val current = effects.retained(authorized)
        assertEquals(prior.budget?.present, current.budget?.present)
        retirement = { proof }
        for ((prefs, saved, receipt) in copies) {
            assertEquals(prefs == preference, LiveSettings.Visit.recover(
                selection, prefs, cadence, false, NotificationPermission.Granted, null,
            ) != null)
            assertFalse(gate.replace(saved, saved))
            assertFalse(arrivals.replace(receipt, receipt))
            visit = fresh()
            replay()
            assertNull(consumer().state())
            assertFalse(consumer().reconcile())
            assertEquals(Result.Held, playOwn(consumer()))
            assertEquals(selected, Triple(preference, durable, notice))
            assertSame(installed, alarm)
            assertEquals(current, effects.retained(authorized))
            assertEquals(attempts, effects.withdrawals to effects.cancellationAttempts)
            assertEquals(0, releases + sends)
        }
        retirement = { null }
        val twin = key.copy(occurrence = key.occurrence + 1)
        for (invalid in listOf(
            record.copy(previous = proof.removal.target), record.copy(next = proof.next),
            record.copy(previous = record.previous.copy(key = twin)), record.copy(next = record.next.copy(key = twin)),
            record.copy(previous = record.previous.copy(id = record.previous.id + 1)),
            record.copy(next = record.next.copy(due = record.next.due + 1)),
        )) {
            rearm = { invalid }
            assertNull(consumer().state())
        }
        rearm = {
            effects.posted = false
            record
        }
        assertNull(consumer().state())
        assertFalse(effects.posted)
        effects.posted = true
        rearm = { null }
        assertNull(consumer().state())
        if (reply != null) {
            val complete = wakeDuringRearm(effects, record, prior, current, copies, replay, reply)
            assertEquals(attempts, effects.withdrawals to effects.cancellationAttempts)
            assertSame(installed, alarm)
            assertEquals(selected, Triple(preference, durable, notice))
            return complete
        }
        rearm = { record }
        effects.observe = { prior }
        assertNull(consumer().state())
        effects.observe = { it }
        assertNotNull(consumer().state())
        replay()
        assertFalse(cleanupOwner.resume(record.previous, record.next, current))
        assertFalse(cleanupOwner.applyIfCurrent(prior) { fail("old registration") })
        assertEquals(current, effects.retained(authorized))
        assertEquals(selected, Triple(preference, durable, notice))
        assertSame(installed, alarm)
        assertEquals(attempts, effects.withdrawals to effects.cancellationAttempts)
        assertEquals(0, releases + sends)
        rearm = { null }
        return record
    }

    private fun interruptAfterRearm(
        effects: CleanupEffects,
        proof: Owner.Retirement,
        record: Owner.Rearm,
        copies: List<Triple<Preference, GateControl.Receipt, Receipt>>,
        retired: () -> Unit,
    ): () -> Unit {
        val direct = effects.retained(authorized)
        val deferred = interrupt(effects, throws = direct.budget?.present == false)
        val attempts = effects.withdrawals to effects.cancellationAttempts
        val selected = Triple(preference, durable, notice)
        val installed = alarm
        val dispatch = effects.dispatch
        effects.dispatch = { fail("uncertain removal retried") }
        retirement = { proof }
        rearm = { record }
        val absent = Slot(record.next, false)
        for ((prefs, saved, receipt) in copies) {
            assertEquals(prefs == preference, LiveSettings.Visit.recover(
                selection, prefs, cadence, false, NotificationPermission.Granted, null,
            ) != null)
            assertFalse(gate.replace(saved, saved))
            assertFalse(arrivals.replace(receipt, receipt))
            visit = fresh()
            retired()
            assertFalse(cleanupOwner.resume(record.previous, record.next, direct))
            assertFalse(cleanupOwner.applyIfCurrent(direct) { fail("pending command") })
            for (report in listOf(direct, Reading(key, absent, absent, absent, absent))) {
                effects.observe = { report }
                assertNull(consumer().state())
                assertFalse(consumer().reconcile())
                assertEquals(Result.Held, playOwn(consumer()))
            }
            authorized = key.copy(occurrence = key.occurrence + 1)
            assertFalse(cleanupOwner.applyIfCurrent(effects.retained(authorized)) { fail("stale slots") })
            authorized = key
            assertEquals(selected, Triple(preference, durable, notice))
            assertSame(installed, alarm)
            assertEquals(direct, effects.retained(authorized))
            assertEquals(attempts, effects.withdrawals to effects.cancellationAttempts)
            assertEquals(0, releases + sends)
        }
        effects.observe = { direct }
        deferred()
        assertNotEquals(direct, effects.retained(authorized))
        assertFalse(consumer().reconcile())
        assertEquals(Result.Held, playOwn(consumer()))
        effects.observe = { it }
        effects.dispatch = dispatch
        return {
            retired()
            deferred()
        }
    }

    private fun rearmBeforeCompletion(
        withdrawal: Boolean, wakes: Int = 1, loseRemoval: Boolean = false, reply: ProofReply? = null,
    ) {
        val live = Triple(preference, durable, notice)
        val effects = shiftedWait()
        val copies = listOf(live, Triple(preference, durable, notice))
        effects.posted = true
        if (!withdrawal) assertFalse(consumer().reconcile())
        val prior = effects.retained(authorized)
        val old = effects.target
        var acknowledgment: (() -> Unit)? = null
        effects.acknowledge = { acknowledgment = it }
        val delayed = interrupt(effects, throws = !withdrawal)
        val installed = alarm
        val selected = Triple(preference, durable, notice)
        assertNull(effects.earlyRearm(now))
        val firstRearm = effects.retained(authorized)
        if (wakes >= 2) {
            now -= 60_000
            assertNull(effects.earlyRearm(now))
        }
        val next = effects.target
        assertEquals(old.copy(revision = old.revision + minOf(wakes, 2)), next)
        val rearmed = effects.retained(authorized)
        for ((prefs, saved, receipt) in copies) {
            assertEquals(prefs == preference, LiveSettings.Visit.recover(
                selection, prefs, cadence, false, NotificationPermission.Granted, null,
            ) != null)
            assertFalse(gate.replace(saved, saved))
            assertFalse(arrivals.replace(receipt, receipt))
            visit = fresh()
            delayed()
            if (!withdrawal) assertNotNull(acknowledgment).invoke()
            assertFalse(consumer().reconcile())
            assertEquals(Result.Held, playOwn(consumer()))
            assertEquals(selected, Triple(preference, durable, notice))
            assertSame(installed, alarm)
            assertEquals(rearmed, effects.retained(authorized))
            assertEquals(if (withdrawal) 0 else 1, effects.withdrawals)
            assertEquals(if (withdrawal) 0 else 1, effects.cancellationAttempts)
            assertEquals(0, releases + sends)
        }

        val proof = effects.retire()
        if (wakes >= 2) {
            assertEquals(listOf(firstRearm), proof.intervening)
            val original = assertNotNull(firstRearm.budget)
            val badStep = listOf(
                prior, rearmed, firstRearm.copy(authorized = key.copy(occurrence = key.occurrence + 1)),
                firstRearm.copy(budget = original.copy(present = !withdrawal)),
                firstRearm.copy(platform = null), firstRearm.copy(installed = rearmed.installed),
                firstRearm.copy(posted = prior.posted),
            )
            for (steps in badStep.map { listOf(it) } + listOf(emptyList(), listOf(firstRearm, firstRearm))) {
                retirement = { proof.copy(intervening = steps) }
                visit = fresh()
                assertFalse(consumer().reconcile())
                assertEquals(Result.Held, playOwn(consumer()))
                assertEquals(rearmed, effects.retained(authorized))
                assertSame(installed, alarm)
                assertEquals(0, releases + sends)
            }
        }
        lateinit var other: Owner.Removal
        assertFalse(Owner { prior }.remove(old, prior) {
            other = it
            Dispatch.Unconfirmed
        })
        for (invalid in listOf(proof.copy(removal = other), proof.copy(next = old),
            proof.copy(next = next.copy(id = next.id + 1)), proof.copy(next = next.copy(due = next.due + 1)))) {
            retirement = { invalid }
            assertNull(consumer().state())
        }
        retirement = {
            effects.posted = false
            proof
        }
        assertNull(consumer().state())
        assertFalse(effects.posted)
        effects.posted = true
        retirement = { null }
        assertNull(consumer().state())
        retirement = { proof }
        assertNotNull(consumer().state())
        retirement = { null }
        delayed()
        if (!withdrawal) assertNotNull(acknowledgment).invoke()
        assertSame(installed, alarm)
        assertEquals(rearmed, effects.retained(authorized))
        var replay: () -> Unit = {
            delayed()
            acknowledgment?.invoke()
        }
        if (wakes == 3) {
            val record = rearmAfterRetirement(effects, proof, copies, replay, reply)
            if (loseRemoval) {
                effects.acknowledge = { it() }
                replay = interruptAfterRearm(effects, proof, record, copies, replay)
            }
        }

        effects.acknowledge = { it() }
        effects.pause = false
        assertTrue(consumer().reconcile())
        val cleared = alarm
        assertEquals(0, releases)
        loseRelease = true
        assertEquals("lost release reply", assertFailsWith<IllegalStateException> { playOwn(consumer()) }.message)
        for ((_, saved, receipt) in copies) {
            assertFalse(gate.replace(saved, saved))
            assertFalse(arrivals.replace(receipt, receipt))
            visit = fresh()
            replay()
            assertSame(cleared, alarm)
            assertFalse(consumer().reconcile())
            assertEquals(Result.Held, playOwn(consumer()))
        }
        assertEquals(if (withdrawal) 1 else 2, effects.cancellationAttempts)
        effects.verify(pending = false)
        assertNull(durable.current)
        assertEquals(1, releases)
        assertEquals(0, sends)
        if (wakes == 1) return

        val stale = consumer()
        selectNextWait()
        val freshEffects = shiftedWait(effects.supersede(key))
        freshEffects.posted = true
        val freshAlarm = alarm
        assertSame(effects.owner, freshEffects.owner)
        assertNotEquals(next.key, freshEffects.target.key)
        assertEquals(next.due, freshEffects.target.due)
        for ((prefs, saved, receipt) in copies) {
            assertNull(LiveSettings.Visit.recover(selection, prefs, cadence, false, NotificationPermission.Granted, null))
            assertFalse(gate.replace(saved, saved))
            assertFalse(arrivals.replace(receipt, receipt))
            visit = fresh()
            replay()
            assertFalse(effects.lateAlarm())
            assertFalse(stale.reconcile())
            assertEquals(Result.Held, playOwn(stale))
            assertEquals(first, durable.current?.gate)
            assertFalse(notice.closed)
            assertSame(freshAlarm, alarm)
            freshEffects.verifyLive()
        }
        loseRelease = false
        freshEffects.pause = false
        assertTrue(consumer().reconcile())
        assertEquals(1, releases)
        assertEquals(Result.Released, playOwn(consumer()))
        visit = fresh()
        assertEquals(Result.Held, playOwn(consumer()))
        freshEffects.verify(pending = false)
        assertEquals(2, releases)
        assertEquals(0, sends)
    }

    @Test fun rearmedGrantNeedsItsWithdrawalRetirement() = rearmBeforeCompletion(withdrawal = true)
    @Test fun rearmedAlarmNeedsItsCancellationRetirement() = rearmBeforeCompletion(withdrawal = false)
    @Test fun twoEarlyRearmsNeedEveryGrantRevision() = rearmBeforeCompletion(withdrawal = true, wakes = 2)
    @Test fun twoEarlyRearmsKeepWithdrawalFinal() = rearmBeforeCompletion(withdrawal = false, wakes = 2)
    @Test fun wakeAfterRetirementRequiresFreshGrantEvidence() = rearmBeforeCompletion(withdrawal = true, wakes = 3)
    @Test fun wakeAfterRetirementCannotReviveWithdrawal() = rearmBeforeCompletion(withdrawal = false, wakes = 3)
    @Test fun lostWithdrawalAfterTheAcceptedRearmHoldsBothSaves() =
        rearmBeforeCompletion(withdrawal = true, wakes = 3, loseRemoval = true)
    @Test fun lostCancellationAfterTheAcceptedRearmHoldsBothSaves() =
        rearmBeforeCompletion(withdrawal = false, wakes = 3, loseRemoval = true)

    @Test fun aLaterWakeSupersedesAnOtherwiseValidRearm() =
        rearmBeforeCompletion(withdrawal = false, wakes = 3, reply = ProofReply.Earlier)
    @Test fun anAbsentRearmReplyCannotHideALaterGrantRevision() =
        rearmBeforeCompletion(withdrawal = true, wakes = 3, reply = ProofReply.Missing)
    @Test fun aForeignRearmReplyCannotHideALaterGrantRevision() =
        rearmBeforeCompletion(withdrawal = true, wakes = 3, reply = ProofReply.Foreign)
    @Test fun doubleFailureCannotRestoreAnEarlierAlarm() =
        rearmBeforeCompletion(withdrawal = false, wakes = 3, reply = ProofReply.DoubleFailure)
    @Test fun doubleFailureCannotReuseAnEarlierGrant() =
        rearmBeforeCompletion(withdrawal = true, wakes = 3, reply = ProofReply.DoubleFailure)
    @Test fun missingReadAfterDispatcherFailureHoldsTheEarlierAlarm() =
        rearmBeforeCompletion(withdrawal = false, wakes = 3, reply = ProofReply.LostRead)
    @Test fun aThrowingRearmReplyCannotRestoreAnEarlierAlarm() =
        rearmBeforeCompletion(withdrawal = false, wakes = 3, reply = ProofReply.Throwing)

    @Test fun retirementWithMissingBudgetHoldsBothSaves() {
        rollbackAfterProof(ProofReply.MissingBudget)
        rearmBeforeCompletion(withdrawal = true, wakes = 3, reply = ProofReply.MissingBudget)
    }

    @Test fun retirementWithForeignBudgetHoldsBothSaves() {
        rollbackAfterProof(ProofReply.ForeignBudget)
        rearmBeforeCompletion(withdrawal = false, wakes = 3, reply = ProofReply.ForeignBudget)
    }

    @Test fun retirementWithForeignPlatformHoldsBothSaves() {
        rollbackAfterProof(ProofReply.ForeignPlatform)
        rearmBeforeCompletion(withdrawal = true, wakes = 3, reply = ProofReply.ForeignPlatform)
    }

    @Test fun retirementWithForeignInstallationHoldsBothSaves() {
        rollbackAfterProof(ProofReply.ForeignInstallation)
        rearmBeforeCompletion(withdrawal = false, wakes = 3, reply = ProofReply.ForeignInstallation)
    }

    @Test fun retirementWithForeignPostHoldsBothSaves() {
        rollbackAfterProof(ProofReply.ForeignPost)
        rearmBeforeCompletion(withdrawal = true, wakes = 3, reply = ProofReply.ForeignPost)
    }

    @Test fun retirementWithForeignSelectionHoldsBothSaves() {
        rollbackAfterProof(ProofReply.ForeignSelection)
        rearmBeforeCompletion(withdrawal = false, wakes = 3, reply = ProofReply.ForeignSelection)
    }

    @Test fun aNewSelectionCannotBorrowEvenOneSlotFromTheUnconfirmedRemoval() {
        val old = Slot(Registration(key, 31, key.initialEnd, 4), true)
        val next = key.copy(occurrence = key.occurrence + 1)
        val fresh = Slot(old.registration.copy(key = next, id = 32), true)
        var direct = Reading(key, old, old, old, old)
        val owner = Owner { direct }
        assertFalse(owner.remove(old.registration, direct) { Dispatch.Unconfirmed })
        val complete = Reading(next, fresh, fresh, fresh, fresh)
        for (invalid in listOf(null, old, old.copy(present = false), fresh.copy(
            registration = fresh.registration.copy(revision = 3),
        ))) {
            for (mixed in listOf(
                complete.copy(budget = invalid), complete.copy(platform = invalid),
                complete.copy(installed = invalid), complete.copy(posted = invalid),
            )) {
                direct = mixed
                assertFalse(owner.applyIfCurrent(mixed) { fail("incomplete new authority") })
            }
        }
        direct = complete
        assertTrue(owner.applyIfCurrent(complete) { true })
    }

    @Test fun aFreshReceiptCannotReplaceAnAcceptedSlotOrSkipAWake() {
        val initial = Registration(key, 31, key.initialEnd, 1)
        val accepted = initial.copy(revision = 2)
        val next = initial.copy(revision = 3)
        val gap = initial.copy(revision = 4)
        fun reading(target: Registration, granted: Boolean): Reading {
            val live = Slot(target, true)
            return Reading(key, live.copy(present = granted), live, live, live)
        }
        // Try the ordinary successor and the observed gap on separate owners. A gap is irreversible evidence.
        for (granted in listOf(true, false)) for (sawGap in listOf(true, false)) {
            var retained = reading(initial, granted)
            lateinit var command: Owner.Removal
            var receipt = Owner.Rearm(accepted, gap)
            val owner = Owner({ Owner.Retirement(command, accepted) }, { receipt }) { retained }
            assertFalse(owner.remove(initial, retained) {
                command = it
                Dispatch.Unconfirmed
            })
            retained = reading(accepted, granted)
            assertTrue(owner.resume(initial, accepted, retained))
            if (sawGap) {
                retained = reading(gap, granted)
                assertFalse(owner.resume(accepted, gap, retained))
                receipt = Owner.Rearm(next, gap)
                assertFalse(owner.resume(next, gap, retained))
            }
            receipt = Owner.Rearm(accepted, next)
            val exact = reading(next, granted)
            for (invalid in listOf(
                reading(next, !granted), exact.copy(authorized = null), exact.copy(platform = null),
                exact.copy(installed = Slot(next, false)), exact.copy(posted = Slot(accepted, true)),
            )) {
                retained = invalid
                assertFalse(owner.resume(accepted, next, invalid))
            }
            retained = exact
            if (sawGap) {
                assertFalse(owner.resume(accepted, next, retained), "rolled-back intermediate revision")
                receipt = Owner.Rearm(accepted, gap, listOf(exact))
                retained = reading(gap, granted)
                assertTrue(owner.resume(accepted, gap, retained))
            } else assertTrue(owner.resume(accepted, next, retained))
            retained = reading(accepted, granted)
            assertFalse(owner.applyIfCurrent(retained) { fail("old accepted slot") })
            assertFalse(command.mutate { fail("retired removal") })
        }
    }

    @Test fun retirementRejectsEvenAFormerlyValidAcknowledgmentAfterRollback() {
        val old = OwnPaceCleanup.Registration(key, 31, key.initialEnd, 1)
        val next = old.copy(revision = 2)
        fun reading(registration: OwnPaceCleanup.Registration, present: Boolean): OwnPaceCleanup.Reading {
            val slot = OwnPaceCleanup.Slot(registration, present)
            return OwnPaceCleanup.Reading(key, slot.copy(present = false), slot, slot, slot)
        }
        var actual = reading(old, true)
        lateinit var removal: Owner.Removal
        val owner = Owner({ Owner.Retirement(removal, next) }) { actual }
        assertFalse(owner.remove(old, actual) {
            removal = it
            Dispatch.Unconfirmed
        })
        assertTrue(removal.mutate { actual = reading(old, false) })
        val removed = actual
        actual = reading(next, true)
        assertFalse(removal.cleared { fail("old callback cleared the rearm") })
        assertTrue(owner.resume(old, next, actual))
        assertFalse(owner.resume(old, next, actual))
        actual = removed
        assertFalse(removal.cleared { fail("rolled-back acknowledgment") })
        assertFalse(owner.applyIfCurrent(actual) { fail("rolled-back removal") })
    }

    @Test fun matchingOccurrenceAloneCannotAuthorizeEitherCompletion() {
        val target = OwnPaceCleanup.Registration(key, 23, key.initialEnd, 1)
        fun reading(registration: OwnPaceCleanup.Registration, present: Boolean): OwnPaceCleanup.Reading {
            val alarm = OwnPaceCleanup.Slot(registration, present)
            return OwnPaceCleanup.Reading(key, alarm.copy(present = false), alarm, alarm, alarm)
        }
        var retained = reading(target, true)
        val owner = OwnPaceCleanup.Owner { retained }
        lateinit var pending: OwnPaceCleanup.Owner.Removal
        assertFalse(owner.remove(target, retained) {
            pending = it
            Dispatch.Unconfirmed
        })
        val others = listOf(target.copy(id = 24), target.copy(due = target.due + 1), target.copy(revision = 2))
        for (other in others) {
            retained = reading(other, true)
            assertFalse(pending.mutate { fail("foreign cancellation") })
        }
        retained = reading(target, true)
        assertTrue(pending.mutate { retained = reading(target, false) })
        for (other in others) {
            retained = reading(other, false)
            assertFalse(pending.cleared { fail("foreign acknowledgment") })
        }
        retained = reading(target, false)
        assertTrue(pending.cleared {})
        assertFalse(pending.cleared { fail("repeated acknowledgment") })
        retained = reading(target, true)
        assertFalse(pending.mutate { fail("repeated cancellation") })
    }

    @Test fun separateDismissalSurvivesInterruptionAndASecondAuthorizedWaitSurvivesBothOldSaves() {
        val live = Triple(preference, durable, notice)
        val effects = shiftedWait()
        val edited = Triple(preference, durable, notice)
        val stale = consumer()
        effects.pause = false
        effects.posted = true
        effects.dropDismissal = true
        assertFalse(stale.reconcile())
        effects.dropDismissal = false
        val confirm = interrupt(effects, throws = true)
        assertEquals(2, effects.cancellationAttempts)
        confirm()
        assertTrue(consumer().reconcile())
        effects.verify(pending = false)
        loseRelease = true
        assertFailsWith<IllegalStateException> { playOwn(consumer()) }
        assertNull(durable.current)
        assertEquals(1, releases)

        selectNextWait()
        val next = shiftedWait()
        assertSame(effects.owner, next.owner)
        assertNotEquals(effects.target, next.target)
        for ((prefs, saved, receipt) in listOf(live, edited)) {
            assertNull(LiveSettings.Visit.recover(selection, prefs, cadence, false, NotificationPermission.Granted, null))
            assertFalse(gate.replace(saved, saved))
            assertFalse(arrivals.replace(receipt, receipt))
            visit = fresh()
            assertFalse(stale.reconcile())
            assertFalse(effects.lateAlarm())
            assertEquals(Result.Held, playOwn(stale))
            assertEquals(first, durable.current?.gate)
        }
        next.pause = false
        assertTrue(consumer().reconcile())
        next.verify(pending = false)
        loseRelease = false
        assertEquals(Result.Released, playOwn(consumer()))
        visit = fresh()
        assertEquals(Result.Held, playOwn(consumer()))
        assertEquals(2, releases)
        assertEquals(0, sends)
    }

    @Test fun confirmedWithdrawalResumesOnlyTheAlarmAndUnknownReadsHoldPlay() {
        val effects = shiftedWait()
        assertFalse(consumer().reconcile())
        assertTrue(notice.closed)
        assertNull(assertNotNull(durable.current).gate)
        effects.verify(pending = true)
        val reading = assertNotNull(effects.read(authorized))
        val foreign = OwnPaceCleanup.Slot(effects.target.copy(revision = 0), true)
        for (missing in listOf(null, reading.copy(budget = null), reading.copy(platform = null),
            reading.copy(installed = null), reading.copy(posted = null), reading.copy(authorized = null),
            reading.copy(installed = foreign), reading.copy(platform = foreign, installed = foreign))) {
            effects.observe = { missing }
            visit = fresh()
            assertFalse(consumer().reconcile())
            assertEquals(Result.Held, playOwn(consumer()))
        }
        effects.verify(pending = true)
        effects.observe = { it }
        repeat(2) { assertTrue(consumer().reconcile()) }
        effects.verify(pending = false)
        assertEquals(0, sends + releases)
    }

    @Test fun agreeingForeignProjectionsCannotCloseTheArrivalOrGate() {
        val effects = shiftedWait()
        val original = effects.target
        for (other in listOf(original.copy(id = original.id + 1), original.copy(revision = 0),
            original.copy(due = key.initialEnd), original.copy(key = key.copy(episode = key.episode + 1)),
            original.copy(key = key.copy(setAt = start - 1)), original.copy(key = key.copy(initialEnd = start + 1)),
            original.copy(key = key.copy(title = "foreign")), original.copy(key = key.copy(occurrence = 99)))) {
            val wrong = OwnPaceCleanup.Slot(other, true)
            effects.observe = { it.copy(budget = wrong, platform = wrong, installed = wrong) }
            assertFalse(consumer().reconcile())
            effects.observe = { it.copy(installed = wrong) }
            assertFalse(consumer().reconcile())
            assertFalse(notice.closed)
            assertEquals(first, durable.current?.gate)
        }
        effects.observe = { it.copy(budget = OwnPaceCleanup.Slot(original, false)) }
        assertFalse(consumer().reconcile())
        assertEquals(0, effects.withdrawals + sends + releases)
        assertEquals(first, durable.current?.gate)
    }

    @Test fun successfulCancelStillRequiresIndependentInstallationConfirmation() {
        val effects = shiftedWait()
        effects.pause = false
        effects.afterWithdrawal = { assertFalse(consumer().reconcile()) }
        effects.afterCancellation = { effects.observe = { it.copy(installed = null) } }
        assertFalse(consumer().reconcile())
        assertEquals(Result.Held, playOwn(consumer()))
        effects.verify(pending = false)
        visit = fresh()
        effects.observe = { it }
        assertTrue(consumer().reconcile())
        effects.verify(pending = false)
        assertEquals(Result.Released, playOwn(consumer()))
        assertEquals(1, releases)
    }

    @Test fun residualNotificationRequiresItsOwnBindingAndDoesNotCancelTheAlarmTwice() {
        val effects = shiftedWait()
        effects.pause = false
        effects.posted = true
        effects.dropDismissal = true
        assertFalse(consumer().reconcile())
        assertEquals(Result.Held, playOwn(consumer()))
        val wrong = OwnPaceCleanup.Slot(effects.target.copy(id = 87), true)
        effects.dropDismissal = false
        effects.observe = { it.copy(posted = wrong) }
        visit = fresh()
        assertFalse(consumer().reconcile())
        assertTrue(effects.posted)
        effects.observe = { it }
        assertTrue(consumer().reconcile())
        assertFalse(effects.posted)
        effects.verify(pending = false)
        assertEquals(0, releases + sends)
    }

    @Test fun interruptedRemovalCannotRetryFromTwoMatchingOldAlarmReports() {
        val effects = shiftedWait()
        val original = assertNotNull(effects.read(authorized))
        val wake = assertNotNull(visit.owner.record).wake
        effects.pause = false
        effects.delayRegistrationClear = true
        effects.posted = true
        effects.dropDismissal = true
        assertFalse(consumer().reconcile())
        val split = assertNotNull(effects.read(authorized))
        assertEquals(true, split.platform?.present)
        assertEquals(false, split.installed?.present)
        now = start - 60_000
        visit = fresh()
        effects.lateAlarm()
        assertFalse(app.foreground(visit))
        assertFalse(app.fire(visit, wake))
        for (report in listOf(split, split.copy(installed = original.installed),
            split.copy(platform = split.installed, installed = original.installed), original)) {
            effects.observe = { report }
            assertFalse(consumer().reconcile())
            assertEquals(Result.Held, playOwn(consumer()))
        }
        assertEquals(1, effects.cancellationAttempts)
        assertEquals(0, sends + releases)
        effects.confirmRegistrationClear()
        effects.observe = { it }
        effects.dropDismissal = false
        assertTrue(consumer().reconcile())
        effects.verify(pending = false)
        assertEquals(2, effects.cancellationAttempts)
        assertEquals(Result.Released, playOwn(consumer()))
        visit = fresh()
        assertEquals(Result.Held, playOwn(consumer()))
        assertEquals(1, releases)
    }

    @Test fun staleBudgetCannotAuthorizeAnotherWithdrawalAfterAnUncertainReply() {
        val effects = shiftedWait()
        val original = assertNotNull(effects.read(authorized))
        assertFalse(consumer().reconcile())
        assertEquals(false, assertNotNull(effects.read(authorized)).budget?.present)
        effects.observe = { original }
        visit = fresh()
        assertFalse(consumer().reconcile())
        assertEquals(Result.Held, playOwn(consumer()))
        effects.verify(pending = true)
        effects.observe = { it }
        assertTrue(consumer().reconcile())
        effects.verify(pending = false)
    }

    @Test fun staleNotificationCannotReappearWhileRegistrationRemovalIsUnconfirmed() {
        val effects = shiftedWait()
        effects.pause = false
        effects.delayRegistrationClear = true
        effects.posted = true
        assertFalse(consumer().reconcile())
        assertFalse(effects.posted)
        effects.confirmRegistrationClear()
        val stale = OwnPaceCleanup.Slot(effects.target, true)
        val foreign = stale.copy(registration = effects.target.copy(id = 73))
        for (report in listOf(null, stale, foreign, foreign.copy(present = false))) {
            effects.observe = { it.copy(posted = report) }
            visit = fresh()
            assertFalse(consumer().reconcile())
            assertEquals(Result.Held, playOwn(consumer()))
        }
        effects.observe = { it }
        assertTrue(consumer().reconcile())
        effects.verify(pending = false)
        assertEquals(1, effects.cancellationAttempts)
        assertEquals(0, sends + releases)
    }

    @Test fun replacementDuringWithdrawalKeepsTheNewBudgetAlarmAndGate() {
        val effects = shiftedWait()
        val old = consumer()
        val oldEdit = assertNotNull(own)
        effects.pause = false
        effects.afterWithdrawal = {
            key = key.copy(occurrence = key.occurrence + 1)
            authorized = key
            durable = GateControl.Receipt(GateControl.Saved(key.occurrence, first), start)
            notice = Receipt(key)
            visit = fresh()
            now = start
            assertTrue(app.finish(visit, Lines("sender", "sample", "public")))
            effects.replace(key)
        }
        assertFalse(old.reconcile())
        assertFalse(old.reconcile())
        assertFalse(consumer(oldEdit).reconcile())
        assertEquals(Result.Held, playOwn(consumer(oldEdit)))
        effects.verifyReplacement()
        assertEquals(first, durable.current?.gate)
        assertFalse(notice.closed)
        assertEquals(0, sends + releases)
    }

    @Test fun lostRepliesBeforeAnyAbsenceCannotRepeatEffectsOrSpendEitherSave() {
        val live = Triple(preference, durable, notice)
        val effects = shiftedWait()
        val changed = Triple(preference, durable, notice)
        val before = assertNotNull(effects.read(authorized))
        effects.afterWithdrawal = {
            effects.observe = { before }
            assertFalse(effects.lateAlarm())
            assertFalse(consumer().reconcile())
        }
        repeat(2) {
            visit = fresh()
            assertFalse(consumer().reconcile())
            assertEquals(Result.Held, playOwn(consumer()))
        }
        effects.verify(pending = true)
        effects.observe = { it }
        val afterBudget = assertNotNull(effects.read(authorized))
        effects.afterCancellation = {
            effects.observe = { afterBudget }
            assertFalse(effects.lateAlarm())
            assertFalse(consumer().reconcile())
        }
        repeat(2) {
            now = start - 60_000
            visit = fresh()
            assertFalse(consumer().reconcile())
            assertEquals(Result.Held, playOwn(consumer()))
        }
        assertEquals(1, effects.cancellationAttempts)
        assertEquals(0, releases + sends)
        effects.observe = { it }
        assertTrue(consumer().reconcile())
        loseRelease = true
        assertFailsWith<IllegalStateException> { playOwn(consumer()) }
        for ((prefs, saved, receipt) in listOf(live, changed)) {
            assertEquals(prefs == preference, LiveSettings.Visit.recover(
                selection, prefs, cadence, false, NotificationPermission.Granted, null,
            ) != null)
            assertFalse(gate.replace(saved, saved))
            assertFalse(arrivals.replace(receipt, receipt))
            visit = fresh()
            assertFalse(effects.lateAlarm())
            assertFalse(app.foreground(visit))
            assertEquals(Result.Held, playOwn(consumer()))
        }
        effects.verify(pending = false)
        assertEquals(1, releases)
        assertEquals(0, sends)
    }

    @Test fun lostDismissalReplyWithOnlyStalePositiveReportsHoldsWithoutAnotherDismissal() {
        val effects = shiftedWait()
        effects.pause = false
        effects.posted = true
        effects.dropDismissal = true
        assertFalse(consumer().reconcile())
        val posted = assertNotNull(effects.read(authorized))
        effects.observe = { it.copy(posted = OwnPaceCleanup.Slot(effects.target, false)) }
        assertFalse(consumer().reconcile())
        assertEquals(Result.Held, playOwn(consumer()))
        assertTrue(effects.posted)
        effects.observe = { it }
        effects.dropDismissal = false
        effects.afterCancellation = { effects.observe = { posted } }
        repeat(3) {
            visit = fresh()
            assertFalse(consumer().reconcile())
            assertEquals(Result.Held, playOwn(consumer()))
        }
        assertEquals(2, effects.cancellationAttempts)
        effects.observe = { it }
        assertTrue(consumer().reconcile())
        effects.verify(pending = false)
        assertEquals(Result.Released, playOwn(consumer()))
        assertEquals(1, releases)
    }

    @Test fun sharedClaimRejectsNestedReceiverAndAReplacedOccurrenceWithoutBlockingItsOwnEffect() {
        val effects = shiftedWait()
        val old = assertNotNull(effects.read(authorized))
        assertTrue(effects.owner.applyIfCurrent(old) {
            assertFalse(effects.lateAlarm())
            assertFalse(consumer().reconcile())
            assertEquals(0, effects.withdrawals)
            true
        })
        assertFalse(consumer().reconcile())
        val pending = assertNotNull(effects.read(authorized))
        val next = key.copy(occurrence = key.occurrence + 1)
        effects.replace(next)
        effects.observe = { pending }
        assertFalse(consumer().reconcile())
        assertEquals(0, effects.cancellationAttempts)
        effects.verifyReplacement()
        effects.observe = { it }
        authorized = next
        val replacement = assertNotNull(effects.read(next))
        assertEquals(next, replacement.installed?.registration?.key)
        assertEquals(replacement.budget, replacement.installed)
        assertEquals(replacement.platform, replacement.installed)
        assertFalse(effects.owner.applyIfCurrent(pending) { fail("stale cancellation") })
        assertTrue(effects.owner.applyIfCurrent(replacement) { true })
        assertEquals(0, releases + sends)
    }

    @Test fun restoredCopiesCannotRepeatTheReleaseAfterPartialCleanup() {
        val live = Triple(preference, durable, notice)
        val effects = shiftedWait()
        val pending = Triple(preference, durable, notice)
        assertFalse(consumer().reconcile())
        now = start - 60_000
        visit = fresh()
        assertTrue(consumer().reconcile())
        loseRelease = true
        assertFailsWith<IllegalStateException> { playOwn(consumer()) }
        for ((prefs, saved, receipt) in listOf(live, pending)) {
            val restored = LiveSettings.Visit.recover(
                selection, prefs, cadence, false, NotificationPermission.Granted, null,
            )
            assertEquals(prefs == preference, restored != null)
            assertFalse(gate.replace(saved, saved))
            assertFalse(arrivals.replace(receipt, receipt))
            visit = fresh()
            assertFalse(app.finish(visit, assertNotNull(receipt.pending).lines))
            assertFalse(consumer().reconcile())
            assertEquals(Result.Held, playOwn(consumer()))
        }
        effects.verify(pending = false)
        assertNull(durable.current)
        assertEquals(1, releases)
        assertEquals(0, sends)
    }
}
