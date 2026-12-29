package studio.media.bench

import studio.media.audio.SILENT
import studio.media.audio.UNITY
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Where a channel of the layered file is heard: one of two speakers, or the middle. */
public enum class BenchSide { LEFT, MIDDLE, RIGHT }

/**
 * The faders and the head, made into sound: one channel of 16-bit frames for each of [sides] in, two out, frame n always as
 * frame n.
 *
 * A gain is the cube of its level, close to the volume keys of the phone, so that the rule for the written sound can count in
 * halves of a level (`Clarity` in :engine). A turned head brings the near side to both ears and takes the far one down and
 * dull. Nothing is delayed: on one loudspeaker two ears add up, and a late copy would cut a hole into the voice.
 *
 * One thread aims, another mixes.
 */
internal class LayerMix(
    private val sides: List<BenchSide>,
    rate: Int,
) {
    private val ramp = rate / RAMPS_A_SECOND
    private val open = UNITY - exp(-TWICE * PI * DULL_HZ / rate).toFloat()
    private val low = FloatArray(sides.size)
    private val step = FloatArray(sides.size * PARTS)

    @Volatile
    private var aim = target(IntArray(sides.size) { FULL.toInt() }, AHEAD)
    private var going = aim
    private val now = aim.copyOf()
    private var left = DONE

    /** [levels] from 0 to 100 for each channel, [turn] from -100, left, to 100, right. Heard within 10 ms of the next frame. */
    fun aim(
        levels: IntArray,
        turn: Int,
    ) {
        aim = target(levels, turn)
    }

    /** For the thread that mixes, after a silence: nobody hears a step there, so nothing glides out of the old levels. */
    fun settle() {
        going = aim
        going.copyInto(now)
        left = DONE
    }

    /** How much of [channel] is heard at this moment. For the thread that mixes. */
    fun loud(channel: Int): Float = now[channel * PARTS + ON_LEFT] + now[channel * PARTS + ON_RIGHT]

    private fun target(
        levels: IntArray,
        turn: Int,
    ): FloatArray {
        val gains = FloatArray(sides.size * PARTS)
        sides.forEachIndexed { channel, side ->
            val toward =
                when (side) {
                    BenchSide.LEFT -> -turn / FULL
                    BenchSide.MIDDLE -> SILENT
                    BenchSide.RIGHT -> turn / FULL
                }.coerceIn(-UNITY, UNITY)
            val near = max(SILENT, toward)
            val away = max(SILENT, -toward)
            val level = (levels[channel] / FULL).coerceIn(SILENT, UNITY) * (UNITY - away)
            val own = level * level * level
            val other = if (side == BenchSide.MIDDLE) own else own * (ACROSS + (UNITY - ACROSS) * near)
            val at = channel * PARTS
            gains[at + ON_LEFT] = if (side == BenchSide.RIGHT) other else own
            gains[at + ON_RIGHT] = if (side == BenchSide.LEFT) other else own
            gains[at + DULL] = min(UNITY, TWICE * away)
        }
        return gains
    }

    /** Takes whole frames from the position of [input] to its limit and puts as many into [output]. */
    fun mix(
        input: ByteBuffer,
        output: ByteBuffer,
    ) {
        if (going !== aim) start()
        while (input.remaining() >= sides.size * Short.SIZE_BYTES) {
            if (left > DONE) glide()
            var onLeft = SILENT
            var onRight = SILENT
            for (channel in sides.indices) {
                val at = channel * PARTS
                val sound = input.getShort().toFloat()
                low[channel] += open * (sound - low[channel]) + BREATH
                val heard = sound + now[at + DULL] * (low[channel] - sound)
                onLeft += heard * now[at + ON_LEFT]
                onRight += heard * now[at + ON_RIGHT]
            }
            output.putShort(soft(onLeft)).putShort(soft(onRight))
        }
    }

    private fun start() {
        going = aim
        left = ramp
        for (part in step.indices) step[part] = (going[part] - now[part]) / ramp
    }

    private fun glide() {
        left--
        for (part in now.indices) now[part] = if (left == DONE) going[part] else now[part] + step[part]
    }

    /** Leaves everything below the knee as it is and bends the rest under full scale. */
    private fun soft(sum: Float): Short {
        val over = abs(sum) - KNEE
        if (over <= SILENT) return sum.roundToInt().toShort()
        val bent = KNEE + ABOVE * over / (over + ABOVE)
        return (if (sum < SILENT) -bent else bent).toInt().toShort()
    }

    private companion object {
        const val RAMPS_A_SECOND = 100
        const val DONE = 0
        const val AHEAD = 0
        const val FULL = 100f
        const val TWICE = 2
        const val PARTS = 3
        const val ON_LEFT = 0
        const val ON_RIGHT = 1
        const val DULL = 2

        /** What the other ear gets of a voice that sits on one side: 6 dB less, as behind a head. */
        const val ACROSS = 0.5f

        /** Above it lie the sounds that make words. */
        const val DULL_HZ = 700

        /** Far below one step of the sound. Without it the filter fades through numbers that make a processor crawl. */
        const val BREATH = 1e-15f
        const val KNEE = 0.8f * Short.MAX_VALUE
        const val ABOVE = Short.MAX_VALUE - KNEE
    }
}
