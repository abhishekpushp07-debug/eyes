package studio.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.kernel.Rng
import studio.sim.policy.Expiry
import studio.sim.policy.WaitCoverage
import studio.sim.policy.WaitPolicy

internal class WaitPolicyTest {
    private data class Step(val site: Int, val expiry: Expiry? = null)

    private val zero = Expiry.Deadline(0, 0)
    private val skip = Expiry.Deadline(1, null)
    private val sites = listOf(zero, Expiry.Fallback(0), Expiry.Fallback(1), skip)

    private fun choices(index: Int): List<Move<Step>> {
        val site = sites.getOrNull(index) ?: return emptyList()
        val kind = if (site is Expiry.Deadline) MoveKind.CHOOSE else MoveKind.TARGET
        val key = if (site is Expiry.Deadline && site.option != null) OptionKey(site.interaction, site.option) else null
        return listOf(Move(Step(index, site), kind, key), Move(Step(index), kind))
    }

    @Test fun seededCampaignReachesBothFallbacksAndTheTimeoutInTwoHundredRuns() {
        campaign {}
    }

    fun campaign(elapse: (Expiry) -> Unit) {
        fun run(seed: Long, threads: Int): Map<Expiry, Int> {
            val coverage = WaitCoverage(sites.toSet(), Step::expiry)
            val bot = Bot<Int, Step>(
                terminal = { if (it == sites.size) Stop.ENDED else null },
                valid = { index, _ -> choices(index) },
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
            assertEquals(mapOf(OptionKey(0, 0) to counts.getValue(zero)), result.visits.single())
            return counts
        }
        val single = run(31, 1)
        println("seed=31, runs=200, hits=$single")
        assertEquals(single, run(31, 4))
        assertTrue(single != run(32, 1))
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
}
