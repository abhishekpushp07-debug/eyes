package studio.services.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test
import studio.services.core.notify.BudgetVerdict.*
import studio.services.core.notify.Candidate
import studio.services.core.notify.Kind
import studio.services.core.notify.NotificationBudget
import studio.services.core.notify.Posted
import studio.services.core.notify.QuietHours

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
        val history = listOf(Posted("a", Kind.Arrival, ms("2024-01-01T07:00:00Z")))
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
        val history = listOf("a", "b", "c").map { Posted(it, Kind.StoryHour, ms("2024-01-01T23:40:00Z")) }
        assertEquals(listOf(Drop, Post), decide("2024-01-02T00:01:00Z", story, story.copy(title = "d"), history = history))
        assertEquals(listOf(Post), decide("2024-01-02T22:00:00Z", story.copy(chosenNight = night.plusDays(1)), history = history))
    }

    @Test fun simultaneousArrivalsHavePriorityForLastSlotAcrossTitles() {
        val history = listOf("x", "y").map { Posted(it, Kind.Arrival, ms("2024-01-01T09:00:00Z")) }
        val laterQuiet = QuietHours(LocalTime.of(23, 0), LocalTime.of(7, 0))
        val second = first.copy(title = "b", quiet = laterQuiet)
        assertEquals(listOf(Drop, Post, Drop), decide("2024-01-01T22:30:00Z",
            story, second, second.copy(title = "c"), history = history))
        val full = history + Posted("z", Kind.Arrival, ms("2024-01-01T09:00:00Z"))
        assertEquals(listOf(Drop), decide("2024-01-01T12:00:00Z", first, history = full))
    }

    @Test fun localDayIsNotUtcAndShiftDoesNotConsumeTheLastSlot() {
        val history = listOf("x", "y").map { Posted(it, Kind.Arrival, ms("2024-01-01T16:00:00Z")) }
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
        assertEquals(listOf(Drop), decide(end, first, history = listOf(Posted("a", Kind.Arrival, ms(end)))))
        assertEquals(listOf(Post), decide(end, first))
    }

    @Test fun repeatedLocalHourDoesNotGiveASecondStorySlot() {
        val chosen = story.copy(chosenNight = LocalDate.of(2024, 11, 2))
        val before = "2024-11-03T05:30:00Z"
        val after = "2024-11-03T06:30:00Z"
        val zone = "America/New_York"
        assertEquals(listOf(Post), decide(before, chosen, zone = zone))
        val history = listOf(Posted(chosen.title, chosen.kind, ms(before)))
        assertEquals(listOf(Drop), decide(after, chosen, zone = zone, history = history))
    }
}
