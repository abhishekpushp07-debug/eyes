package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.check.Guards
import studio.script.compiler.check.authorScripts
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class GuardsTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun fiveRulesApplyToEachOfThreeEpisodes() {
        val source = storySource()
        val path = Path.of("build/private-rules/guards.toml")
        val results = Guards.check(authorScripts(source, storyTree(source)), path)
        assertEquals(COUNT, results.size)
        assertTrue(results.all { it.passed })
        val order = (FIRST..LAST).flatMap { episode -> (ONE..TYPES).map { episode to "guard.$it" } }
        assertEquals(order, results.map { it.episode to it.id })
    }

    @Test
    fun eachGuardCanFailWithoutChangingAnother() {
        val file = temp.newFile("guards.toml").toPath()
        Files.writeString(file, PRACTICE)
        val failures =
            listOf(
                "# Rowan",
                "10:00 Clerk: Rowan",
                "? LOOK · Rowan",
                "10:00 Rowan: TICKET",
                "10:00 Rowan: No entry",
            )
        failures.forEachIndexed { index, text ->
            val failed = Guards.check(mapOf(ONE to text), file).single { !it.passed }
            assertEquals("guard.${index.inc()}", failed.id)
        }
    }

    @Test
    fun missingOrMalformedRulesGiveAResult() {
        val file = temp.root.toPath().resolve("unavailable.toml")
        assertFalse(Guards.check(emptyMap(), file).single().passed)
        Files.writeString(file, PRACTICE.replace("words = 'ticket'", "words = '['"))
        assertEquals("guard.input", Guards.check(emptyMap(), file).single().id)
    }

    private companion object {
        const val COUNT = 15
        const val FIRST = 4
        const val LAST = 6
        const val ONE = 1
        const val TYPES = 5
        val PRACTICE =
            """
            [[guards]]
            first = 1
            last = 1
            name = 'Rowan'
            own = '10:00 Rowan:'
            speakers = ['Clerk:']
            mention = 'Rowan'
            tool = 'LOOK'
            toolName = 'Rowan'
            words = 'ticket'
            phrases = ['No entry']
            ownPhrases = ['Missing key']
            """.trimIndent()
    }
}
