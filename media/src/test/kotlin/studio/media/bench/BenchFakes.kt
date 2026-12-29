@file:Suppress("MagicNumber")

package studio.media.bench

import studio.media.bench.LayerPcm.Companion.HOP
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files

internal const val RATE = LayerPcm.RATE

/** A recording of [lengthMs] in a real file, of which the decoder has done [doneMs]. */
internal fun pcm(
    lengthMs: Int,
    channels: Int,
    doneMs: Int = lengthMs,
    sound: (frame: Int, channel: Int) -> Int,
): LayerPcm {
    val pcm = LayerPcm(channels, lengthMs * (RATE / 1_000))
    val dir = Files.createTempDirectory("bench").toFile()
    pcm.open(dir)
    check(dir.delete()) { "Something stayed behind" }
    pcm.decode(doneMs, sound)
    return pcm
}

/** Goes on where the last call stopped. */
internal fun LayerPcm.decode(
    toMs: Int,
    sound: (frame: Int, channel: Int) -> Int,
) {
    val from = ready
    val count = (toMs * (RATE / 1_000) - from) * channels
    val data = ByteBuffer.allocateDirect(count * 2).order(ByteOrder.nativeOrder())
    repeat(count) { data.putShort(sound(from + it / channels, it % channels).toShort()) }
    data.flip()
    append(data)
}

/** The phone without a phone: a real tape, a loudspeaker that is [LAG] pieces behind, and a clock that the test turns. */
internal class FakeTransport(
    pcm: LayerPcm,
    sides: List<BenchSide>,
) : BenchTransport {
    private val out = ByteBuffer.allocateDirect(HOP * 4).order(ByteOrder.nativeOrder())
    private val mix = LayerMix(sides, RATE)
    val tape = BenchTape(pcm, mix)
    var gain = 0f
    var closes = 0
    var broken = false
    var end: (BenchOrder) -> Unit = {}
    var fail: () -> Unit = {}
    private var pieces = 0
    private var played = 0L
    private var parked: BenchOrder? = null

    override val positionMs: Long get() = tape.placeMs(played)

    override fun start(
        onEnd: (BenchOrder) -> Unit,
        onFail: () -> Unit,
    ) {
        end = onEnd
        fail = onFail
        if (broken) onFail()
    }

    override fun order(next: BenchOrder) {
        tape.order = next
    }

    override fun mix(
        levels: IntArray,
        turn: Int,
    ) = mix.aim(levels, turn)

    override fun volume(gain: Float) {
        this.gain = gain
    }

    override fun close() {
        closes++
    }

    /** What the left ear gets in [ms], silence included. */
    fun run(ms: Int): List<Int> = List(ms / 20) { piece() }.flatten().map { (it * gain).toInt() }

    private fun piece(): List<Int> {
        val order = tape.order
        out.clear()
        if (order === parked || closes > 0) {
            played = minOf(played + HOP, pieces * HOP.toLong())
            return List(HOP) { 0 }
        }
        val step = tape.fill(out)
        if (step == TapeStep.SOUND) pieces++ else parked = order
        played = if (step == TapeStep.SOUND) maxOf(played, (pieces - LAG) * HOP.toLong()) else pieces * HOP.toLong()
        if (step == TapeStep.END) end(order)
        out.flip()
        return List(HOP) { if (step == TapeStep.SOUND) out.getShort(it * 4).toInt() else 0 }
    }

    companion object {
        const val LAG = 4
    }
}

/** The rule of `TitleSound.lease`: the newest wins, the one before hears of it once, and nothing speaks while it may not. */
internal class FakeSlot {
    var allowed = true
    private var owner: Lease? = null
    val free get() = owner == null

    fun lease(
        silence: () -> Unit,
        volume: (Float) -> Unit,
    ): AutoCloseable? {
        end()
        if (!allowed) return null
        volume(1f)
        return Lease(silence, volume).also { owner = it }
    }

    fun volume(gain: Float) {
        owner?.volume(gain)
    }

    /** A call, a lock, a pulled plug, or a note that begins. */
    fun end() = owner?.also { owner = null }?.silence?.invoke()

    private inner class Lease(
        val silence: () -> Unit,
        val volume: (Float) -> Unit,
    ) : AutoCloseable {
        override fun close() {
            if (owner === this) owner = null
        }
    }
}

/** By name, because the classes of Android do not know the memory counter of the desktop. */
internal fun allocated(): Long {
    val threads = Class.forName("java.lang.management.ManagementFactory").getMethod("getThreadMXBean").invoke(null)
    val count = Class.forName("com.sun.management.ThreadMXBean").getMethod("getCurrentThreadAllocatedBytes")
    return count.invoke(threads) as Long
}

/** What each command must leave behind, whatever came before or after it. */
internal data class Model(
    val run: Boolean = false,
    val slow: Boolean = false,
    val round: LongRange? = null,
    val under: Long? = null,
    val place: Long = 0,
) {
    /** 200 ms were made and 80 of them are still on their way to the ear. */
    fun after200Ms(): Long {
        val from = if (run && round != null && place !in round) round.first else place
        return under ?: (
            from +
                if (!run) {
                    0
                } else if (slow) {
                    60
                } else {
                    120
                }
        )
    }
}
