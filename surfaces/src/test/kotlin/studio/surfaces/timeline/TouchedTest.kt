package studio.surfaces.timeline

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TouchedTest {
    @Test
    fun aLoneKnotIsFoundByAWholeFingerAndOneOnAStayOnlyWhereItLies() {
        val strands = strands("a 21:00-22:00", "b 21:30", "c 22:30")
        assertEquals(listOf("b"), strands.knotted(strands.y("21:30") + BEAD))
        assertEquals(listOf("a"), strands.knotted(strands.y("21:30") + TWENTY))
        assertEquals(listOf("c"), strands.knotted(strands.y("22:30") + TWENTY))
        assertEquals(Touched.Empty, strands.touch(strands.y("22:30") + FINGER))
    }

    @Test
    fun whereTheThreadPartsItIsTheSplitAndTheNearerContradictionCounts() {
        val strands = strands("a 21:00-22:00 @gate", "b 21:20 @pier", "c 21:22 @pier")
        val split = strands.lane.splits.single()
        assertEquals("b", strands.second(split.from))
        assertEquals("c", strands.second(split.to))
        assertEquals("b", strands.second(split.start))
        assertEquals("c", strands.second(split.end))
    }

    @Test
    fun wordsAreTouchedWhereTheyStandAndNotWhereTheNextOnesWould() {
        val strands = strands("a 21:00", "b 22:00")

        fun words(y: Double) = strands.spoken(strands.lane, emptyList(), strands.y("21:00") + y)
        assertEquals(listOf("a"), (words(TWENTY) as Touched.Knotted).names())
        assertEquals(Touched.Empty, words(FINGER - TWENTY))
    }

    @Test
    fun whatSpeaksAlreadyKeepsItsWordsAndTwoSilentOnesNeverSpeakOverEachOther() {
        val strands = strands("a 21:00 @gate", "b 21:00 @pier", "c 21:10", "d 21:12", "e 21:14")
        val lane = strands.lane
        val (a, b, c, d) = lane.lane.things
        assertSame(lane.captions, strands.speaking(lane, listOf(a, b)), "both names stay")
        val asked = strands.speaking(lane, listOf(c, d)).map(Caption::y).sorted()
        assertTrue(strands.y("21:10") in asked)
        assertTrue(asked.zipWithNext { above, below -> below - above }.all { it >= WORDS }, "$asked")
    }

    private val Strands.lane get() = lanes.single()

    private fun Strands.touch(y: Double) = touched(lane, y)

    private fun Strands.y(time: String) = height(minuteOf(time).minutes)

    private fun Strands.knotted(y: Double) = (touch(y) as Touched.Knotted).names()

    private fun Touched.Knotted.names() = things.map { it.note.words }

    private fun Strands.second(y: Double) = (touch(y) as Touched.Both).second.note.words

    private fun strands(vararg lines: String) = Strands(NightPlan(night(*lines)), SCALE, WordRoom(WORDS, WORDS))

    private companion object {
        const val SCALE = 3.0
        const val WORDS = 36.0
        const val TWENTY = 20.0
    }
}
