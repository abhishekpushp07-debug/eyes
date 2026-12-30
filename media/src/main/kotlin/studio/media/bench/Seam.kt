package studio.media.bench

import studio.media.bench.LayerPcm.Companion.HOP
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** No place in the recording: silence. */
internal const val NOWHERE = -1

/** The most pieces on the way to the ear, 120 ms. */
internal const val WAY_PIECES = 6

/** So many pieces of silence follow every sound, to push all of it out of the way. */
internal const val TAIL = WAY_PIECES + 1

internal enum class TapeStep { SOUND, REST, END }

/**
 * The next 20 ms. If they lie where the last piece stopped, the sound goes on; if not, the old place fades out while the new
 * one fades in. Whatever changes the place, it cannot click.
 */
internal class Seam(
    private val channels: Int,
) {
    private val old = ShortArray(HOP * channels)
    private val new = ShortArray(HOP * channels)
    private val piece = ByteBuffer.allocateDirect(HOP * channels * Short.SIZE_BYTES).order(ByteOrder.nativeOrder())
    private val rise = FloatArray(HOP) { sin((it + HALF) / HOP * PI * HALF).let { edge -> edge * edge }.toFloat() }

    /** [flow] is where the last piece stopped in [from], [next] where this one lies in [into]. Good until the next call. */
    fun piece(
        from: LayerPcm,
        flow: Int,
        into: LayerPcm,
        next: Int,
    ): ByteBuffer {
        val on = from === into && next == flow
        from.take(flow, old)
        if (!on) into.take(next, new)
        piece.clear()
        for (at in old.indices) {
            val was = old[at].toInt()
            piece.putShort(if (on) old[at] else (was + ((new[at] - was) * rise[at / channels]).roundToInt()).toShort())
        }
        piece.flip()
        return piece
    }

    private fun LayerPcm.take(
        at: Int,
        into: ShortArray,
    ) = if (at == NOWHERE) into.fill(QUIET) else read(at, into)

    private companion object {
        const val HALF = 0.5
        const val QUIET: Short = 0
    }
}
