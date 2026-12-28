package studio.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.sim.SeasonCampaign.End
import studio.sim.SeasonCampaign.Episode
import studio.sim.SeasonCampaign.Pack
import studio.sim.SeasonCampaign.Policy
import studio.sim.SeasonCampaign.Season

/** Synthetic reducer controls only. No bound packs or simulator are invoked. */
class SeasonCampaignBoundTest {
    private val schedule = (0L until 24_000L).toList()
    private val roads = setOf("a", "b", "c")
    private val packs = List(6) { Pack("p$it", mapOf("x" to "i > 0", "y" to "i < 0")) }
    private val sample = List(6) { i ->
        Episode("p$i", true, Policy.entries.toSet(), "k$i", "k${i + 1}",
            if (i == 1) setOf("y") else setOf("x"), End.LAST_LINE, 0, if (i == 4) "a" else null)
    }
    private fun season(seed: Long) = Season(seed, true, sample)

    private fun collect(
        seeds: List<Long> = schedule,
        plan: List<Pack> = packs,
        options: Set<String> = roads,
        duration: Long = 1,
        play: (Long) -> Season = ::season,
    ): SeasonCampaign.Report {
        var ticks = 0
        val clock = { if (ticks++ == 0) 19L else 19L + duration }
        return SeasonCampaign.measure(seeds, plan, options, "k0", clock) { emit ->
            for (seed in schedule) emit(play(seed))
        }
    }

    private fun rejects(block: () -> Unit) = assertThrows(IllegalArgumentException::class.java, block)
    private fun badEpisode(index: Int, changed: Episode) {
        val episodes = sample.toMutableList().also { it[index] = changed }
        val error = rejects { collect { season(it).copy(episodes = episodes) } }
        assertTrue(error.message!!.contains("seed=0 episode=${index + 1}"))
    }

    @Test fun allSlotsArePlayedAndZeroShareRoadsRemainVisible() {
        var calls = 0
        val alternate = sample.toMutableList().also { it[4] = it[4].copy(road = "b") }
        val report = collect { seed ->
            assertEquals(calls++.toLong(), seed)
            if (seed % 4 == 0L) season(seed).copy(episodes = alternate) else season(seed)
        }
        assertEquals(24_000, calls)
        assertEquals(mapOf("a" to 18_000, "b" to 6_000, "c" to 0), report.roads)
        assertEquals(0.25, report.share("b"), 0.0)
        assertEquals(0.0, report.share("c"), 0.0)
    }

    @Test fun carryRankingUsesFrequencyThenStableIdAtTheCutoff() {
        val report = collect { seed ->
            val id = if (seed < 21L) "v${30 - seed}" else "z"
            season(seed).copy(episodes = sample.dropLast(1) + sample.last().copy(carryOut = id))
        }
        assertEquals(6, report.episodes.size)
        assertEquals(listOf("k5" to 24_000), report.episodes[4].common)
        val last = report.episodes.last()
        assertEquals(22, last.distinct)
        assertEquals(listOf("z" to 23_979) + (10..28).map { "v$it" to 1 }, last.common)
    }

    @Test fun identicalBlockIdsStayInTheirOwnEpisodeAndLateHitsCount() {
        val report = collect { seed ->
            if (seed < 23_999L) season(seed)
            else season(seed).copy(episodes = sample.dropLast(1) + sample.last().copy(hits = setOf("y")))
        }
        assertEquals(mapOf("y" to "i < 0"), report.episodes[0].unreached)
        assertEquals(mapOf("x" to "i > 0"), report.episodes[1].unreached)
        assertTrue(report.episodes[5].unreached.isEmpty())
    }

    @Test fun rejectsShortLongOrCorruptPlans() {
        val repeated = List(24_000) { 0L }
        assertTrue(rejects { collect(seeds = repeated) }.message!!.contains("independent"))
        rejects { collect(seeds = schedule.dropLast(1)) }
        rejects { collect(seeds = schedule + 24_000L) }
        rejects { collect(plan = packs.take(5)) }
        rejects { collect(plan = packs.take(5) + packs.first()) }
        rejects { collect(plan = packs.map { it.copy(conditions = emptyMap()) }) }
        rejects { collect(options = setOf("a", "b")) }
    }

    @Test fun rejectsUnknownBlocksAndMissingExplanations() {
        badEpisode(0, sample.first().copy(hits = setOf("unknown")))
        val error = rejects { collect(plan = packs.map { it.copy(conditions = mapOf("x" to "ok", "y" to " ")) }) }
        assertTrue(error.message!!.contains("missing condition in episode 1"))
    }

    @Test fun rejectsReplayMismatchPartialAndFaultedSeasons() {
        rejects { collect { season(it + 1) } }
        rejects { collect { season(it).copy(fromFirstNotice = false) } }
        rejects { collect { season(it).copy(episodes = sample.dropLast(1)) } }
        for (end in End.entries - End.LAST_LINE) badEpisode(1, sample[1].copy(end = end))
        badEpisode(3, sample[3].copy(ruleViolations = 1))
    }

    @Test fun rejectsMissingExtraAndDuplicateObservations() {
        fun stream(count: Int) = SeasonCampaign.measure(schedule, packs, roads, "k0") { emit ->
            repeat(count) { emit(season(it.toLong())) }
        }
        assertTrue(rejects { stream(23_999) }.message!!.contains("23999 of 24000"))
        assertTrue(rejects { stream(24_001) }.message!!.contains("extra"))
        assertTrue(rejects { collect { season(0) } }.message!!.contains("index=1"))
    }

    @Test fun swallowedInvalidSixthEpisodeCannotBeRetriedOrIgnored() {
        val broken = sample.dropLast(1) + sample.last().copy(end = End.SOFT_LOCK)
        val error = rejects {
            SeasonCampaign.measure(schedule, packs, roads, "k0") { emit ->
                for (seed in schedule.dropLast(1)) emit(season(seed))
                val final = season(schedule.last())
                rejects { emit(final.copy(episodes = broken)) }
                assertTrue(rejects { emit(final) }.message!!.contains("prior season"))
            }
        }
        assertTrue(error.message!!.contains("23999 of 24000"))
    }

    @Test fun extraEmissionInvalidatesTheBatchAndLateCallsCannotMutateAReport() {
        lateinit var late: (Season) -> Unit
        fun stream(extra: Boolean) = SeasonCampaign.measure(schedule, packs, roads, "k0") { emit ->
            for (seed in schedule) emit(season(seed))
            late = emit
            if (extra) rejects { emit(season(0)) }
        }
        rejects { stream(true) }
        val report = stream(false)
        rejects { late(season(0)) }
        assertEquals(24_000, report.roads.getValue("a"))
        assertEquals(listOf("k6" to 24_000), report.episodes.last().common)
    }

    @Test fun everyPackMustBeBoundInOrderWithAllPolicies() {
        badEpisode(2, sample[2].copy(pack = "p1"))
        badEpisode(3, sample[3].copy(bound = false))
        for (missing in Policy.entries) badEpisode(5, sample[5].copy(policies = sample[5].policies - missing))
    }

    @Test fun rejectsIncorrectHandoverAndRoad() {
        badEpisode(0, sample[0].copy(carryIn = "other"))
        badEpisode(2, sample[2].copy(carryIn = "k0"))
        badEpisode(5, sample[5].copy(carryOut = " "))
        badEpisode(3, sample[3].copy(road = "a"))
        badEpisode(4, sample[4].copy(road = null))
        badEpisode(4, sample[4].copy(road = "other"))
    }

    @Test fun checksStrictNanosecondBudget() {
        assertEquals(119_999_999_999L, collect(duration = 119_999_999_999L).elapsedNs)
        assertTrue(rejects { collect(duration = 120_000_000_000L) }.message!!.contains("profile"))
        rejects { collect(duration = 120_000_000_001L) }
        rejects { collect(duration = 0L) }
        rejects { collect(duration = -1L) }
    }

    @Test fun callerMutationCannotEraseMissesOrChangePlannedRuns() {
        val conditions = packs.first().conditions.toMutableMap()
        val seeds = schedule.toMutableList()
        val report = collect(seeds, listOf(Pack("p0", conditions)) + packs.drop(1)) {
            conditions.remove("y")
            seeds.clear()
            season(it)
        }
        assertEquals(24_000, report.roads.getValue("a"))
        val missed = report.episodes[0].unreached as MutableMap
        assertThrows(UnsupportedOperationException::class.java) { missed.clear() }
        assertEquals(mapOf("y" to "i < 0"), missed)
    }
}
