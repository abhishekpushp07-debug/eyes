package studio.script.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Hash
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** In a folder of its own: the report belongs to one build, and no other test may build beside it. */
@Suppress("MagicNumber") // One file of the build is another one.
internal class MissingReportTest {
    @get:Rule val temporary = TemporaryFolder()

    private val root: Path by lazy { temporary.root.toPath() }
    private val script by lazy { root.resolve("titles/mini/seasons/s1/e1.story") }
    private val page by lazy { root.resolve("build/reports/season/missing.json") }

    @Test
    fun theReportSaysWhatIsMissingInIdsAndNumbersOnly() {
        prepare()
        add("23:50 Nell: [photo] The slot.")
        compile()
        val text = report()
        val said = Json.parseToJsonElement(text).jsonObject
        val index = Files.readAllBytes(root.resolve("build/titles/mini/index.json"))
        assertEquals(setOf("title", "hash", "engine", "seen", "faults", "numbers"), said.keys)
        assertEquals("mini", said.word("title"))
        assertEquals(Hash.sha256(index).hex, said.word("hash"))
        assertEquals(files(), said.count("seen"))
        val faults = said.getValue("faults").jsonArray.map { it.jsonObject }
        val slot = faults.filter { it.word("kind") == "image" && it.count("episode") == 1 }
        assertTrue(slot.map { it.word("what") }.containsAll(listOf("no_file", "no_words")), text)
        assertTrue(faults.all { it.keys == setOf("kind", "id", "episode", "what") })
        val words = faults.flatMap { row -> listOf("kind", "id", "what").map { row.word(it) } }
        assertEquals(emptyList(), words.filterNot(Regex("[A-Za-z0-9][A-Za-z0-9_.:/#-]*")::matches))
        assertFalse("slot" in text.lowercase())
        val numbers = said.getValue("numbers").jsonObject
        assertEquals(
            faults.distinctBy { it.word("kind") + it.word("id") }.size,
            numbers.count("needs") - numbers.count("ready"),
        )
    }

    /** `season_reports.py` refuses the whole report when one name in it is no plain one. */
    @Test
    fun aFilmWithoutItsRowHasAPlainNameToo() {
        prepare()
        add("23:50 Nell: [video, 0.20] The slot.")
        compile()
        val faults =
            Json
                .parseToJsonElement(report())
                .jsonObject
                .getValue("faults")
                .jsonArray
                .map { it.jsonObject }
        val film = faults.filter { it.word("kind") == "clip" }.map { it.word("what") }
        assertTrue(film.size > 1, "$film")
        assertEquals(emptyList(), film.filterNot(Regex("[A-Za-z0-9][A-Za-z0-9_.:/#-]*")::matches))
    }

    @Test
    fun whatHasChangedSinceTheBuildWasNotSeen() {
        prepare()
        compile()
        add("23:50 Nell: I will be there.")
        val said = Json.parseToJsonElement(report()).jsonObject
        assertEquals(files() - 1, said.count("seen"))
    }

    @Test
    fun withoutABuildThereIsNothingToReportOn() {
        prepare()
        val (code, text) = run("missing", "mini", "--json")
        assertEquals(CONTENT_ERROR, code)
        assertContains(text, "Compile the title first")
        assertFalse(Files.exists(page))
        assertEquals(USAGE, run("stats", "mini", "--json").first)
    }

    /** The word that `python3 tools/book3/season_reports.py --engine` prints for the same four files. */
    @Test
    fun theEngineIsNamedAsItsReaderNamesIt() {
        prepare()
        assertEquals(ENGINE, engineOf(root))
        Files.writeString(root.resolve("kernel/src/main/a.txt"), "another")
        assertFalse(engineOf(root) == ENGINE)
    }

    private fun prepare() {
        val title = Fixtures.repoRoot().resolve("titles/_fixtures/mini").toFile()
        title.copyRecursively(root.resolve("titles/mini").toFile())
        for (file in listOf(
            "kernel/src/main/a.txt",
            "kernel/src/main/a/b.txt",
            "engine/src/main/c.txt",
            "script/model/src/main/d.txt",
        )) {
            Files.createDirectories(root.resolve(file).parent)
            Files.writeString(root.resolve(file), file)
        }
    }

    private fun add(line: String) {
        val before = "23:50 Nell: Someone just returned the book we lost last year.\n"
        Files.writeString(script, Files.readString(script).replace(before, "$before$line\n"))
    }

    private fun compile() = assertEquals(SUCCESS, run("compile", "mini").first)

    private fun report(): String {
        val (code, text) = run("missing", "mini", "--json")
        assertEquals(SUCCESS, code, text)
        assertContains(text, "$page")
        return Files.readString(page)
    }

    private fun files(): Int {
        val index = Files.readString(root.resolve("build/titles/mini/index.json"))
        return Json
            .parseToJsonElement(index)
            .jsonObject
            .getValue("files")
            .jsonArray.size
    }

    private fun JsonObject.word(name: String) = getValue(name).jsonPrimitive.content

    private fun JsonObject.count(name: String) = getValue(name).jsonPrimitive.int

    private fun run(vararg words: String): Pair<Int, String> {
        val output = ByteArrayOutputStream()
        val code = PrintStream(output).use { runCli(arrayOf(*words), root, it) }
        return code to "$output"
    }

    private companion object {
        const val ENGINE = "a3687925adfcfa6e1adb570e8a47b4cd90b5e05bc8178282ff49e2b7917bdb79"
    }
}
