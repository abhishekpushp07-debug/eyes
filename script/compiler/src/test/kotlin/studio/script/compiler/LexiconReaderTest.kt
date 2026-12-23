package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.read.LexiconReader
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.testkit.Fixtures
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LexiconReaderTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun realTitleOverridesOnlyEvidence() {
        val title = Fixtures.repoRoot().resolve("titles/tareekh")
        val result = LexiconReader.read(title)
        assertTrue(result.problemsOrEmpty().isEmpty())
        val words = assertNotNull(result.getOrNull())
        assertEquals("Saboot", words.text(LexKeys.EVIDENCE_TITLE))
        val keys =
            LexKeys::class.java.fields
                .filter { it.type == String::class.java }
                .map { it.get(null) as String }
        val changed = keys.filter { words.text(it) != Lexicons.defaults.text(it) }
        assertEquals(listOf(LexKeys.EVIDENCE_TITLE), changed)
    }

    @Test
    fun tableKeysReportTheOriginalLineAndSuggestion() {
        val title = temp.root.toPath()
        assertEquals(Lexicons.defaults, LexiconReader.read(title).getOrNull())
        Files.writeString(title.resolve("lexicon.toml"), "[chat]\ntypng = \"…\"\n")
        val problem = LexiconReader.read(title).problemsOrEmpty().single()
        assertEquals(Severity.WARNING, problem.severity)
        assertEquals(ProblemCode.SEMANTIC_LEXICON_KEY_UNKNOWN, problem.code)
        assertContains(problem.message, LexKeys.CHAT_TYPING)
        assertEquals(SECOND_LINE, problem.ref?.line)
    }

    @Test
    fun valuesMustBeText() {
        val title = temp.root.toPath()
        Files.writeString(title.resolve("lexicon.toml"), "chat.typing = 42")
        val problem = LexiconReader.read(title).problemsOrEmpty().single()
        assertEquals(ProblemCode.PARSE_VALUE_INVALID, problem.code)
        assertEquals(Severity.ERROR, problem.severity)
    }

    private companion object {
        const val SECOND_LINE = 2
    }
}
