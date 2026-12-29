package studio.ui.hub

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset.UTC
import kotlin.test.*
import studio.app.live.ArrivalCoordinator
import studio.app.live.ArrivalCoordinator.Lines
import studio.app.live.ArrivalCoordinator.Occurrence
import studio.app.live.ArrivalCoordinator.Receipt as ArrivalReceipt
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
    private val key = ArrivalCoordinator.Key(31, "one", 2, now, Instant.parse("2026-01-02T08:30:00Z").toEpochMilli())
    private var authorized: ArrivalCoordinator.Key? = key
    private var retained = ArrivalReceipt(key)
    private var loseSpend = false
    private val journal = object : ArrivalCoordinator.Journal {
        override fun selected() = retained.copy()
        override fun replace(previous: ArrivalReceipt, next: ArrivalReceipt): Boolean {
            if (previous != retained || previous.key != authorized) return false
            retained = next
            if (loseSpend && next.spent && !next.closed) error("lost spend reply")
            return true
        }
    }
    private fun recover() = Occurrence.recover(authorized, journal, CadenceMath::effectiveEnd)?.let {
        ArrivalCoordinator.Visit(it)
    }
    private var selected = recover()
    private val owner get() = assertNotNull(selected).owner
    private fun end(hour: LocalTime) = CadenceMath.nextOpen(key.setAt, UTC, hour, LocalTime.MIDNIGHT)
    private var authority = Selection(key.title, key.occurrence, 0)
    private var preferences = Receipt(authority, Values(Pace.Live, cadence.opening, Display.Story, false))
    private val values get() = preferences.values
    private var appEnabled = true
    private var channelEnabled = true
    private var losePost = false
    private var attempts = 0
    private var permission = NotificationPermission.Granted
    private var permits = false
    private var requests = 0
    private var clears = 0
    private var serial = 0L
    private var alarm: ArrivalAlarm? = null
    private val posted = mutableListOf<Any>()
    private val notifier = SystemNotifierImpl({}, { notice ->
        assertTrue(retained.spent)
        assertNotNull(page).delivery.main<Any>(notice, notice.publicVersion)?.let(posted::add)
        if (losePost) error("lost post reply")
    }, {})
    private val alarms = ArrivalAlarms(notifier, CadenceMath::effectiveEnd, { alarm = it }, { alarm = null })
    private val budget = RetainedBudget()
    private var release: (() -> Unit)? = null
    private val coordinator = ArrivalCoordinator(
        { selected }, { now }, CadenceMath::effectiveEnd,
        { visit, wake, lines ->
            assertSame(selected, visit)
            alarm?.let { budget.withdraw(it.id) }
            val notice = ArrivalNotification(wake.title, lines.sender, lines.line, PublicArrival("One", lines.publicLine))
            assertTrue(alarms.schedule(++serial, notice, now, wake.due))
            val charge = RetainedBudget.Wake(serial, wake.title, Kind.Arrival, wake.due)
            assertTrue(budget.scheduleArrival(charge, now) { assertNotNull(release).invoke() })
        },
        { _, _, _ -> attempts++ },
        {
            clears++
            alarm?.let { budget.withdraw(it.id) }
            alarms.opened(it.owner.title)
        },
    )

    private val monitor = MissedArrival(alarms, {}, { false }, {})
    private fun visit(): Visit? {
        if (selected == null || authorized != retained.key) return null
        val disabled = monitor.settings(appEnabled, channelEnabled, "app off", "channel off", "settings")?.let {
            val target = when (it.target) {
                MissedArrival.Screen.AppNotifications -> Destination.AppNotifications
                MissedArrival.Screen.ArrivalChannel -> Destination.ArrivalChannel
            }
            Disabled(it.line, it.button, target)
        }
        return Visit.recover(authority, preferences, cadence, permits, permission, disabled)
    }
    private var page = visit()

    private fun restore() {
        selected = recover()
        page = visit()
    }

    private fun receive(alarm: ArrivalAlarm) {
        val visit = selected ?: return
        val wake = visit.owner.record?.wake ?: return
        val delivery = page?.delivery ?: return
        if (retained.key != authorized || retained.spent || wake.due != alarm.due || wake.title != alarm.title) return
        alarms.deliver(alarm, now) { _, at, post ->
            val charge = RetainedBudget.Wake(alarm.id, alarm.title, Kind.Arrival, alarm.due)
            val quiet = QuietHours(cadence.quietStart, cadence.quietEnd)
            val live = Candidate(alarm.title, Kind.Arrival, quiet, delivery != Display.Nothing)
            release = { if (coordinator.fire(visit, wake)) post() }
            val result = budget.fire(charge, budget.authorize(charge), at, UTC, live)
            assertFalse(result is BudgetVerdict.Shift)
            null
        }
    }

    private val lexicon = object : Lexicon {
        override fun pace(value: Pace) = value.name
        override fun opening(hour: LocalTime) = hour.toString()
        override fun display(value: Display) = value.name
        override fun askAboutHours(enabled: Boolean) = enabled.toString()
    }
    private val settings = LiveSettings({ page.takeIf { selected != null } }, lexicon) { source, next, ask ->
        assertSame(page, source)
        val edit = next.opening.takeIf { it != values.opening }?.let(::end)
        coordinator.foreground(assertNotNull(selected), openNow = next.pace == Pace.Own, newEnd = edit)
        authority = authority.copy(revision = authority.revision + 1)
        preferences = Receipt(authority, next)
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
        receive(assertNotNull(alarm))
        now = old.due
        assertFalse(coordinator.fire(assertNotNull(selected), oldWake))
        assertEquals("private", assertIs<ArrivalNotification>(posted.single()).line)
    }

    @Test fun titleOnlyReplacesTheMainNoticeAtDeliveryEvenAfterBothLocalCopiesRollBack() {
        val scheduled = start()
        val old = section()
        val rollback = List(2) { preferences.copy() }
        val wake = assertNotNull(owner.record).wake
        assertTrue(settings.display(old, Display.Title))
        now = scheduled.due
        restore()
        assertNotSame(wake, assertNotNull(owner.record).wake)
        receive(scheduled)
        for (copy in rollback) {
            assertEquals(Display.Story, copy.values.display)
            assertNull(Visit.recover(authority, copy, cadence, permits, permission, null))
            restore()
            assertEquals(Display.Title, section().values.display)
            receive(scheduled)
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
        receive(assertNotNull(alarm))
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
        restore()
        assertFalse(settings.opening(stale, earlier))
        assertSame(registered, alarm)
        assertEquals(0, clears)
        assertIs<EpisodeAccess.Waiting>(eligible())
    }

    @Test fun disabledChannelShowsOnlyItsDestinationAndDropsWithoutSpendingTheOccurrence() {
        val scheduled = start()
        assertNull(section().disabled)
        channelEnabled = false
        restore()
        val disabled = section()
        assertEquals(Disabled("channel off", "settings", Destination.ArrivalChannel), disabled.disabled)
        val opened = mutableListOf<Destination>()
        assertTrue(settings.openSystemSettings(disabled) { opened += it })
        assertFalse(settings.openSystemSettings(disabled) { fail() })
        assertEquals(Destination.ArrivalChannel, opened.single())
        assertNull(settings.observe())
        now = scheduled.due
        receive(scheduled)
        assertFalse(retained.spent)
        assertTrue(posted.isEmpty())
        assertEquals(0, attempts + requests)
        assertSame(EpisodeAccess.Ready, eligible())
    }

    @Test fun appDenialWinsAndAStaleChannelButtonCannotNavigate() {
        channelEnabled = false
        restore()
        val stale = section()
        appEnabled = false
        restore()
        assertFalse(settings.openSystemSettings(stale) { fail() })
        val current = section()
        assertEquals(Disabled("app off", "settings", Destination.AppNotifications), current.disabled)
        assertFailsWith<IllegalStateException> {
            settings.openSystemSettings(current) {
                assertEquals(Destination.AppNotifications, it)
                error("lost navigation reply")
            }
        }
        assertFalse(settings.openSystemSettings(current) { fail() })
        appEnabled = true
        channelEnabled = true
        restore()
        assertNull(section().disabled)
        assertFalse(settings.openSystemSettings(section()) { fail() })
        assertEquals(0, requests)
    }

    @Test fun conflictingOrMissingSelectionsCannotRecoverOrEditEitherCopy() {
        val scheduled = start()
        val stale = section()
        val original = retained
        for (other in listOf(null, key.copy(occurrence = 32), key.copy(episode = 3))) {
            authorized = other
            restore()
            assertNull(settings.observe())
            assertFalse(settings.pace(stale, Pace.Own))
        }
        val conflicts = listOf(null, authority.copy(title = "two"), authority.copy(occurrence = 32),
            authority.copy(revision = 1))
        for (other in conflicts) {
            assertNull(Visit.recover(other, preferences, cadence, permits, permission, null))
        }
        assertNull(Visit.recover(authority, null, cadence, permits, permission, null))
        val bad = preferences.copy(values = values.copy(opening = LocalTime.MIDNIGHT))
        assertNull(Visit.recover(authority, bad, cadence, permits, permission, null))
        assertSame(scheduled, alarm)
        assertEquals(original, retained)
        assertEquals(0, clears + requests)
    }

    @Test fun restoredHourAndClosedOccurrenceSurviveTwoStaleCopiesAndALiveToggle() {
        val original = start()
        val copies = List(2) { assertNotNull(owner.record).copy() }
        assertTrue(settings.opening(section(), earlier))
        val updated = assertNotNull(alarm)
        restore()
        assertEquals(earlier, section().values.opening)
        assertEquals(end(earlier), assertNotNull(owner.record).wake.due)
        assertEquals(end(earlier), updated.due)
        assertTrue(settings.pace(section(), Pace.Own))
        restore()
        assertTrue(settings.pace(section(), Pace.Live))
        now = original.due
        for (copy in copies) {
            restore()
            assertSame(EpisodeAccess.Ready, eligible())
            assertFalse(coordinator.finish(assertNotNull(selected), copy.lines))
            assertFalse(coordinator.fire(assertNotNull(selected), copy.wake))
            receive(original)
            receive(updated)
        }
        assertNull(alarm)
        assertTrue(retained.closed)
        assertEquals(1, clears)
        assertEquals(0, attempts + posted.size)
    }

    private fun lostReply() {
        val scheduled = start()
        val copies = List(2) { assertNotNull(owner.record).copy() }
        assertTrue(settings.display(section(), Display.Title))
        now = scheduled.due
        assertFailsWith<IllegalStateException> { receive(scheduled) }
        assertTrue(retained.spent)
        for (copy in copies) {
            restore()
            val fresh = assertNotNull(selected)
            assertFalse(coordinator.fire(fresh, copy.wake))
            assertFalse(coordinator.fire(fresh, assertNotNull(owner.record).wake))
            receive(scheduled)
            assertNotNull(release).invoke()
        }
        assertTrue(settings.pace(section(), Pace.Own))
        assertSame(EpisodeAccess.Ready, eligible())
        assertEquals(1, clears)
    }

    @Test fun lostSpendReplyDoesNotRetryOrPost() {
        loseSpend = true
        lostReply()
        assertEquals(0, attempts + posted.size)
    }

    @Test fun lostPostReplyDoesNotRepeatThePublicVersion() {
        losePost = true
        lostReply()
        assertEquals(1, attempts)
        assertEquals(PublicArrival("One", "label"), posted.single())
    }
}
