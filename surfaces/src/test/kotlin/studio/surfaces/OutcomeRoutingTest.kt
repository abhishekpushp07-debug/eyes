package studio.surfaces

import studio.surfaces.card.OutcomeRoute
import studio.surfaces.card.OutcomeRouting
import kotlin.test.Test
import kotlin.test.assertEquals

internal class OutcomeRoutingTest {
    @Test
    fun retryWaitsForLastItemAndIgnoresStaleAndRepeatedReveals() {
        val subject = OutcomeRouting<String>()
        val events = mutableListOf<String>()
        val route = OutcomeRoute.Thread("news")
        subject.start("new", route, LAST) { events += it.toString() }
        subject.revealed("old", LAST) { error("stale") }
        subject.revealed("new", BEFORE) { error("early") }
        subject.revealed("new", LAST) { events += "open" }
        subject.revealed("new", LAST) { error("duplicate") }
        assertEquals(listOf(route.toString(), "open"), events)
    }

    @Test
    fun commitReplacesAnOutstandingRetryAndRoutesToItsOrigin() {
        val routes = listOf(OutcomeRoute.Thread("t"), OutcomeRoute.AppMain("log"), OutcomeRoute.Scene)
        val actual = mutableListOf<OutcomeRoute>()
        val subject = OutcomeRouting<String>()
        for (route in routes) {
            subject.start("attempt", route, null, actual::add)
            subject.revealed("attempt", LAST) { error("commit must stay closed") }
        }
        assertEquals(routes, actual)
    }

    private companion object {
        const val BEFORE = 12L
        const val LAST = 13L
    }
}
