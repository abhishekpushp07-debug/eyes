package studio.surfaces.unlock

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

@Suppress("MagicNumber") // Keys of a pad and cells of a three by three grid.
class PadStateTest {
    private fun digits(vararg keys: Int) = keys.fold(PadState(pattern = false, length = 4), PadState::press)

    private fun pattern(vararg dots: Int) = dots.fold(PadState(pattern = true, length = 4), PadState::press)

    private fun PadState.shown() = keys.joinToString("")

    @Test
    fun `a code can be tried at full length and a fifth press does nothing`() {
        assertNull(digits(0, 9, 0).attempt())
        assertEquals(PadTry.Send("0907"), digits(0, 9, 0, 7).attempt())
        val full = digits(0, 9, 0, 7)
        assertSame(full, full.press(1))
        assertEquals("090", full.delete().shown())
        assertSame(digits().keys, digits().delete().keys)
    }

    @Test
    fun `a code that failed is known and costs nothing again`() {
        val after = digits(1, 2, 3, 4).refuse("1234")
        assertEquals("", after.shown())
        val again = listOf(1, 2, 3, 4).fold(after, PadState::press)
        assertEquals(PadTry.KnownWrong, again.attempt())
        assertEquals("1234", again.shown())
        assertEquals(PadTry.KnownWrong, again.decided().slip)
        assertEquals("", again.decided().shown())
        assertNull(again.decided().press(1).slip)
        assertEquals(PadTry.Send("1243"), listOf(1, 2, 4, 3).fold(again.cleared(), PadState::press).attempt())
    }

    @Test
    fun `a late verdict refuses the code it is about and leaves the next one alone`() {
        val next = digits(5, 6).refuse("1234")
        assertEquals("56", next.shown())
        assertEquals(setOf("1234"), next.refused.toSet())
    }

    @Test
    fun `one mistake is paid once, however often the hand taps`() {
        val sent = digits(1, 2, 3, 4).decided()
        assertEquals("1234", sent.sent)
        assertNull(sent.attempt())
        assertSame(sent, sent.decided())
        assertEquals(PadTry.KnownWrong, listOf(1, 2, 3, 4).fold(sent.refuse("1234"), PadState::press).attempt())
        assertEquals(PadTry.Send("1234"), sent.returned().attempt())
    }

    @Test
    fun `a verdict in the middle of a stroke is not forgotten`() {
        val drawing = pattern(1, 3, 6).decided().cleared().press(5)
        val after = drawing.refuse("1236").press(9)
        assertEquals("59", after.shown())
        assertEquals(setOf("1236"), after.refused.toSet())
        assertNull(after.sent)
    }

    @Test
    fun `a pattern takes a dot once and the free dot between two others`() {
        assertEquals("123", pattern(1, 3).shown())
        assertEquals("159", pattern(1, 9).shown())
        assertEquals("852", pattern(8, 2).shown())
        assertEquals("213", pattern(2, 1, 3).shown())
        assertEquals("16", pattern(1, 6).shown())
        assertEquals("1", pattern(1, 1).shown())
    }

    @Test
    fun `a pattern with too few dots is a slip`() {
        assertNull(pattern().attempt())
        assertEquals(PadTry.TooShort, pattern(1, 3).attempt())
        assertEquals(PadTry.Send("1236"), pattern(1, 3, 6).attempt())
        assertEquals(PadTry.Send("12369"), pattern(1, 3, 9).attempt())
    }

    @Test
    fun `a fast finger leaves no dot out and may pass between two`() {
        val start = PadState(pattern = true, length = 4)
        assertEquals("123", start.follow(Stroke(0.5f, 0.5f, 2.5f, 0.5f)).shown())
        assertEquals("321", start.follow(Stroke(2.5f, 0.5f, 0.5f, 0.5f)).shown())
        assertEquals("16", start.follow(Stroke(0.5f, 0.5f, 0.5f, 0.5f)).follow(Stroke(1.0f, 0.95f, 2.5f, 1.5f)).shown())
        assertEquals("", start.follow(Stroke(1.0f, 0f, 1.0f, 3f)).shown())
        assertEquals("5", start.follow(Stroke(1.4f, 1.6f, 1.4f, 1.6f)).shown())
    }

    @Test
    fun `only a try that costs nothing empties the pad by itself`() {
        assertEquals("1234", digits(1, 2, 3, 4).decided().shown())
        assertSame(PadTry.TooShort, pattern(1, 3).decided().slip)
        val open = digits(1, 2)
        assertSame(open, open.decided())
    }
}
