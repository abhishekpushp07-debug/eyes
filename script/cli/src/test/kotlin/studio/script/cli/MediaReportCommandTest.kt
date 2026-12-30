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
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** `studioc media <title> --json`: a title that the gate of the season lets through, and the same one with something wrong. */
internal class MediaReportCommandTest {
    @get:Rule val temporary = TemporaryFolder()

    private val root: Path by lazy { temporary.root.toPath() }
    private val place by lazy { root.resolve("titles/p68/assets/place") }

    @Test
    fun theStoreRoomPassesAsARelease() {
        prepare()
        assertEquals(SUCCESS to emptyList(), run("compile", "p68", "--release"))
        val said = report()
        val index = Files.readAllBytes(root.resolve("build/titles/p68/index.json"))
        assertEquals(Hash.sha256(index).hex to engineOf(root), said.word("hash") to said.word("engine"))
        assertEquals("p68" to files(), said.word("title") to said.getValue("seen").jsonPrimitive.int)
        assertEquals(emptyList(), said.faults())
    }

    @Test
    fun aRoomThatNobodyShowsIsAFaultWithItsName() {
        prepare()
        Files.copy(place.resolve("storeroom-a.webp"), place.resolve("attic.webp"))
        assertEquals(SUCCESS to emptyList(), run("compile", "p68"))
        assertEquals(listOf("file assets/place/attic.webp idle_file"), report().faults())
    }

    /** The gate waits for a new build and passes nothing that it did not see. */
    @Test
    fun whatHasChangedSinceTheBuildWasNotSeen() {
        prepare()
        run("compile", "p68")
        val script = root.resolve("titles/p68/seasons/s1/e1.story")
        Files.writeString(script, Files.readString(script).replace("bigger than that", "larger than that"))
        assertEquals(files().dec(), report().getValue("seen").jsonPrimitive.int)
    }

    /** Without the word it is the page for the writer, which needs no build and is no report for the gate. */
    @Test
    fun withoutABuildThereIsNoReportAndWithoutTheWordItIsAPage() {
        prepare()
        assertEquals(CONTENT_ERROR, run("media", "p68", "--json").first)
        assertEquals(SUCCESS to emptyList(), run("media", "p68"))
        assertFalse(Files.exists(root.resolve("build/reports/season/media.json")))
    }

    private fun prepare() {
        val title = Fixtures.repoRoot().resolve("titles/_fixtures/p68").toFile()
        title.copyRecursively(root.resolve("titles/p68").toFile())
        for (part in listOf("kernel", "engine", "script/model")) {
            val file = root.resolve(part).resolve("src/main/a.txt")
            Files.createDirectories(file.parent)
            Files.writeString(file, part)
        }
    }

    private fun report(): JsonObject {
        assertEquals(SUCCESS to emptyList(), run("media", "p68", "--json"))
        return Json.parseToJsonElement(Files.readString(root.resolve("build/reports/season/media.json"))).jsonObject
    }

    private fun JsonObject.faults(): List<String> =
        getValue(
            "faults",
        ).jsonArray.map { it.jsonObject }.map { "${it.word("kind")} ${it.word("id")} ${it.word("what")}" }

    private fun files(): Int {
        val index = Files.readString(root.resolve("build/titles/p68/index.json"))
        return Json
            .parseToJsonElement(index)
            .jsonObject
            .getValue("files")
            .jsonArray.size
    }

    private fun JsonObject.word(name: String) = getValue(name).jsonPrimitive.content

    /** The code, and what was said to be wrong. */
    private fun run(vararg words: String): Pair<Int, List<String>> {
        val output = ByteArrayOutputStream()
        val code = PrintStream(output).use { runCli(arrayOf(*words), root, it) }
        return code to "$output".lines().filter { "error" in it.lowercase() }
    }
}
