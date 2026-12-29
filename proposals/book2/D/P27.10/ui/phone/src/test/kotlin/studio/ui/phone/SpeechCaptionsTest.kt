package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.query.RecordingRow
import studio.kernel.ContactId
import studio.ui.phone.speech.CaptionLayout
import studio.ui.phone.speech.MeterBars
import studio.ui.phone.speech.SpeakingState
import studio.ui.phone.speech.captionScrollTarget

/** JVM probes for draw inputs. Actual recomposition counts and screenshots require the UI host. */
class SpeechCaptionsTest {
    private val speaker = ContactId("a")

    @Test
    fun fortyWordsAtSixtyFramesPerSecondReadOneClockPerDraw() {
        val words = List(40) { "w$it" }
        var elapsed = 0L
        var reads = 0
        var names = 0
        val active = SpeakingState(speaker, words.joinToString(" "), false, 10_000) {
            reads++
            elapsed
        }
        val layout = CaptionLayout(emptyList(), active, {
            names++
            "A"
        }, "Notice")
        val line = layout.lines.single()
        assertEquals(0, reads)
        for (frame in 0..600) {
            elapsed = frame * 1000L / 60
            var bars = 0
            val end = layout.drawLast(false) { _, _, _ -> bars++ }
            assertEquals(7, bars)
            assertEquals(words.take((frame + 14) / 15).joinToString(" "), line.text.take(end))
            assertEquals(frame + 1, reads)
        }
        assertEquals(1, names)
        assertEquals("A", line.name)
        assertFalse(line.alignEnd)
    }

    @Test
    fun spacingPunctuationAndEmojiKeepOriginalLayoutOffsets() {
        val text = "  one,\t👩‍💻\nthree\u00a0four!  "
        var elapsed = 50L
        val active = SpeakingState(speaker, text, true, 100) { elapsed }
        val layout = CaptionLayout(emptyList(), active, { if (it == null) "Me" else "A" }, "Notice")
        val line = layout.lines.single()
        assertTrue(line.alignEnd)
        assertEquals("Me", line.name)
        fun end() = layout.drawLast(false) { _, _, _ -> }
        assertEquals("  one,\t👩‍💻", line.text.take(end()))
        elapsed = Long.MAX_VALUE
        assertEquals(text.length, end())
        elapsed = -1L
        assertEquals(0, end())
    }

    @Test
    fun reducedAndInstantSpeechNeedNoAnimation() {
        for (duration in listOf(0L, 900L)) {
            val active = SpeakingState(speaker, "one two", false, duration) { error("clock read") }
            val layout = CaptionLayout(emptyList(), active, { "A" }, "Notice")
            val heights = mutableListOf<Float>()
            val end = layout.drawLast(duration > 0L) { _, _, height -> heights.add(height) }
            assertEquals(active.text.length, end)
            assertEquals(listOf(0.5f), heights)
        }
    }

    @Test
    fun notificationNeverLooksUpANameOrReadsSpeechProgress() {
        val rows = listOf(RecordingRow.notification(75))
        val layout = CaptionLayout(rows, null, { error("name read") }, "Notice")
        val line = layout.lines.single()
        assertNull(line.name)
        assertEquals("Notice", line.text)
        assertEquals(6, layout.drawLast(false) { _, _, _ -> error("meter") })
        assertEquals("", rows.single().text)
    }

    @Test
    fun onlyNewRowsAtTheBottomHaveAScrollTarget() {
        assertEquals(0, captionScrollTarget(0, 1, false))
        assertEquals(4, captionScrollTarget(2, 5, false))
        assertNull(captionScrollTarget(2, 3, true))
        assertNull(captionScrollTarget(2, 2, false))
        assertNull(captionScrollTarget(2, 1, false))
    }

    @Test
    fun meterIsBoundedAndRepeatableAcrossSeeksAndChangesWithSpeakerAndTime() {
        fun sample(id: ContactId?, time: Long): List<Float> {
            val heights = mutableListOf<Float>()
            var reads = 0
            MeterBars(id).draw(false, { reads++; time }) { index, count, height ->
                assertEquals(heights.size, index)
                assertEquals(7, count)
                assertTrue(height in 0f..1f)
                heights.add(height)
            }
            assertEquals(7, heights.size)
            assertEquals(1, reads)
            return heights
        }

        val first = sample(speaker, 0L)
        assertNotEquals(first, sample(speaker, 125L))
        assertNotEquals(first, sample(ContactId("b"), 0L))
        assertEquals(first, sample(speaker, 0L))
        assertEquals(sample(null, 0L), sample(null, -1L))
    }

    @Test
    fun reducedMeterDrawsOneSteadyBarWithoutReadingTime() {
        val heights = mutableListOf<Float>()
        MeterBars(speaker).draw(true, { error("time read") }) { index, count, height ->
            assertEquals(0, index)
            assertEquals(1, count)
            heights.add(height)
        }
        assertEquals(listOf(0.5f), heights)
    }
}
