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
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The practice title of phase 70 on every road, as the script alone and with what the compiler can bind today. */
internal class PracticeHearingTest {
    @get:Rule
    val temp = TemporaryFolder()
    private val title = Fixtures.repoRoot().resolve("titles/_fixtures/p70")

    private fun compile(files: (Path) -> Boolean): CompiledInputs {
        val source = temp.newFolder().toPath()
        Files.walk(title).use { paths ->
            for (file in paths.filter { Files.isRegularFile(it) && files(it) }) {
                val copy = source.resolve(title.relativize(file).toString())
                Files.createDirectories(copy.parent)
                file.copyTo(copy)
            }
        }
        val out = temp.newFolder().toPath()
        val loaded = assertNotNull(ManifestReader.read(source).getOrNull())
        val emitted = Emitter.emit(loaded, out)
        assertEquals(emptyList(), emitted.problemsOrEmpty().map { it.message })
        return assertNotNull(CompiledInputs.read(out.resolve(title.name)).getOrNull())
    }

    /** Two roads that stand at the same place with the same things in hand go on alike, whatever was said before. */
    private fun standing(world: World): Any =
        with(world.pending) {
            val open = (optional + setOfNotNull(interaction)).associateWith { attempt(it).tried to attempt(it).misses }
            listOf(world.cursor, world.flags, world.inventory.pins.keys, world.status, open)
        }

    private fun everyRoad(inputs: CompiledInputs) {
        var starts = setOf(Carry())
        for (pack in inputs.episodes) {
            val routes = MiniRoutes(inputs.title, pack, ::standing)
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
        everyRoad(compile { it.name == "title.toml" || it.name == "cast.toml" || it.name.endsWith(".story") })

    @Test
    fun theBoundEpisodesMeetEveryAnswerToo() = everyRoad(compile { true })

    private companion object {
        const val NEVER = 0
    }
}
