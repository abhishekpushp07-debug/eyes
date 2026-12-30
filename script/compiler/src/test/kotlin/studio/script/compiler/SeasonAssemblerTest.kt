package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.compiler.sem.StoryNote
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SeasonAssemblerTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun seasonsResolveIndependently() {
        for ((name, count) in listOf("tareekh" to FULL, "_fixtures/mini" to MINI)) {
            val root = Fixtures.repoRoot().resolve("titles/$name")
            val title = assertNotNull(ManifestReader.read(root).getOrNull())
            val tree = SeasonAssembler.assemble(title, title.manifest.seasons.single())
            assertEquals((FIRST..count).toList(), tree.episodes.map { it.number })
            assertTrue(tree.episodes.all { it.ast != null })
            assertTrue(
                tree.resolved.threads.first
                    .isNotEmpty(),
            )
            if (count == FULL) {
                assertEquals(emptyList(), afterKnownClocks(tree.problems))
                assertEquals(PINS, tree.pins.pins.size)
                assertEquals(FLAGS, tree.flags.flags.size)
                assertEquals(THREADS, tree.resolved.threads.first.size)
            }
        }
    }

    @Test
    fun reversedManifestWithGapStillReturnsBothFilesInOrder() {
        val title = fixture(listOf(THIRD, FIRST))
        val result = SeasonAssembler.assemble(title, title.manifest.seasons.single())
        assertEquals(listOf(FIRST, THIRD), result.episodes.map { it.number })
        assertEquals(ProblemCode.SEMANTIC_EPISODE_GAP, result.problems.single().code)
        assertEquals(
            "seasons/s1/e3.story",
            result.problems
                .single()
                .ref
                ?.file,
        )
    }

    @Test
    fun failedMiddleEpisodeKeepsItsDiagnosticsAndDoesNotHideTheLastEpisode() {
        val title = fixture(listOf(FIRST, SECOND, THIRD))
        Files.writeString(title.titleDir.resolve("seasons/s1/e2.story"), "= EP broken header")
        val frames = mutableListOf<String>()
        val result = SeasonAssembler.assemble(title, title.manifest.seasons.single(), render = frames::add)
        val stub = result.episodes.single { it.number == SECOND }
        assertNull(stub.ast)
        assertEquals(ProblemCode.PARSE_HEADER, stub.problems.single().code)
        assertNotNull(result.episodes.last().ast)
        assertContains(frames.single(), "broken header")
        val compiled = Compiler.compile(title, CompileOptions(strict = true))
        assertTrue(compiled.problems.containsAll(result.problems))
        assertEquals(THIRD.toString(), compiled.reports["episodes"])
        assertTrue(compiled.reports.values.none { it.contains("broken header") })
    }

    @Test
    fun invalidFileNameKeepsTheSlotAndAllowsTheFollowingEpisode() {
        val root = fixture(listOf(FIRST, SECOND)).titleDir
        val manifest = root.resolve("title.toml")
        val text = Files.readString(manifest).replace("e1.story", "e1\\u0000.story")
        Files.writeString(manifest, text)
        val title = assertNotNull(ManifestReader.read(root).getOrNull())
        val result = SeasonAssembler.assemble(title, title.manifest.seasons.single())
        assertEquals(ProblemCode.SEMANTIC_SCRIPT_MISSING, result.problems.single().code)
        assertNull(result.episodes.first().ast)
        assertEquals(SECOND, assertNotNull(result.episodes.last().ast).number)
        assertTrue(Compiler.compile(title).problems.containsAll(result.problems))
    }

    @Test
    fun aTitleReportsWhatIsWrongWithTheWritersNotes() {
        val title = copied("09:00 Asha: There.\n# PHNE: Asha\n# PHONE: Asja\n* Next")
        val root = title.titleDir
        val tree = SeasonAssembler.assemble(title, title.manifest.seasons.single())
        assertEquals(
            tree.episodes
                .last()
                .story
                .notes<StoryNote.Same>()
                .single()
                .note.id,
            "M0101",
        )
        val notes = tree.problems.filter { it.code == ProblemCode.BIND_INVALID }
        val lines = Files.readAllLines(root.resolve("seasons/s1/e2.story"))
        val named = notes.map { lines[assertNotNull(it.ref).line.dec()].substringBefore(':') }
        assertEquals(listOf("# PHNE", "# PHONE"), named)
        assertTrue(notes.all { it.ref?.file == "seasons/s1/e2.story" })
        assertTrue(Compiler.compile(title).problems.containsAll(notes))
    }

    /** A copy may lie in a later episode. It has to agree with the first one all the same. */
    @Test
    fun aCopyInTheNextEpisodeIsComparedToo() {
        val fault = Emitter.prepare(copied("09:00 Asha: There."), CompileOptions()).compilation.problems
        val differs = fault.single { it.code == ProblemCode.STORY_SAME_MESSAGE_DIFFERS }
        assertEquals("seasons/s1/e2.story", differs.ref?.file)
        assertTrue("Another message on this phone" in differs.message)
    }

    /** Two episodes with one marked message each, the second one followed by [second]. */
    private fun copied(second: String): TitleSource {
        val root = fixture(listOf(FIRST, SECOND)).titleDir
        val cast = root.resolve("cast.toml")
        Files.writeString(cast, Files.readString(cast) + "\n[[contacts]]\nid = \"asha\"\nname = \"Asha\"\n")
        for ((name, body) in listOf("e1" to "09:00 Asha: Here.", "e2" to second)) {
            val file = root.resolve("seasons/s1/$name.story")
            Files.writeString(file, Files.readString(file) + "\n@ Asha\n# SAME: M0101\n$body\n! Done")
        }
        return assertNotNull(ManifestReader.read(root).getOrNull())
    }

    private fun fixture(numbers: List<Int>): TitleSource {
        val dir = temp.root.toPath()
        val source = "titles/_fixtures/bad-manifests/valid"
        val metadata = Fixtures.read("$source.title.toml").substringBefore("episodes = ")
        val episodes =
            numbers.joinToString { number ->
                """{ id = "e$number", number = $number, file = "e$number.story" }"""
            }
        Files.writeString(dir.resolve("title.toml"), "${metadata}episodes = [$episodes] }]")
        Files.writeString(dir.resolve("cast.toml"), Fixtures.read("$source.cast.toml"))
        val season = Files.createDirectories(dir.resolve("seasons/s1"))
        for (number in numbers) {
            val header = "= EP $number | Page | 1 Jan 2000 | The story begins."
            Files.writeString(season.resolve("e$number.story"), header)
        }
        return assertNotNull(ManifestReader.read(dir).getOrNull())
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val FULL = 6
        const val MINI = 2
        const val PINS = 35
        const val FLAGS = 69
        const val THREADS = 26
    }
}
