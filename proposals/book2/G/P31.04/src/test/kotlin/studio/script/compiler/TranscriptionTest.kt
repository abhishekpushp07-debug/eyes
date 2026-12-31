package studio.script.compiler

import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.bind.DocBindingV2
import studio.script.compiler.check.Transcription
import studio.script.compiler.check.Transcription.Episode
import studio.script.compiler.check.Transcription.Level
import studio.script.compiler.check.Transcription.Pin
import studio.script.model.ir.Para

class TranscriptionTest {
    private fun report(
        description: String,
        vararg lines: String,
        release: Boolean = true,
        messages: List<String> = emptyList(),
    ): Transcription.Table {
        val bound = DocBindingV2.bind(
            "f", "typed", mapOf("typed" to DocBindingV2.Template()), listOf(listOf(Para(lines.toList()))),
        ) as DocBindingV2.Bound
        val episode = Episode("e", listOf(Pin("p", description, "f"), Pin("q", "silver")), messages)
        return Transcription.check(episode, mapOf("f" to bound.document), release)
    }

    @Test fun changedWordIncludesBothVersions() {
        val table = report("“blue circle”", "Blue square")
        assertTrue(table.failed)
        with(table.rows.single()) {
            assertEquals(listOf("blue circle"), missing)
            assertEquals(listOf("Blue square"), actualLines)
            assertEquals(Level.ERROR, level)
        }
    }

    @Test fun addedSentenceHasSeparateDevelopmentAndReleasePolicy() {
        for (release in listOf(false, true)) {
            val table = report("\"red\"", "Red. Extra dots appear.", release = release)
            assertEquals(release, table.failed)
            assertEquals(if (release) Level.ERROR else Level.WARNING, table.rows.single().level)
            assertEquals(listOf("extra", "dots", "appear"), table.rows.single().additions)
        }
    }

    @Test fun smallEpisodeIncludesUnboundPinAndMessageVocabulary() {
        val table = report("«café blue» and ‘ink’", "CAFE", "Blue silver ink 12:40", messages = listOf("12:40"))
        assertEquals("e", table.episode)
        with(table.rows.single()) {
            assertEquals("p", pin)
            assertEquals("f", file)
            assertEquals(listOf("café blue", "ink"), found)
            assertTrue(missing.isEmpty() && additions.isEmpty())
            assertEquals(Level.OK, level)
        }
        assertEquals(listOf("12:40"), report("“ink”", "ink 12:40").rows.single().additions)
    }

    @Test fun orderedWholeWordsCannotBeReused() {
        val row = report("“a” “b” “a” “aa”", "b a aaa").rows.single()
        assertEquals(listOf("a"), row.found)
        assertEquals(listOf("b", "a", "aa"), row.missing)
    }

    @Test fun quotedWordsMustBeContiguous() {
        assertTrue(report("“a b”", "a silver b").failed)
    }

    @Test fun unquotedNoteIsNotAnError() {
        val table = report("A blue triangle.", "blue triangle")
        assertFalse(table.failed)
        assertEquals(Level.NOTE, table.rows.single().level)
        assertEquals("described, not quoted", table.rows.single().problem)
    }

    @Test fun proseBoundariesAndApostrophes() {
        val parts = Transcription.split("It's blue. Next line. 'can't stop' After.")
        assertEquals(listOf("It's blue.", "Next line.", "can't stop", "After."), parts.map { it.text })
        assertEquals(listOf("can't stop"), parts.filter { it.quoted }.map { it.text })
    }

    @Test fun orphanClosersAndInternalApostrophes() {
        assertTrue(report("blue”", "blue").failed)
        assertTrue(report("blue»", "blue").failed)
        assertEquals(Level.NOTE, report("can‘t stop", "stop").rows.single().level)
    }

    @Test fun malformedQuotesCannotSilentlyPass() {
        assertTrue(report("“blue", "blue").failed)
        assertTrue(report("“...”", "silver").failed)
    }

    @Test fun unresolvedFileCannotPassAsDescription() {
        val episode = Episode("e", listOf(Pin("p", "blue", "absent")), emptyList())
        assertTrue(Transcription.check(episode, emptyMap(), true).failed)
    }

    @Test fun decomposedWordBeforeApostropheDoesNotSwallowTheNextQuotation() {
        for (word in listOf("café", "cafe\u0301", "नीली", "𐐀")) {
            val row = report("$word's 'blue gate'", "blue").rows.single()
            assertEquals(listOf("blue gate"), row.missing)
            assertEquals(listOf("blue"), row.actualLines)
            assertNull(row.problem)
            assertEquals(Level.NOTE, report("$word’s blue", "blue").rows.single().level)
        }
    }

    @Test fun quotedPassagesAcrossScriptsShareOneReadingOrder() {
        val description = "‹north road› then 「blue」 and 『gate』"
        val ok = report(description, "North road blue gate").rows.single()
        assertEquals(listOf("north road", "blue", "gate"), ok.found)
        assertEquals(Level.OK, ok.level)
        for (release in listOf(false, true)) {
            val table = report(description, "gate blue north", release = release)
            assertEquals(release, table.failed)
            with(table.rows.single()) {
                assertEquals(listOf("blue"), found)
                assertEquals(listOf("north road", "gate"), missing)
                assertEquals(listOf("gate blue north"), actualLines)
                assertTrue(additions.isEmpty())
                assertEquals(if (release) Level.ERROR else Level.WARNING, level)
            }
        }
    }

    @Test fun unmatchedAngleAndCornerQuotesCannotBecomeNotes() {
        for (text in listOf("‹blue", "blue›", "「blue", "blue」", "『blue", "blue』")) {
            val row = report(text, "blue").rows.single()
            assertEquals(text, Level.ERROR, row.level)
            assertEquals(text, "unmatched quotation", row.problem)
        }
    }

    @Test fun contractionsDoNotClaimALaterQuote() {
        val row = report("can‘t wait for ‘blue’ and 注‘can’t stop’", "blue cant stop").rows.single()
        assertEquals(listOf("blue", "can’t stop"), row.found)
        assertTrue(row.additions.isEmpty())
        assertEquals(Level.OK, row.level)
        assertEquals(Level.NOTE, report("don‘t change it’s blue", "blue").rows.single().level)
    }

    @Test fun contractionCannotBorrowAPossessiveFromAnotherPassage() {
        for ((left, right) in listOf('“' to '”', '「' to '」', '«' to '»', '"' to '"')) {
            val row = report("can‘t read ${left}pilots’ notes$right", "pilots notes").rows.single()
            assertEquals(listOf("pilots’ notes"), row.found)
            assertEquals(Level.OK, row.level)
        }
    }
}
