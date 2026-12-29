package studio.surfaces.unlock

import org.junit.Test
import studio.script.model.story.LockPad
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The pad under the finger and the pad of the pack must know the same codes, or a right code could not be entered. */
@Suppress("MagicNumber") // Dots of a three by three grid.
class PadAgreementTest {
    private val glass = LockPad(LockPad.Kind.PATTERN, 6, emptyList())
    private val empty = PadState(pattern = true, length = LockPad.SHORTEST)

    @Test
    fun `both cross the same dot for each pair`() {
        for (from in 1..9) {
            for (to in 1..9) {
                val drawn = listOf(from, to).fold(empty, PadState::press)
                val crossed = listOfNotNull(from, LockPad.between(from, to), to).distinct()
                assertEquals(crossed, drawn.keys.toList(), "$from to $to")
            }
        }
    }

    @Test
    fun `whatever a finger draws is a try, and each try can be drawn`() {
        val drawn = mutableSetOf<String>()
        val open = ArrayDeque(listOf(empty))
        while (open.isNotEmpty()) {
            val pad = open.removeLast()
            val code = pad.keys.joinToString("")
            if (!drawn.add(code)) continue
            assertEquals(pad.attempt() == PadTry.Send(code), glass.takes(code), code)
            (1..9).mapTo(open, pad::press)
        }
        val taken = drawn.filter(glass::takes)
        assertEquals(389_112, taken.size)
        assertEquals(taken.size, tries("").count())
        assertTrue(tries("").all(drawn::contains))
    }

    /** Each code that the pack takes, found without the pad. */
    private fun tries(start: String): Sequence<String> =
        sequence {
            if (glass.takes(start)) yield(start)
            for (dot in '1'..'9') if (dot !in start) yieldAll(tries(start + dot))
        }
}
