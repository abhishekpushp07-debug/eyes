package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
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

    private fun run(vararg args: String): Pair<Int, String> {
        val output = ByteArrayOutputStream()
        val code = PrintStream(output).use { runCli(arrayOf(*args), Fixtures.repoRoot(), it) }
        return code to output.toString(Charsets.UTF_8)
    }
}
