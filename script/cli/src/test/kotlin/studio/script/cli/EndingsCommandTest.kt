package studio.script.cli

import org.junit.Test
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createTempDirectory
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** In a folder of its own: the report belongs to one build, and no other test may build beside it. */
internal class EndingsCommandTest {
    private val root: Path = createTempDirectory("endings")

    @Test
    fun theReportNamesTheBuildThatItSaw() {
        val title = Fixtures.repoRoot().resolve("titles/_fixtures/p73").toFile()
        title.copyRecursively(root.resolve("titles/p73").toFile())
        val page = root.resolve("build/reports/season/endings.json")
        assertContains(run("endings", "p73", "--json"), "Compile the title first")
        assertEquals(false, Files.exists(page))
        run("compile", "p73")
        val said = run("endings", "p73", "--json")
        assertContains(said, "**names** \"Six names\" · 2 of 8 kinds of road")
        assertContains(said, "$page")
        assertContains(Files.readString(page), "\"seen\":8,\"faults\":[]")
        assertEquals(said, run("endings", "p73"))
    }

    private fun run(vararg words: String): String {
        val output = ByteArrayOutputStream()
        val code = PrintStream(output).use { runCli(arrayOf(*words), root, it) }
        assertEquals(SUCCESS, code, "$output")
        return "$output"
    }
}
