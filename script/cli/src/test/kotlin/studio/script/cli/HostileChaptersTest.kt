package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.SourceRef
import studio.script.cli.story.Move
import studio.script.cli.story.MoveIn
import studio.script.cli.story.Moved
import studio.testkit.Fixtures
import java.io.File
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.readLines
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What can go wrong in a folder of chapters: each thing gets its one question, and nobody else hears of it. */
@Suppress("MagicNumber")
class HostileChaptersTest {
    @get:Rule val temporary = TemporaryFolder()

    private val folder: Path by lazy {
        temporary.newFolder("made").toPath().also {
            val python = if (File.separatorChar == '/') "python3" else "python"
            val script = Fixtures.repoRoot().resolve("tools/book3/make_chapters.py").toString()
            val run =
                ProcessBuilder(
                    python,
                    "-I",
                    script,
                    "$it",
                ).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            assertEquals(0, run.waitFor())
        }
    }

    @Test
    fun eachThingThatIsWrongGivesItsOneQuestionAndNothingElse() {
        val titles = temporary.newFolder("titles").toPath().createDirectories()
        val rows = folder.resolve("cases.tsv").readLines().map { it.split('\t') }
        val wanted = rows.associate { (name, told, end) -> name to "$told, $end" }
        val given =
            rows.associate { (name) ->
                name to
                    MoveIn(Move(folder.resolve(name), titles.resolve(name))).run().told()
            }
        assertEquals(wanted.entries.joinToString("\n"), given.entries.joinToString("\n"))
        assertTrue(rows.size > 20, "${rows.size}")
    }

    private fun Moved.told(): String {
        val questions =
            questions
                .filterNot {
                    it.doubt.code == "STORY_TITLE_OPEN"
                }.map { "${it.doubt.code} ${it.doubt.ref.short()}" }
        val told = questions + faults.map { "${it.code} ${it.ref.short()}" }
        val fresh =
            fits
                ?.intake
                ?.fresh()
                .orEmpty()
                .map { (need) -> "NEW ${need.ref.short()}" }
        return "${(told + fresh).joinToString()}, ${if (refused) "stops" else "goes on"}"
    }

    private fun SourceRef.short() =
        "${file.substringAfterLast('/').substringBefore('.').replace("the file called ", "")}:$line"
}
