package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.lex.Lexer
import studio.script.compiler.parse.EpisodeParser
import studio.script.compiler.parse.RawItem
import studio.script.model.Vocab
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class EpisodeParserTest {
    @Test
    fun snapshotsRegistersAndAttachesEachRunOfOptions() {
        val lines = Lexer.lines(SAMPLE)
        assertEquals(LINES, lines.size)
        val result = EpisodeParser.parse(lines, FILE, Vocab(me = "SELF"))
        assertEquals(emptyList(), result.problemsOrEmpty())
        val episode = assertNotNull(result.getOrNull())
        assertEquals(FILE, episode.file)
        val messages = episode.items.filterIsInstance<RawItem.Message>()
        assertNull(messages.first().thread)
        assertTrue(messages.first().me)
        val after = messages.single { it.text == "still here" }
        assertEquals("Reading room", after.thread)
        assertNull(after.branch)
        val choices = episode.items.filterIsInstance<RawItem.Choice>()
        assertEquals(listOf("open", "pass"), choices.first().options.map { it.label })
        val middle = choices.single { it.prompt == "Look" }
        assertEquals("Reading room", middle.thread)
        assertEquals("IN", middle.branch)
        assertEquals(listOf("shelf"), middle.options.map { it.label })
        assertEquals(listOf("exit", "stay"), choices.last().options.map { it.label })
    }

    @Test
    fun aQuestionAtTheEndStillNeedsAnAnswer() {
        val lines = Lexer.lines("= EP 1 | A | 1 Jan 2000 | B\n? Pick")
        val result = EpisodeParser.parse(lines, FILE)
        assertNull(result.getOrNull())
        val problem = result.problemsOrEmpty().single()
        assertEquals(ProblemCode.PARSE_CHOICE_EMPTY, problem.code)
        assertEquals(Severity.ERROR, problem.severity)
        assertEquals(SourceRef(FILE, PROMPT_LINE), problem.ref)
    }

    @Test
    fun keepsIndependentProblemsInSourceOrder() {
        val lines = Lexer.lines("= EP 1 | A | 1 Jan 2000 | B\n? Prompt\n* Pause\n- [ok] no\nbad\n+ incomplete")
        val problems = EpisodeParser.parse(lines, FILE).problemsOrEmpty()
        val codes =
            listOf(
                ProblemCode.PARSE_CHOICE_EMPTY,
                ProblemCode.PARSE_OPTION_ORPHAN,
                ProblemCode.PARSE_LINE,
                ProblemCode.PARSE_PIN,
            )
        assertEquals(codes, problems.map { it.code })
    }

    private companion object {
        const val PROMPT_LINE = 2
        const val LINES = 30
        const val FILE = "sample.story"
        val SAMPLE =
            """
            = EP 1 | Entrance | 2 Jun 2020 | Find the page.
            07:20 SELF: start
            * The door opens
            @ Desk
            07:22 Librarian: welcome
            ? Enter
            - [ok] open => inside {IN}
            - [x] pass
            % IF IN | enter
            @   Reading room
            07:24 SELF: a book
            ? Look
            - [ok] shelf
            % END
            07:25 SELF: still here
            + P01 | Page | A leaf
            # ART: paper
            K | [page]
            ! closing soon
            @ Desk
            07:29 Librarian: done?
            % IF -IN | outside
            * Footsteps
            % END
            # end
            ? Go
            - [ok] exit
            - [x] stay
            07:30 SELF: thanks
            ! closed
            """.trimIndent()
    }
}
