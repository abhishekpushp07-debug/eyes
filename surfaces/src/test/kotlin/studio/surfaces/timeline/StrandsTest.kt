package studio.surfaces.timeline

import org.junit.Test
import studio.kernel.Rng
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StrandsTest {
    @Test
    fun noTwoWordsOverlapAndNoneThatHadRoomGoesAwayAgain() {
        val plan = NightPlan(crowd(EVENING))
        var before = emptySet<Thing>()
        for (scale in listOf(FAR, MIDDLE, CLOSE)) {
            val strand = plan.at(scale)
            val room = strand.captions.zipWithNext { a, b -> b.y - a.y }
            assertTrue(room.all { it >= WORDS }, "$scale: ${room.min()}")
            val now = strand.captions.map(Caption::thing).toSet()
            assertTrue(now.containsAll(before) && now.size > before.size)
            before = now
        }
        val minutes =
            plan.lanes
                .single()
                .things
                .distinctBy(Thing::from)
        assertEquals(minutes.size, plan.at(CLOSEST).captions.size, "from close by everything has its words")
    }

    @Test
    fun aSilenceIsBareAtEveryZoomWhereItCanBeSeen() {
        val plan = NightPlan(night("a 21:00", "b 21:02", "c 21:21", "d 21:40", "e 21:41-22:30", "f 23:00"))
        var scale = SEEN / SILENCE
        while (scale <= CLOSEST) {
            val strand = plan.at(scale)
            val bare = strand.bares.first { it.gap.minutes == SILENCE && it.gap.after.source != it.gap.before.source }
            assertTrue(bare.to - bare.from >= SEEN - NEAR)
            assertTrue(strand.strokes.none { it.to > bare.from + NEAR && it.from < bare.to - NEAR }, "ink at $scale")
            val covered = strand.knots.sumOf { it.over(bare) }
            assertTrue(covered < (bare.to - bare.from) * MOST, "$covered at $scale")
            scale *= FINE
        }
        assertEquals(NONE, plan.at(SEEN / SILENCE * LITTLE_LESS).bares.count { it.gap.minutes == SILENCE })
    }

    @Test
    fun twoThingsThatTouchShareOneKnotUntilTheViewComesCloser() {
        val plan = NightPlan(night("a 21:00", "b 21:02", "c 21:30-21:31", "d 21:31"))
        assertEquals(listOf("a b", "c d"), plan.at(ONE).knotWords())
        assertEquals(listOf("a", "b", "d"), plan.at(CLOSE).knotWords())
        val far = plan.at(ONE).strokes.filter { it.from < it.to }
        assertEquals(listOf(null, null), far.map { it.thing }, "a short stay is a knot from afar")
        val stay = plan.at(CLOSE).strokes.single { it.thing != null }
        assertEquals(CLOSE, stay.to - stay.from, NEAR)
    }

    @Test
    fun peopleBeingQuietIsAThinStrokeAndNothingHangsBeyondTheEnds() {
        val strand = NightPlan(night("a 21:00", "b 21:04", "c 21:30")).at(CLOSE)
        assertEquals(y("21:04"), strand.strokes.first().to, NEAR)
        assertEquals(listOf(y("21:04") to y("21:30")), strand.bares.map { it.from to it.to })
    }

    @Test
    fun aSplitRunsWhereBothHoldTheThread() {
        val plan = NightPlan(night("a 21:00-22:00 @gate", "b 21:30-21:45 @pier", "c 22:30 @gate"))
        val split = plan.at(CLOSE).splits.single()
        assertEquals(y("21:30"), split.from, NEAR)
        assertEquals(y("21:45"), split.to, NEAR)
        val stay = plan.at(CLOSE).strokes.filter { it.thing?.note?.words == "a" }
        assertEquals(listOf(split.start, split.end), listOf(stay.first().to, stay.last().from))
    }

    @Test
    fun twoPapersOfOneMinuteHangSideBySideWithBothNames() {
        val plan = NightPlan(night("a 21:00 @gate", "b 21:30 @gate", "c 21:30 @pier", "d 21:50 @gate"))
        val strand = plan.at(CLOSE)
        val split = strand.splits.single()
        assertEquals(split.from, split.to)
        val leans = strand.knots.filter { it.from == split.from }.map(Knot::lean)
        assertEquals(listOf(Side.FIRST.lean, Side.SECOND.lean), leans)
        val both = strand.captions.single { it.other != null }
        assertEquals(listOf("gate", "pier"), listOf(both.thing, both.other).map { it?.note?.place })
        assertTrue(split.above <= PARTING && split.above > NEAR)
    }

    @Test
    fun aWayTooFastSplitsABareThread() {
        val night = night("a 21:00 @gate", "b 21:20 @pier", roads = listOf("gate pier 40"))
        val strand = NightPlan(night).at(CLOSE)
        assertTrue(strand.splits.single().bare)
        assertEquals(y("21:20"), strand.bares.single().to)
    }

    @Test
    fun aSilenceInsideALongSplitStaysBare() {
        val lines = arrayOf("a 21:00 @gate", "b 21:00 @pier", "c 21:30 @gate", "d 21:32 @pier")
        val split = NightPlan(night(*lines, roads = listOf("gate pier 40"))).at(CLOSE).splits.single()
        assertEquals(listOf(y("21:00") to y("21:30")), split.silent.map { it.from to it.to })
        assertTrue(!split.bare && split.to > split.silent.last().to)
    }

    @Test
    fun aClockSetRightMovesItsThingsAndLeavesAGhost() {
        val night = night("a 21:00", "b 21:27 %book", dials = listOf("book -7"))
        assertEquals(emptyList(), NightPlan(night).at(CLOSE).ghosts)
        val right = NightPlan(night, setOf("book")).at(CLOSE)
        assertEquals(listOf(y("21:27")), right.ghosts.map(Ghost::y))
        assertEquals(y("21:20"), right.knots.last().from, NEAR)
    }

    @Test
    fun threeHundredThingsAreLaidInTwoMilliseconds() {
        val night = crowd(THREE_HUNDRED)
        val rounds =
            List(ROUNDS + ROUNDS) {
                val start = System.nanoTime()
                val strand = NightPlan(night).at(MIDDLE)
                (System.nanoTime() - start).also { assertTrue(strand.knots.isNotEmpty()) }
            }
        // The best round, because a busy computer can only make a round longer.
        val best = rounds.drop(ROUNDS).min() / NANOS
        assertTrue(best <= BUDGET, "$best ms")
    }

    @Test
    fun aTouchBringsTheWordsOfItsKnotForwardAndLettingGoBringsTheOthersBack() {
        val plan = NightPlan(night("a 21:00", "b 21:20", "c 21:22", "d 21:50"))
        val strands = Strands(plan, MIDDLE, WordRoom(WORDS, LINE))
        val strand = strands.lanes.first()

        fun words(held: List<Thing>) = strands.speaking(strand, held).map { it.thing.note.words }.sorted()
        val silent = strand.lane.things.filter { thing -> strand.captions.none { it.thing === thing } }
        assertEquals(listOf("b"), silent.map { it.note.words })
        assertEquals(listOf("a", "b", "d"), words(silent))
        assertEquals(listOf("a", "c", "d"), words(emptyList()))
        assertEquals(listOf("a", "c", "d"), words(strand.lane.things.take(SINGLE)), "who speaks already moves nobody")
    }

    private fun NightPlan.at(scale: Double) = Strands(this, scale, WordRoom(WORDS, LINE)).lanes.first()

    private fun Strand.knotWords() = knots.map { knot -> knot.things.joinToString(" ") { it.note.words } }

    private fun Knot.over(bare: Bare): Double =
        maxOf(START, minOf(to + below, bare.to) - maxOf(from - above, bare.from))

    private fun crowd(size: Int): Night {
        var rng = Rng(SEED)
        val lines =
            List(size) {
                val (minute, next) = rng.nextInt(DAY)
                val (kind, last) = next.nextInt(PLACES.size)
                rng = last
                "n$it ${minute / HOUR}:${minute % HOUR} ${PLACES[kind]}"
            }
        return night(*lines.toTypedArray())
    }

    private fun y(time: String): Double = (minuteOf(time) - minuteOf("21:00")) * CLOSE

    private companion object {
        const val SEED = 67L
        const val EVENING = 40
        const val THREE_HUNDRED = 300
        const val DAY = 1_440
        const val HOUR = 60
        const val WORDS = 36.0
        const val LINE = 20.0
        const val FAR = 0.45
        const val ONE = 1.0
        const val MIDDLE = 3.0
        const val CLOSE = 12.0
        const val CLOSEST = 1_000.0
        const val SILENCE = 19
        const val FINE = 1.07
        const val LITTLE_LESS = 0.99
        const val MOST = 0.7
        const val START = 0.0
        const val NONE = 0
        const val SINGLE = 1
        const val NEAR = 0.000_1
        const val ROUNDS = 50
        const val NANOS = 1_000_000.0
        const val BUDGET = 2.0
        val PLACES = listOf("@gate", "@pier", "@hall")
    }
}
