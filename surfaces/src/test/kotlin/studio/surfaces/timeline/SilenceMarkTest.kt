package studio.surfaces.timeline

import org.junit.Test
import studio.surfaces.timeline.NightFinger.Does
import studio.surfaces.timeline.NightFinger.Spot
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SilenceMarkTest {
    private val lines =
        arrayOf("a 21:00-21:21", "b 21:40", "c 21:42", "d 22:30 @gate", "e 22:30 @pier", "f 23:00")
    private val plan = NightPlan(night(*lines))

    @Test
    fun aTouchAnywhereInTheSilenceGivesTheSameEnds() {
        for (scale in listOf(FAR, NEAR, CLOSE)) {
            val strands = strands(scale)
            val bare =
                strands.lanes
                    .single()
                    .bares
                    .first()
            var y = bare.from + A_LITTLE
            while (y < bare.to - BEAD) {
                val mark = assertNotNull(strands.finger().press(y).mark, "$y at $scale")
                assertEquals(at("21:21")..at("21:40"), mark.span(SilenceMark.DONE))
                assertEquals(NINETEEN, mark.gap.minutes)
                y += A_LITTLE
            }
        }
    }

    @Test
    fun noTouchOnInkOpensABracket() {
        for (scale in listOf(FAR, NEAR, CLOSE)) {
            val strands = strands(scale)
            val strand = strands.lanes.single()
            val ink =
                strand.strokes.flatMap { listOf(it.from, it.to) } + strand.knots.flatMap { listOf(it.from, it.to) } +
                    strand.splits.flatMap { listOf(it.start, it.from, it.end) }
            assertTrue(ink.all { strands.finger().press(it).mark == null }, "$scale")
            assertNull(strands.finger().press(strand.span.endInclusive + FAR_AWAY).mark)
        }
    }

    @Test
    fun aScrollOpensNothingAndATapKeepsTheBracket() {
        val scroll = strands(NEAR).finger().press(IN_IT)
        assertNotNull(scroll.mark)
        scroll.move(Spot(START, IN_IT + SLOP + A_LITTLE, SOON))
        assertEquals(Does.SCROLLS to null, scroll.does to scroll.mark)
        scroll.move(Spot(START, IN_IT, LATER))
        assertNull(scroll.mark, "a scroll stays a scroll")

        val still = strands(NEAR).finger().press(IN_IT)
        still.move(Spot(START, IN_IT + SLOP, SOON))
        assertNotNull(still.mark)
        assertEquals(Touched.Empty, still.up())
    }

    @Test
    fun aFingerDrawnFromOneEndToTheOtherFindsTheSilenceBetween() {
        val strands = strands(NEAR)
        val finger = strands.finger().press(ON_STAY)
        assertNull(finger.mark)
        finger.move(Spot(START, IN_IT, LATER))
        val mark = assertNotNull(finger.mark)
        finger.move(Spot(START, IN_IT + A_LITTLE, LATER))
        assertTrue(finger.mark === mark, "it does not begin anew while it is over the same silence")
        finger.move(Spot(START, strands.height(at("21:41")), LATER))
        assertTrue(finger.mark === mark, "the end is held while the finger is on ink")
        finger.move(Spot(START, strands.height(at("22:00")), LATER))
        assertEquals(minuteOf("21:42"), finger.mark?.gap?.at)
    }

    @Test
    fun whereTheNightCanMoveASlowThumbMovesItAndOnlyARestOnInkDraws() {
        fun drawn(
            from: Double,
            rest: Double,
        ) = strands(NEAR).finger(moves = true).press(from).also {
            it.move(Spot(START, from + SLOP + A_LITTLE, rest))
            it.move(Spot(START, IN_IT, rest + SOON))
        }
        assertEquals(Does.SCROLLS to null, drawn(ON_STAY, LATER).let { it.does to it.mark })
        assertEquals(Does.MARKS, drawn(ON_STAY, LONG).does)
        assertNotNull(drawn(ON_STAY, LONG).mark)
        val kept = drawn(IN_IT - SLOP, LONG)
        assertEquals(Does.SCROLLS, kept.does)
        assertEquals(NINETEEN, kept.mark?.gap?.minutes, "a number he has read goes with the night")
        for (rest in listOf(SOON, LATER)) assertNull(drawn(IN_IT - SLOP, rest).mark)
    }

    @Test
    fun aFingerThatScrolledTapsNothingAndOneBesideTheThreadsDrawsNothing() {
        val scrolled = strands(NEAR).finger().press(ON_STAY)
        scrolled.move(Spot(START, ON_STAY + SLOP + A_LITTLE, SOON))
        assertEquals(Does.SCROLLS to Touched.Empty, scrolled.does to scrolled.up())

        val beside = strands(NEAR).finger().apply { down(Spot(FAR_AWAY, IN_IT, START)) }
        beside.move(Spot(START, IN_IT, LATER))
        assertEquals(Does.SCROLLS to null, beside.does to beside.mark)
    }

    @Test
    fun anotherSilenceOfTheSameLengthIsAnother() {
        val strands = Strands(NightPlan(night("a 21:00", "b 21:19", "c 21:38")), NEAR, WordRoom(WORDS, WORDS))
        val (first, second) = strands.lanes.single().bares
        val finger = strands.finger().press(first.from + ON_STAY)
        finger.move(Spot(START, second.from + ON_STAY, LATER))
        assertEquals(second.gap, finger.mark?.gap)
    }

    @Test
    fun theNearEndIsBittenFirstAndTheNumberComesLast() {
        val strands = strands(NEAR)
        val mark = assertNotNull(strands.finger().press(strands.height(at("21:25"))).mark)
        assertEquals(mark.at..mark.at, mark.span(START))
        val times = generateSequence(START) { it + A_LITTLE }.takeWhile { it <= SilenceMark.DONE }.toList()
        val first = times.first { mark.bites(it) == ONE }
        val second = times.first { mark.bites(it) == ONE.inc() }
        assertTrue(first < SOON && second == GROWN, "$first $second")
        assertEquals(START, mark.words(second))
        assertEquals(FULL, mark.words(SilenceMark.DONE))
    }

    @Test
    fun aSplitIsTouchedAsTwoThingsAndWordsStandForTheirThing() {
        val strands = strands(NEAR)
        val strand = strands.lanes.single()
        val split = strand.splits.single()
        val both = strands.finger().press(split.from).up() as Touched.Both
        assertEquals(listOf("d", "e"), listOf(both.first.note.words, both.second.note.words))
        assertEquals(both, strands.spoken(strand, emptyList(), split.from))
        val pair = strands.finger().press(strands.height(at("21:41"))).up() as Touched.Knotted
        assertEquals(listOf("b", "c"), pair.things.map { it.note.words })
        assertEquals(pair, strands.spoken(strand, emptyList(), strands.height(at("21:40"))))
    }

    private fun at(time: String) = minuteOf(time).minutes

    private fun strands(scale: Double) = Strands(plan, scale, WordRoom(WORDS, WORDS))

    private fun Strands.finger(moves: Boolean = false) =
        NightFinger(SLOP, moves) { x, y -> if (x == START) touched(lanes.single(), y) else Touched.Empty }

    private fun NightFinger.press(y: Double) = apply { down(Spot(START, y, START)) }

    private companion object {
        const val FAR = 0.45
        const val NEAR = 3.0
        const val CLOSE = 48.0
        const val START = 0.0
        const val ONE = 1
        const val NINETEEN = 19
        const val A_LITTLE = 0.5
        const val FAR_AWAY = 100.0
        const val SLOP = 8.0
        const val ON_STAY = 30.0
        const val IN_IT = 90.0
        const val SOON = 40.0
        const val LATER = 200.0
        const val LONG = 420.0
        const val GROWN = 180.0
        const val WORDS = 36.0
    }
}
