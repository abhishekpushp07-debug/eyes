package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.compiler.checkSeason
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.report.EndingReport
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** In a folder of its own: the report belongs to one build, and no other test may build beside it. */
internal class EndingsCommandTest {
    @get:Rule val temporary = TemporaryFolder()

    private val root: Path by lazy { temporary.root.toPath() }
    private val page by lazy { root.resolve("build/reports/season/endings.json") }
    private val table by lazy { root.resolve("titles/p73/book/endings.toml") }

    @Test
    fun theReportNamesTheBuildThatItSaw() {
        prepare()
        assertContains(run("endings", "p73", "--json"), "Compile the title first")
        assertFalse(Files.exists(page))
        run("compile", "p73")
        val said = run("endings", "p73", "--json")
        assertContains(said, "**names** \"Six names\" · 2 of 8 kinds of road")
        assertContains(said, "$page")
        val report = Files.readString(page)
        assertContains(report, "\"engine\":\"${engineOf(root)}\",\"seen\":8,\"faults\":[]")
        assertEquals(said, run("endings", "p73"))
    }

    /** The gate itself reads the report: it can say yes to a title, and it can say no (decision 97). */
    @Test
    fun theGateSaysYesToASeasonAndNoToAHole() {
        prepare()
        run("compile", "p73")
        run("endings", "p73", "--json")
        assertEquals("passed  endings", judged())
        Files.writeString(root.resolve("engine/src/main/c.txt"), "another engine")
        assertContains(judged(), "endings: was made with another engine")
        // No such title is ever compiled. A report of one is refused all the same.
        Files.writeString(table, Files.readString(table).replace("[\"otherwise\"]", "[\"KEPT+WROTE+BUS\"]"))
        val source = assertNotNull(ManifestReader.read(root.resolve("titles/p73")).getOrNull())
        val report = EndingReport(source, source.manifest.seasons.map { checkSeason(source, it) })
        val index = Files.readAllBytes(root.resolve("build/titles/p73/$INDEX"))
        Files.writeString(page, report.json(index, engineOf(root)))
        assertContains(judged(), "failed  endings")
        assertContains(judged(), "episode 4, ending endings: hole")
    }

    /** What he has written since then is in no build yet, and the old report goes. */
    @Test
    fun whatHasChangedSinceTheBuildIsNotVouchedFor() {
        prepare()
        run("compile", "p73")
        run("endings", "p73", "--json")
        val evening = root.resolve("titles/p73/seasons/s1/e4.story")
        Files.writeString(evening, Files.readString(evening).replace("So this is it.", "This is it, then."))
        assertContains(run("endings", "p73", "--json"), "Compile the title first")
        assertFalse(Files.exists(page))
        assertContains(judged(), "endings: not written yet")
    }

    /** The same words make another file for a release. The report is about the build that lies there, whichever it is. */
    @Test
    fun aReleasedBuildIsVouchedForToo() {
        prepare("p68")
        run("compile", "p68", "--release")
        run("endings", "p68", "--json")
        assertTrue(Files.exists(page), "nothing has changed since it was built")
    }

    /** The command is where the writer looks. A page of numbers alone would read like a yes. */
    @Test
    fun theCommandNamesTheRoadThatEndsNowhere() {
        prepare()
        Files.writeString(table, Files.readString(table).replace("[\"otherwise\"]", "[\"KEPT+WROTE+BUS\"]"))
        val said = run("endings", "p73", expected = CONTENT_ERROR)
        assertContains(said, "endings.toml:4: error")
        assertContains(said, "kinds of road end nowhere. For example: e1 line 9 > ")
    }

    /** The season that ends may be the second of the title. */
    @Test
    fun everySeasonOfTheTitleIsLookedAt() {
        prepare()
        val folder = root.resolve("titles/p73")
        val first = Files.createDirectories(folder.resolve("seasons/s0")).resolve("e1.story")
        Files.copy(folder.resolve("seasons/s1/e1.story"), first)
        val title = folder.resolve("title.toml")
        val before =
            "[[seasons]]\nid = \"s0\"\nname = \"Line Six\"\n" +
                "episodes = [{id=\"b1\", number=1, file=\"e1.story\", name=\"Before\"}]\n"
        Files.writeString(title, Files.readString(title).replaceFirst("[[seasons]]\n", "$before\n[[seasons]]\n"))
        Files.writeString(table, "season = \"s1\"\n${Files.readString(table)}")
        assertContains(run("endings", "p73"), "**names** \"Six names\" · 2 of 8 kinds of road")
    }

    private fun prepare(title: String = "p73") {
        val home = Fixtures.repoRoot()
        home.resolve("titles/_fixtures/$title").toFile().copyRecursively(root.resolve("titles/$title").toFile())
        val script = "tools/book3/season_reports.py"
        home.resolve(script).toFile().copyTo(root.resolve(script).toFile())
        for (file in listOf("kernel/src/main/a.txt", "engine/src/main/c.txt", "script/model/src/main/d.txt")) {
            Files.createDirectories(root.resolve(file).parent)
            Files.writeString(root.resolve(file), file)
        }
    }

    /** What the gate says of our report, and why. */
    private fun judged(): String {
        val command = listOf("python3", "tools/book3/season_reports.py", "build/titles/p73")
        val process = ProcessBuilder(command).directory(root.toFile()).redirectErrorStream(true).start()
        val lines = process.inputStream.bufferedReader().use { it.readLines() }
        return lines
            .dropWhile { "endings" !in it }
            .joinToString("\n")
            .also { assertFalse(it.isEmpty(), "$lines") }
    }

    private fun run(
        vararg words: String,
        expected: Int = SUCCESS,
    ): String {
        val output = ByteArrayOutputStream()
        val code = PrintStream(output).use { runCli(arrayOf(*words), root, it) }
        assertEquals(expected, code, "$output")
        return "$output"
    }
}
