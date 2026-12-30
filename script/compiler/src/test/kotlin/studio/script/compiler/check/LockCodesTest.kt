package studio.script.compiler.check

import org.junit.Test
import studio.script.model.story.LockPad
import studio.script.model.story.LockPad.Kind.DIGITS
import studio.script.model.story.LockPad.Kind.PATTERN
import kotlin.test.assertEquals

@Suppress("MagicNumber")
class LockCodesTest {
    /** Every code of four digits, tried one by one against what the glass says. */
    @Test
    fun `the count is what trying them all would find`() {
        for (marks in listOf(
            listOf(0, 1, 4, 7),
            listOf(1, 1, 3, 5),
            listOf(2, 5),
            listOf(7, 7, 7),
            listOf(3),
            emptyList(),
        )) {
            val pad = LockPad(DIGITS, 4, marks)
            val found =
                (0..9_999).map { "%04d".format(it) }.count { code ->
                    val keys = code.map(Char::digitToInt)
                    val pressed = marks.all { key -> keys.count { it == key } >= marks.count { it == key } }
                    pad.takes(code) && pressed && (marks.isEmpty() || keys.all { it in marks })
                }
            assertEquals(found.toLong(), pad.codes(), "$marks")
        }
    }

    @Test
    fun `patterns are counted as fingers draw them`() {
        assertEquals(389_112, LockPad(PATTERN, 5, emptyList()).codes(), "Known for the grid of three by three")
        for (marks in listOf(listOf(1, 2, 3, 6), listOf(2, 4, 6, 8), listOf(1, 3, 5, 7, 9))) {
            val pad = LockPad(PATTERN, marks.size, marks)
            assertEquals(orders(marks).count(pad::takes).toLong(), pad.codes(), "$marks")
        }
    }

    @Test
    fun `one in five may be tried`() {
        assertEquals(
            listOf(4, 2_000),
            listOf(listOf(0, 1, 4, 7), emptyList()).map { LockPad(DIGITS, 4, it).guesses() },
        )
    }

    private fun orders(dots: List<Int>): List<String> =
        if (dots.isEmpty()) listOf("") else dots.flatMap { first -> orders(dots - first).map { "$first$it" } }
}
