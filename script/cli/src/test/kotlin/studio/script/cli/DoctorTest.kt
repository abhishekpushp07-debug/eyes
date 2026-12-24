package studio.script.cli

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.testkit.Fixtures
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DoctorTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun reportsMiniInOneScreenAndLeadsWithAnErrorLocation() {
        val (good, summary) = doctor("mini")
        assertEquals(SUCCESS, good, summary.joinToString("\n"))
        assertTrue(summary.size <= LINE_LIMIT)
        assertTrue(summary.any { it.startsWith("Episodes compiled") })
        assertTrue(summary.any { it.endsWith("Dead lines 0") })
        val broken = temporary.newFolder().toPath()
        Files.writeString(broken.resolve("title.toml"), "[broken")
        Files.copy(Fixtures.repoRoot().resolve("titles/_fixtures/mini/cast.toml"), broken.resolve("cast.toml"))
        val (bad, details) = doctor(broken.toString())
        assertEquals(CONTENT_ERROR, bad)
        assertContains(details.first(), "title.toml:1:")
        assertTrue(details.size <= LINE_LIMIT)
    }

    @Test
    fun starterTitleIsAValidExample() {
        val (status, output) = doctor("_template")
        assertEquals(SUCCESS, status, output.joinToString("\n"))
        assertTrue(output.size <= LINE_LIMIT)
        assertTrue(output.contains("Episodes compiled 1/1"))
        assertTrue(output.any { it.startsWith("Diagnostics 0 errors") })
    }

    private fun doctor(title: String): Pair<Int, List<String>> {
        val buffer = ByteArrayOutputStream()
        val code = PrintStream(buffer).use { runCli(arrayOf("doctor", title), Fixtures.repoRoot(), it) }
        return code to
            buffer
                .toString(Charsets.UTF_8)
                .lineSequence()
                .filter { it.isNotBlank() }
                .toList()
    }

    private companion object {
        const val LINE_LIMIT = 12
    }
}
