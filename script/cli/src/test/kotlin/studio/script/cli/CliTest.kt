package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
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

class CliTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun runsEveryAvailableCommandAndReturnsTheThreeExitCodes() {
        for (command in listOf(
            "check",
            "stats",
            "art-brief",
            "voice-brief",
            "writing-brief",
            "needs",
            "clues",
            "doctor",
        )) {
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
    fun theMapOfASeasonHoldsWordsOnlyWhenAskedAndIsNotDrawnFromHalfAStory() {
        val root = temporary.newFolder()
        val title = root.resolve("titles/mini")
        check(
            Fixtures
                .repoRoot()
                .resolve("titles/_fixtures/mini")
                .toFile()
                .copyRecursively(title),
        )
        val page = root.resolve("build/reports/titles/mini/branches-s1.html")
        for ((options, shown) in listOf(emptyList<String>() to false, listOf("--words") to true)) {
            val (code, text) = run(root.toPath(), listOf("branches", "mini") + options)
            assertEquals(SUCCESS, code, text)
            assertEquals(shown, "What do you do with the receipt?" in page.readText())
            assertTrue(page.delete())
        }
        assertEquals(USAGE, run(root.toPath(), listOf("branches", "mini", "--other")).first)

        title.resolve("seasons/s1/e1.bind.toml").writeText("[[choice]]\nat='Nowhere at all'\n")
        assertEquals(CONTENT_ERROR, run(root.toPath(), listOf("branches", "mini")).first)
        assertFalse(page.exists())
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
        assertTrue(">Episode 1</h2>" in page && "The slot." !in page)
    }

    /** The page says what the player is to find out, so it lies beside the other reports and never beside a pack. */
    @Test
    fun ledgerWritesWhoKnowsWhatForTheWriterAlone() {
        val (status, text) = run("ledger", "p61")
        assertEquals(SUCCESS, status, text)
        val page = Path.of(text.lineSequence().single { it.startsWith("Wrote ") }.removePrefix("Wrote "))
        assertTrue(page.startsWith(Fixtures.repoRoot().resolve("build/reports/titles/p61")), "$page")
        assertTrue("who knows what" in Files.readString(page).lineSequence().first())
        assertContains(run("ledger", "mini").second, "No book/ledger.toml in mini")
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

    private fun run(vararg args: String): Pair<Int, String> = run(Fixtures.repoRoot(), args.asList())

    private fun run(
        root: Path,
        args: List<String>,
    ): Pair<Int, String> {
        val output = ByteArrayOutputStream()
        val code = PrintStream(output).use { runCli(args.toTypedArray(), root, it) }
        return code to output.toString(Charsets.UTF_8)
    }
}
