package studio.engine

import studio.engine.director.FilmTrack
import studio.kernel.AssetId
import studio.script.model.story.VideoCall
import kotlin.test.Test
import kotlin.test.assertEquals

/** The face waits in passes of two seconds. Her first piece lasts five, and carries two captions. */
internal class FilmTrackTest {
    private val face = VideoCall.Piece(FACE, AssetId("waits"), loop = true, PASS_MS)
    private val hello = VideoCall.Piece(HELLO, AssetId("hello"), loop = false, HELLO_MS)

    @Test
    fun captionsShareTheLengthOfTheirPiece() {
        val film = FilmTrack()
        film.show(hello)
        assertEquals(HELLO_MS / FIFTHS * FOUR, film.caption(LONG_LINE_MS, LONG_LINE_MS + SHORT_LINE_MS))
        assertEquals(HELLO_MS / FIFTHS, film.caption(SHORT_LINE_MS, LONG_LINE_MS + SHORT_LINE_MS))
    }

    /** Two joints are 1,300 and 3,300 ms away. A line may be cut by a third and is never talked over at once. */
    @Test
    fun herAnswerBeginsOnTheJointClosestToTheLine() {
        val film = waiting()
        film.elapse(HELLO_MS + PASS_MS - NEAR_MS)
        assertEquals(NEAR_MS, film.jointFrom(A_LINE_MS))
        assertEquals(NEAR_MS + PASS_MS, film.jointFrom(THE_LONGEST_LINE_MS))
        assertEquals(NEAR_MS + PASS_MS, film.jointFrom(A_LONGER_LINE_MS))
    }

    @Test
    fun noJointIsMissedInALongCall() {
        val film = waiting()
        repeat(MANY) { film.elapse(ODD_MS) }
        val left = PASS_MS - (MANY * ODD_MS - HELLO_MS) % PASS_MS
        assertEquals(ZERO, (film.jointFrom(PASS_MS) - left) % PASS_MS)
        film.elapse(film.joint(PASS_MS))
        film.show(hello)
        // The piece starts at the joint and not at its caption, so its own end is still exact.
        assertEquals(HELLO_MS + FilmTrack.LEAD_MS, film.jointFrom(HELLO_MS))
    }

    @Test
    fun whoeverHurriesGetsACutAndTheTimeOfTheNewPiece() {
        val film = waiting()
        film.elapse(NEAR_MS)
        film.show(hello)
        assertEquals(HELLO_MS, film.jointFrom(HELLO_MS))
    }

    @Test
    fun aNewMoodWaitsUntilSheHasSpoken() {
        val film = waiting()
        film.elapse(HELLO_MS - NEAR_MS)
        film.show(face.copy(lengthMs = OTHER_PASS_MS))
        assertEquals(NEAR_MS, film.jointFrom(NEAR_MS))
        film.elapse(NEAR_MS)
        assertEquals(OTHER_PASS_MS, film.jointFrom(OTHER_PASS_MS))
    }

    @Test
    fun withoutFilmOrLengthNothingChanges() {
        val film = FilmTrack()
        assertEquals(NEAR_MS, film.joint(NEAR_MS))
        film.show(face.copy(lengthMs = ZERO))
        film.show(hello.copy(lengthMs = ZERO))
        film.elapse(ODD_MS)
        assertEquals(NEAR_MS, film.joint(NEAR_MS))
        assertEquals(LONG_LINE_MS, film.caption(LONG_LINE_MS, LONG_LINE_MS))
    }

    /** Where the picture changes. The caption comes a moment before. */
    private fun FilmTrack.jointFrom(naturalMs: Long) = joint(naturalMs) + FilmTrack.LEAD_MS

    private fun waiting() =
        FilmTrack().apply {
            show(face)
            show(hello)
        }

    private companion object {
        const val ZERO = 0L
        const val FACE = 1
        const val HELLO = 2
        const val PASS_MS = 2_000L
        const val OTHER_PASS_MS = 900L
        const val HELLO_MS = 5_000L
        const val NEAR_MS = 1_300L
        const val LONG_LINE_MS = 3_200L
        const val SHORT_LINE_MS = 800L
        const val FIFTHS = 5
        const val FOUR = 4
        const val MANY = 1_000
        const val ODD_MS = 1_237L
        const val A_LINE_MS = 1_500L
        const val A_LONGER_LINE_MS = 2_400L
        const val THE_LONGEST_LINE_MS = 2_900L
    }
}
