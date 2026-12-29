package studio.sim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.sim.route.ReachOnSave
import studio.sim.route.ReachOnSave.Site
import studio.sim.route.ReachOnSave.Step

class ReachOnSaveTest {
    private val scan = ReachOnSave()
    private val entry = Site(0, 1, "entry")
    private val guarded = Site(1, 3, "FLAG_A", branch = true)
    private val sites = listOf(entry, guarded, Site(2, 3, "-FLAG_A", branch = true), Site(3, 5, "FLAG_A"))

    private fun save(
        carries: List<Boolean> = listOf(false),
        limit: Int = 6,
        inventory: List<Site> = sites,
    ) = checkNotNull(scan.check(
        inventory, carries, limit,
        start = { Step(it to 0, setOf(0)) },
        moves = { if (it.second == 0) listOf(1, 2) else emptyList() },
        advance = { (flag, _), move ->
            val keys = if (flag) setOf(if (move == 1) 1 else 3) else setOf(2)
            Step(flag to 1, keys)
        },
        isCurrent = { true },
    ))

    @Test fun addedImpossibleBranchWarnsWithinOneSecondAndRemovalClearsIt() {
        val before = listOf(entry, sites[2])
        assertTrue(save(inventory = before).warnings.isEmpty())
        val start = System.nanoTime()
        val result = save()
        val elapsed = System.nanoTime() - start
        assertTrue(elapsed < 1_000_000_000L, "Elapsed $elapsed ns")
        assertEquals(2, result.warnings.size)
        assertTrue(result.warnings.first().contains("branch at line 3 unreachable for cached carries (FLAG_A)"))
        assertTrue(result.warnings.last().contains("line 5 unreachable"))
        assertTrue(save().warnings.isEmpty())
        assertTrue(save(inventory = before).warnings.isEmpty())
        assertEquals(result.warnings, save().warnings)
    }

    @Test fun additionsAfterAnEmptyBaselineCanBeNewlyReachable() {
        val empty = scan.check<Int, Int, Int>(
            emptyList(), listOf(0), 1, { Step(it, emptySet()) }, { emptyList() },
            { _, _ -> error("terminal") }, { true },
        )
        assertTrue(checkNotNull(empty).warnings.isEmpty())
        assertEquals(2, save().warnings.count { it.contains("newly reachable") })
    }

    @Test fun exhaustiveTinyCampaignMatchesBothIncomingEdgesWithOneDestination() {
        for (seeds in listOf(listOf(false), listOf(true), listOf(false, true, false))) {
            val campaign = mutableSetOf(0)
            for (flag in seeds) for (choice in 1..2) {
                campaign += when {
                    !flag -> 2
                    choice == 1 -> 1
                    else -> 3
                }
            }
            val report = save(seeds)
            assertEquals(campaign.toSet(), report.reached)
            assertEquals(3 * seeds.distinct().size, report.frames)
        }
    }

    @Test fun compareByKeyAcrossLineShiftsAndReportBothDirectionsInSourceOrder() {
        save()
        val shifted = sites.map { it.copy(line = it.line + 4) }
        assertTrue(save(inventory = shifted).warnings.isEmpty())
        val change = save(listOf(true), inventory = shifted).warnings
        assertEquals(3, change.size)
        assertTrue(change[0].contains("branch at line 7 newly reachable"))
        assertTrue(change[1].contains("branch at line 7 unreachable for cached carries (-FLAG_A)"))
        assertTrue(change[2].contains("line 9 newly reachable"))
    }

    @Test fun noSeedsAndSharedBoundNeverEraseLastCompleteBaseline() {
        save()
        for (unknown in listOf(save(emptyList()), save(limit = 0), save(listOf(true, false), 5))) {
            assertNull(unknown.reached)
            assertTrue(unknown.warnings.single().contains("unknown"))
            assertFalse(unknown.warnings.single().contains("unreachable"))
        }
        assertEquals(2, save(listOf(true, false), 6).warnings.size)
    }

    @Test fun countCyclicArrivalsAndStopBeforeOverBudgetCall() {
        var calls = 0
        fun run(limit: Int) = checkNotNull(scan.check(
            listOf(entry, guarded), listOf(0), limit,
            start = {
                calls++
                Step(it, setOf(0))
            },
            moves = { listOf(0, 1) },
            advance = { state, input ->
                calls++
                Step(state, setOf(input))
            },
            isCurrent = { true },
        ))
        assertNull(run(2).reached)
        assertEquals(2, calls)
        assertEquals(setOf(0, 1), run(3).reached)
        assertEquals(5, calls)
    }

    @Test fun supersededAndInvalidResultsCannotCommit() {
        save()
        var current = true
        assertNull(scan.check(
            sites, listOf(0), 2,
            start = { Step(it, setOf(0, 1)) },
            moves = { if (it == 0) listOf(1) else emptyList() },
            advance = { _, input ->
                current = false
                Step(input, setOf(3))
            },
            isCurrent = { current },
        ))
        assertFailsWith<IllegalArgumentException> { save(inventory = listOf(entry, entry)) }
        assertFailsWith<IllegalArgumentException> { save(inventory = listOf(entry)) }
        assertFailsWith<IllegalArgumentException> { Site(1, 1, "FLAG\nFake") }
        assertTrue(save().warnings.isEmpty())
    }
}
