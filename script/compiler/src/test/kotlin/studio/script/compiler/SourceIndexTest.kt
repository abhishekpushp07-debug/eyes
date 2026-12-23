package studio.script.compiler

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.lex.Lexer
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.parse.RawItem
import studio.script.compiler.parse.SourceIndex
import studio.script.compiler.parse.sourceRef
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

class SourceIndexTest {
    @Test
    fun rendersLineSevenWithUntrimmedTextAndAFirstColumnCaret() {
        val line = "  not a script line  "
        val text = "$HEADER\n\n\n\n\n\n$line"
        val problems = EpisodeParser.parse(Lexer.lines(text), FILE).problemsOrEmpty()
        assertEquals(listOf(ProblemCode.PARSE_LINE), problems.map { it.code })

        val rendered = SourceIndex(mapOf(FILE to text)).render(problems)
        assertContains(rendered, "$FILE:7:1: error PARSE_LINE")
        assertContains(rendered, "$line\n^\n")
    }

    @Test
    fun onlyRendersFramesFromSeasonScripts() {
        val protectedPath = "builders/secret.story"
        val otherPath = "assets/doc/example.toml"
        val traversal = "seasons/s1/../example.story"
        val index = SourceIndex(listOf(protectedPath, otherPath, traversal).associateWith { "content sentinel" })
        val problems =
            listOf(protectedPath, otherPath, traversal).map { path ->
                Problem(ProblemCode.PARSE_LINE, Severity.ERROR, "Example", SourceRef(path, FIRST_LINE, FIRST_COLUMN))
            }
        assertFalse(index.render(problems).contains("content sentinel"))
    }

    @Test
    fun assignsSeparatePhysicalLinesToThePromptAndItsOption() {
        val script = "$HEADER\n? Pick one\n- [ok] Read it"
        val episode = assertNotNull(EpisodeParser.parse(Lexer.lines(script), FILE).getOrNull())
        val choice = episode.items.filterIsInstance<RawItem.Choice>().single()
        assertEquals(SourceRef(FILE, PROMPT_LINE), episode.sourceRef(choice))
        assertEquals(SourceRef(FILE, OPTION_LINE), episode.sourceRef(choice.options.single()))
    }

    private companion object {
        const val FIRST_LINE = 1
        const val FIRST_COLUMN = 1
        const val PROMPT_LINE = 2
        const val OPTION_LINE = 3
        const val FILE = "seasons/s1/e1.story"
        const val HEADER = "= EP 1 | Practice | 1 Jan 2028 | A short exercise"
    }
}
