package studio.apps.chat

import studio.apps.chat.timeline.NarrationProgress
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.TimelineAnchor
import studio.apps.chat.timeline.TimelinePosition
import studio.apps.chat.timeline.anchor
import studio.apps.chat.timeline.restore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

// These literal row keys and pixel offsets are the scroll restoration fixtures.
@Suppress("MagicNumber")
class TimelineTest {
    @Test
    fun restoredPositionRejectsMissingKeysAndKeepsTheNewestPartialOffset() {
        val rows = view(listOf(Row(-3), Row(6), Row(8)))
        assertNull(rows.resolve(TimelineAnchor(9, 12)))
        assertNull(view(emptyList()).resolve(TimelineAnchor(8, 1)))
        assertEquals(TimelinePosition(0, 13), rows.resolve(TimelineAnchor(8, 13)))
        assertEquals(TimelinePosition(2, 0), rows.resolve(TimelineAnchor(-3, -2)))
    }

    @Test
    fun appendPreservesOffBottomAnchorIncludingAnOffsetOnIndexZero() {
        val rows = (1L..100L).map { Row(it) }
        val before = view(rows)
        val after = view(rows + Row(101))
        val bottom = TimelinePosition(0, 0)
        assertNull(before.anchor(bottom))
        assertEquals(bottom, after.restore(before.anchor(bottom)))
        assertEquals(101L, after.key(0))
        for (position in listOf(TimelinePosition(0, 10), TimelinePosition(30, 17))) {
            val restored = after.restore(before.anchor(position))
            assertSame(before[position.index], after[restored.index])
            assertEquals(position.index + 1, restored.index)
            assertEquals(position.offsetPx, restored.offsetPx)
        }
        assertEquals(bottom, after.restore(TimelineAnchor(102, 90)))
    }

    @Test
    fun cacheWindowAccumulatesPixelsAndStopsAtBothEdges() {
        val timeline = view((1L..100L).map { Row(it) })
        assertEquals(6..18, timeline.window(10..14, 100) { if (it % 2 == 0) 10 else 40 })
        assertEquals(0..3, timeline.window(0..1, 100) { 60 })
        assertEquals(96..99, timeline.window(98..99, 100) { 60 })
        assertEquals(RowKind.BUBBLE, timeline.kind(0))
        assertNull(view(emptyList()).anchor(TimelinePosition(0, 0)))
    }

    @Test
    fun publishedRowsAndRevealedBeatsCannotBeChangedByTheCaller() {
        val source = mutableListOf(Row(1L))
        val words = mutableListOf("Already visible")
        val timeline = view(source)
        val narration = NarrationProgress(words, hasNextBeat = true, history = false)
        source.add(Row(2L))
        words.add("Next")

        assertEquals(1, timeline.size)
        assertEquals(1L, timeline.key(0))
        assertEquals(listOf("Already visible"), narration.revealed)
    }

    private data class Row(
        val key: Long,
    )

    private fun view(rows: List<Row>) = Timeline(rows, { it.key }, { RowKind.BUBBLE })
}
