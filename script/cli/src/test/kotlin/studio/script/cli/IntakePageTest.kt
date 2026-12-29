package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.cli.story.Move
import studio.script.cli.story.MoveIn
import studio.script.cli.story.MovePage
import studio.script.compiler.read.ManifestReader
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.copyTo
import kotlin.io.path.createDirectories
import kotlin.io.path.isRegularFile
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What the page of a long chapter says, held word by word, and what no page may ever say. */
@Suppress("MagicNumber")
class IntakePageTest {
    @get:Rule val temporary = TemporaryFolder()
    private val root: Path by lazy { temporary.newFolder("root").toPath() }
    private val drafts: Path by lazy { root.resolve("drafts").createDirectories() }
    private val titles: Path by lazy { root.resolve("titles").createDirectories() }

    @Test
    fun thePageOfALongChapterIsTheOneThatWasReadAndFoundGood() {
        val big = Fixtures.repoRoot().resolve("titles/_fixtures/big")
        big.resolve("seasons/s1/e1.story").copyTo(drafts.resolve("e1.story"))
        val tools = assertNotNull(ManifestReader.read(big).getOrNull()).manifest.vocab.tools
        drafts.resolve("RULES.md").writeText("Tools: ${tools.entries.joinToString { (word, tool) -> "$word $tool" }}\n")
        val page = MovePage(MoveIn(Move(drafts, titles.resolve("lamp"))).run())
        val now = Path.of("build/reports/golden").createDirectories()
        val was = Fixtures.repoRoot().resolve("script/cli/src/test/golden")
        val pages = mapOf("intake-big.md" to page.text(), "intake-big.json" to page.json())
        for ((name, text) in pages) now.resolve(name).writeText(text)
        for ((name, text) in pages) {
            val held = was.resolve(name).takeIf { it.isRegularFile() }?.readText()
            assertEquals(held, text, "Read $now/$name. If all of it is meant, copy it to $was")
        }
    }

    @Test
    fun noWordOfTheStoryStandsOnAnyPageWhateverLineItIsOn() {
        val plain = "@ Rue\n\n10:00 Rue: Hello.\n10:01 ME: Hi."
        val lines =
            mapOf(
                "a message" to "$plain\n10:02 Rue: $SECRET sleeps.",
                "a person" to "$plain\n10:02 $SECRET: Hello.",
                "a conversation" to "$plain\n\n@ $SECRET\n\n10:03 $SECRET: Hello.",
                "an event" to "$plain\n\n* $SECRET arrives.",
                "a question" to "$plain\n\n? $SECRET?\n- [ok] $SECRET => Good.\n- [x] No => $SECRET.",
                "a tool nobody has" to "$plain\n\n? $SECRET · Which one?\n- [ok] This => Good.",
                "a pin" to "$plain\n\n+ P01 | $SECRET | $SECRET sleeps.",
                "a place" to "$plain\n\nYou are at $SECRET. · rain",
                "a note" to "$plain\n\n# $SECRET: $SECRET\n# HOW: $SECRET",
                "a picture" to "$plain\n10:02 Rue: [photo] $SECRET",
                "a line nobody can read" to "$plain\n\n- [ $SECRET",
                "a flag" to "$plain\n\n? Well?\n- [ok] Yes => Good. {$SECRET}\n\nIF $SECRET\n10:04 Rue: Ah.\nEND",
            )
        var stopped = 0
        for ((what, body) in lines) {
            drafts.resolve("e1.txt").writeText("= EP 1 | $SECRET | 3 Mar 2031 | $SECRET\n\n$body\n\n! $SECRET\n")
            drafts.resolve("$SECRET.txt").writeText("$SECRET\n")
            titles
            val said = ByteArrayOutputStream()
            val id = "lamp-${lines.keys.indexOf(what)}"
            stopped += runCli(arrayOf("story", "intake", "drafts", "--into", id), root, PrintStream(said))
            val reports =
                Files.walk(root.resolve("build/reports")).use { all ->
                    all.toList().filter { it.isRegularFile() }
                }
            val pages = reports.associate { "$it" to it.readText() } + ("the screen" to said.toString(Charsets.UTF_8))
            // The page is not repeated here: a red test may not tell the secret either.
            assertEquals(emptySet(), pages.filterValues { it.contains(SECRET, ignoreCase = true) }.keys, what)
        }
        assertTrue(stopped in 1..<lines.size, "both kinds of page are looked at: $stopped of ${lines.size} stopped")
    }

    private companion object {
        const val SECRET = "PLOVER"
    }
}
