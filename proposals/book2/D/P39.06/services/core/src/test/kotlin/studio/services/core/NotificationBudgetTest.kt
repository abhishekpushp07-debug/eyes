package studio.services.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test
import studio.services.core.notify.BudgetVerdict.*
import studio.services.core.notify.Candidate
import studio.services.core.notify.Kind
import studio.services.core.notify.NotificationBudget
import studio.services.core.notify.Posted
import studio.services.core.notify.QuietHours
import studio.services.core.notify.RetainedBudget
import studio.services.core.notify.RetainedBudget.Wake
import studio.services.core.notify.RetainedBudget.Attempt

class NotificationBudgetTest {
    private fun ms(instant: String) = Instant.parse(instant).toEpochMilli()
    private val quiet = QuietHours(LocalTime.of(22, 0), LocalTime.of(7, 0))
    private val first = Candidate("a", Kind.Arrival, quiet, notificationsEnabled = true)
    private val night = LocalDate.of(2024, 1, 1)
    private val story = first.copy(kind = Kind.StoryHour, storyHours = true, chosenNight = night)

    private fun decide(
        now: String,
        vararg candidates: Candidate,
        history: List<Posted> = emptyList(),
        zone: String = "UTC",
    ) = NotificationBudget.decide(ms(now), ZoneId.of(zone), history, candidates.toList())

    @Test fun duplicateArrivalDropsEvenWithRoomLeftAndOtherTitlesAreIndependent() {
        val history = listOf(Posted("a", Kind.Arrival, ms("2024-01-01T07:00:00Z"), night))
        assertEquals(listOf(Drop, Post), decide("2024-01-01T11:00:00Z", first, first.copy(title = "b"), history = history))
        assertEquals(listOf(Post, Drop), decide("2024-01-02T08:00:00Z", first, first, history = history))
    }

    @Test fun quietIsInclusiveAtStartAndExclusiveAtEndOnBothSidesOfMidnight() {
        val shift = Shift(ms("2024-01-02T07:00:00Z"))
        assertEquals(listOf(Post), decide("2024-01-01T21:59:59.999Z", first))
        assertEquals(listOf(shift), decide("2024-01-01T22:00:00Z", first))
        assertEquals(listOf(shift), decide("2024-01-02T06:10:00Z", first))
        assertEquals(listOf(Post, Drop), decide("2024-01-02T07:00:00Z", first, story))
    }

    @Test fun ownerPermissionAndThisSpecificNightAreBothRequired() {
        assertEquals(listOf(Drop, Drop, Drop, Drop, Post, Drop), decide("2024-01-01T23:40:00Z",
            story.copy(chosenNight = null), story.copy(storyHours = false), story.copy(chosenNight = night.minusDays(1)),
            story.copy(notificationsEnabled = false), story, story))
        assertEquals(listOf(Drop), decide("2024-01-02T08:00:00Z", first.copy(notificationsEnabled = false)))
    }

    @Test fun midnightResetsDayButDoesNotGrantAnotherStoryHour() {
        val history = listOf("a", "b", "c").map { Posted(it, Kind.StoryHour, ms("2024-01-01T23:40:00Z"), night, night) }
        assertEquals(listOf(Drop, Post), decide("2024-01-02T00:01:00Z", story, story.copy(title = "d"), history = history))
        assertEquals(listOf(Post), decide("2024-01-02T22:00:00Z", story.copy(chosenNight = night.plusDays(1)), history = history))
    }

    @Test fun simultaneousArrivalsHavePriorityForLastSlotAcrossTitles() {
        val history = listOf("x", "y").map { Posted(it, Kind.Arrival, ms("2024-01-01T09:00:00Z"), night) }
        val laterQuiet = QuietHours(LocalTime.of(23, 0), LocalTime.of(7, 0))
        val second = first.copy(title = "b", quiet = laterQuiet)
        assertEquals(listOf(Drop, Post, Drop), decide("2024-01-01T22:30:00Z",
            story, second, second.copy(title = "c"), history = history))
        val full = history + Posted("z", Kind.Arrival, ms("2024-01-01T09:00:00Z"), night)
        assertEquals(listOf(Drop), decide("2024-01-01T12:00:00Z", first, history = full))
    }

    @Test fun localDayIsNotUtcAndShiftDoesNotConsumeTheLastSlot() {
        val history = listOf("x", "y").map { Posted(it, Kind.Arrival, ms("2024-01-01T16:00:00Z"), night) }
        assertEquals(listOf(Shift(ms("2024-01-02T12:00:00Z")), Post), decide("2024-01-02T04:00:00Z",
            first, story, history = history, zone = "America/New_York"))
    }

    @Test fun repeatedArrivalInOneBatchProducesOnlyOneShift() {
        assertEquals(listOf(Shift(ms("2024-01-02T07:00:00Z")), Drop), decide("2024-01-02T06:10:00Z", first, first))
    }

    @Test fun shiftedWakeRechecksSettingsAndPriorPosts() {
        val end = "2024-01-02T07:00:00Z"
        assertEquals(listOf(Shift(ms(end))), decide("2024-01-02T06:10:00Z", first))
        assertEquals(listOf(Drop), decide(end, first.copy(notificationsEnabled = false)))
        assertEquals(listOf(Drop), decide(end, first, history = listOf(Posted("a", Kind.Arrival, ms(end), night.plusDays(1)))))
        assertEquals(listOf(Post), decide(end, first))
    }

    @Test fun repeatedLocalHourDoesNotGiveASecondStorySlot() {
        val chosen = story.copy(chosenNight = LocalDate.of(2024, 11, 2))
        val before = "2024-11-03T05:30:00Z"
        val after = "2024-11-03T06:30:00Z"
        val zone = "America/New_York"
        assertEquals(listOf(Post), decide(before, chosen, zone = zone))
        val history = listOf(Posted(chosen.title, chosen.kind, ms(before), chosen.chosenNight!!.plusDays(1), chosen.chosenNight))
        assertEquals(listOf(Drop), decide(after, chosen, zone = zone, history = history))
    }

    @Test fun flyingWestKeepsOriginalDayAndFlyingEastKeepsProjectedDay() {
        val at = ms("2024-01-01T23:00:00Z")
        val today = night.plusDays(1)
        val west = Posted("a", Kind.Arrival, at, today)
        val east = Posted("a", Kind.Arrival, at, night)
        val now = "2024-01-02T08:00:00Z"
        assertEquals(listOf(Drop), decide(now, first, history = listOf(west)))
        assertEquals(listOf(Drop), decide(now, first, history = listOf(east), zone = "Asia/Tokyo"))
        val both = Posted("b", Kind.Arrival, ms(now), today)
        val three = listOf(west, both, both.copy(title = "c"))
        assertEquals(listOf(Drop), decide(now, first.copy(title = "d"), history = three))
        assertEquals(listOf(Post), decide(now, first.copy(title = "d"), history = three.take(2)))
    }

    @Test fun sameChosenNightRemainsSpentWhenTravelMovesItsInstantOutsideQuietHours() {
        val prior = Posted("a", Kind.StoryHour, ms("2024-01-01T14:40:00Z"), night, night)
        assertEquals(listOf(Drop), decide("2024-01-01T23:40:00Z", story, history = listOf(prior)))
    }

    private val utc = ZoneId.of("UTC")
    private val early = ms("2024-01-02T06:10:00Z")
    private val due = ms("2024-01-02T07:00:00Z")
    private val wake = Wake(1, first.title, first.kind, early)
    private val moved = wake.copy(due = due)

    @Test fun shiftRetiresOldAuthorityAndRejectsTwoRolledBackCopies() {
        val owner = RetainedBudget()
        var count = 0
        assertTrue(owner.schedule(wake) { count++ })
        val old = owner.authorize(wake)!!
        assertEquals(Shift(due), owner.fire(wake, old, early, utc, first))
        assertNull(owner.authorize(wake))
        assertNull(owner.fire(moved, old, due, utc, first))
        val fresh = owner.authorize(moved)!!
        assertNull(owner.fire(moved, fresh, due - 1, utc, first))
        assertNull(owner.fire(moved, fresh, due, utc, first.copy(title = "b")))
        assertNull(owner.fire(moved, fresh, due, utc, first))
        val current = owner.authorize(moved)!!
        assertEquals(Post, owner.fire(moved, current, due, utc, first))
        repeat(2) {
            assertFalse(owner.schedule(wake.copy()) { error("reissued") })
            assertNull(owner.fire(wake.copy(), old, due, utc, first))
            assertNull(owner.fire(moved.copy(), current, due, utc, first))
            assertNull(owner.authorize(moved.copy()))
        }
        assertEquals(1, count)
    }

    @Test fun shiftedWakeRechecksInterveningPostsAndSettingsEvenWithAFreshGrant() {
        for (disable in listOf(true, false)) {
            val owner = RetainedBudget()
            assertTrue(owner.schedule(wake) { error("stale decision") })
            assertEquals(Shift(due), owner.fire(wake, owner.authorize(wake), early, utc, first))
            val next = owner.authorize(moved)!!
            if (!disable) {
                val other = moved.copy(id = 2)
                assertTrue(owner.schedule(other) {})
                assertEquals(Post, owner.fire(other, owner.authorize(other), due, utc, first))
            }
            val settings = first.copy(notificationsEnabled = !disable)
            assertEquals(Drop, owner.fire(moved, next, due, utc, settings))
            assertNull(owner.authorize(moved))
        }
    }

    @Test fun ambiguousReceiverAndReentryCannotReplayOrFreeBudget() {
        val owner = RetainedBudget()
        val next = moved.copy(id = 2)
        lateinit var token: RetainedBudget.Grant
        assertTrue(owner.schedule(moved) {
            assertNull(owner.fire(moved, token, due, utc, first))
            assertEquals(Drop, owner.fire(next, owner.authorize(next), due, utc, first))
            throw java.io.IOException()
        })
        assertTrue(owner.schedule(next) { error("duplicate") })
        token = owner.authorize(moved)!!
        assertThrows(java.io.IOException::class.java) { owner.fire(moved, token, due, utc, first) }
        assertNull(owner.fire(moved, token, due, utc, first))
        assertNull(owner.authorize(moved))
    }

    @Test fun missingOrForeignGrantCannotReactivateWithdrawnWake() {
        val owner = RetainedBudget()
        val other = RetainedBudget()
        for (o in listOf(owner, other)) assertTrue(o.schedule(moved) { error("unauthorized") })
        val own = owner.authorize(moved)!!
        assertNull(owner.authorize(moved))
        assertNull(owner.fire(moved, other.authorize(moved), due, utc, first))
        assertNull(owner.fire(moved, null, due, utc, first))
        owner.withdraw(moved.id)
        assertNull(owner.fire(moved, own, due, utc, first))
        assertFalse(owner.schedule(moved) {})
    }

    @Test fun missingSelectionOrAnotherChosenNightConsumesTheAttemptWithoutRelease() {
        val owner = RetainedBudget()
        val at = ms("2024-01-01T23:40:00Z")
        val original = Wake(1, story.title, story.kind, at, night)
        assertFalse(owner.schedule(original.copy(chosenNight = null)) {})
        assertTrue(owner.schedule(original) { error("different occurrence") })
        val old = owner.authorize(original)!!
        assertNull(owner.fire(original, old, at, utc, null))
        assertNull(owner.fire(original, old, at, utc, story))
        val fresh = owner.authorize(original)!!
        val next = story.copy(chosenNight = night.plusDays(1))
        assertNull(owner.fire(original, fresh, ms("2024-01-02T23:40:00Z"), utc, next))
        assertNull(owner.fire(original, fresh, at, utc, story))
    }

    @Test fun retainedBatchGivesArrivalsTheLastSlotEvenWhenStoryIsFirstAndReenters() {
        val owner = RetainedBudget()
        val at = ms("2024-01-01T23:40:00Z")
        val sends = mutableListOf<String>()
        val batch = mutableListOf<Attempt>()
        val awake = first.copy(quiet = QuietHours(LocalTime.MIDNIGHT, LocalTime.of(7, 0)))
        for ((i, candidate) in listOf(story, awake, awake.copy(title = "b"), awake.copy(title = "c")).withIndex()) {
            val item = Wake(i + 1L, candidate.title, candidate.kind, at, candidate.chosenNight)
            assertTrue(owner.schedule(item) {
                sends += candidate.title
                val pending = batch.first()
                assertNull(owner.fire(pending.wake, pending.grant, at, utc, pending.current))
                assertTrue(owner.fireDue(batch, at, utc).all { it == null })
            })
            batch += Attempt(item, owner.authorize(item), candidate)
        }
        assertEquals(listOf(Drop, Post, Post, Post), owner.fireDue(batch, at, utc))
        repeat(2) { assertTrue(owner.fireDue(batch.map { it.copy() }, at, utc).all { it == null }) }
        assertEquals(listOf("a", "b", "c"), sends)
    }

    @Test fun ambiguousHistoryDuringDispatchRetiresOutstandingAndFutureClaims() {
        val owner = RetainedBudget()
        val successor = moved.copy(id = 2, title = "b")
        assertTrue(owner.schedule(moved) { owner.retire() })
        assertTrue(owner.schedule(successor) { error("retired") })
        val batch = listOf(
            Attempt(moved, owner.authorize(moved), first),
            Attempt(successor, owner.authorize(successor), first.copy(title = "b")),
        )
        assertEquals(listOf(Post, null), owner.fireDue(batch, due, utc))
        assertFalse(owner.schedule(successor.copy(id = 3)) {})
        assertNull(owner.authorize(successor))
        assertEquals(listOf(null, null), owner.fireDue(batch, due, utc))
    }

    @Test fun incompleteNightEvidenceFailsClosedEvenAfterTravel() {
        val charge = Posted("a", Kind.StoryHour, ms("2024-01-01T14:40:00Z"), night)
        assertEquals(listOf(Drop), decide("2024-01-01T23:40:00Z", story, history = listOf(charge)))
    }

    @Test fun conflictingSelectionsNeverLetInputOrderAuthorizeTheWake() {
        val owner = RetainedBudget()
        var count = 0
        assertTrue(owner.schedule(moved) { count++ })
        val live = Attempt(moved, owner.authorize(moved), first)
        val disabled = live.copy(current = first.copy(notificationsEnabled = false))
        assertEquals(listOf(null, null), owner.fireDue(listOf(live, disabled), due, utc))
        assertNull(owner.fire(moved, live.grant, due, utc, first))
        assertEquals(0, count)
        assertEquals(Post, owner.fire(moved, owner.authorize(moved), due, utc, first))
        assertEquals(1, count)
    }

    @Test fun simultaneousArrivalsRetainOnlyOneQuietHoursShiftPerTitle() {
        val owner = RetainedBudget()
        val batch = listOf(wake, wake.copy(id = 2)).map {
            assertTrue(owner.schedule(it) { error("quiet") })
            Attempt(it, owner.authorize(it), first)
        }
        assertEquals(listOf(Shift(due), Drop), owner.fireDue(batch, early, utc))
        assertNull(owner.authorize(batch.last().wake))
        assertNotNull(owner.authorize(moved))
    }

    @Test fun zoneChangeRechecksShiftUnderFreshAuthorityEvenWhenDueTimeRepeats() {
        val budget = RetainedBudget()
        val at = ms("2024-01-01T23:00:00Z")
        val original = Wake(1, "a", Kind.Arrival, at)
        var posts = 0
        assertTrue(budget.scheduleArrival(original, at - 100) { posts++ })
        val old = budget.authorize(original)!!
        val shift = Shift(ms("2024-01-02T07:00:00Z"))
        assertEquals(shift, budget.fire(original, old, at, ZoneId.of("UTC"), first))
        val shifted = original.copy(due = shift.toEpochMs, revision = 1)
        val unused = budget.authorize(shifted)!!
        val live = budget.rearmArrival(shifted, at, clockChanged = true)!!
        assertEquals(original.copy(revision = 2), live)
        val west = ZoneId.of("America/Los_Angeles")
        repeat(2) {
            assertNull(budget.authorize(original.copy()))
            assertNull(budget.rearmArrival(shifted.copy(), at, true))
            assertNull(budget.fire(live, unused, at, west, first))
            assertNull(budget.fire(original, old, at, west, first))
        }
        val grant = budget.authorize(live)!!
        assertEquals(Post, budget.fire(live, grant, at, west, first))
        assertNull(budget.fire(live, grant, at, west, first))
        assertNull(budget.rearmArrival(live, at, true))
        assertEquals(1, posts)
    }

    @Test fun rollbackUsesOriginalIntervalAndEarlyRetriesDoNotMoveTheCap() {
        val budget = RetainedBudget()
        val original = Wake(1, "a", Kind.Arrival, 100)
        assertFalse(budget.scheduleArrival(original, 101) {})
        assertFalse(budget.scheduleArrival(original.copy(revision = 1), 50) {})
        assertTrue(budget.scheduleArrival(original, 50) { fail() })
        val rolled = budget.rearmArrival(original, 10, true)!!
        assertEquals(60L, rolled.due)
        val retry = budget.rearmArrival(rolled, 5, false)!!
        assertEquals(rolled.copy(revision = 2), retry)
        assertNull(budget.rearmArrival(retry, 60, false))
        val live = budget.rearmArrival(retry, 75, true)!!
        assertEquals(60L, live.due)
        val off = first.copy(notificationsEnabled = false)
        assertEquals(Drop, budget.fire(live, budget.authorize(live), 75, ZoneId.of("UTC"), off))
        assertNull(budget.authorize(live))
    }
}
