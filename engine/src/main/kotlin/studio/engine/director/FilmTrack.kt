package studio.engine.director

import studio.script.model.story.VideoCall.Piece
import kotlin.math.abs

/**
 * The time of a filmed call. The picture never waits for the story and the story never jumps in the picture: her answer
 * begins where the waiting face ends a pass, and the player's own line is as long as it takes to get there.
 * Without film, or while nobody knows the length of a clip, every wait stays what it was.
 */
internal class FilmTrack {
    private var face: Piece? = null
    private var spoken: Piece? = null

    // Inside the spoken piece, else inside the passes of the face. Negative while the piece before still ends.
    private var place = ZERO_MS

    /** A new mood comes to her face when she has said what she is saying, or when the pass of the old one is over. */
    fun show(piece: Piece) {
        val left = left()
        when {
            !piece.loop -> place = if (left <= LEAD_MS) -left else ZERO_MS
            piece != face && spoken == null -> place = -left
        }
        if (piece.loop) face = piece else spoken = piece
    }

    fun elapse(ms: Long) {
        place += ms
        // Words that nobody measured are over when the next piece says so.
        val length = spoken?.lengthMs?.takeIf { it > ZERO_MS } ?: return
        if (place < length) return
        place -= length
        spoken = null
    }

    /** The share of one caption in the piece that carries it. */
    fun caption(
        naturalMs: Long,
        allMs: Long,
    ): Long {
        val length = spoken?.lengthMs ?: ZERO_MS
        return if (length > ZERO_MS && allMs > ZERO_MS) naturalMs * length / allMs else naturalMs
    }

    /** The joint closest to the wait that would be natural, a moment early: words are read before lips are. */
    fun joint(naturalMs: Long): Long {
        val first = left()
        if (first <= ZERO_MS) return naturalMs
        val pass = face?.lengthMs ?: ZERO_MS
        val earliest = naturalMs * SHORTEST_PERCENT / PERCENT
        val joints = generateSequence(first) { if (pass > ZERO_MS) it + pass else null }
        val late = joints.firstOrNull { it >= naturalMs } ?: if (first >= earliest) first else return naturalMs
        val early = late - pass
        val best = if (early >= maxOf(earliest, first) && abs(naturalMs - early) < late - naturalMs) early else late
        return (best - LEAD_MS).coerceAtLeast(ZERO_MS)
    }

    /** Until the piece on the screen ends, or the face ends its pass. 0 when nothing is on it, or nobody knows. */
    private fun left(): Long {
        val length = (spoken ?: face)?.lengthMs?.takeIf { it > ZERO_MS } ?: return ZERO_MS
        // Nobody gives way before he has begun: a face that is still to come has its first pass ahead.
        return if (spoken != null || place < ZERO_MS) length - place else length - place % length
    }

    companion object {
        const val LEAD_MS = 100L
        private const val SHORTEST_PERCENT = 60
        private const val PERCENT = 100
    }
}
