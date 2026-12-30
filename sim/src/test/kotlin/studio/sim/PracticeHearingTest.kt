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

    private fun everyRoad(inputs: CompiledInputs) {
        var starts = setOf(Carry())
        for (pack in inputs.episodes) {
            val routes = MiniRoutes(inputs.title, pack, World::standing)
            starts.forEach(routes::explore)
            assertEquals(setOf(Stop.ENDED), routes.stops)
            val report = routes.report()
            assertEquals(emptySet(), report.options.filterValues { it == NEVER }.keys, pack.header.name)
            assertTrue(report.full, "${pack.header.name}: lines nobody reads ${report.unreachable}, ${report.branches}")
            starts = routes.carries
        }
    }

    @Test
    fun theScriptAlonePlaysToItsEndAndMeetsEveryAnswer() =
        everyRoad(
            temp.compilePractice { it.name == "title.toml" || it.name == "cast.toml" || it.name.endsWith(".story") },
        )

    @Test
    fun theBoundEpisodesMeetEveryAnswerToo() = everyRoad(temp.compilePractice { true })

    private companion object {
        const val NEVER = 0
    }
}
