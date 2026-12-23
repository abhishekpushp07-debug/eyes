package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.script.compiler.check.TitleRules
import studio.script.compiler.check.authorScripts
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class TitleRulesTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun aMissingReminderOnlyFailsThatEpisode() {
        val source = storySource()
        val tree = storyTree(source)
        val rules = assertNotNull(TitleRules.read(source.titleDir.resolve("rules.toml")).getOrNull())
        val scripts = authorScripts(source, tree)
        val results = rules.check(tree, source.manifest, scripts)
        assertEquals(TITLE_RESULTS, results.size)
        assertTrue(results.all { it.passed }, results.filterNot { it.passed }.toString())
        val edited =
            scripts
                .getValue(FIRST)
                .lineSequence()
                .filterNot { "Reminder ·" in it }
                .joinToString("\n")
        val failures = rules.check(tree, source.manifest, scripts + (FIRST to edited)).filterNot { it.passed }
        assertEquals("require-text", failures.single().id)
        assertEquals(FIRST, failures.single().episode)
    }

    @Test
    fun unsupportedRulesCannotSilentlyPass() {
        val file = temp.newFile("rules.toml").toPath()
        Files.writeString(file, """rules = [{type="unsupported"}]""")
        assertEquals(
            ProblemCode.PARSE_VALUE_INVALID,
            TitleRules
                .read(file)
                .problemsOrEmpty()
                .single()
                .code,
        )
    }

    private companion object {
        const val TITLE_RESULTS = 26
        const val FIRST = 1
    }
}
