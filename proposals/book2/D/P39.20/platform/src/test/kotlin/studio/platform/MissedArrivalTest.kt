package studio.platform

import java.io.File
import java.time.LocalTime
import java.time.ZoneOffset
import studio.services.core.notify.*
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.*
import org.w3c.dom.Element
import studio.app.live.ArrivalCoordinator
import studio.app.live.ArrivalCoordinator.*
import studio.platform.notify.*
import studio.platform.notify.MissedArrival.Screen
import studio.services.core.access.CadenceMath

internal class MissedArrivalTest {
    private val owner = Occurrence("sample", 2, 100, 200)
    private val first = Visit(owner)
    private var selected: Visit? = first
    private var now = 100L
    private var nextId = 0L
    private var alarm: ArrivalAlarm? = null
    private var wake: Wake? = null
    private var clears = 0
    private var dispatches = 0
    private var posts = 0
    private val lateness = mutableListOf<Long>()
    private val notifier = SystemNotifierImpl({}, { posts++ }, {})
    private val alarms = ArrivalAlarms(notifier, CadenceMath::effectiveEnd, { alarm = it }, { alarm = null })
    private val coordinator = ArrivalCoordinator(
        { selected }, { now }, CadenceMath::effectiveEnd,
        { visit, scheduled, lines ->
            assertSame(selected, visit)
            wake = scheduled
            val label = PublicArrival("sample", lines.publicLine)
            val notice = ArrivalNotification(scheduled.title, lines.sender, lines.line, label)
            assertTrue(alarms.schedule(++nextId, notice, now, scheduled.due))
        },
        { visit, scheduled, _ ->
            assertSame(selected, visit)
            assertSame(wake, scheduled)
            dispatches++
        },
        { visit ->
            assertSame(selected, visit)
            alarms.opened(visit.owner.title)
            clears++
        },
    )
    private val receiver = ArrivalReceiver(alarms, { now }) { _, _, post ->
        if (coordinator.fire(assertNotNull(selected), assertNotNull(wake))) post()
        null
    }

    private fun monitor(log: ((Long) -> Unit)? = null) = MissedArrival(
        alarms,
        { selected?.let { coordinator.foreground(it) } },
        { it == alarm && selected?.owner === owner && owner.record?.wake === wake && !owner.spent },
        receiver::receive,
        log,
    )

    private fun schedule(): ArrivalAlarm {
        assertTrue(coordinator.finish(first, Lines("sender", "line", "label")))
        return assertNotNull(alarm)
    }

    @Test fun overdueForegroundClearsBothRegistrationsAndNeverPostsEvenOnALateWake() {
        val app = monitor(lateness::add)
        val lost = schedule()
        now = lost.due + 45
        repeat(2) { app.foreground() }
        assertNull(owner.record)
        assertTrue(owner.closed)
        assertNull(alarm)
        app.background()
        app.received(lost, now)
        receiver.receive(lost)
        assertFalse(coordinator.fire(first, assertNotNull(wake)))
        assertEquals(1, clears)
        assertEquals(0, dispatches)
        assertEquals(0, posts)
        assertTrue(lateness.isEmpty())
    }

    @Test fun everyForegroundChecksTheCurrentDeadlineWithTheOriginalInterval() {
        val app = monitor()
        val original = schedule()
        now = 50
        app.foreground()
        val earlier = assertNotNull(alarm)
        assertEquals(150L, earlier.due)
        now = 149
        app.foreground()
        assertSame(earlier, alarm)
        now++
        app.foreground()
        app.received(original, now)
        assertEquals(1, clears)
        assertNull(owner.record)
        assertEquals(0, posts)
    }

    @Test fun alarmWhileVisibleClearsAtTheDeadlineWithoutDispatch() {
        val app = monitor(lateness::add)
        val scheduled = schedule()
        app.foreground()
        now = scheduled.due
        app.received(scheduled, now)
        assertEquals(listOf(0L), lateness)
        assertEquals(1, clears)
        assertNull(alarm)
        assertEquals(0, dispatches)
        assertEquals(0, posts)
    }

    @Test fun earlyVisibleWakeRearmsOnceForTheNextBackground() {
        val app = monitor()
        val original = schedule()
        app.foreground()
        now = 180
        app.received(original, now)
        val renewed = assertNotNull(alarm)
        assertEquals(original.copy(revision = 1), renewed)
        assertEquals(0, dispatches)
        assertEquals(0, posts)
        app.background()
        now = original.due
        app.received(original, now)
        assertEquals(0, posts)
        app.received(renewed, now)
        assertEquals(1, posts)
    }

    @Test fun backgroundRearmsAnEarlyWakeAndAccountsForTheLateOneOnce() {
        val app = monitor(lateness::add)
        val scheduled = schedule()
        app.foreground()
        app.background()
        now = 199
        app.received(scheduled, now)
        assertEquals(0, posts)
        val replacement = assertNotNull(alarm)
        assertNotEquals(scheduled, replacement)
        now = 217
        app.received(scheduled, now)
        repeat(2) { app.received(replacement, now) }
        assertEquals(listOf(0L, 17L), lateness)
        assertEquals(1, dispatches)
        assertEquals(1, posts)
        app.foreground()
        assertEquals(1, clears)
    }

    @Test fun uncertainSelectionAndTwoRolledBackCopiesCannotAuthorizeAnotherAttempt() {
        val app = monitor()
        val original = schedule()
        val copies = List(2) { assertNotNull(owner.record).copy() }
        now = 201
        selected = null
        app.foreground()
        app.received(original, now)
        assertEquals(original, alarm)
        assertEquals(copies[0], owner.record)
        assertEquals(0, clears)
        for (copy in copies) {
            selected = Visit(owner)
            assertFalse(coordinator.fire(first, copy.wake))
            app.foreground()
            app.received(original, now)
            assertFalse(coordinator.finish(assertNotNull(selected), copy.lines))
        }
        assertEquals(1, clears)
        assertEquals(0, dispatches)
        assertEquals(0, posts)
        assertEquals(copies.first(), copies.last())
    }

    @Test fun onlySettingsOffersASingleSystemDestinationForTheDisabledScope() {
        val app = monitor(lateness::add)
        fun settings(enabled: Boolean, channel: Boolean) = app.settings(enabled, channel, "app", "channel", "open")
        assertNull(settings(true, true))
        assertEquals(MissedArrival.Settings("channel", "open", Screen.ArrivalChannel), settings(true, false))
        for (channel in listOf(false, true)) {
            assertEquals(MissedArrival.Settings("app", "open", Screen.AppNotifications), settings(false, channel))
        }
        assertTrue(lateness.isEmpty())
        assertEquals(0, dispatches)
        assertEquals(0, clears)
        assertEquals(0, posts)
        assertNull(alarm)
    }
}

/** Run only against supplied release merger output. No substitute manifest in this proposal. */
class MissedArrivalManifestTest {
    @Test fun mergedManifestDoesNotRequestABatteryExemption() {
        val manifest = File(checkNotNull(System.getenv("MERGED_MANIFEST")))
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val root = factory.newDocumentBuilder().parse(manifest).documentElement
        assertEquals("manifest", root.tagName)
        val tags = root.getElementsByTagName("*")
        for (index in 0 until tags.length) {
            val tag = tags.item(index) as Element
            if (!tag.tagName.startsWith("uses-permission")) continue
            val name = tag.getAttributeNS("http://schemas.android.com/apk/res/android", "name")
            assertNotEquals("android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", name)
        }
    }
}

internal class MissedRecoveryTest {
    private val key = Key(71, "sample", 2, 100, 200)
    private var authorized: Key? = key
    private var retained: Receipt? = Receipt(key)
    private var selected: Visit? = null
    private var now = 100L
    private var loseWrite = false
    private var losePost = false
    private val writer = object : Journal {
        override fun selected() = retained?.copy()
        override fun replace(previous: Receipt, next: Receipt): Boolean {
            if (previous != retained || authorized != previous.key) return false
            retained = next
            if (loseWrite) error("lost write reply")
            return true
        }
    }
    private var posts = 0
    private var clears = 0
    private var attempts = 0
    private var high = 0L
    private var quiet = QuietHours(LocalTime.of(1, 0), LocalTime.of(10, 0))
    private var system: ArrivalAlarm? = null
    private var registration: ArrivalAlarm? = null
    private var charge: RetainedBudget.Wake? = null
    private var release: (() -> Unit)? = null
    private val budget = RetainedBudget()
    private lateinit var link: ArrivalLink<Wake>
    private val notifier = SystemNotifierImpl({}, {
        assertTrue(assertNotNull(retained).spent)
        posts++
        if (losePost) error("lost post reply")
    }, {})
    private val alarms = ArrivalAlarms(notifier, CadenceMath::effectiveEnd, {
        registration = it
        system = it
    }, { system = null })
    private val app = ArrivalCoordinator(
        { selected }, { now }, CadenceMath::effectiveEnd,
        { _, wake, lines ->
            charge?.let { budget.withdraw(it.id) }
            val notice = ArrivalNotification(wake.title, lines.sender, lines.line, PublicArrival("sample", "label"))
            assertTrue(alarms.schedule(++high, notice, now, wake.due))
            link = ArrivalLink(key.occurrence, assertNotNull(registration))
            val next = RetainedBudget.Wake(high, wake.title, Kind.Arrival, wake.due)
            charge = next
            assertTrue(budget.scheduleArrival(next, now) { assertNotNull(release).invoke() })
        },
        { _, _, _ -> attempts++ },
        {
            charge?.let { budget.withdraw(it.id) }
            charge = null
            registration = null
            alarms.opened(it.owner.title)
            clears++
        },
    )

    private fun restore() {
        selected = Occurrence.recover(authorized, writer, CadenceMath::effectiveEnd)?.let { Visit(it) }
    }

    private fun resolve(alarm: ArrivalAlarm): Wake? {
        val record = selected?.owner?.record ?: return null
        val receipt = writer.selected() ?: return null
        if (receipt.key != authorized || receipt.pending?.lines != record.lines ||
            receipt.pending.due != record.wake.due) return null
        val pending = ArrivalLink.Pending(
            receipt.key.occurrence, record.wake.title, record.wake.due, record.wake, receipt.spent,
        )
        val mirror = charge?.let { ArrivalAlarm(it.id, it.title, it.due, it.revision) }
        return link.resolve(alarm, authorized?.occurrence, pending, registration, mirror)
    }

    private val receiver = ArrivalReceiver(alarms, { now }) { alarm, at, post ->
        val wake = assertNotNull(resolve(alarm))
        val slot = assertNotNull(charge)
        val visit = assertNotNull(selected)
        release = { link.release(wake, { resolve(alarm) }, { app.fire(visit, it) }, post) }
        val candidate = Candidate(slot.title, Kind.Arrival, quiet, true)
        val answer = budget.fire(slot, budget.authorize(slot), at, ZoneOffset.UTC, candidate)
        if (answer is BudgetVerdict.Shift) {
            charge = slot.copy(due = answer.toEpochMs, revision = slot.revision + 1)
            answer.toEpochMs
        } else null
    }

    private val monitor = MissedArrival(
        alarms, { selected?.let { app.foreground(it) } }, { resolve(it) != null }, receiver::receive,
    )

    private fun schedule(): ArrivalAlarm {
        restore()
        assertTrue(app.finish(assertNotNull(selected), Lines("sender", "line", "public")))
        return assertNotNull(system)
    }

    @Test fun lostSystemAlarmClearsOnFirstOverdueForegroundAfterFreshRecovery() {
        val old = schedule()
        system = null
        now = 201
        restore()
        repeat(2) { monitor.foreground() }
        monitor.background()
        monitor.received(old, now)
        assertTrue(assertNotNull(retained).closed)
        assertEquals(1, clears)
        assertNull(charge)
        assertNull(registration)
        assertEquals(0, attempts + posts)
    }

    @Test fun twoLocalRollbacksAfterAmbiguousPostKeepOnlyOneRelease() {
        val alarm = schedule()
        val copies = List(2) { assertNotNull(selected?.owner?.record).copy() }
        restore()
        assertNotSame(copies.first().wake, resolve(alarm))
        now = 201
        losePost = true
        assertFailsWith<IllegalStateException> { monitor.received(alarm, now) }
        now = 50
        for (copy in copies) {
            restore()
            val visit = assertNotNull(selected)
            assertFalse(app.finish(visit, copy.lines))
            assertFalse(app.fire(visit, copy.wake))
            monitor.received(alarm, now)
            assertNotNull(release).invoke()
            monitor.foreground()
            monitor.background()
        }
        assertEquals(1, posts)
        assertEquals(1, attempts)
        assertEquals(1, clears)
        assertTrue(assertNotNull(retained).spent)
    }

    @Test fun ambiguousSpendCannotRetryEvenWhenNoPostEscaped() {
        val alarm = schedule()
        now = 200
        loseWrite = true
        assertFailsWith<IllegalStateException> { monitor.received(alarm, now) }
        loseWrite = false
        restore()
        monitor.received(alarm, now)
        assertNotNull(release).invoke()
        monitor.foreground()
        assertTrue(assertNotNull(retained).spent)
        assertEquals(1, clears)
        assertEquals(0, attempts + posts)
    }

    @Test fun conflictMissingAuthorityAndDisagreeingBudgetHoldTheOriginalRegistration() {
        val alarm = schedule()
        val slot = assertNotNull(charge)
        now = 200
        for (missing in listOf(null, key.copy(occurrence = 72))) {
            authorized = missing
            restore()
            monitor.foreground()
            monitor.background()
            monitor.received(alarm, now)
        }
        authorized = key
        restore()
        charge = slot.copy(revision = 1)
        monitor.received(alarm, now)
        assertEquals(0, clears + posts + attempts)
        assertEquals(alarm, system)
        charge = slot
        monitor.received(alarm, now)
        assertEquals(1, posts)
    }

    @Test fun quietShiftRefreshesOnlyPlatformRevisionAndRequiresFreshBudgetAuthorization() {
        quiet = QuietHours(LocalTime.of(22, 0), LocalTime.of(7, 0))
        val original = schedule()
        now = 200
        monitor.received(original, now)
        val shifted = assertNotNull(system)
        assertEquals(original.copy(due = 25_200_000, revision = 1), shifted)
        assertEquals(0, posts + attempts)
        restore()
        now = shifted.due
        monitor.received(original, now)
        assertEquals(0, posts)
        repeat(2) { monitor.received(shifted, now) }
        assertEquals(1, posts)
        assertEquals(1, attempts)
    }

    @Test fun earlierClockReplacesTheAlarmAndWithdrawsTheOriginalBudgetGrant() {
        val old = schedule()
        val slot = assertNotNull(charge)
        now = 50
        restore()
        monitor.foreground()
        monitor.background()
        val replacement = assertNotNull(system)
        assertEquals(150L, replacement.due)
        assertNull(budget.authorize(slot))
        now = 201
        monitor.received(old, now)
        assertEquals(0, posts)
        monitor.received(replacement, now)
        assertEquals(1, posts)
    }
}

internal class ArrivalLinkTest {
    private val alarm = ArrivalAlarm(5, "sample", 200)
    private val link = ArrivalLink<Wake>(8, alarm)
    private val wake = Wake("sample", 200)
    private var posts = 0
    private var spends = 0
    private fun release(current: () -> Wake? = { wake }) {
        link.release(wake, current, { spends++ == 0 }, { posts++ })
    }

    @Test fun nestedReleaseCannotSpendInsideAnotherCurrentRead() {
        release {
            release()
            wake
        }
        release()
        assertEquals(1, spends)
        assertEquals(1, posts)
    }

    @Test fun cancellationDuringCurrentReadWinsEvenIfTheCallbackReturnsItsOldWake() {
        release {
            assertTrue(link.cancel(8, alarm, alarm) {
                assertFalse(link.cancel(8, alarm, alarm) { fail("duplicate removal") })
                release()
                true
            })
            wake
        }
        assertFalse(link.cancel(8, alarm, alarm) { fail("already removed") })
        assertEquals(0, spends + posts)
    }

    @Test fun interruptedRemovalCanRetryOnlyCleanupAndNeverDelivery() {
        assertFailsWith<IllegalStateException> { link.cancel(8, alarm, alarm) { error("lost reply") } }
        release()
        assertTrue(link.cancel(8, alarm, alarm) { it == alarm })
        assertEquals(0, spends + posts)
    }
}
