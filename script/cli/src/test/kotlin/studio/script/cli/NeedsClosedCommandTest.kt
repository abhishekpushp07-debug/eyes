package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** What the evening of new episodes asks: may they go on, or does somebody have to decide something first. */
internal class NeedsClosedCommandTest {
    @get:Rule val temporary = TemporaryFolder()

    private fun run(vararg args: String): Pair<Int, List<String>> {
        val output = ByteArrayOutputStream()
        val code = PrintStream(output).use { runCli(arrayOf(*args), Fixtures.repoRoot(), it) }
        return code to "$output".lines().filter(String::isNotBlank)
    }

    /** One question more in the second episode, for a tool that nobody has heard of. */
    private fun mini(): String {
        val copy = temporary.newFolder()
        val mini = Fixtures.repoRoot().resolve("titles/_fixtures/mini").toFile()
        check(mini.copyRecursively(copy, overwrite = true))
        val second = copy.resolve("seasons/s1/e2.story")
        val lines = second.readLines()
        val end = lines.indexOfLast { it.startsWith("!") }
        val asked = listOf("? LAMP · Which one is lit?", "- [ok] The left one => Yes.", "- [x] The right one => No.")
        second.writeText((lines.take(end) + asked + lines.drop(end)).joinToString("\n"))
        return copy.absolutePath
    }

    @Test
    fun anEpisodeThatIsSettledGoesOnAndTheOneBesideItIsHeldWithItsLine() {
        val title = mini()
        assertEquals(
            SUCCESS to "Episodes 1 to 1 are settled",
            run("needs", title, "--episodes", "1-1").run {
                first to
                    second.single()
            },
        )
        for (order in listOf(arrayOf(title, "--episodes", "1-2"), arrayOf("--episodes", "s1.1-2", title))) {
            val (code, said) = run("needs", *order)
            assertEquals(CONTENT_ERROR, code)
            assertContains(said.single { "error" in it }, "e2.story")
            assertEquals("Episodes 1 to 2 are held back, open lines: 1", said.first())
        }
    }

    @Test
    fun aRangeThatNobodyUnderstandsAsksForAnotherOne() {
        for (span in listOf("1", "2-1", "one-two", "s1.", "")) {
            assertEquals(USAGE, run("needs", "mini", "--episodes", span).first, span)
        }
        assertEquals(USAGE, run("needs", "mini", "--episodes").first)
        assertEquals(USAGE, run("needs", "mini", "other", "--episodes", "1-1").first)
        // A season or an episode that the title does not have is a fault in what was asked about it, not in how it was asked.
        for ((span, answer) in mapOf(
            "s9.1-1" to "Say which season: --episodes s1.1-3",
            "1-7" to "has no episode 3, 4, 5, 6, 7",
        )) {
            val (code, said) = run("needs", "mini", "--episodes", span)
            assertEquals(CONTENT_ERROR, code, span)
            assertContains(said.single { "error" in it }, answer)
        }
    }
}
