package studio.script.compiler

import studio.kernel.EngineApi
import studio.kernel.TitleId
import studio.script.compiler.sem.EventGrammar
import studio.script.compiler.sem.EventKinds
import studio.script.model.EventPatternDef
import studio.script.model.TitleManifest
import kotlin.test.Test
import kotlin.test.assertEquals

internal class EventGrammarTest {
    @Test
    fun keepsClockNamedFieldsAndNarration() {
        val grammar = grammar(emptyList())
        val reminder = grammar.classify("21:00 · Reminder · \"Tablet\"")
        assertEquals(EventKinds.REMINDER, reminder.kind)
        assertEquals("21:00", reminder.clock?.format())
        assertEquals("Tablet", reminder.fields["label"])
        val other = grammar.classify("A door closes.")
        assertEquals(EventKinds.NARRATION, other.kind)
        assertEquals("A door closes.", other.fields["text"])
    }

    @Test
    fun titlePatternsHavePriority() {
        val custom = EventPatternDef("alarm", "Reminder · (?<body>.+)")
        val result = grammar(listOf(custom)).classify("Reminder · \"Tablet\"")
        assertEquals("alarm", result.kind)
        assertEquals("\"Tablet\"", result.fields["body"])
    }

    private fun grammar(patterns: List<EventPatternDef>) =
        EventGrammar(
            TitleManifest(
                TitleId("example"),
                "Example",
                VERSION,
                EngineApi.CURRENT,
                seasons = emptyList(),
                eventPatterns = patterns,
            ),
        )

    private companion object {
        const val VERSION = 1
    }
}
