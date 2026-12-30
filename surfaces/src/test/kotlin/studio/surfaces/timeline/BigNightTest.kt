package studio.surfaces.timeline

import org.junit.Test
import studio.testkit.Bench
import kotlin.math.abs
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Three hundred kept things on six threads: more than any evening will have. */
class BigNightTest {
    private val room = WordRoom(WIDE, LINE)

    /** Every mark, knot, silence and word at one scale, for all six threads. */
    @Test
    fun allThreadsAreLaidInTwoMilliseconds() {
        val plan = NightPlan(crowd())
        for (scale in listOf(FAR, NEAR, CLOSE)) {
            val time = Bench.ownMedianMs(WARM, RUNS) { check(Strands(plan, scale, room).lanes.size == LANES) }
            System.out.appendLine("300 things, $scale dp a minute: laid in $time ms")
            assertTrue(time <= LAYOUT_MS, "$time ms at $scale")
        }
    }

    /** From the facts to the first frame: the clocks, the silences, the contradictions, the threads and their words. */
    @Test
    fun theBoardIsOpenInEightMilliseconds() {
        val time =
            Bench.ownMedianMs(WARM, RUNS) {
                val view = NightView(crowd())
                view.resize(HEIGHT)
                val strands = view.strands(checkNotNull(view.axis), room)
                check(strands.lanes.map { view.hung(strands, it, START) }.any { it.captions.isNotEmpty() })
            }
        System.out.appendLine("300 things: open in $time ms")
        assertTrue(time <= OPEN_MS, "$time ms")
    }

    @Test
    fun aNightThatIsOnlyMovedIsNotLaidAgain() {
        val view = NightView(crowd())
        view.resize(HEIGHT)
        val whole = checkNotNull(view.axis)
        val near = whole.spread(HEIGHT, HEIGHT, CLOSER)
        val laid = view.strands(near, room)
        var axis = near
        repeat(RUNS) {
            axis = axis.pan(-FINGER)
            assertSame(laid, view.strands(axis, room))
        }
        assertTrue(abs(axis.top - near.top) > START)
        assertNotSame(laid, view.strands(whole, room))
    }

    private companion object {
        const val LANES = 6
        const val THINGS = 300
        const val EVERY = 7
        const val EVENING = 480
        const val HOUR = 60
        const val SIX = 18
        const val STAYS = 9
        const val PRINTS = 4
        const val LAYOUT_MS = 2.0
        const val OPEN_MS = 8.0
        const val WARM = 20
        const val RUNS = 21
        const val START = 0.0
        const val WIDE = 36.0
        const val LINE = 20.0
        const val HEIGHT = 520.0
        const val FAR = 1.0
        const val NEAR = 3.0
        const val CLOSE = 8.0
        const val CLOSER = 4.0
        val PLACES = listOf("gate", "pier", "hall")

        /** Fifty things a thread in eight hours, some of them long, every fourth by a clock that runs fast. */
        fun crowd(): Night {
            val lines =
                List(THINGS) {
                    val minute = it * EVERY % EVENING
                    val from = clock(minute)
                    val time = if (it % STAYS == NONE) "$from-${clock(minute + STAYS)}" else from
                    val paper = if (it % PRINTS == NONE) " %book" else ""
                    "n$it $time @${PLACES[it % PLACES.size]} /lane${it % LANES}$paper"
                }
            return night(
                *lines.toTypedArray(),
                dials = listOf("book -7"),
                roads = listOf("gate pier 20", "pier hall 15"),
            )
        }

        private fun clock(minute: Int) = "${SIX + minute / HOUR}:${minute % HOUR}"

        const val NONE = 0
    }
}
