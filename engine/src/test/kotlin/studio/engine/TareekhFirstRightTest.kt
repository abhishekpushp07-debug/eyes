package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Status
import studio.kernel.Hash
import studio.script.model.pack.PackCodec
import studio.testkit.Bench
import studio.testkit.EngineDriver
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The author's reference walk uses the source script before presentation bindings are applied. */
internal class TareekhFirstRightTest {
    private val expected =
        Fixtures
            .read(GOLDEN)
            .trimEnd()
            .lines()
            .drop(FIRST)
            .map { it.split('\t') }
    private val byEpisode =
        Fixtures
            .read("$ROOT/source.tsv")
            .trimEnd()
            .lines()
            .map { it.split('\t') }
            .groupBy { it.first().toInt() }
    private val raw =
        expected.associate { row ->
            val number = row.first().toInt()
            val bytes = Fixtures.bytes("$ROOT/e$number.pack")
            number to (sample(TITLE, number).first to checkNotNull(PackCodec.V1.decode(bytes).getOrNull()))
        }

    @Test
    fun sourcePathAndCarryMatchAllSixReferenceEpisodes() {
        assertEquals(EPISODES, expected.size)
        val trace = Trace()
        val driver = EngineDriver.forTitle(TITLE, { _, episode -> raw.getValue(episode) }, trace::observe)
        for (row in expected) {
            val episode = row.first().toInt()
            trace.reset()
            val step = end(driver, episode)
            val source = byEpisode.getValue(episode).filter { trace.has(it[KEY]) }
            val lines = source.map { it[LINE].toInt() }.distinct().sorted()
            val digest = Hash.sha256(lines.joinToString(",").encodeToByteArray()).hex.take(DIGEST)
            val words = source.sumOf { it[WORDS].toInt() }
            val flags =
                step.world.flags
                    .map { it.value }
                    .sorted()
            val actual = listOf("$episode", "$words", lines.size.toString(), digest, flags.joinToString(" "))
            assertEquals(row, actual, "Reference path in episode $episode")
            System.out.appendLine(
                "Path $episode: $words words, " + lines.size + " lines, $digest, " + flags.size + " flags",
            )
        }
    }

    @Test fun actualBoundPacksReachAllLocksAndPreserveTheAuthorFlags() {
        val driver = EngineDriver.forTitle(TITLE)
        for (row in expected) {
            val step = end(driver, row.first().toInt())
            assertEquals(
                row.last(),
                step.world.flags
                    .map { it.value }
                    .sorted()
                    .joinToString(" "),
            )
        }
    }

    @Test fun firstRightSeasonFitsTheExecutionBudget() {
        val bound = expected.associate { it.first().toInt() to sample(TITLE, it.first().toInt()) }
        val elapsed =
            Bench.medianMs {
                val driver = EngineDriver.forTitle(TITLE, { _, episode -> bound.getValue(episode) })
                for (episode in FIRST..EPISODES) end(driver, episode)
            }
        System.out.appendLine("Six episodes: $elapsed ms")
        assertTrue(elapsed < LIMIT, "Six episodes took $elapsed ms")
    }

    private fun end(
        driver: StoryDriver,
        episode: Int,
    ): Step {
        driver.start(episode)
        val step = driver.runPolicy(FirstRight)
        assertEquals(Block.Ended, step.block)
        assertEquals(Status.ENDED, step.world.status)
        assertNull(step.world.fault)
        return step
    }

    private class Trace {
        private val keys = mutableSetOf<String>()

        fun reset() {
            keys.clear()
            keys.add("header")
        }

        fun observe(
            step: Step,
            input: Input?,
        ) {
            step.visited.forEach { keys.add("op:$it") }
            if (input is Input.Choose) keys.add("option:" + input.interaction + ":" + input.option)
        }

        fun has(key: String) = key in keys
    }

    private companion object {
        const val FIRST = 1
        const val EPISODES = 6
        const val DIGEST = 16
        const val KEY = 1
        const val LINE = 2
        const val WORDS = 3
        const val LIMIT = 60.0
        const val TITLE = "tareekh"
        const val ROOT = "script/compiler/build/fixtures/engine-level-zero"
        const val GOLDEN = "titles/_fixtures/golden/tareekh/tareekh-first-right.tsv"
    }
}
