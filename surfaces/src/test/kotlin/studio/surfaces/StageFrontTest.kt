package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.surfaces.film.StageFront

@Suppress("MagicNumber") // Frames of a made-up film: twelve to a still.
internal class StageFrontTest {
    private val front = StageFront(Yard.film, 0)

    @Test
    fun thePosterStandsUntilTheFirstPictureIsOnTheScreen() {
        assertEquals(Yard.poster, front.still?.sharp)
        front.look(0, null)
        assertEquals(Yard.poster, front.still?.sharp)
        assertFalse(front.waits && front.still == null)
        repeat(2) {
            front.look(0, 0)
            assertEquals(Yard.poster, front.still?.sharp)
        }
        front.look(0, 0)
        assertNull(front.still)
        assertFalse(front.waits)
    }

    @Test
    fun aJumpShowsTheStillAtOnceAndTheExactPictureWhenItIsThere() {
        val front = settledOn(0)
        front.look(100, 0)
        assertEquals(8, front.still?.cell)
        repeat(50) { front.look(100, 0) }
        assertEquals(8, front.still?.cell)
        assertTrue(front.waits)
        repeat(2) { front.look(100, 100) }
        assertEquals(8, front.still?.cell)
        front.look(100, 100)
        assertNull(front.still)
        assertFalse(front.waits)
    }

    @Test
    fun aStepAndAFilmThatRunsNeverShowAStill() {
        val front = settledOn(119)
        for (frame in listOf(120, 121, 120, 119)) {
            front.look(frame, frame - 1)
            assertNull(front.still)
            assertTrue(front.waits)
        }
        for (frame in 119..200) {
            front.look(frame, frame + if (frame % 2 == 0) 2 else -2)
            assertNull(front.still)
        }
    }

    /** What comes four frames late is still sharper than any still of the strip. Later than that, the still is nearer. */
    @Test
    fun aSlowDragKeepsAPictureThatComesALittleLate() {
        val slow = settledOn(0)
        for (frame in 0..239) {
            slow.look(frame, maxOf(frame - 4, 0))
            assertNull("frame $frame", slow.still)
        }
        assertEquals(5, settledOn(55).apply { look(60, 55) }.still?.cell)
    }

    @Test
    fun aStillThatIsHardlyNearerDoesNotTakeThePlaceOfAPicture() {
        val front = settledOn(129)
        front.look(124, 129)
        assertNull("four frames beside it instead of five", front.still)
        front.look(122, 129)
        assertEquals("two frames beside it instead of seven", 10, front.still?.cell)
    }

    @Test
    fun aPictureTwoFramesBesideItIsGoodEnoughToFollowAStill() {
        val front = StageFront(Yard.film, 120)
        repeat(3) { front.look(120, 122) }
        assertNull(front.still)
        assertTrue("the exact one is still on its way", front.waits)
    }

    @Test
    fun onlyAPictureThatStaysTakesThePlaceOfAStill() {
        val front = settledOn(0)
        front.look(100, 0)
        repeat(2) { front.look(100, 100) }
        front.look(100, 0)
        repeat(2) {
            front.look(100, 100)
            assertEquals(8, front.still?.cell)
        }
        front.look(100, 100)
        assertNull(front.still)
    }

    /** Behind the picture in the window and just as far before the next still, with a finger that shakes by a frame. */
    @Test
    fun aRestingFingerNeverMakesThePictureJumpBackAndForth() {
        for (shown in 0..239) {
            for (rests in 0..238) {
                val changes =
                    maxOf(changes(StageFront(Yard.film, rests), rests, shown), changes(settledOn(shown), rests, shown))
                assertTrue("picture $shown, finger $rests: $changes changes", changes <= 2)
            }
        }
    }

    /** The window has shown this picture long enough. */
    private fun settledOn(frame: Int) = StageFront(Yard.film, frame).apply { repeat(4) { look(frame, frame) } }

    private fun changes(
        front: StageFront,
        rests: Int,
        shown: Int,
    ): Int {
        front.look(rests, shown)
        val seen =
            List(12) { turn ->
                front.look(rests + turn % 2, shown)
                front.still
            }
        return seen.zipWithNext().count { (before, after) -> before != after }
    }

    @Test
    fun aMomentTheStoryKnowsHasItsOwnPictureAndKeepsIt() {
        front.look(149, null)
        assertEquals(null to 12, front.still?.run { sharp to cell })
        front.look(150, null)
        assertEquals(Yard.close, front.still?.sharp)
        for (frame in listOf(149, 150, 170, 171)) {
            front.look(frame, null)
            assertEquals(Yard.close, front.still?.sharp)
        }
        front.look(172, null)
        assertNull(front.still?.sharp)
        front.look(171, null)
        assertNull(front.still?.sharp)
    }

    @Test
    fun withoutADecoderItIsAlwaysTheStillOfTheFrame() {
        for (frame in 0 until Yard.film.size.frames) {
            val front = StageFront(Yard.film, frame)
            repeat(5) { front.look(frame, null) }
            assertEquals(frame / 12, front.still?.cell)
        }
    }
}
