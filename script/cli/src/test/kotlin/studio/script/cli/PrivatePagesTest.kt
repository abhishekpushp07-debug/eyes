package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readLines
import kotlin.io.path.readText
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `studioc ledger`, `studioc days` and `studioc media`: the page lies among the reports, and the terminal says only numbers and places. */
internal class PrivatePagesTest {
    @get:Rule val temporary = TemporaryFolder()

    private val root by lazy { temporary.root.toPath() }

    private fun title(name: String): Path =
        root.resolve("titles/$name").also {
            val origin = Fixtures.repoRoot().resolve("titles/_fixtures/$name")
            check(origin.toFile().copyRecursively(it.toFile()))
        }

    private fun run(vararg words: String): Pair<Int, String> {
        val bytes = ByteArrayOutputStream()
        val code = PrintStream(bytes).use { runCli(arrayOf(*words), root, it) }
        return code to bytes.toString()
    }

    @Test
    fun theLedgerOfASeasonIsAPageForTheWriterAlone() {
        val book = title("p61").resolve("book/ledger.toml").readText()
        val secret = Regex("""(?m)^is = "([^"]{12,})"""").find(book)?.groupValues?.last()
        val page = root.resolve("build/reports/titles/p61/ledger-s1.md")
        val (code, told) = run("ledger", "p61")
        assertEquals(SUCCESS, code, told)
        assertContains(page.readText(), checkNotNull(secret) { "the practice ledger has no sentence to look for" })
        assertFalse(secret in told)
        assertEquals(
            emptySet(),
            page.readLines().toSet() - privateLines(root).toSet(),
            "the scan does not know the page",
        )
    }

    @Test
    fun aTitleWithoutALedgerGetsNoPage() {
        title("mini")
        assertEquals(SUCCESS, run("ledger", "mini").first)
        assertFalse(root.resolve("build/reports/titles/mini/ledger-s1.md").exists())
        assertEquals(USAGE, run("ledger", "mini", "--words").first)
    }

    /** Everybody's day says what he shall find out: the terminal names the page alone, and the scan knows every line. */
    @Test
    fun everybodysDayIsAPageForTheWriterAlone() {
        title("p67")
        val (code, told) = run("days", "p67")
        assertEquals(SUCCESS, code, told)
        val page = root.resolve("build/reports/titles/p67/days-s1-e1.md")
        // Her whole evening stands on these two papers, so the page names them, and says that they are no mistake.
        val both = page.readText().substringAfter("## What cannot both be true\n", "")
        assertContains(both, "- Tarun cannot be at Front desk and at Yard at 20:24.")
        assertContains(both, "  A question asks for these two.")
        assertEquals("Wrote $page", told.lines().first())
        assertEquals(
            emptySet(),
            page.readLines().toSet() - privateLines(root).toSet(),
            "the scan does not know the page",
        )
    }

    @Test
    fun aQuestionAboutAFilmIsAskedOnceAndAnOldYesStopsTheCommand() {
        val asked = title("mini").resolve("book/second-look.toml")
        val (code, told) = run("media", "mini")
        assertEquals(SUCCESS, code, told)
        assertContains(root.resolve("build/reports/titles/mini/media.html").readText(), "Episode 1")
        assertFalse(asked.exists(), "Nothing is written into the title before it is asked for")

        asked.parent.toFile().mkdirs()
        val row = mapOf("item" to "s1.e1.q1", "answer" to "yes", "why" to "Seen", "story" to "older", "earlier" to "[]")
        val answer = row.entries.joinToString("\n", "[[look]]\n", "\n") { (key, value) -> "$key = \"$value\"" }
        asked.toFile().writeText(answer)
        assertEquals(CONTENT_ERROR, run("media", "mini").first)
        assertEquals(answer, asked.readText())
        assertContains(run("media", "mini", "--ask").second, "1 questions written")
        assertTrue(asked.readText().startsWith(answer))
        val twice = asked.readText()
        assertContains(run("media", "mini", "--ask").second, "0 questions not asked yet")
        assertEquals(twice, asked.readText())
    }
}
