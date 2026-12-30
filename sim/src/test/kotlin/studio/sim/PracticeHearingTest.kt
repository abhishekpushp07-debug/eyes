package studio.sim

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.engine.world.Carry
import studio.engine.world.World
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.copyTo
import kotlin.io.path.name
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The practice title of phase 70 on every road, as the script alone and with what the compiler can bind today. */
internal class PracticeHearingTest {
    @get:Rule
    val temp = TemporaryFolder()

    /** [unsaid] are the answers of each episode that nobody can give, and there must be no others. */
    private fun everyRoad(
        inputs: CompiledInputs,
        unsaid: List<Set<String>> = inputs.episodes.map { emptySet() },
    ) {
        var starts = setOf(Carry())
        for ((pack, silent) in inputs.episodes.zip(unsaid)) {
            val routes = MiniRoutes(inputs.title, pack, World::standing)
            starts.forEach(routes::explore)
            assertEquals(setOf(Stop.ENDED), routes.stops)
            val report = routes.report()
            val never = report.options.filterValues { it == NEVER }.keys
            assertEquals(silent, never.map { pack.interactions[it.interaction].options[it.option].label }.toSet())
            val given = report.copy(options = report.options - never)
            assertTrue(given.full, "${pack.header.name}: lines nobody reads ${report.unreachable}, ${report.branches}")
            starts = routes.carries
        }
    }

    @Test
    fun theScriptAlonePlaysToItsEndAndMeetsEveryAnswer() =
        everyRoad(
            temp.compilePractice { it.name == "title.toml" || it.name == "cast.toml" || it.name.endsWith(".story") },
        )

    /**
     * At a table that lies open beside a question he has his papers and no words, and a paper that is no answer there gets the
     * word of the bench. So these answers are read in the script alone, and nothing may ever depend on one of them.
     */
    @Test
    fun theBoundEpisodesMeetEveryAnswerThatAHandCanGive() {
        val inputs = temp.compilePractice()
        everyRoad(inputs, BESIDE)
        for ((pack, silent) in inputs.episodes.zip(BESIDE)) {
            val options = pack.interactions.filter { it.tool == "exhibit" }.flatMap { it.options }
            assertEquals(emptySet(), options.filter { it.label in silent }.flatMap { it.flags }.toSet())
        }
    }

    private companion object {
        const val NEVER = 0

        /**
         * Three of them say that he lays nothing: he does that by going on. The others are papers that prove nothing there. He
         * can lay each of them and hears "Go on". Bound, any answer would shut that table for good, and the right paper with it.
         */
        val BESIDE =
            listOf(
                setOf(
                    "Nothing yet",
                    "The night register, line 4",
                    "The label, ninety",
                    "The house rules, rule 4",
                    "What Bea wrote",
                    "Nothing more",
                ),
                setOf("The counter receipt", "Bea's message", "Nothing"),
            )
    }
}
