package studio.media.bench

import studio.kernel.AssetId

/**
 * A recording in layers: [sides] names for each of its five channels where it is heard, and null for one that no layer uses. It
 * may still hold a copy of the channel beside it, so it is never heard.
 */
public data class BenchSound(
    val file: AssetId,
    val lengthMs: Long,
    val sides: List<BenchSide?>,
) {
    internal val used: List<Int> get() = sides.indices.filter { sides[it] != null }
}

/** A place to go to once. The [turn] tells two wishes for the same place apart. */
internal data class BenchJump(
    val turn: Int = 0,
    val toMs: Long = 0,
)

/**
 * All that the finger wants, as one state and not as a row of commands: only the newest counts, so no two of them can meet
 * in a wrong order. [under] is the place under a finger that drags the strip, [round] the span to go round in.
 */
internal data class BenchOrder(
    val run: Boolean = false,
    val slow: Boolean = false,
    val round: LongRange? = null,
    val under: Long? = null,
    val jump: BenchJump = BenchJump(),
) {
    val sounding: Boolean get() = run || under != null
}

/** Makes the orders for one recording heard. Called on the thread of the player, and calls back on it. */
internal interface BenchTransport : AutoCloseable {
    /** The place that the ear is at, not the one that is being prepared. */
    val positionMs: Long

    /** Orders may come before. [onEnd] names the one that ran into the end of the recording: a newer one has not ended. */
    fun start(
        onEnd: (BenchOrder) -> Unit,
        onFail: () -> Unit,
    )

    fun order(next: BenchOrder)

    fun mix(
        levels: IntArray,
        turn: Int,
    )

    /** At once, and [studio.media.audio.SILENT] until it is first called. */
    fun volume(gain: Float)
}
