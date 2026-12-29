package studio.ui.phone

import org.junit.Assert.*
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.media.audio.FloatState
import studio.script.model.ir.SpokenMarks
import studio.ui.phone.speech.CaptionLayout
import studio.ui.phone.speech.SpeakingState
import studio.ui.phone.speech.SubtitleLines

class SubtitleLinesTest {
    private val marks = SpokenMarks(AssetId("take"), listOf(100, 300, 700), "left")
    private var elapsed = 0L
    private val spoken = SpeakingState(ContactId("test"), "a  b c  ", true, 400) { elapsed }
    private val translated = "aa  bb\ncc dd "
    private val tables = SubtitleLines(mapOf(marks.asset to "en")) { language, key ->
        if (language == "fr" && key == "k") translated else null
    }

    private fun layout(state: SpeakingState) = CaptionLayout(emptyList(), state, { it?.value ?: "self" }, "test")

    @Test fun translationUsesItsOwnWordsAndOriginalControlDoesNotChangeTheClock() {
        var reads = 0
        val fraction = object : FloatState {
            override val floatValue: Float get() {
                reads++
                return elapsed / 400f
            }
        }
        val line = checkNotNull(tables.bind(marks, 1, 900, spoken, "k", "fr") { fraction })
        assertTrue(line.hasOriginal)
        val caption = layout(line.display(false))
        assertEquals(translated, caption.lines.single().text)
        assertTrue(caption.lines.single().alignEnd)
        assertEquals("self", caption.lines.single().name)
        assertEquals(400L, line.caption.durationMs)
        assertEquals(translated.length, caption.drawLast(true) { _, _, _ -> })
        assertEquals(0, reads)
        for ((at, end) in listOf(0 to 0, 1 to 2, 100 to 2, 101 to 6, 200 to 6, 201 to 9, 301 to 12, 400 to 13)) {
            elapsed = at.toLong()
            assertEquals(end, caption.drawLast(false) { _, _, _ -> })
        }
        val original = layout(line.display(true))
        assertEquals(spoken.text, original.lines.single().text)
        assertEquals(spoken.text.length, original.drawLast(false) { _, _, _ -> })
        assertSame(line.caption, line.display(false))
        assertEquals(8, reads)
    }

    @Test fun oneLanguageMatchesEveryBodyAndMeterFrameWithoutReadingAnotherClock() {
        val legacy = SubtitleLines(mapOf(marks.asset to "en")) { _, _ -> error("unexpected translation") }
        val line = checkNotNull(legacy.bind(marks, 1, 900, spoken, "k", "en") { error("second clock") })
        assertFalse(line.hasOriginal)
        assertSame(spoken, line.display(true))
        val before = layout(spoken)
        val after = layout(line.display(false))
        for (still in listOf(false, true)) for (ms in -1L..401L) {
            elapsed = ms
            val bars = mutableListOf<Float>()
            val end = before.drawLast(still) { _, _, height -> bars += height }
            val result = mutableListOf<Float>()
            assertEquals(end, after.drawLast(still) { _, _, height -> result += height })
            assertEquals(bars, result)
        }
    }

    @Test fun unknownAssetBadIndexOrBrokenSpanCannotSelectTranslation() {
        val invalid = listOf(marks.copy(asset = AssetId("other")), marks.copy(startsMs = listOf(0, 50, 50)),
            marks.copy(startsMs = listOf(0, 50, 901)), marks.copy(startsMs = listOf(0)))
        for (take in invalid) assertNull(tables.bind(take, 1, 900, spoken, "k", "fr") { null })
        assertNull(tables.bind(marks, -1, 900, spoken, "k", "fr") { null })
        val missing = checkNotNull(tables.bind(marks, 1, 900, spoken, "missing", "fr") { null })
        assertSame(spoken, missing.caption)
        assertFalse(missing.hasOriginal)
    }

    @Test fun lastLineEndsAtFileEndAndShownOrInvalidPositionLeavesTextReadable() {
        val line = checkNotNull(tables.bind(marks, 2, 950, spoken, "k", "fr") { null })
        assertEquals(250L, line.caption.durationMs)
        assertEquals(translated.length, layout(line.caption).drawLast(false) { _, _, _ -> })
        for ((value, expected) in listOf(Float.NaN to 250L, -1f to 0L, 2f to 250L)) {
            val other = checkNotNull(tables.bind(marks, 2, 950, spoken, "k", "fr") {
                object : FloatState { override val floatValue = value }
            })
            assertEquals(expected, other.caption.elapsedMs())
        }
    }
}
