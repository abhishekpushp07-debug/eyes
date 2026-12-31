package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.cli.story.Aside
import studio.script.cli.story.Found
import studio.script.cli.story.Move
import studio.script.cli.story.MoveIn
import studio.script.cli.story.MovePage
import studio.script.cli.story.Moved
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
    fun thePageSaysWhatWasReadAndWhatStayedBehind() {
        fun said(found: Found) = MovePage(Moved(refused = false, emptyList(), found = found)).found
        assertEquals("Read from the folder: chapter 3.", said(Found(listOf(3))))
        val aside = "Left aside and not played: 2 files and 1 folder."
        assertEquals("Read from the folder: chapters 1, 2. $aside", said(Found(listOf(1, 2), Aside(2, 1))))
        assertEquals("No chapter was read.", said(Found(emptyList())))
        assertEquals(null, said(Found()), "the folder was not read to its end")
    }

    @Test
    fun noWordOfTheStoryStandsOnAnyPageWhateverLineItIsOn() {
        val plain = "@ Rue\n\n10:00 Rue: Hello.\n10:01 ME: Hi."
        val lines =
            mapOf(
                "a message" to "$plain\n10:02 Rue: $HIDDEN sleeps.",
                "a person" to "$plain\n10:02 $HIDDEN: Hello.",
                "a conversation" to "$plain\n\n@ $HIDDEN\n\n10:03 $HIDDEN: Hello.",
                "an event" to "$plain\n\n* $HIDDEN arrives.",
                "a question" to "$plain\n\n? $HIDDEN?\n- [ok] $HIDDEN => Good.\n- [x] No => $HIDDEN.",
                "a tool nobody has" to "$plain\n\n? $HIDDEN · Which one?\n- [ok] This => Good.",
                "a pin" to "$plain\n\n+ P01 | $HIDDEN | $HIDDEN sleeps.",
                "a place" to "$plain\n\nYou are at $HIDDEN. · rain",
                "a note" to "$plain\n\n# $HIDDEN: $HIDDEN\n# HOW: $HIDDEN",
                "a picture" to "$plain\n10:02 Rue: [photo] $HIDDEN",
                "a line nobody can read" to "$plain\n\n- [ $HIDDEN",
                "a flag" to "$plain\n\n? Well?\n- [ok] Yes => Good. {$HIDDEN}\n\nIF $HIDDEN\n10:04 Rue: Ah.\nEND",
            )
        var stopped = 0
        for ((what, body) in lines) {
            drafts.resolve("e1.txt").writeText("= EP 1 | $HIDDEN | 3 Mar 2031 | $HIDDEN\n\n$body\n\n! $HIDDEN\n")
            drafts.resolve("$HIDDEN.txt").writeText("$HIDDEN\n")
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
            assertEquals(emptySet(), pages.filterValues { it.contains(HIDDEN, ignoreCase = true) }.keys, what)
        }
        assertTrue(stopped in 1..<lines.size, "both kinds of page are looked at: $stopped of ${lines.size} stopped")
    }

    private companion object {
        const val HIDDEN = "PLOVER"
    }
}
