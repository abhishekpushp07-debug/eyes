package studio.engine

import studio.engine.director.FilmTrack
import studio.kernel.AssetId
import studio.script.model.story.VideoCall
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a real reel does to the arithmetic: a clip nobody measured, no face at all, a mood in the middle of a wait. */
internal class FilmEdgeTest {
    private val face = VideoCall.Piece(FACE, AssetId("waits"), loop = true, PASS_MS)
    private val smile = VideoCall.Piece(SMILE, AssetId("smiles"), loop = true, OTHER_PASS_MS)
    private val words = VideoCall.Piece(WORDS, AssetId("hello"), loop = false, WORDS_MS)

    private fun film(vararg shown: VideoCall.Piece) = FilmTrack().apply { shown.forEach(::show) }

    @Test
    fun wordsNobodyMeasuredLeaveEveryWaitAlone() {
        val film = film(face, words.copy(lengthMs = UNKNOWN))
        assertEquals(LINE_MS, film.joint(LINE_MS))
        film.elapse(ODD_MS)
        assertEquals(LINE_MS, film.joint(LINE_MS), "Nobody knows where the face is after them")
        film.show(face)
        film.elapse(ODD_MS)
        assertEquals(LINE_MS, film.joint(LINE_MS))
        film.show(words)
        assertEquals(WORDS_MS - FilmTrack.LEAD_MS, film.joint(LINE_MS), "The next measured piece brings the time back")
    }

    @Test
    fun withoutAWaitingFaceHisLineIsNotCutShort() {
        for (shown in listOf(film(words), film(face.copy(lengthMs = UNKNOWN), words))) {
            shown.elapse(WORDS_MS - ODD_MS)
            assertEquals(LINE_MS, shown.joint(LINE_MS), "Nothing follows her words that he could meet")
            assertEquals(ODD_MS - FilmTrack.LEAD_MS, shown.joint(ODD_MS))
            assertEquals(ODD_MS - FilmTrack.LEAD_MS, shown.joint(ODD_MS + FilmTrack.LEAD_MS), "Near enough")
        }
    }

    @Test
    fun aFaceThatIsAlreadyThereDoesNotBeginAgain() {
        val film = film(face)
        film.elapse(ODD_MS)
        film.show(face)
        assertEquals(PASS_MS - ODD_MS - FilmTrack.LEAD_MS, film.joint(PASS_MS - ODD_MS))
    }

    /** The old face ends its pass, then the new one needs a whole pass of its own. */
    @Test
    fun aMoodInTheMiddleOfAWaitComesWithTheNextPass() {
        val film = film(face)
        film.elapse(ODD_MS)
        film.show(smile)
        val first = PASS_MS - ODD_MS + OTHER_PASS_MS
        assertEquals(first - FilmTrack.LEAD_MS, film.joint(first))
        assertEquals(first - FilmTrack.LEAD_MS, film.joint(first - OTHER_PASS_MS), "The new face has only just come")
        film.elapse(first)
        assertEquals(OTHER_PASS_MS - FilmTrack.LEAD_MS, film.joint(OTHER_PASS_MS))
    }

    private companion object {
        const val FACE = 1
        const val WORDS = 2
        const val SMILE = 3
        const val UNKNOWN = 0L
        const val PASS_MS = 2_000L
        const val OTHER_PASS_MS = 900L
        const val WORDS_MS = 5_000L
        const val LINE_MS = 3_000L
        const val ODD_MS = 700L
    }
}
