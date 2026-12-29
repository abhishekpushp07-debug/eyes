package studio.script.cli

import org.junit.Test
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import kotlin.test.assertContains
import kotlin.test.assertEquals

internal class ThreadsCommandTest {
    @Test
    fun itWritesOneLineForEachPromise() {
        val page = Fixtures.repoRoot().resolve("build/reports/threads/p72.md")
        Files.deleteIfExists(page)
        assertContains(run("p72"), "$page")
        assertEquals(PROMISES, Files.readAllLines(page).count { it.startsWith("- **") })
        assertContains(run("mini"), "This title has no book/threads.toml")
    }

    private fun run(title: String): String {
        val output = ByteArrayOutputStream()
        val code = PrintStream(output).use { runCli(arrayOf("threads", title), Fixtures.repoRoot(), it) }
        assertEquals(SUCCESS, code, "$output")
        return "$output"
    }

    private companion object {
        const val PROMISES = 4
    }
}
