package studio.apps.chat

import org.junit.Assert.*
import org.junit.Test
import studio.apps.chat.media.TranscriptSentences as Note
import studio.script.compiler.bind.VoiceMarksBinding as Compiler
import studio.surfaces.compare.HeardAgainstRead as Compare

internal class TranscriptSentencesTest {
    private val pieces = listOf(
        "  Dr. C said, “One? ‘Don’t.’ Two!” and paused.\r\n",
        "Wait... no… try again!  ",
        "Done।",
    )
    private val text = pieces.joinToString("")
    private val times = listOf(120L, 400L, 770L)

    private fun ends(value: String, at: Int) =
        value[at - 1] in ".?!।" && !value.startsWith("Dr.", at - 3)

    private fun bind(marks: List<Long>?) = Compiler.bind(text, marks, ::ends) as Compiler.Bound

    @Test fun titleRuleKeepsNestedQuotesEllipsesAndEveryOriginalCharacter() {
        val bound = bind(times)
        assertEquals(pieces, bound.sentences)
        assertEquals(text, bound.sentences.joinToString(""))
        val short = "I'm here. 'Yes. No.' Stay... still. “Not finished. Wait!"
        val parts = Compiler.bind(short, ends = ::ends) as Compiler.Bound
        assertEquals(listOf("I'm here. ", "'Yes. No.' Stay... still. ", "“Not finished. Wait!"), parts.sentences)
    }

    @Test fun missingAndInvalidMarksHaveDistinctOutcomes() {
        fun code(values: List<Long>) = (Compiler.bind(text, values, ::ends) as Compiler.Invalid).code
        assertNull(bind(null).marksMs)
        assertEquals("BIND_VOICE_MARKS_COUNT", code(emptyList()))
        assertEquals("BIND_VOICE_MARKS_COUNT", code(times.dropLast(1)))
        assertEquals("BIND_VOICE_MARKS_COUNT", code(times + 800L))
        for (marks in listOf(listOf(-1L, 0L, 1L), listOf(0L, 3L, 3L), listOf(1L, 5L, 4L))) {
            assertEquals("BIND_VOICE_MARKS_ORDER", code(marks))
        }
        assertTrue(Compiler.bind("  ", ends = ::ends) is Compiler.Invalid)
    }

    @Test fun repeatedSentencePinReopensOnlyItsMessageAndOccurrence() {
        val marks = mutableListOf(0L, 99L, 170L)
        val bound = Compiler.bind("Repeat. Repeat. Next.", marks, ::ends) as Compiler.Bound
        marks.clear()
        val note = Note("message:4", bound.sentences, bound.marksMs)
        val saved = mutableListOf<Note.Pin<String>>()
        saved.add(checkNotNull(note.pin(1)))
        val fresh = Note("message:4", bound.sentences, bound.marksMs)
        assertEquals(Note.Position(1, 99L), fresh.reopen(saved.single()))
        assertNull(Note("message:5", bound.sentences).reopen(saved.single()))
        assertNull(fresh.reopen(saved.single().copy(sentence = 3)))
        assertNull(fresh.pin(-1))
        assertEquals(Note.Position(1, null), Note("message:4", bound.sentences).reopen(saved.single()))
    }

    @Test fun wordSelectionCitesTheMessageWithItsOriginalTextBetweenTokens() {
        val source = "One,\t  two!"
        val note = Note("m", listOf(source))
        val spans = mutableListOf(0..2, 7..9)
        val picker = checkNotNull(note.words(0, spans))
        spans.clear()
        assertNull(picker.phrase())
        picker.state.tap(1)
        assertEquals(Note.Phrase("m", "two"), picker.phrase())
        picker.state.tap(0)
        assertEquals(Note.Phrase("m", "One,\t  two"), picker.phrase())
        assertEquals(source, note.sentences.single())
    }

    @Test fun staleAndMalformedRangesCannotMarkOtherWords() {
        val note = Note("x", listOf("A B C", "🌿"))
        for (ranges in listOf(listOf(-1..2), listOf(0..0, 4..4), listOf(0..2, 2..4), listOf(0..7))) {
            assertNull(note.words(0, ranges))
        }
        assertNull(note.words(1, listOf(0..0)))
        assertNull(note.words(2, listOf(0..0)))
        assertNotNull(note.words(1, listOf(0..1)))
    }

    @Test fun marksAndUnmarkedPlaybackMatchTheCompareScreenAcrossSeeksAndPause() {
        for (marks in listOf(times, null)) {
            val bound = bind(marks)
            val note = Note("m", bound.sentences, bound.marksMs)
            val compare = Compare(listOf(Compare.Line("a", 1)), note.sentences, note.marksMs)
            for ((at, expected) in listOf(0L to -1, 120L to 0, 399L to 0, 400L to 1, 790L to 2, 1L to -1)) {
                assertTrue(compare.playback(true, at))
                val hit = note.highlighted(true, at)
                assertEquals(when {
                    marks == null -> pieces.indices
                    expected < 0 -> IntRange.EMPTY
                    else -> expected..expected
                }, hit)
                assertEquals(hit.toList(), pieces.indices.filter(compare::highlighted))
            }
            compare.playback(false, 400L)
            assertTrue(note.highlighted(false, 400L).isEmpty())
            assertFalse(pieces.indices.any(compare::highlighted))
        }
    }
}
