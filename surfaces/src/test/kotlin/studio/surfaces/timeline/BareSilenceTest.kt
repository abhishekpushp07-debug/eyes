package studio.surfaces.timeline

import org.junit.Test
import studio.kernel.Rng
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Ink covers at most three tenths of a silence at each end, whatever it belongs to and wherever it stands. */
class BareSilenceTest {
    @Test
    fun inManyNightsEverySilenceThatCanBeSeenKeepsMostOfItsLength() {
        var seen = NOBODY
        for (seed in ALONE..LAST_NIGHT) {
            val plan = NightPlan(anyNight(seed))
            for (scale in ZOOMS) {
                val strand = plan.at(scale)
                for (bare in strand.bares) {
                    seen++
                    assertTrue(
                        strand.bareShare(bare) >= MOST - NEAR,
                        "night $seed at $scale: ${strand.bareShare(bare)}",
                    )
                }
                val apart = strand.splits.zipWithNext { a, b -> b.start - a.end }
                assertTrue(apart.all { it >= -NEAR }, "night $seed at $scale: two splits cross")
            }
        }
        assertTrue(seen > ENOUGH, "$seen silences")
    }

    @Test
    fun whatStandsAMinuteAwayFromASilenceLeavesItBareToo() {
        val nights =
            listOf(
                night("a 21:00-22:00", "c 22:19"),
                night("a 21:00-22:00", "b 21:59", "c 22:19"),
                night("a 21:00 @gate", "b 21:19-21:40 @gate", "c 21:20 @pier"),
                night("a 21:00-21:46 @gate", "b 21:30-21:45 @pier", "c 22:05 @gate"),
            )
        for (night in nights) {
            for (scale in ZOOMS) {
                val strand = NightPlan(night).at(scale)
                assertTrue(strand.bares.all { strand.bareShare(it) >= MOST - NEAR }, "$scale: ${strand.bareShares()}")
            }
        }
    }

    @Test
    fun onlyWhatReachesASilenceIsCutShort() {
        val strand = NightPlan(night("a 21:00-22:00 @gate", "b 21:20 @pier", "c 21:55 @gate", "d 22:19")).at(ONE)
        val far = strand.knots.first { knot -> knot.things.any { it.note.words == "b" } }
        assertEquals(listOf(BEAD, BEAD), listOf(far.above, far.below))
        assertEquals(PARTING, strand.splits.single().above)
        // Five dp away from the silence, where the bead ends before it gets there.
        val under = NightPlan(night("a 21:00", "b 21:20-22:00", "c 21:30")).at(HALF).knots.last()
        val over = NightPlan(night("a 21:00-21:40", "b 21:30", "c 22:00")).at(HALF).knots.first()
        assertEquals(listOf(BEAD, BEAD), listOf(under.above, over.below))
    }

    @Test
    fun twoSplitsNearEachOtherCloseBetweenThemAndNearerOnesAreOne() {
        val apart = night("a 21:00-22:00 @gate", "b 21:10 @pier", "c 21:14 @pier", "d 21:30 @pier")
        val (first, second) = NightPlan(apart).at(ONE).splits
        assertEquals(first.end, second.start, NEAR)
        assertEquals(TWO, first.pairs.size)
        assertEquals(THREE, NightPlan(apart).at(CLOSE).splits.size)
        val inside = night("a 21:00-22:00 @gate", "b 21:00-21:50 @pier", "c 21:10 @pier", "d 21:40 @pier")
        assertEquals(
            THREE,
            NightPlan(inside)
                .at(CLOSE)
                .splits
                .single()
                .pairs.size,
        )
    }

    @Test
    fun aKnotRightBesideASplitSitsOnItsFork() {
        val lines = arrayOf("a 21:00-22:00 @gate", "b 21:29", "c 21:30 @pier", "d 21:31")
        val above = NightPlan(night(*lines.dropLast(LAST).toTypedArray())).at(ONE)
        assertEquals(above.knots.first().let { it.from - it.above }, above.splits.single().start)
        val below = NightPlan(night(*lines.filter { "b" !in it }.toTypedArray())).at(ONE)
        assertEquals(below.knots.last().let { it.to + it.below }, below.splits.single().end)
    }

    @Test
    fun aFingerOnInkInsideASilenceFindsTheInk() {
        val plan = NightPlan(night("a 21:00-22:00", "b 21:59", "c 22:19"))
        val strands = Strands(plan, ONE, WordRoom(WORDS, LINE))
        val strand = strands.lanes.single()
        val knot = strand.knots.first()
        val edge = knot.to + knot.below
        assertTrue(edge > strand.bares.single().from + NEAR)
        assertTrue(strands.touched(strand, edge) is Touched.Knotted)
        assertTrue(strands.touched(strand, edge + NEAR) is Touched.Silence)
    }

    @Test
    fun aFingerBetweenTheTwoStrandsOfAWayTooFastFindsTheSilence() {
        val plan = NightPlan(night("a 21:00 @gate", "b 21:20 @pier", "c 21:21 @gate", roads = listOf("gate pier 40")))
        val strands = Strands(plan, CLOSE, WordRoom(WORDS, LINE))
        val strand = strands.lanes.single()
        val bare = strand.bares.single()
        assertTrue(strand.splits.any { bare in it.silent })
        assertTrue(strands.touched(strand, (bare.from + bare.to) * HALF) is Touched.Silence)
        assertTrue(strands.touched(strand, bare.to + NEAR) is Touched.Both)
    }

    private fun Strand.bareShares() = bares.map { bareShare(it) }

    /** How much of a silence shows no ink. The two strands of a split may run through it: they are bare there. */
    private fun Strand.bareShare(bare: Bare): Double {
        val ink =
            strokes.map { it.from to it.to } +
                knots.map { it.from - it.above to it.to + it.below } +
                splits.filter { bare !in it.silent }.map { it.start to it.end }
        val covered =
            ink.map { (from, to) -> maxOf(from, bare.from) to minOf(to, bare.to) }.filter {
                it.first <
                    it.second
            }
        val above = covered.filter { it.first == bare.from }.maxOfOrNull { it.second } ?: bare.from
        val below = covered.filter { it.first > bare.from }.minOfOrNull { it.first } ?: bare.to
        return (below - above) / (bare.to - bare.from)
    }

    private fun NightPlan.at(scale: Double) = Strands(this, scale, WordRoom(WORDS, LINE)).lanes.first()

    /** Up to twenty papers between eight and midnight: points and stays, with one of three places or none. */
    private fun anyNight(seed: Long): Night {
        var rng = Rng(seed)

        fun dice(sides: Int): Int = rng.nextInt(sides).let { (value, next) -> value.also { rng = next } }
        val lines =
            List(TWO + dice(PAPERS)) {
                val from = EVENING + dice(HOURS * HOUR)
                val to = from + if (dice(THREE) == NOBODY) dice(HOUR) else NOBODY
                "n$it ${time(from)}-${time(to)} ${PLACES[dice(PLACES.size)]}".trim()
            }
        return night(*lines.toTypedArray(), roads = listOf("gate pier ${dice(HOUR)}", "pier hall ${dice(HOUR)}"))
    }

    private fun time(minute: Int): String = "${minute / HOUR}:${minute % HOUR}"

    private companion object {
        const val LAST_NIGHT = 300L
        val PLACES = listOf("@gate", "@pier", "@hall", "")
        const val MOST = 0.4
        const val ENOUGH = 5_000
        const val EVENING = 1_200
        const val HOUR = 60
        const val HOURS = 4
        const val PAPERS = 19
        const val NOBODY = 0
        const val ALONE = 1L
        const val LAST = 1
        const val TWO = 2
        const val THREE = 3
        const val QUARTER = 0.25
        const val HALF = 0.5
        const val ONE = 1.0
        const val MIDDLE = 3.0
        const val CLOSE = 12.0
        const val WORDS = 36.0
        const val LINE = 20.0
        const val NEAR = 0.000_1
        val ZOOMS = listOf(QUARTER, HALF, ONE, MIDDLE, CLOSE)
    }
}
