package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.world.Carry
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.story.SoundTable
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The title of Phase 62 can be played on every road, with its three benches and without any binding at all. */
internal class BenchTitleTest {
    @get:Rule val output = TemporaryFolder()
    private val title = Fixtures.repoRoot().resolve("titles/_fixtures/p62")

    @Test
    fun withItsBenchesItCompilesCleanAndEveryRoadEnds() {
        val (title, findings) = compile(title)
        // Until every story table counts as a use (P51.10) the files behind the notes are called unused.
        val behind = Regex("""assets/(img|audio/bench)/e1/(porch|stair|attic)-\w+\.(webp|ogg)""")
        val other = findings.filterNot { it.code == ProblemCode.ASSET_UNUSED && behind.matches(it.ref?.file.orEmpty()) }
        assertEquals(emptyList(), other)
        val pack = title.episodes.single()
        assertEquals(listOf("porch", "stair", "attic"), SoundTable.of(pack).benches.map { it.note.value })
        assertEquals(QUESTIONS, pack.interactions.size)
        assertTrue(
            pack.interactions.any { asked ->
                asked.tool == "bench" &&
                    asked.options.all { it.targets.isNotEmpty() }
            },
        )
        plays(title)
    }

    @Test
    fun withoutItsBindingsItIsTheSameStoryInQuestionsOfWords() {
        val bare = output.newFolder("bare").toPath()
        for (name in listOf("title.toml", "cast.toml", "seasons/s1/e1.story")) {
            Files.createDirectories(bare.resolve(name).parent)
            Files.copy(title.resolve(name), bare.resolve(name))
        }
        val (title, findings) = compile(bare)
        assertEquals(emptyList(), findings)
        assertTrue(
            title.episodes
                .single()
                .tables
                .isEmpty(),
        )
        plays(title)
    }

    private fun compile(folder: Path): Pair<CompiledInputs, List<Problem>> {
        val source = assertNotNull(ManifestReader.read(folder).getOrNull())
        val result = Emitter.emit(source, output.newFolder().toPath())
        val packs = assertIs<Outcome.Ok<Path>>(result, result.problemsOrEmpty().joinToString("\n"))
        return assertNotNull(CompiledInputs.read(packs.value).getOrNull()) to result.problemsOrEmpty()
    }

    private fun plays(title: CompiledInputs) {
        val routes = MiniRoutes(title.title, title.episodes.single())
        routes.explore(Carry())
        assertEquals(setOf(Stop.ENDED), routes.stops)
        assertTrue(routes.report().full)
    }

    private companion object {
        const val QUESTIONS = 6
    }
}
