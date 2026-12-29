package studio.platform

import java.io.File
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
