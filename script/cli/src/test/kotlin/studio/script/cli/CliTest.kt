package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CliTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun runsEveryAvailableCommandAndReturnsTheThreeExitCodes() {
        for (command in listOf("check", "stats", "art-brief", "voice-brief", "writing-brief", "doctor")) {
            val (code, text) = run(command, "mini")
            assertEquals(SUCCESS, code, "$command $text")
        }
        assertEquals(SUCCESS, run("compile", "mini", "--out", temporary.newFolder().absolutePath).first)
        val (explained, guidance) = run("explain", "PARSE_LINE")
        assertEquals(SUCCESS, explained)
        assertTrue(guidance.isNotBlank())
        val broken = temporary.newFolder().toPath()
        Files.writeString(broken.resolve("title.toml"), "[broken")
        assertEquals(CONTENT_ERROR, run("check", broken.toString()).first)
        assertEquals(USAGE, run("unknown", "mini").first)
    }

    @Test
    fun checkAndDoctorIdentifyCandidateLinesWithoutPrintingStoryText() {
        val source = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val copy = temporary.newFolder().toPath()
        for (file in listOf("title.toml", "cast.toml", "seasons/s1/e1.story", "seasons/s1/e2.story")) {
            Files.createDirectories(copy.resolve(file).parent)
            Files.copy(source.resolve(file), copy.resolve(file))
        }
        val binding = copy.resolve("seasons/s1/e1.bind.toml")
        Files.writeString(binding, "[[choice]]\nat='Replx'\n")
        for (command in listOf("check", "doctor")) {
            val (status, text) = run(command, copy.toString())
            assertEquals(CONTENT_ERROR, status)
            val line = text.lineSequence().single { "BIND_ANCHOR_NOT_FOUND" in it }
            assertTrue("Nearest candidates" in line && "line 18" in line)
            assertFalse("Reply" in line)
        }
        Files.writeString(binding, "[[choice]]\nat='Reply'\nextraKey=true\n")
        assertTrue("choice.extraKey" in run("check", copy.toString()).second)
    }

    @Test
    fun missingNamesWhatIsNotReadyAndWritesThePage() {
        val source = Fixtures.repoRoot().resolve("titles/_fixtures/mini")
        val copy = temporary.newFolder().toPath()
        source.toFile().copyRecursively(copy.toFile())
        val script = copy.resolve("seasons/s1/e1.story")
        val line = "23:50 Nell: Someone just returned the book we lost last year.\n"
        Files.writeString(script, Files.readString(script).replace(line, line + "23:50 Nell: [photo] The slot.\n"))
        val (status, text) = run("missing", copy.toString())
        assertEquals(SUCCESS, status, text)
        assertTrue(text.lineSequence().any { "e1.story" in it && "has no file" in it && "has no words" in it }, text)
        val page = Files.readString(Path.of(text.trim().substringAfterLast("· ")))
        assertTrue("<h2>Episode 1</h2>" in page && "The slot." !in page)
    }

    /** The page says what the player is to find out, so it lies beside the other reports and never beside a pack. */
    @Test
    fun ledgerWritesWhoKnowsWhatForTheWriterAlone() {
        val (status, text) = run("ledger", "p61")
        assertEquals(SUCCESS, status, text)
        val page = Path.of(text.lineSequence().single { "who knows what" in it }.substringAfterLast("· "))
        assertTrue(page.startsWith(Fixtures.repoRoot().resolve("build/reports/titles/p61")), "$page")
        assertTrue("who knows what" in Files.readString(page).lineSequence().first())
        assertEquals("No book/ledger.toml in mini", run("ledger", "mini").second.trim())
    }

    @Test
    fun checkAndDoctorExplainWhenNoDirectChatCanBeInferred() {
        for (command in listOf("check", "doctor")) {
            val (status, output) = run(command, "mini")
            assertEquals(SUCCESS, status)
            val warning = output.lineSequence().single { "SEMANTIC_CONTEXT_LEAK" in it }
            assertTrue("e1.story:74:" in warning)
            assertTrue("no unique one-to-one chat" in warning)
            assertFalse("branch" in warning)
        }
    }

    private fun run(vararg args: String): Pair<Int, String> {
        val output = ByteArrayOutputStream()
        val code = PrintStream(output).use { runCli(arrayOf(*args), Fixtures.repoRoot(), it) }
        return code to output.toString(Charsets.UTF_8)
    }
}
