package studio.app.live

import kotlin.test.*
import studio.app.live.ArrivalCoordinator.*
import studio.engine.director.GateControl
import studio.engine.director.GateControl.Result
import studio.engine.session.EpisodeHandover
import studio.engine.syntheticHandovers
import studio.engine.world.EpisodeKey
import studio.services.core.access.*
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
import studio.ui.hub.live.NotificationPermission
import studio.ui.hub.live.Surface
import studio.ui.hub.live.Visit as Page
import studio.ui.hub.live.deliveryRow

class RequestEpisodeTest {
    private val target: EpisodeKey = (syntheticHandovers()[0] as EpisodeHandover.Available).key
    private val key: Key = Key(12, target.title.value, target.episode, 0, 100)
    private val unit = UnitId(key.title, "pack", "v1", key.episode)
    private val installed = ChapterDelivery(unit, listOf(RequiredFile(unit, 4)),
        mapOf(unit to DeliveryState.Installed), setOf(unit), false, true, true, 0)
    private val saved = GateControl.Saved(12, GateControl.SetGate(100, GateControl.Reason.NextDay))
    private var durable = GateControl.Receipt(saved, 0)
    private var receipt = Receipt(key)
    private var now = 99L
    private var clears = 0
    private var sends = 0
    private var releases = 0
    private var loseReply = false
    private var denySpend = false
    private var denyNotice = false
    private var dropSchedule = false
    private var dropClear = false
    private var alarm: Wake? = null
    private var posted = false
    private val edit = OwnPace(key, 9)
    private var own: OwnPace? = null
    private var installedFor = key
    private var loseGateReply = false
    private var schedules = 0
    private var visit: Visit? = null
    private fun read(
        outcome: Int = 0, completed: Set<EpisodeKey> = setOf(target.copy(episode = 1)),
        chapter: ChapterDelivery = installed, revision: Long = 7, occurrence: Long = 12,
    ): SelectionDelivery {
        val gate = durable.current?.gate?.let { Gate(it.untilEpochMs, WaitReason.NextDay) }
        val pace = if (own == null) Pace.Live else Pace.Own
        val source = SelectedEpisode(91, revision, occurrence, syntheticHandovers()[outcome], pace, gate)
        return SelectionDelivery(source, target, unit, completed, chapter)
    }
    private var selected: SelectionDelivery? = read()
    private var afterClear: () -> SelectionDelivery? = { read() }
    private val gate = object : GateControl.Journal {
        override fun selected() = durable.copy()
        override fun replace(previous: GateControl.Receipt, next: GateControl.Receipt): Boolean {
            if (previous != durable || (next.current == null && denySpend)) return false
            durable = next
            if (next.current != null) selected = afterClear()
            return true
        }
    }
    private val notifications = object : Journal {
        override fun selected() = receipt.copy()
        override fun replace(previous: Receipt, next: Receipt): Boolean {
            if (previous != receipt || denyNotice) return false
            receipt = next
            return true
        }
    }
    private fun restore() = Visit(assertNotNull(Occurrence.recover(key, notifications, CadenceMath::effectiveEnd)))
        .also { visit = it }
    private val app = ArrivalCoordinator({ visit }, { now }, CadenceMath::effectiveEnd, { _, wake, _ ->
        schedules++
        assertEquals(wake.due, receipt.pending?.due)
        if (!dropSchedule) alarm = wake
    },
        { _, _, _ ->
            sends++
            posted = true
        }, {
            assertNull(assertNotNull(durable.current).gate)
            if (!dropClear) {
                alarm = null
                posted = false
            }
            clears++
        })
    private val first: Visit = restore().also { assertTrue(app.finish(it, Lines("sender", "sample", "public"))) }
    private val observed = assertNotNull(selected)
    private val page = Page(key.title, Surface.TitlePage, 1, EpisodeAccess.Ready, null, NotificationPermission.Disabled)
    private fun request(
        owner: Visit = first, view: SelectionDelivery = assertNotNull(selected), intent: GateControl.OpenNow? = null,
    ) = app.requestEpisode(owner, view, { selected }, gate, { alarm }, now, intent, ::state) {
        assertNull(durable.current)
        assertTrue(receipt.closed)
        assertNull(alarm)
        releases++
        if (loseReply) error("lost reply")
    }
    private val row = deliveryRow(page, observed, AccessPolicy { now }, { selected }, { "at $it" }) {
        request(view = it, intent = GateControl.OpenNow)
    }

    private fun state(): OwnPaceState? {
        val choice = own ?: return null
        val retained = durable.current ?: return null
        if (durable.initial != saved || durable.setAt != key.setAt || retained.occurrence != key.occurrence) return null
        return OwnPaceState(choice, installedFor, retained.gate != null, alarm, posted)
    }

    private fun reconcile(owner: Visit) = app.reconcileOwnPace(owner, edit, ::state) { choice ->
        val retained = durable.current ?: return@reconcileOwnPace false
        own == choice && gate.replace(durable, durable.copy(current = retained.copy(gate = null))) && !loseGateReply
    }

    @Test fun ownPaceSupersedesInterruptedHourEditAndRollbackWithoutPlaying() {
        dropSchedule = true
        now = -40
        assertTrue(app.foreground(first, newEnd = 200))
        assertEquals(160L, receipt.pending?.due)
        assertEquals(100L, alarm?.due)
        own = edit
        val current = restore()
        assertTrue(reconcile(current))
        assertTrue(reconcile(current))
        assertNull(alarm)
        assertNull(assertNotNull(durable.current).gate)
        assertTrue(receipt.closed)
        assertEquals(1, clears)
        assertEquals(0, sends + releases)
        now = -100
        assertSame(EpisodeAccess.Ready, AccessPolicy { now }.access(assertNotNull(selected)) { selected })
        assertEquals(Result.Released, request(current))
        assertEquals(1, releases)
    }

    @Test fun lostClearReplyAndStaleAlarmAreRepairedAfterClose() {
        own = edit
        loseGateReply = true
        assertFalse(reconcile(first))
        assertTrue(receipt.closed)
        assertNull(assertNotNull(durable.current).gate)
        assertNotNull(alarm)
        loseGateReply = false
        dropClear = true
        assertFalse(reconcile(restore()))
        assertEquals(Result.Held, request(restore()))
        dropClear = false
        assertTrue(reconcile(restore()))
        assertNull(alarm)
        assertEquals(0, releases + sends)
    }

    @Test fun postedNoticeWithNoAlarmStillRequiresCancellationAfterClockRollback() {
        now = 100
        val old = assertNotNull(alarm)
        assertTrue(app.fire(first, old))
        alarm = null
        own = edit
        now = -40
        dropClear = true
        assertFalse(reconcile(first))
        assertTrue(posted)
        assertEquals(Result.Held, request(restore()))
        dropClear = false
        val fresh = restore()
        assertTrue(reconcile(fresh))
        assertFalse(posted)
        assertFalse(app.fire(fresh, old))
        assertEquals(0, releases)
        assertEquals(1, sends)
        assertEquals(Result.Released, request(fresh))
    }

    @Test fun oldPreferencesUnknownEffectsAndWrongOccurrenceCannotCloseTheWait() {
        for (choice in listOf(null, edit.copy(revision = 8), edit.copy(key = key.copy(occurrence = 13)))) {
            own = choice
            assertFalse(reconcile(first))
        }
        own = edit
        assertFalse(app.reconcileOwnPace(first, edit, { null }) { fail("unknown") })
        assertFalse(reconcile(Visit(first.owner)))
        installedFor = key.copy(occurrence = 13)
        assertFalse(reconcile(first))
        assertFalse(receipt.closed)
        assertEquals(saved, durable.current)
        assertEquals(0, clears + sends + releases)
    }

    @Test fun staleLivePageCannotBypassOwnPaceNoticeRepair() {
        now = 100
        assertTrue(app.fire(first, assertNotNull(alarm)))
        alarm = null
        dropClear = true
        durable = durable.copy(current = saved.copy(gate = null))
        selected = read()
        own = edit
        assertFalse(reconcile(first))
        assertTrue(posted)
        assertEquals(Result.Held, request())
        assertEquals(0, releases)
    }

    @Test fun settingsReplacementDuringGateWriteDoesNotCancelAnUnrelatedAlarm() {
        own = edit
        afterClear = {
            own = edit.copy(revision = 10)
            read()
        }
        assertFalse(reconcile(first))
        assertTrue(receipt.closed)
        assertNotNull(alarm)
        assertEquals(0, clears + sends + releases)
    }

    @Test fun twoRestoredDisplaysCannotSpendAnOwnPacePlayAgain() {
        val copies = List(2) { read() }
        own = edit
        assertTrue(reconcile(first))
        loseReply = true
        assertFailsWith<IllegalStateException> { request() }
        now = -40
        for (old in copies) {
            selected = old
            val current = restore()
            assertFalse(reconcile(current))
            assertEquals(Result.Held, request(current))
            selected = read()
            assertEquals(Result.Held, request(current))
        }
        assertNull(durable.current)
        assertEquals(1, releases)
        assertEquals(0, sends)
    }

    @Test fun deadlineRechecksPackAndKeepsClearedGateForAnExplicitRetry() {
        val early = assertNotNull(row.observe())
        assertEquals("at 100", early.arrival)
        assertEquals(Result.Waiting, request())
        now++
        assertFalse(row.openNow(early))
        assertSame(EpisodeAccess.Ready, row.observe()?.access)
        assertEquals(0, releases)
        afterClear = { read(outcome = 1) }
        assertEquals(Result.Held, request())
        assertNull(assertNotNull(durable.current).gate)
        assertEquals(0, releases)
        assertEquals(1, clears)
        selected = read()
        assertEquals(Result.Released, request(restore()))
        assertEquals(1, releases)
        assertEquals(0, sends)
    }

    @Test fun spentNoticeAndChangedCompletionCannotReveal() {
        now++
        assertTrue(app.fire(first, assertNotNull(first.owner.record).wake))
        assertTrue(receipt.spent)
        assertEquals(saved, durable.current)
        afterClear = { read(completed = observed.completed + target) }
        assertEquals(Result.Held, request())
        assertNull(assertNotNull(durable.current).gate)
        assertSame(EpisodeAccess.Ready, AccessPolicy { now }.access(assertNotNull(selected)) { selected })
        assertEquals(Result.Held, request(restore()))
        assertEquals(1, sends)
        assertEquals(0, releases)
    }

    @Test fun freeExitAlsoRequeriesVerificationBeforeSpending() {
        afterClear = { read(chapter = installed.copy(verified = emptySet())) }
        val display = assertNotNull(row.observe())
        assertTrue(row.openNow(display))
        assertFalse(row.openNow(display))
        assertNull(assertNotNull(durable.current).gate)
        assertEquals(1, clears)
        assertEquals(0, releases)
    }

    @Test fun editedHourHoldsAStaleGate() {
        assertTrue(app.foreground(first, newEnd = 200))
        now++
        assertEquals(Result.Held, request())
        assertEquals(saved, durable.current)
        assertEquals(200L, receipt.pending?.due)
        assertEquals(0, clears + releases)
    }

    @Test fun rollbackReplacesTheAlarmAndRetiresBothStaleActions() {
        val old = assertNotNull(alarm)
        now = -40
        assertEquals(Result.Waiting, request())
        assertEquals(60L, durable.current?.gate?.untilEpochMs)
        assertEquals(60L, receipt.pending?.due)
        assertEquals(60L, alarm?.due)
        assertEquals(Result.Held, request(view = observed, intent = GateControl.OpenNow))
        now = 59
        assertEquals(Result.Waiting, request())
        assertEquals(2, schedules)
        assertEquals(0, releases)
        now++
        assertFalse(app.fire(first, old))
        assertTrue(app.fire(first, assertNotNull(alarm)))
        assertEquals(Result.Released, request())
        assertEquals(Result.Held, request(restore()))
        assertEquals(1, releases)
        assertEquals(1, sends)
    }

    @Test fun restartAfterGateOnlyCommitPreservesTheEarlierSample() {
        denyNotice = true
        now = -40
        assertEquals(Result.Held, request())
        assertEquals(60L, durable.current?.gate?.untilEpochMs)
        assertEquals(100L, receipt.pending?.due)
        denyNotice = false
        now = 50
        val fresh = restore()
        assertEquals(Result.Waiting, request(fresh))
        assertEquals(-40L, receipt.pending?.earliest)
        assertEquals(60L, alarm?.due)
        now = 60
        assertEquals(Result.Released, request(restore()))
        assertEquals(1, releases)
        assertEquals(0, sends)
    }

    @Test fun restartAfterNoticeOnlyCommitNeverExtendsTheWait() {
        now = -40
        assertTrue(app.foreground(first))
        assertEquals(100L, durable.current?.gate?.untilEpochMs)
        val old = assertNotNull(alarm)
        now = 10
        val fresh = restore()
        assertEquals(Result.Waiting, request(fresh))
        assertEquals(60L, durable.current?.gate?.untilEpochMs)
        assertEquals(60L, alarm?.due)
        now = 60
        assertFalse(app.fire(fresh, old))
        assertEquals(Result.Released, request(fresh))
        assertEquals(1, releases)
    }

    @Test fun lostScheduleIsCheckedEvenWhenBothReceiptsAgree() {
        now = -40
        dropSchedule = true
        assertEquals(Result.Held, request())
        assertEquals(100L, alarm?.due)
        assertEquals(60L, receipt.pending?.due)
        assertEquals(60L, durable.current?.gate?.untilEpochMs)
        dropSchedule = false
        val fresh = restore()
        assertEquals(Result.Waiting, request(fresh))
        assertSame(fresh.owner.record?.wake, alarm)
        now = -90
        assertEquals(Result.Waiting, request(fresh))
        assertEquals(10L, alarm?.due)
        assertEquals(0, releases + sends)
        assertEquals(Result.Released, request(fresh, intent = GateControl.OpenNow))
    }

    @Test fun spentNotificationRemainsSpentAcrossRollback() {
        now = 100
        assertTrue(app.fire(first, assertNotNull(alarm)))
        alarm = null
        now = -40
        assertEquals(Result.Waiting, request())
        assertEquals(1, schedules)
        assertEquals(0, releases)
        now = 60
        val fresh = restore()
        assertFalse(app.fire(fresh, assertNotNull(fresh.owner.record).wake))
        assertEquals(Result.Released, request(fresh))
        assertEquals(1, sends)
        assertEquals(1, releases)
    }

    @Test fun sameDueWithAnEditedHourIsNotRollback() {
        now = -40
        assertTrue(app.foreground(first, newEnd = 140))
        assertEquals(100L, receipt.pending?.due)
        now = 100
        assertEquals(Result.Held, request())
        assertEquals(0, releases + clears)
    }

    @Test fun differentOriginalIntervalIsNotRollback() {
        durable = durable.copy(setAt = -1)
        now = 100
        assertEquals(Result.Held, request())
        assertEquals(0, releases + clears)
    }

    @Test fun editedHourAfterInterruptedClearNeedsReconciliation() {
        denyNotice = true
        now = 100
        assertEquals(Result.Held, request())
        assertNull(assertNotNull(durable.current).gate)
        denyNotice = false
        val fresh = restore()
        now = 50
        assertTrue(app.foreground(fresh, newEnd = 200))
        assertEquals(Result.Held, request(fresh))
        assertEquals(200L, alarm?.due)
        assertEquals(0, releases + clears)
    }

    @Test fun staleInstalledAlarmAfterClearHoldsUntilWriterConfirmsCleanup() {
        dropClear = true
        now = 100
        assertEquals(Result.Held, request())
        assertTrue(receipt.closed)
        assertNotNull(alarm)
        val fresh = restore()
        assertEquals(Result.Held, request(fresh))
        assertEquals(0, releases)
        alarm = null
        assertEquals(Result.Released, request(fresh))
        assertEquals(1, releases)
        assertEquals(1, clears)
    }

    @Test fun replacementAndFailedSpendHoldTheSameOccurrence() {
        now++
        afterClear = { read(revision = 8) }
        assertEquals(Result.Held, request())
        assertNull(assertNotNull(durable.current).gate)
        selected = read(occurrence = 13)
        assertEquals(Result.Held, request())
        selected = read()
        denySpend = true
        assertEquals(Result.Held, request())
        assertNotNull(durable.current)
        assertEquals(0, releases)
    }

    @Test fun lostReplyAndTwoRolledBackCopiesCannotReleaseTwice() {
        val copies = List(2) { saved.copy() to receipt.copy() }
        now++
        loseReply = true
        assertFailsWith<IllegalStateException> { request() }
        for ((oldGate, oldNotice) in copies) {
            assertNotEquals(oldNotice, receipt)
            assertNotEquals(oldGate, durable.current)
            val restored = restore()
            selected = observed
            assertEquals(Result.Held, request(restored))
            selected = read()
            assertEquals(Result.Held, request(restored))
        }
        assertEquals(1, clears)
        assertEquals(1, releases)
    }
}
