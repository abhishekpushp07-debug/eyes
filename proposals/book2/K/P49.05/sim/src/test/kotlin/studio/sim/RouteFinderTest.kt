package studio.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.sim.route.Arrival
import studio.sim.route.FlagSite
import studio.sim.route.GuardCheck
import studio.sim.route.RouteFinder
import studio.sim.route.RoutePack
import studio.sim.route.RouteResult

class RouteFinderTest {
    private data class State(val at: Int, val flags: Set<String>)

    private val ready = setOf("A", "B")
    private val empty = emptySet<String>()
    private val sites = listOf(FlagSite("A", 1, 11), FlagSite("B", 2, 21), FlagSite("C", 2, 31))
    private val terms = linkedMapOf("A" to true, "B" to true, "C" to false)

    private fun fixture(campaign: List<Set<String>> = listOf(ready), limit: Int = 64) =
        RoutePack<String, Set<String>, State>(
            campaign, sites,
            start = { Arrival(State(0, it), setOf(1, 2)) },
            moves = {
                when (it.at) {
                    0 -> listOf("long", "short", "tie")
                    1 -> listOf("next")
                    2 -> listOf("back", "finish")
                    else -> emptyList()
                }
            },
            advance = { state, input ->
                fun go(at: Int, line: Int) = Arrival(state.copy(at = at), setOf(line))
                when (input) {
                    "long" -> go(1, 3)
                    "next" -> go(2, 4)
                    "short" -> go(2, 5)
                    "tie" -> go(2, 6)
                    "back" -> go(0, 7)
                    "finish" -> {
                        val check = GuardCheck(terms, state.flags)
                        val visible = if (state.flags.containsAll(ready) && "C" !in state.flags) 8 else 9
                        Arrival(state.copy(at = 3), setOf(visible), mapOf(8 to check))
                    }
                    else -> error("Unknown synthetic move")
                }
            },
            maxFrames = limit,
        )

    @Test fun replayEveryReachableLineAtMinimumDepth() {
        val pack = fixture()
        for ((carry, ending) in listOf(ready to 8, empty to 9)) {
            val depths = mapOf(1 to 0, 2 to 0, 3 to 1, 4 to 2, 5 to 1, 6 to 1, 7 to 2, ending to 2)
            for ((line, depth) in depths) {
                val hit = RouteFinder.to(pack, line, carry)
                check(hit is RouteResult.Found)
                assertEquals(carry, hit.carry)
                assertEquals(depth, hit.inputs.size)
                var frame = pack.start(hit.carry)
                for (input in hit.inputs) {
                    assertTrue(input in pack.moves(frame.state))
                    frame = pack.advance(frame.state, input)
                }
                assertTrue(line in frame.revealed)
            }
        }
    }

    @Test fun convergingAndCyclicEdgesRevealBeforeDeduplication() {
        val pack = fixture()
        assertEquals(RouteResult.Found(listOf("tie"), ready, 3), RouteFinder.to(pack, 6, ready))
        assertEquals(RouteResult.Found(listOf("long", "next"), ready, 3), RouteFinder.to(pack, 4, ready))
        assertEquals(RouteResult.Found(listOf("short", "back"), ready, 3), RouteFinder.to(pack, 7, ready))
        assertEquals(RouteResult.Found(listOf("short", "finish"), ready, 4), RouteFinder.to(pack, 8, ready))
    }

    @Test fun explicitPastIsNeverSilentlyReplaced() {
        val result = RouteFinder.to(fixture(), 8, setOf("A", "C"))
        assertEquals(RouteResult.Blocked("A+B-C", sites.drop(1), 4), result)
        assertEquals(RouteResult.Blocked("A+B-C", sites.take(2), 4), RouteFinder.to(fixture(), 8, empty))
    }

    @Test fun rankDistinctCarriesByFrequencyThenFirstOccurrenceAndRetryFromStart() {
        val other = ready + "D"
        val pack = fixture(listOf(other, empty, ready, ready, empty, empty))
        repeat(5) {
            assertEquals(RouteResult.Found(listOf("short", "finish"), ready, 8), RouteFinder.to(pack, 8, null))
        }
        val tie = fixture(listOf(other, ready))
        assertEquals(RouteResult.Found(emptyList<String>(), other, 1), RouteFinder.to(tie, 1, null))
    }

    @Test fun closestObservedGuardWinsOnlyOnExhaustion() {
        val pack = fixture(listOf(empty, empty, setOf("A")))
        assertEquals(RouteResult.Blocked("A+B-C", listOf(sites[1]), 8), RouteFinder.to(pack, 8, null))
        val unknown = RouteFinder.to(pack, 10, null)
        check(unknown is RouteResult.Blocked)
        assertFalse(unknown.limited)
        assertTrue(unknown.needs.isEmpty())
    }

    @Test fun frameBudgetIsSharedAndIncludesDuplicateArrivals() {
        val order = listOf(empty, ready)
        val limited = RouteFinder.to(fixture(order, 13), 8, null)
        check(limited is RouteResult.Blocked)
        assertTrue(limited.limited)
        assertTrue(limited.needs.isEmpty())
        assertEquals(7, limited.visited)
        assertEquals(
            RouteResult.Found(listOf("short", "finish"), ready, 8),
            RouteFinder.to(fixture(order, 14), 8, null),
        )
        val exhausted = RouteFinder.to(fixture(order, 7), 8, empty)
        check(exhausted is RouteResult.Blocked)
        assertFalse(exhausted.limited)
    }

    @Test fun stopBeforeInvokingAnOutOfBudgetTransition() {
        var work = 0
        val pack = RoutePack<Int, Int, Int>(
            listOf(0), emptyList(),
            start = {
                work += 1
                Arrival(it, emptySet())
            },
            moves = { listOf(0, 1, 2, 3, 4) },
            advance = { at, _ ->
                work += 1
                Arrival(at, emptySet())
            },
            maxFrames = 4,
        )
        val result = RouteFinder.to(pack, 1, null)
        check(result is RouteResult.Blocked)
        assertTrue(result.limited)
        assertEquals(1, result.visited)
        assertEquals(4, work)
    }

    @Test fun invalidAndUnseededQueriesVisitNothing() {
        val pack = fixture(emptyList())
        assertEquals(0, RouteFinder.to(pack, 0, ready).visited)
        assertEquals(0, RouteFinder.to(pack, 1, null).visited)
        assertEquals(1, RouteFinder.to(pack, 1, empty).visited)
        assertEquals(0, RouteFinder.to(fixture(limit = 0), 1, null).visited)
    }
}
