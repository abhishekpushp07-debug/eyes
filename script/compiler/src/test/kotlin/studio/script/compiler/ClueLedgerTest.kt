package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.check.ClueLedger
import studio.script.compiler.check.authorScripts
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ClueLedgerTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun thePrivateReferenceLedgerMatchesAllEntriesInOrder() {
        val source = storySource()
        val path = Path.of("build/private-rules/clues.toml")
        val results = ClueLedger.check(authorScripts(source, storyTree(source)), path)
        assertEquals(ENTRIES, results.size)
        assertEquals(ENTRIES, ClueLedger.labels(path).size)
        assertTrue(results.all { it.passed })
        assertEquals(results.indices.map { "clue.${it.inc()}" }, results.map { it.id })
    }

    @Test
    fun failuresRevealNeitherTheLabelNorTheExpectedFragment() {
        val path = temp.newFile("clues.toml").toPath()
        val rows =
            List(TARGET) { index ->
                val fragment = if (index.inc() == TARGET) "omitted" else "present"
                """[[clues]]
episode = 4
label = "private label"
fragment = "$fragment"
"""
            }
        Files.writeString(path, rows.joinToString("\n"))
        val issue = ClueLedger.check(mapOf(EPISODE to "present"), path).single { !it.passed }
        assertEquals("clue 17: not found in episode 4", issue.detail)
        assertFalse(issue.toString().contains("private label"))
        assertFalse(issue.toString().contains("omitted"))
    }

    @Test
    fun missingOrIncompleteTablesFailClosed() {
        val path = temp.root.toPath().resolve("clues.toml")
        assertEquals("clue.input", ClueLedger.check(emptyMap(), path).single().id)
        Files.writeString(path, "[[clues]]\nepisode = 4")
        assertFalse(ClueLedger.check(emptyMap(), path).single().passed)
    }

    private companion object {
        const val ENTRIES = 41
        const val TARGET = 17
        const val EPISODE = 4
    }
}
