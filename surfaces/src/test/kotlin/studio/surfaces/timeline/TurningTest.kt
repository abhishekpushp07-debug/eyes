package studio.surfaces.timeline

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** One night with its clock at one time or the other, or between them. */
internal class TurningTest {
    private val view = NightView(NightSamples.clock)
    private val dial = view.night.dials.single()

    @Test
    fun sevenMinutesFastMovesTheMarkAndLeavesItsGhost() {
        val small = NightView(night("row 21:07 %book", dials = listOf("book -7")))
        small.take(small.night.dials.single())
        assertTrue(small.choose(right = true))
        assertTrue(!small.choose(right = true))
        small.turns.lie()
        val lane = Strands(small.plan, A_LOOK, WordRoom(FINGER, FINGER)).lanes.single()
        assertEquals(
            minuteOf("21:00").minutes,
            lane.knots
                .single()
                .things
                .single()
                .from,
        )
        val seven = lane.ghosts.single().y - lane.knots.single().from
        assertEquals(FAST * A_LOOK, seven, CLOSE)
    }

    @Test
    fun onlyTheMarksOfThatPaperMoveAndAPaleTickStaysWhereItPutThem() {
        val before = look()
        val minutes = view.plan.things.map(Thing::from)
        set(right = true)
        val moved = view.plan.things.map { it.from - minutes[it.index] }
        assertEquals(view.night.notes.map { if (it.dial == dial.id) -FAST else STANDS }, moved)
        val ghosts = strands().lanes.flatMap { it.ghosts }
        assertEquals(listOf(strands().height(minuteOf("21:02").minutes)), ghosts.map { it.y })
        assertTrue(look() != before)
        set(right = false)
        assertEquals(before, look())
    }

    /** Drawn small, a short stay is a knot, and it stays the same knot. */
    @Test
    fun whileOneThreadIsTurnedTheOthersStand() {
        for (scale in listOf(A_LOOK, FAR_AWAY)) {
            val before = look(scale)
            view.take(dial)
            view.turns.turn(HALF)
            assertEquals(before.drop(HERS), look(scale).drop(HERS))
            assertTrue(before.first() != look(scale).first())
            set(right = false)
        }
    }

    @Test
    fun eachClockTurnsAloneAndLeavesTheOtherWhereItStands() {
        val small = NightView(night("row 21:02 %gate", "walk 21:40 %book", dials = listOf("gate -7", "book 10")))
        val (gate, book) = small.night.dials
        val said =
            listOf(gate to true, book to true, gate to false).map { (clock, right) ->
                small.take(clock)
                small.choose(right)
                small.turns.lie()
                small.plan.things.map {
                    it.fact.at.clock
                        .format()
                }
            }
        assertEquals(listOf(listOf("20:55", "21:40"), listOf("20:55", "21:50"), listOf("21:02", "21:50")), said)
    }

    @Test
    fun aBracketThatCannotGoAlongIsClosed() {
        val small = NightView(night("tea 20:50", "row 21:00 %book", dials = listOf("book -7")))
        val quiet =
            small.plan.lanes
                .single()
                .silences
                .single()
        small.marks.open(
            SilenceMark(
                small.night.lanes
                    .single()
                    .id,
                quiet,
                quiet.after.to + A_MINUTE,
            ),
        )
        small.take(small.night.dials.single())
        assertNull(small.marks.silence)
    }

    /** He has known it since an earlier episode, so there is no sentence to show. */
    @Test
    fun aClockWithoutASentenceShowsNone() {
        view.marks.tell(dial.copy(told = ""))
        assertTrue(view.marks.holding.isEmpty)
        view.marks.tell(dial)
        assertEquals(dial, view.marks.holding.dial)
    }

    @Test
    fun thingsThatStillFallLieInTheirPlacesOnceHeTakesTheClock() {
        view.arrive { true }
        assertNotNull(view.arrival)
        view.take(dial)
        assertNull(view.arrival)
    }

    @Test
    fun theRingOfAStayGoesWithIt() {
        val small = NightView(night("row 21:07-21:40 %book", dials = listOf("book -7")))
        small.take(small.night.dials.single())
        small.turns.turn(HALF)
        val now = Strands(small.plan, A_LOOK, WordRoom(FINGER, FINGER))
        val lane = small.hung(now, now.lanes.single(), START).strand
        val stay = lane.strokes.single { it.thing != null }
        val ring = checkNotNull(now.inkOf(lane, small.turns.now(small.plan.things.single())))
        assertEquals(now.height(minuteOf("21:07").minutes) - FAST * HALF * A_LOOK, stay.from, CLOSE)
        assertEquals(stay.from, ring.from, CLOSE)
        assertEquals(stay.to, ring.to, CLOSE)
    }

    @Test
    fun whatHeHoldsStaysInHisHandAndItsSlipSaysTheTrueTime() {
        view.marks.take(view.plan.things.single { it.note.dial == dial.id })
        view.take(dial)
        view.turns.turn(HALF)
        val now = strands()
        val hung = view.hung(now, now.lanes.first(), START).strand
        val knot = hung.knots.single { knot -> knot.things.any { it.note.dial == dial.id } }
        val ring =
            now.inkOf(
                hung,
                view.turns.now(
                    view.marks.holding.things
                        .single(),
                ),
            )
        assertEquals(knot.from - knot.above, checkNotNull(ring).from)
        set(right = true)
        val held =
            view.marks.holding.things
                .single()
        assertEquals(listOf("21:02 on paper", "Really 20:55"), view.night.slip(held).time)
        assertNotNull(strands().inkOf(strands().lanes.first(), held))
    }

    private fun set(right: Boolean) {
        view.take(dial)
        view.choose(right)
        view.turns.lie()
    }

    private fun strands(scale: Double = A_LOOK) = Strands(view.plan, scale, WordRoom(FINGER, FINGER))

    /** Everything that is drawn of the threads in this frame, thread by thread. */
    private fun look(scale: Double = A_LOOK): List<List<Any>> {
        val strands = strands(scale)
        return strands.lanes.map { lane ->
            val (now, captions) = view.hung(strands, lane, START).let { it.strand to it.captions }
            listOf(
                now.span,
                now.knots.map { knot ->
                    listOf(fine(knot.from), fine(knot.to), knot.lean, knot.things.map { it.index })
                },
                now.strokes.sortedBy { it.from }.map { listOf(fine(it.from), fine(it.to), it.ink) },
                now.splits.map { listOf(it.start, it.end, it.open) },
                captions.map { listOf(fine(it.y), it.thing.index, it.minute, it.ink) },
                now.ghosts.map { it.y },
            )
        }
    }

    /** To a hundredth of a dp. */
    private fun fine(y: Double): Long = Math.round(y / CLOSE)

    private companion object {
        const val HERS = 1
        const val FAST = 7.0
        const val STANDS = 0.0
        const val START = 0.0
        const val A_MINUTE = 1.0
        const val A_LOOK = 2.0
        const val FAR_AWAY = 1.2
        const val HALF = 0.5
        const val CLOSE = 0.01
    }
}
