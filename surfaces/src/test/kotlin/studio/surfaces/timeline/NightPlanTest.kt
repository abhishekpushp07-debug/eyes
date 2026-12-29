package studio.surfaces.timeline

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

class NightPlanTest {
    /** The second this phase is made for: the bill was seven minutes fast, and nineteen minutes stand empty. */
    @Test
    fun aClockSetRightOpensTheSilenceAndShowsTheTwoPlaces() {
        val night =
            night("a 20:24 @gate", "b 20:31 @pier %book", "c 20:43 @gate", dials = listOf("book -7"))
        val wrong = NightPlan(night).lanes.single()
        assertEquals(listOf(span("20:24", "20:31"), span("20:31", "20:43")), wrong.quiet())
        assertTrue(wrong.doubles.isEmpty())
        val right = NightPlan(night, setOf("book")).lanes.single()
        assertEquals(listOf(span("20:24", "20:43")), right.quiet())
        val pair = right.doubles.single()
        assertEquals("a" to "b", pair.first.note.words to pair.second.note.words)
        assertEquals(minuteOf("20:24").minutes, pair.from)
    }

    @Test
    fun theWordsFurthestFromAllThatSpeakComeFirst() {
        val lane = NightPlan(night("a 21:00", "b 21:10", "c 21:15", "d 21:40", "e 21:55")).lanes.single()
        assertEquals(listOf(Double.MAX_VALUE, FIVE, FIFTEEN, FIFTEEN, FIFTY_FIVE), lane.room.toList())
    }

    @Test
    fun aThingWithTwoContradictionsIsNamedWithTheFirst() {
        val night = night("a 21:00-22:00 @gate", "b 21:01 @pier", "c 21:50 @hall")
        val lane = NightPlan(night).lanes.single()
        val (a, b, c) = lane.things
        assertSame(b, lane.against[a])
        assertSame(a, lane.against[c])
        val both =
            Strands(NightPlan(night), SMALL, ROOM)
                .lanes
                .single()
                .captions
                .first()
        assertEquals(listOf("gate", "pier"), listOf(both.thing, both.other).map { it?.note?.place })
        assertEquals(Side.SECOND, both.side)
    }

    /** The later thing found room for its words first. The names still stand in the order of the strands. */
    @Test
    fun theNameOfTheFirstStrandStandsAboveWhoeverSpeaks() {
        val plan = NightPlan(night("x 20:00", "a 20:50-21:10 @gate", "b 21:05 @pier"))
        val view = Strands(plan, SMALL, ROOM)
        val (_, first, later) = plan.lanes.single().things
        val names =
            view.lanes
                .single()
                .captions
                .last()
        assertEquals(listOf(first, later), listOf(names.thing, names.other))
        assertEquals(view.height(later.from), names.y, "the words stay at the minute that has room")
        assertEquals(Side.SECOND, names.side)
    }

    @Test
    fun betweenTheStrandsHangsWhatBelongsToNeitherPlace() {
        val lines = arrayOf("a 21:00-22:00 @gate", "b 21:30 @pier", "c 21:30", "d 21:30 @hall", "e 20:50-22:10")
        val plan = NightPlan(night(*lines))
        val strand = Strands(plan, CLOSE, ROOM).lanes.single()
        val split = strand.splits.single()
        val sides = strand.lane.things.associate { it.note.words to split.sideOf(it) }
        val nowhere = Side.MIDDLE
        assertEquals(
            mapOf("a" to Side.FIRST, "b" to Side.SECOND, "c" to nowhere, "d" to nowhere, "e" to nowhere),
            sides,
        )
        val hung = strand.knots.associate { knot -> knot.lean to knot.things.map { it.note.words } }
        assertEquals(mapOf(Side.SECOND.lean to listOf("b"), nowhere.lean to listOf("c", "d")), hung)
        assertEquals(ALONE, strand.strokes.count { it.thing?.note?.words == "e" }, "a stay nowhere runs through")
    }

    @Test
    fun aSecondLineOfWordsNeverReachesTheNextThing() {
        val lane = NightPlan(night("a 21:00", "b 21:15", "c 21:45"))
        val captions = Strands(lane, CLOSE_BY, ROOM).lanes.single().captions
        assertEquals(listOf("a" to false, "b" to false, "c" to true), captions.map { it.thing.note.words to it.tall })
    }

    @Test
    fun aPanLaysNothingAnewAndAnotherSizeOfWordsDoes() {
        val plan = NightPlan(night("a 21:00", "b 21:15"))
        val memory = StrandMemory()
        val first = memory.at(plan, SMALL, ROOM)
        assertSame(first, memory.at(plan, SMALL, ROOM.copy()))
        val larger = memory.at(plan, SMALL, ROOM.copy(caption = ROOM.caption + ROOM.line))
        assertNotSame(first, larger)
        assertNotSame(larger, memory.at(plan, CLOSE, larger.words))
    }

    private fun PlannedLane.quiet() = silences.map { it.gap.at to it.gap.until }

    private fun span(
        from: String,
        to: String,
    ) = minuteOf(from) to minuteOf(to)

    private companion object {
        const val FIVE = 5.0
        const val FIFTEEN = 15.0
        const val FIFTY_FIVE = 55.0
        const val SMALL = 2.0
        const val CLOSE_BY = 2.5
        const val CLOSE = 12.0
        const val ALONE = 1
        const val WORDS = 36.0
        const val LINE = 20.0
        val ROOM = WordRoom(WORDS, LINE)
    }
}
