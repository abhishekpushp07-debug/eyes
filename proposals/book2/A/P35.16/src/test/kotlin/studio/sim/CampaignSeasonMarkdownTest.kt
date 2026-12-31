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

/** Synthetic observations and controlled time. No simulator, packs or CI evidence. */
class CampaignSeasonMarkdownTest {
    private fun draft(
        branches: Map<String, String> = mapOf("hit" to "true"),
        stop: Boolean = false,
    ): String {
        val plan = (1..6).map { Pack("p$it", if (it == 2) branches else emptyMap()) }
        val schedule = (0L until 24_000L).toList()
        val policies = Policy.entries.toSet()
        val clock = listOf(7L, 1_234_567_897L).iterator()
        return SeasonCampaign.measure(schedule, plan, setOf("z", "a", "m"), "start", clock::next) { emit ->
            for (seed in schedule) {
                var previous = "start"
                val episodes = plan.mapIndexed { index, pack ->
                    val carry = if (index == 0) "c${seed.coerceAtMost(20)}" else "k$index"
                    val episode = Episode(
                        pack.id, true, policies, previous, carry,
                        if (index == 1) setOf("hit") else emptySet(),
                        if (stop && index == 5) End.STOPPED else End.LAST_LINE,
                        0, if (index == 4) (if (seed == 0L) "a" else "m") else null,
                    )
                    previous = carry
                    episode
                }
                emit(Season(seed, true, episodes))
            }
        }.campaignSeasonMarkdown()
    }

    @Test fun multilineConditionCannotForgeHeading() {
        val text = draft(mapOf("hit" to "true", "b" to "x\n~~~\n## Episode 7\n\"y\""))
        assertTrue("\"b\" -> \"x\\n~~~\\n## Episode 7\\n\\\"y\\\"\"" in text.lines())
        assertEquals(7, text.lines().count { it.startsWith("## ") })
    }

    @Test fun zeroAndSingleObservationAreExact() {
        val rows = draft().substringAfter("~~~text\n").substringBefore("~~~")
        assertEquals("\"a\" = 1/24000\n\"m\" = 23999/24000\n\"z\" = 0/24000\n", rows)
    }

    @Test fun countAllButShowOnlyTwentyInReducerOrder() {
        val text = draft()
        val first = text.substringAfter("## Episode 1\n").substringBefore("## Episode 2\n")
        assertTrue("Distinct carries: 21" in first.lines())
        val tied = (0..19).map { "c$it" }.sorted().take(19).map { "\"$it\" = 1" }
        assertEquals(listOf("\"c20\" = 23980") + tied, first.lines().filter { " = " in it && it.startsWith('"') })
        for (i in 1..5) {
            val body = text.substringAfter("## Episode ${i + 1}\n").substringBefore("\n~~~\n")
            assertTrue("Pack: \"p${i + 1}\"\nDistinct carries: 1\n" in body)
            assertTrue("\"k$i\" = 24000" in body.lines())
        }
        assertEquals(6, text.lines().count { it == "None" })
    }

    @Test fun stableByBranchIdEvenForRepeatedConditions() {
        val branches = linkedMapOf("b" to "x | y", "hit" to "true", "a" to "x | y")
        val text = draft(branches)
        assertEquals(text, draft(branches.toList().reversed().toMap()))
        assertEquals(listOf("\"a\" -> \"x | y\"", "\"b\" -> \"x | y\""),
            text.lines().filter { it.startsWith('"') && " -> " in it })
    }

    @Test fun warningAndExactElapsedSurviveUtf8() {
        val text = draft().toByteArray().decodeToString()
        assertTrue(text.startsWith("# Season campaign · supplied observations\n\nUnverified input."))
        assertTrue("Elapsed time: 1234567890 ns" in text.lines())
        assertTrue(text.endsWith("~~~\n") && '\r' !in text)
    }

    @Test fun stoppedSeasonCannotProduceDraft() {
        val error = assertThrows(IllegalArgumentException::class.java) { draft(stop = true) }
        assertTrue("seed=0 episode=6 end=STOPPED" in error.message.orEmpty())
    }
}
