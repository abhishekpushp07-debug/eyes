package studio.surfaces.paper

import androidx.compose.runtime.Immutable
import studio.script.model.story.PaperBox
import studio.script.model.story.PaperFolds
import studio.script.model.story.PaperPoint
import studio.script.model.story.PaperSize
import kotlin.math.abs
import kotlin.math.roundToInt

/** One crease of the sheet, counted from the top or from the left. */
@Immutable
internal data class Crease(
    val across: Boolean,
    val index: Int,
)

/** The creases that are turned over now. Paper folded in any order ends as the same packet, so no order is kept. */
@Immutable
internal data class FoldPose(
    val turned: Set<Crease> = emptySet(),
) {
    fun tap(crease: Crease): FoldPose = FoldPose(if (crease in turned) turned - crease else turned + crease)
}

/** How a packet meets an envelope on its better side, with the millimetres that are too many each way. */
@Immutable
internal data class PacketSlot(
    val lying: Boolean,
    val wide: Int,
    val tall: Int,
) {
    val excess: Int get() = maxOf(wide, tall)
    val goesIn: Boolean get() = excess == NONE

    private companion object {
        const val NONE = 0
    }
}

/** A sheet and its creases. The panel in the middle of the open sheet never leaves the table, all others turn over it. */
internal class FoldedSheet(
    val size: PaperSize,
    private val folds: PaperFolds,
) {
    val creases: List<Crease> =
        folds.across.indices.map { Crease(true, it) } + folds.down.indices.map { Crease(false, it) }

    /** Where the crease lies, as a part of the open sheet. */
    fun at(crease: Crease): Double = (if (crease.across) folds.across else folds.down)[crease.index]

    fun packet(pose: FoldPose): PaperSize = PaperFolds(pose.places(true), pose.places(false)).folded(size)

    /** The part of the table that the folded sheet covers, measured on the open sheet. */
    fun place(pose: FoldPose): PaperBox {
        val across = pose.covered(false)
        val down = pose.covered(true)
        return PaperBox(across.first(), down.first(), across.last() - across.first(), down.last() - down.first())
    }

    /** The crease a finger means. Of two creases on top of each other it is the outer one, which has to open first. */
    fun nearest(
        pose: FoldPose,
        touch: PaperPoint,
    ): Crease =
        creases.minWith(
            compareBy(
                { crease ->
                    val finger = if (crease.across) touch.y else touch.x
                    val length = if (crease.across) size.height else size.width
                    (abs(pose.seen(crease.across, at(crease)) - finger) * length).roundToInt()
                },
                { crease -> -abs(at(crease) - MIDDLE) },
            ),
        )

    fun slot(
        pose: FoldPose,
        envelope: PaperSize,
    ): PacketSlot {
        val packet = packet(pose)
        val ways =
            listOf(false, true).map { lying ->
                val wide = if (lying) packet.height else packet.width
                val tall = if (lying) packet.width else packet.height
                PacketSlot(lying, tooMuch(wide, envelope.width), tooMuch(tall, envelope.height))
            }
        return ways.minBy(PacketSlot::excess)
    }

    private fun tooMuch(
        paper: Int,
        envelope: Int,
    ): Int = (paper + PaperSize.SPARE_MM - envelope).coerceAtLeast(NOTHING)

    private fun FoldPose.places(across: Boolean): List<Double> =
        turned.filter { it.across == across }.map(::at).sorted()

    private fun FoldPose.covered(across: Boolean): List<Double> =
        (places(across) + START + END).map { seen(across, it) }.sorted()

    /** Where a line of the open sheet lies now: every turned crease between it and the middle has thrown it over. */
    private fun FoldPose.seen(
        across: Boolean,
        line: Double,
    ): Double {
        val turned = places(across)
        val passed =
            if (line > MIDDLE) {
                turned.filter { it > MIDDLE && it < line }.asReversed()
            } else {
                turned.filter { it <= MIDDLE && it > line }
            }
        return passed.fold(line) { place, crease -> crease + (crease - place) }
    }

    companion object {
        const val MIDDLE = 0.5
        private const val NOTHING = 0
        private const val START = 0.0
        private const val END = 1.0
    }
}
