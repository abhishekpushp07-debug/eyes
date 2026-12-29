package studio.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.Rng
import studio.sim.policy.Expiry
import studio.sim.policy.WaitCampaign
import studio.sim.policy.WaitCoverage
import studio.sim.policy.WaitPolicy
import studio.sim.policy.withExpiry

internal class WaitPolicyTest {
    private data class Step(val site: Int, val expiry: Expiry? = null)

    private val zero = Expiry.Deadline(0, 0)
    private val skip = Expiry.Deadline(1, null)
    private val sites = listOf(zero, Expiry.Fallback(0), Expiry.Fallback(1), skip)

    private fun choices(index: Int, rng: Rng = Rng(2)): List<Move<Step>> {
        val site = sites.getOrNull(index) ?: return emptyList()
        val moves = Moves<Step>(rng)
        when (site) {
            is Expiry.Deadline -> moves.option(OptionKey(site.interaction, 1), false, true, Step(index))
            is Expiry.Fallback -> moves.targets(listOf(Move(Step(index), MoveKind.TARGET, right = true)), Step(-1))
        }
        return moves.valid().withExpiry(Step(index, site), 25_000, Step::expiry)
    }

    @Test fun seededCampaignReachesBothFallbacksAndTheTimeoutInTwoHundredRuns() {
        campaign {}
    }

    fun campaign(elapse: (Expiry) -> Unit) {
        fun run(seed: Long, threads: Int): Map<Expiry, Int> {
            val coverage = WaitCoverage(sites.toSet(), Step::expiry)
            val bot = Bot<Int, Step>(
                terminal = { if (it == sites.size) Stop.ENDED else null },
                valid = ::choices,
                apply = { index, step, _ ->
                    step.expiry?.let(elapse)
                    index + 1
                },
            )
            val campaign = Campaign<Int, Step>(1, { _, _, trace -> coverage.record(trace) }) { _, _, _, policy, rng ->
                bot.play(0, policy, rng)
            }
            val mix = PolicyMix<Step> { _, _ -> WaitPolicy(40, expiry = Step::expiry) }
            val result = campaign.run(200, seed, mix, threads).report
            assertEquals(mapOf(Stop.ENDED to 200), result.stops.single())
            assertTrue(result.failures.isEmpty())
            assertTrue(coverage.missedDeadlines().isEmpty())
            val counts = coverage.report()
            assertTrue(counts.values.all { it in 1..199 })
            val picks = mapOf(
                OptionKey(0, 0) to counts.getValue(zero),
                OptionKey(0, 1) to 200 - counts.getValue(zero),
                OptionKey(1, 1) to 200 - counts.getValue(skip),
            )
            assertEquals(picks, result.visits.single())
            return counts
        }
        val single = run(31, 1)
        println("seed=31, runs=200, hits=$single")
        assertEquals(single, run(31, 4))
        assertTrue(single != run(32, 1))
    }

    @Test fun restoredBudgetPreservesOrdinaryOrderUntilOnlyExpiryIsLegal() {
        val actions = Moves<Step>(Rng(2))
        actions.option(OptionKey(0, 0), true, true, Step(0))
        repeat(2) { actions.option(OptionKey(0, 1), false, false, Step(1)) }
        actions.offer(Step(2), Step(3))
        val ordinary = actions.valid()
        val active = ordinary.withExpiry(Step(0, zero), 1, Step::expiry)
        assertEquals(listOf(Step(1), Step(2), Step(3)), ordinary.map { it.input })
        assertEquals(ordinary, active.drop(1))
        assertEquals(OptionKey(0, 0), active.first().key)
        assertEquals(ordinary[1], WaitPolicy(0, expiry = Step::expiry).choose(active, emptyList(), Rng(2)))
        for (site in sites) {
            val due = ordinary.withExpiry(Step(0, site), 0, Step::expiry)
            assertEquals(Step(0, site), due.single().input)
            assertEquals(if (site == zero) OptionKey(0, 0) else null, due.single().key)
            assertEquals(due, emptyList<Move<Step>>().withExpiry(Step(0, site), 1, Step::expiry))
            assertEquals(due.single(), WaitPolicy(0, expiry = Step::expiry).choose(due, emptyList(), Rng(2)))
        }
        assertEquals(ordinary, actions.valid())
    }

    @Test fun rejectUnknownDuplicateOrNegativeExpiryBeforeOfferingAMove() {
        val active = choices(0)
        val ordinary = active.drop(1)
        assertThrows(IllegalArgumentException::class.java) { ordinary.withExpiry(Step(3), 1, Step::expiry) }
        assertThrows(IllegalArgumentException::class.java) { active.withExpiry(Step(3, skip), 0, Step::expiry) }
        assertThrows(IllegalArgumentException::class.java) { ordinary.withExpiry(Step(3, skip), -1, Step::expiry) }
    }

    @Test fun ordinaryMovesNeverTakeWaitAndUnvisitedDeadlinesRemainListed() {
        val never = WaitPolicy<Step>(0, expiry = Step::expiry)
        val always = WaitPolicy<Step>(100, expiry = Step::expiry)
        val choices = choices(0)
        assertEquals(choices.last(), never.choose(choices, emptyList(), Rng(2)))
        assertEquals(choices.first(), always.choose(choices, emptyList(), Rng(2)))
        assertEquals(choices.last(), always.choose(choices.drop(1), emptyList(), Rng(2)))
        assertThrows(IllegalArgumentException::class.java) { WaitPolicy<Step>(101, expiry = Step::expiry) }
        val coverage = WaitCoverage(sites.toSet(), Step::expiry)
        val bot = Bot<Int, Step>({ if (it == 1) Stop.ENDED else null }, { _, _ -> choices }, { _, _, _ -> 1 })
        coverage.record(bot.play(0, never, Rng(2)))
        assertEquals(listOf(0, 1), coverage.missedDeadlines())
        coverage.record(bot.play(0, always, Rng(2)))
        assertEquals(listOf(1), coverage.missedDeadlines())
    }

    @Test fun aTimeoutLeadingNowhereFailsAndRefusedInputsDoNotEnterTheJournal() {
        val always = WaitPolicy<Step>(100, expiry = Step::expiry)
        for (stop in listOf(Stop.SOFT_LOCK, Stop.FAULTED, Stop.BUDGET)) {
            val coverage = WaitCoverage(sites.toSet(), Step::expiry)
            val bot = Bot<Int, Step>({ null }, { index, _ -> choices(index) }, { _, _, _ ->
                when (stop) {
                    Stop.SOFT_LOCK -> -1
                    Stop.FAULTED -> null
                    else -> 0
                }
            })
            val trace = bot.play(0, always, Rng(8), budget = 2)
            assertEquals(stop, trace.stop)
            assertEquals(stop == Stop.FAULTED, trace.journal.isEmpty())
            coverage.record(trace)
            assertThrows(IllegalStateException::class.java) { coverage.report() }
        }
    }

    @Test fun fourEpisodesKeepRepeatedTimeoutsManualPicksAndLegacySkipsSeparate() {
        val legacy = Expiry.Deadline(0, null)
        val fallback = Expiry.Fallback(0)
        val unvisited = Expiry.Deadline(8, null)
        val domains = listOf(setOf(zero, fallback), setOf(legacy, fallback), setOf(unvisited, zero), setOf(zero))
        val routes = listOf(listOf(zero, zero, fallback), listOf(legacy), listOf(zero), listOf(zero))
        val key = OptionKey(0, 0)
        val mix = PolicyMix<Step> { _, _ -> WaitPolicy(0, expiry = Step::expiry) }
        for (threads in listOf(1, 4)) {
            val coverage = WaitCampaign(domains, Step::expiry)
            val campaign = Campaign<Int, Step>(4, coverage::observe) { _, episode, previous, policy, rng ->
                val route = routes[episode - 1]
                val start = previous ?: 0
                val bot = Bot<Int, Step>(
                    terminal = { if (it == start + route.size) Stop.ENDED else null },
                    valid = { index, _ ->
                        val site = route[index - start]
                        val kind = if (site is Expiry.Fallback) MoveKind.TARGET else MoveKind.CHOOSE
                        val due = Move(Step(index, site), kind, key.takeIf { site == zero })
                        if (episode == 3) listOf(due, Move(Step(index), kind, key)) else listOf(due)
                    },
                    apply = { index, _, _ -> index + 1 },
                )
                bot.play(start, policy, rng)
            }
            val result = campaign.run(65, 31, mix, threads).report
            assertEquals(listOf(mapOf(key to 130), emptyMap(), mapOf(key to 65), mapOf(key to 65)), result.visits)
            val reports = coverage.report(result)
            assertEquals(listOf(1, 2, 3, 4), reports.map { it.episode })
            assertEquals(mapOf(zero to 130, fallback to 65), reports[0].hits)
            assertEquals(mapOf(legacy to 65, fallback to 0), reports[1].hits)
            assertEquals(mapOf(zero to 0, unvisited to 0), reports[2].hits)
            assertEquals(mapOf(zero to 65), reports[3].hits)
            val missed = listOf(emptyList(), emptyList(), listOf(0, 8), emptyList())
            assertEquals(missed, reports.map { it.missedDeadlines })
        }
    }

    @Test fun omittedOrDuplicateObservationsCannotPassAsCampaignCoverage() {
        val domains = listOf(setOf(zero), setOf(zero))
        val bot = Bot<Int, Step>({ if (it == 1) Stop.ENDED else null }, { _, _ -> choices(0) }, { _, _, _ -> 1 })
        val trace = bot.play(0, WaitPolicy(100, expiry = Step::expiry), Rng(2))
        val result = Campaign<Int, Step>(2) { _, _, _, _, _ -> trace }.run(2, 31).report
        for (runs in listOf(emptyList(), listOf(0), listOf(0, 0), listOf(0, 2))) {
            val coverage = WaitCampaign(domains, Step::expiry)
            coverage.observe(0, 1, trace)
            coverage.observe(1, 1, trace)
            for (run in runs) coverage.observe(run, 2, trace)
            assertThrows(IllegalStateException::class.java) { coverage.report(result) }
        }
    }

    @Test fun aDeadEndRetainsItsFailureTraceWhenTheNextRunFinishes() {
        val coverage = WaitCampaign(List(4) { setOf(zero) }, Step::expiry)
        val campaign = Campaign<Int, Step>(4, coverage::observe) { run, episode, _, policy, rng ->
            val deadEnd = run == 0 && episode == 2
            val bot = Bot<Int, Step>(
                terminal = { if (it == 1 && !deadEnd) Stop.ENDED else null },
                valid = { index, _ -> if (index == 0) choices(0) else emptyList() },
                apply = { _, _, _ -> 1 },
            )
            bot.play(0, policy, rng)
        }
        val saved = mutableListOf<FailedRun<Step>>()
        val mix = PolicyMix<Step> { _, _ -> WaitPolicy(100, expiry = Step::expiry) }
        val result = campaign.run(2, 31, mix, saveFirst = saved::add).report
        val failure = result.failures.single()
        assertEquals(saved.single(), failure)
        assertEquals(2, failure.episode)
        assertEquals(Stop.SOFT_LOCK, failure.stop)
        assertEquals(List(2) { listOf(Step(0, zero)) }, failure.journals)
        assertEquals(mapOf(Stop.ENDED to 1), result.stops.last())
        assertThrows(IllegalStateException::class.java) { coverage.report(result) }
    }
}
