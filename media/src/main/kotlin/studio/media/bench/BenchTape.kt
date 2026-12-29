package studio.media.bench

import studio.media.audio.SILENT
import studio.media.bench.LayerPcm.Companion.HOP
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class TapeStep { SOUND, REST, END }

/**
 * Plays by one rule. Every 20 ms it asks where the sound should come from next. If that is where the last piece stopped, it
 * goes on; if not, the old place fades out while the new one fades in. A seek, half speed, a dragging finger, a start and a
 * stop are all this one change of place, so none of them can click.
 *
 * One thread fills. Any thread may set [order] and ask for [placeMs].
 */
internal class BenchTape(
    private val pcm: LayerPcm,
    private val mix: LayerMix,
) {
    @Volatile
    var order: BenchOrder = BenchOrder()

    private val old = ShortArray(HOP * pcm.channels)
    private val new = ShortArray(HOP * pcm.channels)
    private val piece = ByteBuffer.allocateDirect(HOP * pcm.channels * Short.SIZE_BYTES).order(ByteOrder.nativeOrder())
    private val rise = FloatArray(HOP) { sin((it + HALF) / HOP * PI * HALF).let { edge -> edge * edge }.toFloat() }
    private val fit = PieceFit(pcm, mix)
    private var jumped = NOTHING
    private var place = NOTHING
    private var flow = NOWHERE
    private var still = NOTHING
    private var breath = NOTHING
    private var tail = NOTHING

    private val starts = IntArray(KEPT)
    private val steps = IntArray(KEPT)
    private val jumps = IntArray(KEPT)

    @Volatile
    private var written = NOTHING

    /** Puts the next 20 ms into [out], or nothing when the tape rests or has ended and the ear has heard all of it. */
    fun fill(out: ByteBuffer): TapeStep {
        val want = order
        obey(want.jump)
        val step = if (flow != NOWHERE || (want.sounding && !over(want))) TapeStep.SOUND else idle(want)
        if (step != TapeStep.SOUND) return step
        if (flow == NOWHERE) mix.settle()
        val next = if (over(want)) NOWHERE else next(want)
        blend(next)
        mix.mix(piece, out)
        flow = if (next == NOWHERE) NOWHERE else next + HOP
        advance(if (next == NOWHERE) NOTHING else pace(want))
        return step
    }

    /** Some silence follows every sound, to push it out of the phone. */
    private fun idle(want: BenchOrder): TapeStep {
        if (tail == NOTHING) return if (want.sounding) TapeStep.END else TapeStep.REST
        tail--
        return TapeStep.SOUND
    }

    private fun over(want: BenchOrder) = want.under == null && want.round == null && place >= pcm.frames

    private fun pace(want: BenchOrder) = if (want.under != null) NOTHING else HOP / (if (want.slow) TWO else ONE)

    private fun obey(jump: BenchJump) {
        if (jump.turn == jumped) return
        jumped = jump.turn
        place = frame(jump.toMs)
        breath = NOTHING
        still = NOTHING
    }

    /** The place the ear is at after [played] frames have left the phone. A jump that is not heard yet is already shown. */
    fun placeMs(played: Long): Long {
        val jump = order.jump
        val block = min(played / HOP, written.dec().toLong()).toInt()
        val at = block % KEPT
        if (block < NOTHING || jumps[at] != jump.turn) return jump.toMs
        val part = min(played - block.toLong() * HOP, HOP.toLong())
        return (starts[at] + steps[at] * part / HOP) * SECOND_MS / LayerPcm.RATE
    }

    private fun advance(step: Int) {
        val at = written % KEPT
        starts[at] = place
        steps[at] = step
        jumps[at] = jumped
        written++
        place += step
        if (flow != NOWHERE) tail = TAIL
    }

    /** Where the next piece comes from. A finger may leave the round, the tape may not. */
    private fun next(want: BenchOrder): Int {
        val under = want.under
        val round = if (under == null) want.round else null
        val first = if (round == null) NOTHING else frame(round.first)
        // The last piece of a round needs one more behind it to fade out.
        val last = if (round == null) pcm.frames else frame(round.last.inc()) - TWO * HOP
        val silent = if (under != null) rests(frame(under)) else !want.run || breathes(first, last)
        if (silent || !decoded()) return NOWHERE
        return if (pace(want) == HOP) place else fit.near(place, flow, first, last)
    }

    private fun decoded() = pcm.ready >= min(pcm.frames, place + AHEAD * HOP)

    /** A finger that rests lets the sound ring for a moment, so that a slow drag does not stutter. Then it is quiet. */
    private fun rests(under: Int): Boolean {
        still = if (under == place) still.inc() else NOTHING
        place = under
        return still > HOLD
    }

    /** At the end of a round a breath, or the ear would take the seam for a cut. From elsewhere it starts at once. */
    private fun breathes(
        first: Int,
        last: Int,
    ): Boolean {
        if (place !in first..last) {
            breath = if (place in last..last + TWO * HOP) BREATH else NOTHING
            place = first
        }
        return breath > NOTHING && breath-- > NOTHING
    }

    private fun blend(next: Int) {
        val on = next == flow
        if (flow == NOWHERE) old.fill(NOTHING.toShort()) else pcm.read(flow, old)
        if (next == NOWHERE) {
            new.fill(NOTHING.toShort())
        } else if (!on) {
            pcm.read(next, new)
        }
        piece.clear()
        for (at in old.indices) {
            val from = old[at].toInt()
            piece.putShort(
                if (on) old[at] else (from + ((new[at] - from) * rise[at / pcm.channels]).roundToInt()).toShort(),
            )
        }
        piece.flip()
    }

    /** All places lie on the 20 ms of the picture. */
    private fun frame(ms: Long): Int = (ms * PIECES_A_SECOND / SECOND_MS).toInt() * HOP

    private companion object {
        const val HALF = 0.5
        const val PIECES_A_SECOND = 50
        const val SECOND_MS = 1_000
        const val KEPT = 64

        /** Pieces that must be there before one is played: itself, its way out and the reach of [PieceFit]. */
        const val AHEAD = 3
        const val HOLD = 6
        const val BREATH = 12

        /** 100 ms, more than the phone keeps on its way to the ear. */
        const val TAIL = 5
    }
}

/**
 * Finds near a wanted place the piece that goes on best from where the last one stopped. So half speed and a slow finger keep
 * the pitch of a voice and the hum of a room, weighed as the faders stand. All channels move together.
 */
private class PieceFit(
    private val pcm: LayerPcm,
    private val mix: LayerMix,
) {
    private val piece = ShortArray(HOP * pcm.channels)
    private val pieces = ShortArray(TWO * HOP * pcm.channels)
    private val before = FloatArray(HOP / STRIDE)
    private val around = FloatArray(TWO * HOP / STRIDE)

    fun near(
        place: Int,
        flow: Int,
        first: Int,
        last: Int,
    ): Int {
        if (flow == NOWHERE) return place
        val from = max(first, place - REACH)
        read(flow, piece, before)
        read(from, pieces, around)
        var best = (place - from) / STRIDE
        var least = apart(best)
        for (shift in NOTHING..(min(last, place + REACH) - from) / STRIDE) {
            val apart = apart(shift)
            if (apart < least) {
                least = apart
                best = shift
            }
        }
        return from + best * STRIDE
    }

    private fun apart(shift: Int): Float {
        var sum = SILENT
        for (at in before.indices) sum += abs(before[at] - around[shift + at])
        return sum
    }

    private fun read(
        from: Int,
        sound: ShortArray,
        into: FloatArray,
    ) {
        pcm.read(from, sound)
        for (at in into.indices) {
            var sum = SILENT
            for (channel in NOTHING until pcm.channels) {
                sum += sound[at * STRIDE * pcm.channels + channel] * mix.loud(channel)
            }
            into[at] = sum
        }
    }

    private companion object {
        /** Half a piece each way: together one whole swing of the lowest hum, 50 Hz. */
        const val REACH = HOP / TWO
        const val STRIDE = 4
    }
}

/** No place in the recording: silence. */
private const val NOWHERE = -1
private const val NOTHING = 0
private const val ONE = 1
private const val TWO = 2
