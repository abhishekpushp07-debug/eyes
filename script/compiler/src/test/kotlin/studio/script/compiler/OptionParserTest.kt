package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.lex.Lexer
import studio.script.compiler.lex.RawLine
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionParser
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.parse.RawOption
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class OptionParserTest {
    @Test
    fun separatesTheFirstArrowAndReadsFlagsOnlyInTheOutcome() {
        val option = parse("[ok] show {LABEL} => enter => leave {RIG}{M-}")
        assertEquals(OptionKind.OK, option.kind)
        assertEquals(OptionResult.RIGHT, option.result)
        assertEquals("show {LABEL}", option.label)
        assertEquals("enter => leave", option.outcome)
        assertEquals(listOf("RIG", "M-"), option.flags)
        assertEquals(LINE, option.line)
        assertEquals("", parse("[ok] wait").outcome)
        assertEquals("{rig}", parse("[ok] show => {rig}").outcome)
        assertEquals(OptionResult.WRONG, parse("[x] turn").result)
        assertEquals(OptionKind.X, parse("[x] turn").kind)
    }

    @Test
    fun trailingArrowSeparatesAnEmptyOutcome() {
        assertEquals(parse("[ok] Wait"), parse("[ok] Wait =>"))
        assertEquals("a=>b", parse("[ok] a=>b").label)
    }

    @Test
    fun markupInALabelWarnsWithoutChangingTheOption() {
        for (label in listOf("Bell=>ring", "Open {gate", "Close gate}")) {
            val result = OptionParser.parse(line("[ok] $label"), FILE, followsPrompt = true)
            val warning = result.problemsOrEmpty().single()
            assertEquals(ProblemCode.PARSE_OPTION, warning.code)
            assertEquals(Severity.WARNING, warning.severity)
            assertEquals(label, assertNotNull(result.getOrNull()).label)
        }
        val outcome = OptionParser.parse(line("[ok] Bell => ring {GOOD}"), FILE, followsPrompt = true)
        assertTrue(outcome.problemsOrEmpty().isEmpty())
    }

    @Test
    fun emptyLabelsWarnAndKeepTheOutcome() {
        for (value in listOf("[ok]", "[ok] =>", "[ok] => Done {GOOD}")) {
            val result = OptionParser.parse(line(value), FILE, true)
            val option = assertNotNull(result.getOrNull())
            val warning = result.problemsOrEmpty().single()
            assertEquals(ProblemCode.PARSE_OPTION_LABEL_EMPTY, warning.code)
            assertEquals(Severity.WARNING, warning.severity)
            assertEquals(SourceRef(FILE, LINE), warning.ref)
            assertEquals("", option.label)
        }
        val withText = parse("[ok] => Done {GOOD}")
        assertEquals("Done", withText.outcome)
        assertEquals(listOf("GOOD"), withText.flags)
    }

    @Test
    fun preservesPinOrderAndModifiers() {
        val single = parse("[pin P02] open")
        assertEquals(OptionKind.PIN, single.kind)
        assertEquals(OptionResult.RIGHT, single.result)
        assertEquals(listOf("P02"), single.pins)
        assertEquals(listOf("P05", "P04"), parse("[pin P05/P04] open").pins)
        assertEquals(OptionResult.PARTIAL, parse("[pin P01 ~] close").result)
        assertEquals(OptionResult.WRONG, parse("[pin P02 x] close").result)
    }

    @Test
    fun rejectsOrphansAndMalformedTags() {
        val orphan = OptionParser.parse(line("[ok] lost"), FILE, false).problemsOrEmpty().single()
        assertEquals(ProblemCode.PARSE_OPTION_ORPHAN, orphan.code)
        assertEquals(SourceRef(FILE, LINE), orphan.ref)
        for (source in listOf("[other] open", "[pin P02/]", "[pin P01 ?]", "[ok")) {
            val issue = OptionParser.parse(line(source), FILE, true).problemsOrEmpty().single()
            assertEquals(ProblemCode.PARSE_OPTION, issue.code)
        }
    }

    private fun line(value: String) = Lexer.lex("- $value", LINE) as RawLine.Option

    private fun parse(value: String): RawOption = assertNotNull(OptionParser.parse(line(value), FILE, true).getOrNull())

    private companion object {
        const val FILE = "option.story"
        const val LINE = 8
    }
}
