package studio.app.live

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset.UTC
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
import studio.ui.hub.live.ChoiceCadence
import studio.ui.hub.live.LiveSettings
import studio.ui.hub.live.LiveSettings.HourEdit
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
    private val key: Key = Key(12, target.title.value, target.episode, start, end(original))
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
    private var dropAlarm = false
    private var alarm: Installation? = Installation(key, null)
    private var releases = 0
    private var sends = 0
    private var writes = 0
    private val first = GateControl.SetGate(key.initialEnd, GateControl.Reason.NextDay)
    private var durable = GateControl.Receipt(GateControl.Saved(key.occurrence, first), start)
    private var notice = Receipt(key)

    private val settings = object : OpeningJournal {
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
    private val app = ArrivalCoordinator({ visit.takeIf { authorized == key } }, { now }, CadenceMath::effectiveEnd,
        { _, wake, _ -> alarm = Installation(key, wake) }, { _, _, _ -> sends++ },
        { if (!dropAlarm) alarm = Installation(key, null) })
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
        val unit = UnitId(key.title, "pack", "v1", key.episode)
        val installed = ChapterDelivery(unit, listOf(RequiredFile(unit, 4)),
            mapOf(unit to DeliveryState.Installed), setOf(unit), false, true, true, 0)
        val source = SelectedEpisode(91, 7, key.occurrence, handover, Pace.Live, null)
        val completed = setOf(target.copy(episode = target.episode - 1))
        val observed = SelectionDelivery(source, target, unit, completed, installed)
        return app.requestEpisode(visit, observed, { observed.takeIf { !pending && edit.current(settings, cadence) } },
            gate, { alarm?.wake }, now) {
            assertNull(durable.current)
            assertTrue(notice.closed)
            assertEquals(Installation(key, null), alarm)
            releases++
            if (loseRelease) error("lost release reply")
        }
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
}
