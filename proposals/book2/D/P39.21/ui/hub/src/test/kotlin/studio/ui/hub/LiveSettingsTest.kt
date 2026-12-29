package studio.ui.hub

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset.UTC
import kotlin.test.*
import studio.app.live.ArrivalCoordinator
import studio.app.live.ArrivalCoordinator.Lines
import studio.app.live.ArrivalCoordinator.Occurrence
import studio.platform.notify.*
import studio.services.core.access.*
import studio.services.core.notify.*
import studio.ui.hub.live.ChoiceCadence
import studio.ui.hub.live.LiveSettings
import studio.ui.hub.live.LiveSettings.*
import studio.ui.hub.live.NotificationPermission

class LiveSettingsTest {
    private val cadence = ChoiceCadence(true, Pace.Live, LocalTime.of(8, 30), LocalTime.of(22, 0), LocalTime.of(7, 0))
    private val earlier = LocalTime.of(7, 15)
    private var now = Instant.parse("2026-01-01T18:00:00Z").toEpochMilli()
    private val access = AccessPolicy { now }
    private var values = Values(Pace.Live, cadence.opening, Display.Story, false)
    private fun end(hour: LocalTime) = CadenceMath.nextOpen(owner.setAt, UTC, hour, LocalTime.MIDNIGHT)
    private val owner = Occurrence("one", 2, now, Instant.parse("2026-01-02T08:30:00Z").toEpochMilli())
    private var selected: ArrivalCoordinator.Visit? = ArrivalCoordinator.Visit(owner)
    private var permission = NotificationPermission.Granted
    private var permits = false
    private var requests = 0
    private var clears = 0
    private var serial = 0L
    private var alarm: ArrivalAlarm? = null
    private val posted = mutableListOf<Any>()
    private val notifier = SystemNotifierImpl({}, { notice ->
        values.display.main<Any>(notice, notice.publicVersion)?.let(posted::add)
    }, {})
    private val alarms = ArrivalAlarms(notifier, CadenceMath::effectiveEnd, { alarm = it }, { alarm = null })
    private val budget = RetainedBudget()
    private val coordinator = ArrivalCoordinator(
        { selected }, { now }, CadenceMath::effectiveEnd,
        { visit, wake, lines ->
            assertSame(selected, visit)
            alarm?.let { budget.withdraw(it.id) }
            val notice = ArrivalNotification(wake.title, lines.sender, lines.line, PublicArrival("One", lines.publicLine))
            assertTrue(alarms.schedule(++serial, notice, now, wake.due))
            val charge = RetainedBudget.Wake(serial, wake.title, Kind.Arrival, wake.due)
            assertTrue(budget.scheduleArrival(charge, now) {
                assertSame(wake, owner.record?.wake)
                alarms.deliver(assertNotNull(alarm), now) { _, _, release -> release().let { null } }
            })
        },
        { _, wake, _ ->
            val charge = RetainedBudget.Wake(serial, wake.title, Kind.Arrival, wake.due)
            val enabled = values.display != Display.Nothing && permission == NotificationPermission.Granted
            val quiet = QuietHours(cadence.quietStart, cadence.quietEnd)
            val live = Candidate(wake.title, Kind.Arrival, quiet, enabled)
            budget.fire(charge, budget.authorize(charge), now, UTC, live)
        },
        {
            clears++
            alarm?.let { budget.withdraw(it.id) }
            alarms.opened(it.owner.title)
        },
    )

    private fun visit() = Visit(owner.title, cadence, permits, permission, values)
    private var page = visit()
    private val lexicon = object : Lexicon {
        override fun pace(value: Pace) = value.name
        override fun opening(hour: LocalTime) = hour.toString()
        override fun display(value: Display) = value.name
        override fun askAboutHours(enabled: Boolean) = enabled.toString()
    }
    private val settings = LiveSettings({ page.takeIf { selected?.owner === owner } }, lexicon) { source, next, ask ->
        assertSame(page, source)
        val edit = next.opening.takeIf { it != values.opening }?.let(::end)
        coordinator.foreground(assertNotNull(selected), openNow = next.pace == Pace.Own, newEnd = edit)
        values = next
        if (ask) requests++
        page = visit()
        true
    }

    private fun start(): ArrivalAlarm {
        assertTrue(coordinator.finish(assertNotNull(selected), Lines("sender", "private", "label")))
        return assertNotNull(alarm)
    }

    private fun eligible(): EpisodeAccess {
        val gate = owner.record?.let { Gate(it.wake.due, WaitReason.NextDay) }
        return access.access(TitleSnapshot(Handover.Next, values.pace, gate))
    }

    private fun section() = assertNotNull(settings.observe())

    @Test fun movingAnActiveOpeningReplacesTheAlarmAndUsesTheOriginalFinishDay() {
        val old = start()
        val oldWake = assertNotNull(owner.record).wake
        now = Instant.parse("2026-01-02T07:00:00Z").toEpochMilli()
        assertTrue(settings.opening(section(), earlier))
        val due = Instant.parse("2026-01-02T07:15:00Z").toEpochMilli()
        assertEquals(due, alarm?.due)
        assertNotEquals(old.id, alarm?.id)
        assertEquals(EpisodeAccess.Waiting(due, WaitReason.NextDay), eligible())
        now = due
        assertSame(EpisodeAccess.Ready, eligible())
        assertTrue(coordinator.fire(assertNotNull(selected), assertNotNull(owner.record).wake))
        now = old.due
        assertFalse(coordinator.fire(assertNotNull(selected), oldWake))
        assertEquals("private", assertIs<ArrivalNotification>(posted.single()).line)
    }

    @Test fun titleOnlyReplacesTheMainNoticeAtDeliveryEvenAfterBothLocalCopiesRollBack() {
        val scheduled = start()
        val old = section()
        val rollback = List(2) { old.values }
        val wake = assertNotNull(owner.record).wake
        assertTrue(settings.display(old, Display.Title))
        now = scheduled.due
        assertTrue(coordinator.fire(assertNotNull(selected), wake))
        for (copy in rollback) {
            assertEquals(Display.Story, copy.display)
            selected = ArrivalCoordinator.Visit(owner)
            page = visit()
            assertFalse(settings.pace(old, Pace.Own))
            assertFalse(coordinator.fire(assertNotNull(selected), wake))
        }
        assertEquals(PublicArrival("One", "label"), posted.single())
    }

    @Test fun ownPaceClearsOnceAndLiveDoesNotRecreateTheWait() {
        val old = start()
        val wake = assertNotNull(owner.record).wake
        val view = section()
        assertTrue(settings.pace(view, Pace.Own))
        assertFalse(settings.pace(view, Pace.Own))
        assertSame(EpisodeAccess.Ready, eligible())
        assertNull(owner.record)
        assertNull(alarm)
        assertTrue(settings.pace(section(), Pace.Live))
        assertSame(EpisodeAccess.Ready, eligible())
        now = old.due
        assertFalse(coordinator.fire(assertNotNull(selected), wake))
        assertEquals(1, clears)
        assertTrue(posted.isEmpty())
    }

    @Test fun openingAlreadyPastClearsInsteadOfWaitingAnotherDay() {
        start()
        now = end(earlier)
        assertTrue(settings.opening(section(), earlier))
        assertSame(EpisodeAccess.Ready, eligible())
        assertNull(alarm)
        assertTrue(posted.isEmpty())
    }

    @Test fun mutedDoesNotPostOrBlockAccess() {
        val old = start()
        assertTrue(settings.display(section(), Display.Nothing))
        now = old.due
        assertTrue(coordinator.fire(assertNotNull(selected), assertNotNull(owner.record).wake))
        assertTrue(posted.isEmpty())
        assertSame(EpisodeAccess.Ready, eligible())
    }

    @Test fun onlyExplicitEnablementCanAskAgain() {
        permission = NotificationPermission.MayAsk
        page = visit()
        assertTrue(settings.display(section(), Display.Title))
        assertTrue(settings.display(section(), Display.Nothing))
        assertTrue(settings.opening(section(), earlier))
        assertEquals(0, requests)
        val edit = section()
        assertTrue(settings.display(edit, Display.Story))
        assertFalse(settings.display(edit, Display.Story))
        permission = NotificationPermission.Disabled
        page = visit()
        assertTrue(settings.display(section(), Display.Nothing))
        assertTrue(settings.display(section(), Display.Title))
        assertEquals(1, requests)
    }

    @Test fun quietAndSubminuteEditsHoldAndStoryControlRequiresPermissionFromTheTitle() {
        val hidden = section()
        assertNull(hidden.storyHint)
        assertFalse(settings.askAboutHours(hidden, true))
        assertFalse(settings.opening(hidden, LocalTime.of(6, 59)))
        assertFalse(settings.opening(hidden, earlier.plusNanos(1)))
        permits = true
        page = visit()
        val shown = section()
        assertEquals("false", shown.storyHint)
        assertTrue(settings.askAboutHours(shown, true))
        assertEquals("true", section().storyHint)
        assertEquals(0, requests)
    }

    @Test fun uncertainAndReplacedSelectionsCannotEditTheRetainedWait() {
        val registered = start()
        val stale = section()
        selected = null
        assertFalse(settings.pace(stale, Pace.Own))
        assertNull(settings.observe())
        selected = ArrivalCoordinator.Visit(owner)
        page = visit()
        assertFalse(settings.opening(stale, earlier))
        assertSame(registered, alarm)
        assertEquals(0, clears)
        assertIs<EpisodeAccess.Waiting>(eligible())
    }
}
