package studio.surfaces

import org.junit.Assert.*
import org.junit.Test
import studio.surfaces.compare.HeardAgainstRead
import studio.surfaces.compare.HeardAgainstRead.Line
import studio.surfaces.compare.HeardAgainstRead.Panel.*

internal class HeardAgainstReadTest {
    private data class Target(val page: Int, val sourceLine: Int)
    private val lines = listOf(Line("A", Target(1, 1)), Line("B", Target(1, 2)), Line("C", Target(2, 7)))
    private val sentences = listOf("X… ", "Y.")
    private val view = HeardAgainstRead(lines, sentences, listOf(100L, 400L))

    @Test fun paragraphThreeSubmitsItsOriginalAddressOnlyAfterConfirmation() {
        val sent = mutableListOf<Target>()
        assertFalse(view.choose(3))
        assertNull(view.answer)
        assertTrue(view.choose(2))
        val shown = requireNotNull(view.answer)
        assertSame(lines[2].target, shown.target)
        assertTrue(sent.isEmpty())
        assertTrue(view.submit(shown) {
            assertFalse(view.choose(0))
            assertFalse(view.submit(shown, sent::add))
            sent.add(it)
        })
        assertFalse(view.submit(shown, sent::add))
        assertEquals(listOf(Target(2, 7)), sent)
    }

    @Test fun replacementRefusalAndUnknownWriteRespectTheShownIdentity() {
        assertTrue(view.choose(1))
        val old = requireNotNull(view.answer)
        assertTrue(view.choose(1))
        assertFalse(view.submit(old) { error("stale") })
        val answer = requireNotNull(view.answer)
        assertFalse(view.submit(answer) { false })
        assertTrue(view.canChoose)
        assertThrows(IllegalStateException::class.java) { view.submit(answer) { error("unknown") } }
        assertFalse(view.submit(answer) { error("duplicate") })
        assertFalse(view.canChoose)
    }

    @Test fun playPauseSeekAndSentenceBoundariesNeverMoveOrSelectReaderLines() {
        assertTrue(view.scroll(DOCUMENT, 400))
        assertTrue(view.scroll(TRANSCRIPT, 55))
        assertTrue(view.playPause { it })
        assertFalse(view.playing)
        for ((position, expected) in listOf(99L to -1, 100L to 0, 399L to 0, 400L to 1, 750L to 1, 130L to 0)) {
            assertTrue(view.playback(true, position))
            for (index in sentences.indices) assertEquals(expected == index, view.highlighted(index))
            assertEquals(400, view.documentOffset)
            assertEquals(55, view.transcriptOffset)
            assertNull(view.answer)
        }
        assertTrue(view.playPause { !it })
        assertTrue(view.playback(false, 130))
        assertFalse(view.highlighted(0))
        assertFalse(view.playback(true, -1))
        assertFalse(view.playing)
    }

    @Test fun unmarkedAudioHighlightsTheWholeTranscriptAndSilenceLeavesItReadable() {
        for (audio in listOf(true, false)) {
            val compare = HeardAgainstRead(lines, sentences, audio = audio)
            assertEquals("X… Y.", compare.sentences.joinToString(""))
            assertEquals(audio, compare.playVisible)
            assertEquals(audio, compare.playPause {
                check(audio) { "silent" }
                it
            })
            assertEquals(audio, compare.playback(true, 400))
            for (index in sentences.indices) assertEquals(audio, compare.highlighted(index))
            assertFalse(compare.highlighted(-1))
            assertFalse(compare.highlighted(2))
            assertTrue(compare.choose(2))
        }
    }

    @Test fun marksAreSnapshottedAndMustMatchTheBoundSentenceOrder() {
        val marks = mutableListOf(0L, 500L)
        val compare = HeardAgainstRead(lines, sentences, marks)
        marks[1] = 100L
        assertTrue(compare.playback(true, 200L))
        assertTrue(compare.highlighted(0))
        for (bad in listOf(listOf(0L), listOf(-1L, 0L), listOf(5L, 5L), listOf(9L, 2L))) {
            assertThrows(IllegalArgumentException::class.java) { HeardAgainstRead(lines, sentences, bad) }
        }
        assertThrows(IllegalArgumentException::class.java) { HeardAgainstRead(lines + lines[0], sentences) }
    }
}
