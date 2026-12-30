package studio.script.compiler.emit

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.script.compiler.CompileOptions
import studio.script.compiler.RoundRelease
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.appendText
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The practice title is ready for strangers as far as its first evening. Its second one is still in the making. */
@Suppress("MagicNumber") // Episodes count from one.
internal class RoundEndTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val fixtures = Fixtures.repoRoot().resolve("titles/_fixtures")

    private val root: Path by lazy {
        val copy = temporary.newFolder().toPath()
        check(fixtures.resolve("mini").toFile().copyRecursively(copy.toFile(), true))
        for (name in listOf("return-gate", "return-slip")) copy.picture("e1", name)
        copy
    }

    private fun Path.picture(
        episode: String,
        name: String,
    ) {
        val folder = Files.createDirectories(resolve("assets/img/$episode"))
        Files.copy(fixtures.resolve("box/box-back.webp"), folder.resolve("$name.webp"))
        folder.resolve("$name.asset.toml").writeText("licence = \"CC0\"\n")
    }

    private fun secondEvening(
        line: String,
        bound: String = "",
    ) {
        val script = root.resolve("seasons/s1/e2.story")
        script.writeText(script.readText().replaceFirst("00:09 Nell:", "$line\n00:09 Nell:"))
        root.resolve("seasons/s1/e2.bind.toml").appendText("\n$bound\n")
    }

    private fun stops(through: Int?): List<Problem> {
        val source = assertNotNull(ManifestReader.read(root).getOrNull())
        val round = if (through == null) RoundRelease() else RoundRelease(SeasonId("s1"), through)
        val options = CompileOptions(release = true, round = round)
        val said = Emitter.emit(source, temporary.newFolder().toPath(), options).problemsOrEmpty()
        return said.filter { it.severity == Severity.ERROR }
    }

    /** What stops the round with the second evening stops the whole title too, and never the round before it. */
    private fun waitsForItsEvening(fault: String) {
        assertEquals(emptyList(), stops(1))
        for (through in listOf(2, null)) {
            val said = stops(through)
            assertTrue(said.isNotEmpty() && said.all { fault in it.message }, "$said")
        }
    }

    @Test
    fun aFilmThatRunsTooLong() {
        secondEvening("00:08 Nell: [video, 1.31] The gate.")
        waitsForItsEvening("runs 91 seconds")
    }

    @Test
    fun anActionThatNamesNothingToTouch() {
        val question = "What is left to do?"
        secondEvening(
            "? $question\n- [ok] Go back => The gate is open.",
            "[[choice]]\nat = \"$question\"\npresent = \"action\"",
        )
        waitsForItsEvening("Nobody can answer this action")
    }

    @Test
    fun aPlaceOnAPictureThatIsANewOne() {
        root.picture("e2", "attic")
        val photo = "at = 'message(nell,\"[photo] The attic\")'\nassets = [\"attic\"]\nalt = \"The attic.\""
        val drawn = "shape = \"rect\"\ncoords = [0.1, 0.1, 0.2, 0.2]\ncut = \"00000000\""
        secondEvening(
            "00:08 Nell: [photo] The attic",
            "[[art]]\n$photo\n[[art.regions]]\nid = \"lid\"\naltLabel = \"Lid\"\n$drawn",
        )
        waitsForItsEvening("is a new one")
    }
}
