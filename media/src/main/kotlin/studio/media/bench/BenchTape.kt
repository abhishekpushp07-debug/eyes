package studio.media.bench

import studio.media.audio.SILENT
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** The recording, laid open: 16-bit frames of all channels, filled from the front while it is already being played. */
internal class LayerPcm(
    private val data: ByteBuffer,
    val channels: Int,
    val rate: Int,
) {
    val frames: Int = data.capacity() / (channels * Short.SIZE_BYTES)

    /** So many frames are there. The decoder counts up after it has written. */
    @Volatile
    var ready: Int = NOTHING

    /** Past the end there is silence, so that the last sound can fade. */
    fun sample(
        frame: Int,
        channel: Int,
    ): Int = if (frame < frames) data.getShort((frame * channels + channel) * Short.SIZE_BYTES).toInt() else NOTHING
}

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

    /** Frames in one piece of 20 ms. */
    val hop: Int = pcm.rate / PIECES_A_SECOND
    private val piece = ByteBuffer.allocateDirect(hop * pcm.channels * Short.SIZE_BYTES).order(ByteOrder.nativeOrder())
    private val rise = FloatArray(hop) { sin((it + HALF) / hop * PI * HALF).let { edge -> edge * edge }.toFloat() }
    private val fit = PieceFit(pcm, mix, hop)
    private var jumped = NOTHING
    private var place = NOTHING
    private var flow = NOWHERE
    private var still = NOTHING
    private var breath = NOTHING

    private val starts = IntArray(KEPT)
    private val steps = IntArray(KEPT)
    private val jumps = IntArray(KEPT)

    @Volatile
    private var written = NOTHING

    /** Puts the next 20 ms into [out], or nothing when the tape rests or has ended. */
    fun fill(out: ByteBuffer): TapeStep {
        val want = order
        obey(want.jump)
        if (flow == NOWHERE) {
            if (!want.sounding) return TapeStep.REST
            if (over(want)) return TapeStep.END
            mix.settle()
        }
        val next = if (over(want)) NOWHERE else next(want)
        blend(next)
        mix.mix(piece, out)
        flow = if (next == NOWHERE) NOWHERE else next + hop
        advance(if (next == NOWHERE) NOTHING else pace(want))
        return TapeStep.SOUND
    }

    private fun over(want: BenchOrder) = want.under == null && want.round == null && place >= pcm.frames

    private fun pace(want: BenchOrder) =
        if (want.under != null) {
            NOTHING
        } else if (want.slow) {
            hop / TWO
        } else {
            hop
        }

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
        val block = min(played / hop, written.dec().toLong()).toInt()
        val at = block % KEPT
        if (block < NOTHING || jumps[at] != jump.turn) return jump.toMs
        val part = min(played - block.toLong() * hop, hop.toLong())
        return (starts[at] + steps[at] * part / hop) * SECOND_MS / pcm.rate
    }

    private fun advance(step: Int) {
        val at = written % KEPT
        starts[at] = place
        steps[at] = step
        jumps[at] = jumped
        written++
        place += step
    }

    /** Where the next piece comes from. A finger may leave the round, the tape may not. */
    private fun next(want: BenchOrder): Int {
        val under = want.under
        val round = if (under == null) want.round else null
        val first = if (round == null) NOTHING else frame(round.first)
        // The last piece of a round needs one more behind it to fade out.
        val last = if (round == null) pcm.frames else frame(round.last.inc()) - TWO * hop
        val silent = if (under != null) rests(frame(under)) else !want.run || breathes(first, last)
        if (silent || !decoded()) return NOWHERE
        return if (pace(want) == hop) place else fit.near(place, flow, first, last)
    }

    private fun decoded() = pcm.ready >= min(pcm.frames, place + AHEAD * hop)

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
            breath = if (place in last..last + TWO * hop) BREATH else NOTHING
            place = first
        }
        return breath > NOTHING && breath-- > NOTHING
    }

    private fun blend(next: Int) {
        piece.clear()
        for (at in NOTHING until hop) {
            for (channel in NOTHING until pcm.channels) {
                val old = if (flow == NOWHERE) NOTHING else pcm.sample(flow + at, channel)
                val new = if (next == NOWHERE) NOTHING else pcm.sample(next + at, channel)
                piece.putShort((if (next == flow) new else old + ((new - old) * rise[at]).roundToInt()).toShort())
            }
        }
        piece.flip()
    }

    /** All places lie on the 20 ms of the picture. */
    private fun frame(ms: Long): Int = (ms * PIECES_A_SECOND / SECOND_MS).toInt() * hop

    private companion object {
        const val HALF = 0.5
        const val PIECES_A_SECOND = 50
        const val SECOND_MS = 1_000
        const val KEPT = 64

        /** Pieces that must be there before one is played: itself, its way out and the reach of [PieceFit]. */
        const val AHEAD = 3
        const val HOLD = 6
        const val BREATH = 12
    }
}

/**
 * Finds near a wanted place the piece that goes on best from where the last one stopped. So half speed and a slow finger keep
 * the pitch of a voice and the hum of a room, weighed as the faders stand. All channels move together.
 */
private class PieceFit(
    private val pcm: LayerPcm,
    private val mix: LayerMix,
    hop: Int,
) {
    /** Half a piece each way: one whole swing of the lowest hum, 50 Hz. */
    private val reach = hop / TWO
    private val before = FloatArray(hop / STRIDE)
    private val around = FloatArray((hop + TWO * reach) / STRIDE)

    fun near(
        place: Int,
        flow: Int,
        first: Int,
        last: Int,
    ): Int {
        if (flow == NOWHERE) return place
        val from = max(first, place - reach)
        read(flow, before)
        read(from, around)
        var best = (place - from) / STRIDE
        var least = apart(best)
        for (shift in NOTHING..(min(last, place + reach) - from) / STRIDE) {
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
        into: FloatArray,
    ) {
        for (at in into.indices) {
            var sum = SILENT
            for (channel in NOTHING until pcm.channels) {
                sum +=
                    pcm.sample(from + at * STRIDE, channel) * mix.loud(channel)
            }
            into[at] = sum
        }
    }

    private companion object {
        const val STRIDE = 8
    }
}

/** No place in the recording: silence. */
private const val NOWHERE = -1
private const val NOTHING = 0
private const val TWO = 2
