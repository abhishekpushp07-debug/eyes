package studio.apps.chat

import studio.apps.chat.timeline.BubbleCorners
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.PixelSize
import studio.apps.chat.timeline.TextBounds
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BubbleSpecTest {
    @Test
    fun placementMatchesTwelveMeasuredExamples() {
        // Body width, height, last right edge, name width, meta width, expected width, height, meta x, meta y.
        val cases = """
            40 20 40 0 30   96 34 56 15
            140 20 140 0 30   160 46 120 27
            20 20 20 110 30   130 50 90 31
            140 60 20 0 30   160 74 120 55
            140 60 140 0 30   160 86 120 67
            104 20 104 0 30   160 34 120 15
            105 20 105 0 30   125 46 85 27
            80 40 20 90 30   110 70 70 51
            0 20 0 0 30   56 34 16 15
            60 20 60 0 100   120 46 10 27
            60 20 60 140 100   160 62 50 43
            90 40 60 0 40   126 54 76 35
        """
        for (case in cases.trim().lines()) verify(case.trim().split(Regex("\\s+")).map(String::toInt))
    }

    private fun verify(values: List<Int>) {
        val (width, height, right, name, meta) = values
        val body = TextBounds(PixelSize(width, height), right, LINE)
        val label = PixelSize(name, if (name == ZERO) ZERO else LABEL)
        val result = BubbleSpec.measure(body, label, PixelSize(meta, META), MAX, UNIT)
        val bounds = listOf(result.size.width, result.size.height, result.meta.x, result.meta.y)
        assertEquals(values.takeLast(OUTPUTS), bounds)
        assertTrue(result.meta.y + META <= result.size.height)
        assertTrue(result.meta.x + meta <= result.size.width)
    }

    @Test
    fun densityAndRunEdges() {
        assertEquals(MAX, BubbleSpec.maxWidth(LIST, UNIT))
        assertEquals(CAP, BubbleSpec.maxWidth(WIDE, DOUBLE))
        assertEquals(BubbleCorners(ROUND, SMALL, ROUND, GAP), BubbleSpec.corners(false, true, UNIT))
        assertEquals(BubbleCorners(ROUND, ROUND, SMALL, GAP), BubbleSpec.corners(true, true, UNIT))
        assertEquals(BubbleCorners(ROUND, ROUND, ROUND, TIGHT), BubbleSpec.corners(false, false, UNIT))
        val empty = BubbleSpec.measure(null, PixelSize(ZERO, ZERO), PixelSize(MAX, META), ZERO, UNIT)
        assertEquals(ZERO, empty.size.width)
        assertEquals(ZERO, empty.meta.x)
    }

    private companion object {
        const val ZERO = 0
        const val UNIT = 1f
        const val DOUBLE = 2f
        const val LINE = 20
        const val LABEL = 16
        const val META = 12
        const val MAX = 160
        const val LIST = 200
        const val WIDE = 2000
        const val CAP = 840
        const val ROUND = 18
        const val SMALL = 6
        const val GAP = 10
        const val TIGHT = 2
        const val OUTPUTS = 4
    }
}
