package studio.platform

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset.UTC
import kotlin.test.*
import studio.app.live.ArrivalCoordinator
import studio.app.live.ArrivalCoordinator.*
import studio.app.live.OwnPaceConsumer
import studio.app.live.requestEpisode
import studio.engine.director.GateControl
import studio.engine.director.GateControl.Result
import studio.engine.session.EpisodeHandover
import studio.engine.syntheticHandovers
import studio.engine.world.EpisodeKey
import studio.platform.notify.*
import studio.services.core.access.*
import studio.services.core.delivery.DeliveryState
import studio.services.core.delivery.UnitId
import studio.services.core.notify.*
import studio.ui.hub.live.ChoiceCadence
import studio.ui.hub.live.LiveSettings
import studio.ui.hub.live.LiveSettings.HourEdit
import studio.ui.hub.live.LiveSettings.OwnEdit
import studio.ui.hub.live.LiveSettings.Receipt as Preference
import studio.ui.hub.live.LiveSettings.Selection
import studio.ui.hub.live.NotificationPermission

internal class MissedShiftTest {
    private val handover: EpisodeHandover.Available = syntheticHandovers().first() as EpisodeHandover.Available
    private val target: EpisodeKey = handover.key
    private val start = Instant.parse("2026-01-01T18:00:00Z").toEpochMilli()
    private val original = LocalTime.of(8, 30)
    private val cadence = ChoiceCadence(true, Pace.Live, original, LocalTime.of(22, 0), LocalTime.of(7, 0))
    private fun end(time: LocalTime) = CadenceMath.nextOpen(start, UTC, time, LocalTime.MIDNIGHT)
    private var key: Key = Key(12, target.title.value, target.episode, start, end(original))
    private var authorized: Key? = key
    private var now = start
    private var selection: Selection? = Selection(key.title, key.occurrence, 8)
    private val values = LiveSettings.Values(Pace.Live, original, LiveSettings.Display.Story, false)
    private var preference = Preference(assertNotNull(selection), values)
    private var releases = 0
    private var sends = 0
    private val first = GateControl.SetGate(key.initialEnd, GateControl.Reason.NextDay)
    private var durable = GateControl.Receipt(GateControl.Saved(key.occurrence, first), start)
    private var notice = Receipt(key)

    private var own: OwnEdit? = null
    private val settings = object : LiveSettings.OwnJournal {
        override fun own() = own
        override fun replace(edit: OwnEdit): Boolean {
            if (own != null || selection != edit.before.selection || preference != edit.before ||
                edit.superseded != null || authorized != key || durable.current?.occurrence != key.occurrence ||
                edit.before.selection.occurrence != key.occurrence || notice.key != key) return false
            own = edit
            preference = edit.after
            selection = preference.selection
            visit = fresh()
            return false // Committed but the reply was lost before cleanup.
        }
        override fun selected() = selection
        override fun receipt() = preference
        override fun edit() = null
        override fun pending() = false
        override fun replace(edit: HourEdit) = false
        override fun settled(edit: HourEdit) = false
    }

    private val gate = object : GateControl.Journal {
        override fun selected() = durable
        override fun replace(previous: GateControl.Receipt, next: GateControl.Receipt): Boolean {
            if (authorized != key || previous != durable) return false
            durable = next
            return true
        }
    }
    private val arrivals = object : Journal {
        override fun selected() = notice
        override fun replace(previous: Receipt, next: Receipt): Boolean {
            if (authorized != key || previous != notice) return false
            notice = next
            return true
        }
    }
    private fun fresh() = Visit(assertNotNull(Occurrence.recover(authorized, arrivals, CadenceMath::effectiveEnd)))
    private var visit = fresh()
    private fun page(copy: Preference = preference) =
        LiveSettings.Visit.recover(selection, copy, cadence, false, NotificationPermission.Granted, null)

    private val budget = RetainedBudget()
    private var slot: RetainedBudget.Wake? = null
    private var alarm: ArrivalAlarm? = null
    private var registration: ArrivalAlarm? = null
    private var installed = OwnPaceConsumer.Effects(key, null, false)
    private lateinit var link: ArrivalLink<Wake>
    private var high = 0L
    private var dropRemoval = false
    private var posts = 0
    private var dispatches = 0
    private val cancelled = mutableListOf<ArrivalAlarm>()
    private val cleared = mutableListOf<String>()
    private val notifier = SystemNotifierImpl({}, { posts++ }, cleared::add)
    private val alarms = ArrivalAlarms(notifier, CadenceMath::effectiveEnd, {
        registration = it
        alarm = it
    }, {
        assertEquals(it, alarm?.title)
        cancelled += assertNotNull(alarm)
        alarm = null
    })
    private fun mirror() = slot?.let { ArrivalAlarm(it.id, it.title, it.due, it.revision) }
    private lateinit var send: () -> Unit
    private val app = ArrivalCoordinator(
        { visit.takeIf { authorized == key } }, { now }, CadenceMath::effectiveEnd,
        { _, wake, lines ->
            val info = ArrivalNotification(wake.title, lines.sender, lines.line, PublicArrival(key.title, "public"))
            assertTrue(alarms.schedule(++high, info, now, wake.due))
            link = ArrivalLink(key.occurrence, assertNotNull(alarm))
            installed = OwnPaceConsumer.Effects(key, wake, false)
            val charge = RetainedBudget.Wake(high, key.title, Kind.Arrival, wake.due)
            assertTrue(budget.scheduleArrival(charge, now) { send() })
            slot = charge
        },
        { _, _, _ -> sends++ },
        { selected ->
            val active = selected.owner.selectedKey()
            if (active != null && active == authorized && active == installed.key && notice.closed) {
                link.cancel(active.occurrence, registration, mirror()) { exact ->
                    if (dropRemoval || registration != exact || mirror() != exact) return@cancel false
                    budget.withdraw(exact.id)
                    slot = null
                    alarms.opened(exact.title)
                    registration = null
                    installed = installed.copy(alarm = null)
                    true
                }
            }
        },
    )
    private fun resolve(received: ArrivalAlarm): Wake? {
        val active = app.selectedKey(visit) ?: return null
        if (active != authorized || active != installed.key) return null
        if (page()?.delivery != LiveSettings.Display.Story) return null
        val record = visit.owner.record ?: return null
        val pending = ArrivalLink.Pending(active.occurrence, active.title, record.wake.due, record.wake, notice.spent)
        return link.resolve(received, active.occurrence, pending, registration, mirror())
    }
    private val candidate = Candidate(key.title, Kind.Arrival, QuietHours(cadence.quietStart, cadence.quietEnd), true)
    private val receiver = ArrivalReceiver(alarms, { now }) { received, at, post ->
        dispatches++
        val current = assertNotNull(slot)
        val wake = assertNotNull(resolve(received))
        val owner = visit
        val issued = link
        send = { issued.release(wake, { resolve(received) }, { app.fire(owner, it) }, post) }
        val answer = budget.fire(current, budget.authorize(current), at, UTC, candidate)
        if (answer is BudgetVerdict.Shift) {
            slot = current.copy(due = answer.toEpochMs, revision = current.revision + 1)
            answer.toEpochMs
        } else null
    }

    private fun playOwn(consuming: OwnPaceConsumer): Result {
        val state = consuming::state
        val unit = UnitId(key.title, "pack", "v1", key.episode)
        val files = ChapterDelivery(unit, listOf(RequiredFile(unit, 4)),
            mapOf(unit to DeliveryState.Installed), setOf(unit), false, true, true, 0)
        val source = SelectedEpisode(91, 7, key.occurrence, handover, Pace.Own, null)
        val completed = setOf(target.copy(episode = target.episode - 1))
        val observed = SelectionDelivery(source, target, unit, completed, files)
        return app.requestEpisode(visit, observed, { observed.takeIf { state() != null } },
            gate, { installed.alarm }, now, ownPace = state) {
            assertNull(durable.current)
            assertTrue(notice.closed)
            assertNull(installed.alarm)
            releases++
            error("lost release reply")
        }
    }

    private fun consumer(edit: OwnEdit = assertNotNull(own)) = OwnPaceConsumer(
        app, visit, edit, settings, cadence,
        { active ->
            val saved = durable.current
            if (saved?.occurrence != active.occurrence || active != authorized || durable.setAt != active.setAt ||
                durable.initial != GateControl.Saved(active.occurrence, first)) null else saved.gate != null
        },
        { installed.takeIf { registration == mirror() && (it.alarm == null) == (registration == null) } },
    ) { choice ->
        val saved = durable.current
        saved != null && choice == OwnPace(key, edit.after.selection.revision) && edit.current(settings, cadence) &&
            gate.replace(durable, durable.copy(current = saved.copy(gate = null)))
    }

    private val monitor = MissedArrival(alarms, {
        when (preference.values.pace) {
            Pace.Own -> own?.let { consumer(it).reconcile() }
            Pace.Live -> if (app.selectedKey(visit) == authorized && authorized != null) app.foreground(visit)
        }
    }, { resolve(it) != null }, receiver::receive)

    private fun startWait(): ArrivalAlarm {
        assertTrue(app.finish(visit, Lines("sender", "sample", "label")))
        return assertNotNull(alarm)
    }
    private val initial = startWait()
    private val before = Triple(preference, durable, notice)
    private val shifted: ArrivalAlarm
    init {
        now = Instant.parse("2026-01-02T22:15:00Z").toEpochMilli()
        monitor.received(initial, now)
        shifted = assertNotNull(alarm)
        assertEquals(initial.copy(due = Instant.parse("2026-01-03T07:00:00Z").toEpochMilli(), revision = 1), shifted)
        assertEquals(shifted, mirror())
        assertNotNull(resolve(shifted))
        assertEquals(key.initialEnd, durable.current?.gate?.untilEpochMs)
        assertNull(assertNotNull(page()).commitOwnPace(values.copy(pace = Pace.Own), settings))
        assertNotNull(own)
        now = shifted.due
        visit = fresh()
    }

    @Test fun foregroundResumesPendingCleanupWithoutReleasingTheShiftedAlarmOrPlaying() {
        val charge = assertNotNull(slot)
        val grant = assertNotNull(budget.authorize(charge))
        monitor.received(shifted, now)
        dropRemoval = true
        monitor.foreground()
        monitor.received(shifted, now)
        assertTrue(notice.closed)
        assertNull(assertNotNull(durable.current).gate)
        assertEquals(shifted, alarm)
        assertEquals(Result.Held, playOwn(consumer()))
        monitor.background()
        visit = fresh()
        dropRemoval = false
        monitor.received(shifted, now)
        repeat(2) { monitor.foreground() }
        monitor.background()
        monitor.received(shifted, now)
        assertNull(alarm)
        assertNull(registration)
        assertNull(slot)
        assertNull(budget.fire(charge, grant, now, UTC, candidate))
        assertEquals(listOf(initial, shifted), cancelled)
        assertEquals(listOf(key.title), cleared)
        assertEquals(1, dispatches)
        assertEquals(0, posts + sends + releases)
    }

    @Test fun lostExplicitPlayReplyAndBothOldCopiesCannotSpendTheIndependentReleaseAgain() {
        val pending = Triple(preference, durable, notice)
        monitor.foreground()
        assertEquals(0, releases)
        assertFailsWith<IllegalStateException> { playOwn(consumer()) }
        assertNull(durable.current)
        now = start - 60_000
        for ((prefs, saved, receipt) in listOf(before, pending)) {
            assertEquals(prefs == preference, page(prefs) != null)
            assertFalse(gate.replace(saved, saved))
            assertFalse(arrivals.replace(receipt, receipt))
            visit = fresh()
            assertFalse(app.finish(visit, assertNotNull(receipt.pending).lines))
            monitor.foreground()
            monitor.background()
            monitor.received(shifted, now)
            assertEquals(Result.Held, playOwn(consumer()))
        }
        assertEquals(1, releases)
        assertEquals(0, sends + posts)
        assertEquals(listOf(initial, shifted), cancelled)
        assertNull(durable.current)
    }

    @Test fun absentAuthorityAndWrongBudgetRevisionHoldUntilExactCleanup() {
        val charge = assertNotNull(slot)
        for (uncertain in listOf(null, key.copy(episode = key.episode + 1))) {
            authorized = uncertain
            monitor.foreground()
            monitor.received(shifted, now)
            assertFalse(notice.closed)
            assertEquals(first, durable.current?.gate)
        }
        authorized = key
        visit = fresh()
        slot = charge.copy(revision = 0)
        monitor.foreground()
        assertFalse(notice.closed)
        assertEquals(first, durable.current?.gate)
        assertEquals(shifted, alarm)
        assertEquals(Result.Held, playOwn(consumer()))
        assertFalse(link.cancel(key.occurrence, initial, initial) { fail("old revision") })
        slot = charge
        monitor.foreground()
        assertEquals(listOf(initial, shifted), cancelled)
        assertNull(alarm)
        assertEquals(0, posts + sends + releases)
    }

    @Test fun oldEditAndShiftCannotCancelTheNewWaitOnTheSameTitleAndDeadline() {
        val prior = consumer()
        val oldEdit = assertNotNull(own)
        val stale = link
        dropRemoval = true
        monitor.foreground()
        assertEquals(shifted, alarm)
        dropRemoval = false
        now = start
        key = key.copy(occurrence = key.occurrence + 1)
        authorized = key
        own = null
        selection = preference.selection.copy(occurrence = key.occurrence, revision = preference.selection.revision + 1)
        preference = Preference(assertNotNull(selection), values)
        durable = GateControl.Receipt(GateControl.Saved(key.occurrence, first), start)
        notice = Receipt(key)
        visit = fresh()
        budget.withdraw(shifted.id)
        val current = startWait()
        assertFalse(prior.reconcile())
        assertFalse(consumer(oldEdit).reconcile())
        assertFalse(stale.cancel(key.occurrence, registration, mirror()) { fail("foreign occurrence") })
        assertFalse(stale.cancel(oldEdit.after.selection.occurrence, registration, mirror()) { fail("foreign id") })
        monitor.foreground()
        monitor.received(shifted, now)
        monitor.background()
        monitor.received(initial, now)
        assertEquals(current, alarm)
        assertEquals(current, mirror())
        assertNotNull(resolve(current))
        assertNotNull(budget.authorize(assertNotNull(slot)))
        assertEquals(first, durable.current?.gate)
        assertFalse(notice.closed)
        assertEquals(listOf(initial), cancelled)
        assertTrue(cleared.isEmpty())
        assertEquals(0, posts + sends + releases)
    }
}
