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
    private var visit: Visit? = null
    private fun read(
        outcome: Int = 0, completed: Set<EpisodeKey> = setOf(target.copy(episode = 1)),
        chapter: ChapterDelivery = installed, revision: Long = 7, occurrence: Long = 12,
    ): SelectionDelivery {
        val gate = durable.current?.gate?.let { Gate(it.untilEpochMs, WaitReason.NextDay) }
        val source = SelectedEpisode(91, revision, occurrence, syntheticHandovers()[outcome], Pace.Live, gate)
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
            if (previous != receipt) return false
            receipt = next
            return true
        }
    }
    private fun restore() = Visit(assertNotNull(Occurrence.recover(key, notifications, CadenceMath::effectiveEnd)))
        .also { visit = it }
    private val app = ArrivalCoordinator({ visit }, { now }, CadenceMath::effectiveEnd, { _, _, _ -> },
        { _, _, _ -> sends++ }, {
            assertNull(assertNotNull(durable.current).gate)
            clears++
        })
    private val first: Visit = restore().also { assertTrue(app.finish(it, Lines("sender", "sample", "public"))) }
    private val observed = assertNotNull(selected)
    private val page = Page(key.title, Surface.TitlePage, 1, EpisodeAccess.Ready, null, NotificationPermission.Disabled)
    private fun request(
        owner: Visit = first, view: SelectionDelivery = assertNotNull(selected), intent: GateControl.OpenNow? = null,
    ) = app.requestEpisode(owner, view, { selected }, gate, now, intent) {
        assertNull(durable.current)
        assertTrue(receipt.closed)
        releases++
        if (loseReply) error("lost reply")
    }
    private val row = deliveryRow(page, observed, AccessPolicy { now }, { selected }, { "at $it" }) {
        request(view = it, intent = GateControl.OpenNow)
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
