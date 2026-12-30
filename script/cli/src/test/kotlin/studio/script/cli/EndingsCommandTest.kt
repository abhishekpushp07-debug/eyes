package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.Hash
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
        assertContains(report, "\"engine\":\"${engineOf(root)}\",\"seen\":4,\"faults\":[]")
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

    /** One command before the gate, and none of the three waits any longer: each is said to be right or wrong. */
    @Test
    fun theGateHasAWordForEachReportOfTheSeason() {
        prepare()
        run("compile", "p73")
        run("season", "p73")
        val index = Hash.sha256(Files.readAllBytes(root.resolve("build/titles/p73/$INDEX"))).hex
        val robots = listOf("names", "seat", "museum", "stop").joinToString { "\"ending:$it\":1" }
        Files.writeString(
            page.resolveSibling("campaign.json"),
            "{\"report\":\"campaign\",\"title\":\"p73\",\"hash\":\"$index\",\"engine\":\"${engineOf(root)}\"," +
                "\"seen\":4,\"faults\":[],\"numbers\":{\"seasons\":4,\"stuck\":0,$robots}}",
        )
        val said = python("season_gate.py").filterNot { it.startsWith(' ') }.map { it.split(Regex(" +")).take(WORDS) }
        val ours = said.filter { (_, name) -> name in setOf("missing", "media", "endings") }
        // No evening of this title has a picture, and what nobody has weighed is not called light.
        assertEquals(listOf("passed missing", "waiting media", "passed endings"), ours.map { it.joinToString(" ") })
        Files.delete(root.resolve("build/titles/p73/$INDEX"))
        val output = ByteArrayOutputStream()
        assertEquals(CONTENT_ERROR, PrintStream(output).use { runCli(arrayOf("season", "p73"), root, it) })
        assertContains("$output", "Compile the title first")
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

    private fun prepare() {
        val home = Fixtures.repoRoot()
        home.resolve("titles/_fixtures/p73").toFile().copyRecursively(root.resolve("titles/p73").toFile())
        val tools =
            listOf(
                "season_reports",
                "season_gate",
                "season_limits",
                "endings",
                "people",
            ).map { "tools/book3/$it.py" }
        for (file in tools + listOf("docs/book3/season.toml", "docs/budgets.md")) {
            home.resolve(file).toFile().copyTo(root.resolve(file).toFile())
        }
        for (file in listOf("kernel/src/main/a.txt", "engine/src/main/c.txt", "script/model/src/main/d.txt")) {
            Files.createDirectories(root.resolve(file).parent)
            Files.writeString(root.resolve(file), file)
        }
    }

    /** What the gate says of our report, and why. */
    private fun judged(): String {
        val lines = python("season_reports.py")
        return lines
            .dropWhile { "endings" !in it }
            .joinToString("\n")
            .also { assertFalse(it.isEmpty(), "$lines") }
    }

    private fun python(tool: String): List<String> {
        val command = listOf("python3", "tools/book3/$tool", "build/titles/p73")
        val process = ProcessBuilder(command).directory(root.toFile()).redirectErrorStream(true).start()
        return process.inputStream.bufferedReader().use { it.readLines() }
    }

    private fun run(vararg words: String): String {
        val output = ByteArrayOutputStream()
        val code = PrintStream(output).use { runCli(arrayOf(*words), root, it) }
        assertEquals(SUCCESS, code, "$output")
        return "$output"
    }

    private companion object {
        const val WORDS = 2
    }
}
