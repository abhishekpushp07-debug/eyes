package studio.media.bench

import studio.media.bench.LayerPcm.Companion.HOP
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.min

/** All that is wanted of the two rooms, only the newest counts. The [turn] tells one run from the next. */
internal data class PairOrder(
    val run: Boolean = false,
    val turn: Int = 0,
    val hereMs: Long = 0,
    val otherMs: Long = 0,
)

/**
 * Two rooms in turn, each for [TURN] pieces from its own place, and again from the same two places. One mixer brings out both,
 * so none can be louder than the other. A turn lies whole in its recording: a hum that broke within one would tell the player
 * of a cut that is not there. What is shorter than a turn plays once and is quiet for the rest of it.
 *
 * One thread fills. Any thread may set [order] and ask what is [heard].
 */
internal class PairTape(
    private val rooms: List<LayerPcm>,
) {
    @Volatile
    var order: PairOrder = PairOrder()

    private val mix = LayerMix(listOf(BenchSide.MIDDLE), LayerPcm.RATE)
    private val seam = Seam(ONE)
    private var turn = NOTHING
    private var part = NOTHING
    private var room = NOTHING
    private var flow = NOWHERE
    private var tail = NOTHING
    private val turns = IntArray(KEPT)

    @Volatile
    private var written = NOTHING

    /** Puts the next 20 ms into [out], or nothing when it rests and the ear has heard all of it. */
    fun fill(out: ByteBuffer): TapeStep {
        val want = order
        if (want.turn != turn) part = NOTHING
        turn = want.turn
        if (want.run || flow != NOWHERE) tail = TAIL.inc()
        if (tail == NOTHING) return TapeStep.REST
        tail--
        play(want, out)
        return TapeStep.SOUND
    }

    private fun play(
        want: PairOrder,
        out: ByteBuffer,
    ) {
        val now = part / TURN % rooms.size
        val pcm = rooms[now]
        val at = place(pcm, if (now == NOTHING) want.hereMs else want.otherMs)
        val end = at + TWO * HOP
        val plays = want.run && pcm.ready >= min(end, pcm.frames)
        val next = if (plays && end <= pcm.frames) at else NOWHERE
        mix.mix(seam.piece(rooms[room], flow, pcm, next), out)
        flow = if (next == NOWHERE) NOWHERE else next + HOP
        room = now
        turns[written % KEPT] = if (plays) now else NOWHERE
        written++
        if (plays) part++
    }

    /** Behind the last piece of a turn one more must lie, for its way out. */
    private fun place(
        pcm: LayerPcm,
        fromMs: Long,
    ): Int {
        val from = min((fromMs * LayerPcm.RATE / SECOND_MS / HOP).toInt(), pcm.frames / HOP - TURN - ONE)
        return (max(from, NOTHING) + part % TURN) * HOP
    }

    /** Which of the rooms the ear has after [played] frames have left the phone. */
    fun heard(played: Long): Int? {
        val piece = min(played / HOP, written.dec().toLong()).toInt()
        return if (piece < NOTHING) null else turns[piece % KEPT].takeIf { it != NOWHERE }
    }

    companion object {
        /** Two seconds in pieces of 20 ms. */
        const val TURN: Int = 100
        private const val SECOND_MS = 1_000
        private const val KEPT = 64
        private const val NOTHING = 0
        private const val ONE = 1
        private const val TWO = 2
    }
}
