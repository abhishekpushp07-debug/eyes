package studio.ui.hub

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.test.*
import studio.services.core.access.*
import studio.ui.hub.live.*

class WaitingRowTest {
    private val deadline = Instant.parse("2026-01-06T03:00:00Z").toEpochMilli()
    private var now = deadline - 60_000
    private val policy = AccessPolicy { now }
    private val title = TitleSnapshot(Handover.Next, Pace.Live, Gate(deadline, WaitReason.NextDay))
    private val cadence = ChoiceCadence(true, Pace.Live, LocalTime.of(8, 30), LocalTime.of(22, 0), LocalTime.of(7, 0))
    private fun page(
        access: EpisodeAccess? = policy.access(title),
        surface: Surface = Surface.TitlePage,
        key: String = "one",
    ) = Visit(key, surface, 1, access, cadence, NotificationPermission.Disabled)

    private var visit: Visit? = page()
    private val sent = mutableListOf<Visit>()
    private val rows = WaitingRow({ visit }, { it.toString() }, { sent.add(it) })

    @Test fun oneFormattedArrivalUntilTheExactDeadlineWithoutATicker() {
        val local = DateTimeFormatter.ofPattern("EEE HH:mm", Locale.US).withZone(ZoneOffset.ofHoursMinutes(5, 30))
        var formats = 0
        val row = WaitingRow({
            val answer = policy.access(title)
            if (answer != visit?.access) visit = page(answer)
            visit
        }, {
            formats++
            local.format(Instant.ofEpochMilli(it))
        }, { error("automatic open") })
        val first = assertNotNull(row.observe())
        assertEquals("Tue 08:30", first.arrival)
        assertEquals(EpisodeAccess.Waiting(deadline, WaitReason.NextDay), first.access)
        repeat(60_000) {
            assertSame(first, row.observe())
            now++
        }
        val ready = assertNotNull(row.observe())
        assertSame(EpisodeAccess.Ready, ready.access)
        assertNull(ready.arrival)
        assertFalse(row.openNow(first))
        assertFalse(row.openNow(ready))
        assertEquals(1, formats)
    }

    @Test fun liveChoiceWithoutNotificationsStillOffersOneFreeExit() {
        visit = page(EpisodeAccess.Ready)
        val choice = LiveChoice({ visit }, alreadyAsked = true)
        assertNull(choice.choose(assertNotNull(choice.show()), Pace.Live))
        assertFalse(choice.notificationsEnabled())
        val pace = assertNotNull(choice.preference("one")).pace
        visit = page(policy.access(title.copy(pace = pace)))
        val waiting = assertNotNull(rows.observe())
        assertTrue(rows.openNow(waiting))
        assertFalse(rows.openNow(waiting))
        assertNull(rows.observe())
        assertSame(visit, sent.single())
    }

    @Test fun recheckTheDeadlineOnTapEvenBeforeThePageRefreshes() {
        val row = WaitingRow({
            if (now >= deadline) visit = page()
            visit
        }, { "time" }, { error("expired action") })
        val old = assertNotNull(row.observe())
        now = deadline
        assertFalse(row.openNow(old))
    }

    @Test fun restoreRetiresEvenAnIdenticalLookingAction() {
        val old = assertNotNull(rows.observe())
        visit = page()
        assertFalse(rows.openNow(old))
        val fresh = assertNotNull(rows.observe())
        assertFalse(rows.openNow(old))
        assertTrue(rows.openNow(fresh))
        assertSame(visit, sent.single())
    }

    @Test fun absentSelectionAndOtherSurfacesHoldAndKeepUnavailableReasons() {
        for (other in listOf(null, page(null), page(key = " "), page(surface = Surface.Playing),
            page(surface = Surface.Ending))) {
            visit = page()
            val old = assertNotNull(rows.observe())
            visit = other
            assertFalse(rows.openNow(old))
            assertNull(rows.observe())
        }
        val missing = EpisodeAccess.Unavailable(object : NoNextReason {})
        visit = page(missing)
        val stop = assertNotNull(rows.observe())
        assertSame(missing, stop.access)
        assertNull(stop.arrival)
        assertFalse(rows.openNow(stop))
        assertTrue(sent.isEmpty())
    }

    @Test fun onlyWaitingFormatsAndAChangedAnswerRetiresItsAction() {
        var formats = 0
        val row = WaitingRow({ visit }, {
            formats++
            "time"
        }, { sent += it })
        val old = assertNotNull(row.observe())
        val missing = EpisodeAccess.Unavailable(object : NoNextReason {})
        for (access in listOf(missing, missing.copy(), EpisodeAccess.Ready)) {
            visit = page(access)
            val display = assertNotNull(row.observe())
            assertSame(access, display.access)
            assertNull(display.arrival)
            assertFalse(row.openNow(old))
            assertFalse(row.openNow(display))
            assertSame(display, row.observe())
        }
        assertEquals(1, formats)
        assertTrue(sent.isEmpty())
        visit = page()
        val fresh = assertNotNull(row.observe())
        assertFalse(row.openNow(old))
        assertTrue(row.openNow(fresh))
        assertSame(visit, sent.single())
    }

    @Test fun changedSelectionDuringFormattingNeverPublishesTheOldTime() {
        val row = WaitingRow({ visit }, {
            visit = page(key = "two")
            "time"
        }, { error("wrong selection") })
        assertNull(row.observe())
    }

    @Test fun formattingCannotPublishASecondActionForTheSameVisit() {
        lateinit var row: WaitingRow
        var formats = 0
        row = WaitingRow({ visit }, {
            formats++
            if (formats == 1) assertNull(row.observe())
            "time"
        }, { sent += it })
        assertTrue(row.openNow(assertNotNull(row.observe())))
        assertEquals(1, formats)
        assertSame(visit, sent.single())
    }

    @Test fun lostReplyAndReentryCannotRepeatTheIntent() {
        lateinit var row: WaitingRow
        lateinit var shown: WaitingRow.Display
        row = WaitingRow({ visit }, { "time" }, {
            sent += it
            assertFalse(row.openNow(shown))
            assertNull(row.observe())
            error("lost reply")
        })
        shown = assertNotNull(row.observe())
        assertFailsWith<IllegalStateException> { row.openNow(shown) }
        assertFalse(row.openNow(shown))
        assertNull(row.observe())
        assertSame(visit, sent.single())
    }
}
