package studio.ui.kit

import studio.ui.kit.components.PaperBracket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The bracket grows out of the finger and says which line is nearer. */
@Suppress("MagicNumber") // Places on a page.
internal class PaperBracketTest {
    @Test
    fun itBeginsAtTheFingerAndBitesTheNearerLineFirst() {
        val bracket = PaperBracket(marked = null)
        bracket.finger = 20f
        bracket.part = PaperBracket.START
        assertEquals(20f..20f, bracket.span(0f, 100f))
        assertEquals(0, bracket.bites(0f, 100f))
        val steps =
            List(101) {
                bracket.part = it / 100f
                bracket.bites(0f, 100f)
            }
        assertEquals(listOf(0, 1, 2), steps.distinct(), "one line after the other, and none is let go")
        assertTrue(steps.indexOf(1) < 20)
        assertEquals(100, steps.indexOf(2))
        assertEquals(0f..100f, bracket.span(0f, 100f))
    }

    @Test
    fun withoutAFingerItGrowsFromTheMiddleAndBitesBothAtOnce() {
        val bracket = PaperBracket(marked = 3)
        assertEquals(10f..60f, bracket.span(10f, 60f), "One that was there before stands there")
        bracket.part = 0.5f
        val span = bracket.span(10f, 60f)
        assertEquals(35f - span.start, span.endInclusive - 35f)
        assertEquals(0, bracket.bites(10f, 60f))
        bracket.finger = 900f
        assertEquals(60f, bracket.span(10f, 60f).endInclusive, "A finger beside the space counts at its end")
    }
}
