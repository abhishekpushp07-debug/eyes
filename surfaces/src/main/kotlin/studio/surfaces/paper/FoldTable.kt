package studio.surfaces.paper

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import studio.script.model.story.PaperSize

/** The envelope on the table, the creases that are turned, and whether the packet has been pushed in, when the page opens. */
@Immutable
internal class FoldOpening(
    val envelope: String? = null,
    val pose: FoldPose = FoldPose(),
    val pushed: Boolean = false,
)

/** The letter in the hand and the envelope below it. All lengths are millimetres of real paper. */
@Stable
internal class FoldTable(
    val sheet: FoldedSheet,
    opened: FoldOpening = FoldOpening(),
    laid: PaperSize? = null,
) {
    var pose by mutableStateOf(opened.pose)
        private set
    var envelope by mutableStateOf(laid)
        private set
    private val turns = sheet.creases.associateWith { Animatable(if (it in opened.pose.turned) OVER else OPEN) }
    private val slide = Animatable(if (opened.pushed) stop() else OUT)

    val slot: PacketSlot? get() = envelope?.let { sheet.slot(pose, it) }

    /** How far the packet has been pushed towards the envelope and into it. */
    val pushed: Float get() = slide.value

    /** It has met the bottom of the envelope, or its mouth when it is too wide. */
    val stopped: Boolean get() = envelope != null && pushed >= stop()

    fun turn(crease: Crease): Float = turns.getValue(crease).value

    suspend fun lay(next: PaperSize) {
        if (next == envelope) return
        slide.snapTo(OUT)
        envelope = next
    }

    suspend fun fold(
        crease: Crease,
        milliseconds: Int,
    ) {
        slide.snapTo(OUT)
        pose = pose.tap(crease)
        turns.getValue(crease).animateTo(if (crease in pose.turned) OVER else OPEN, tween(milliseconds))
    }

    suspend fun push(by: Float) = slide.snapTo((pushed + by).coerceIn(OUT, stop()))

    suspend fun slideIn(milliseconds: Int) {
        slide.animateTo(stop(), tween(milliseconds))
    }

    /** A packet that never reached the mouth was only lifted. */
    suspend fun release(milliseconds: Int) {
        if (pushed < AIR && !stopped) slide.animateTo(OUT, tween(milliseconds))
    }

    /** The height of the packet as it stands before the envelope. */
    fun height(): Int = sheet.packet(pose).let { if (slot?.lying == true) it.width else it.height }

    private fun stop(): Float {
        val now = slot ?: return OUT
        return if (now.wide > NOTHING) AIR.toFloat() else (AIR + height() - now.tall).toFloat()
    }

    companion object {
        /** Whether the packet was pushed in, and the numbers of its turned creases. A crease the sheet has no more is left out. */
        fun saver(
            sheet: FoldedSheet,
            laid: PaperSize?,
        ): Saver<FoldTable, Any> =
            listSaver(
                { table -> listOf(table.stopped) + table.pose.turned.map(sheet.creases::indexOf) },
                { kept ->
                    val turned = kept.mapNotNull { (it as? Int)?.let(sheet.creases::getOrNull) }
                    FoldTable(sheet, FoldOpening(pose = FoldPose(turned.toSet()), pushed = true in kept), laid)
                },
            )

        /** The packet waits this far above the mouth. */
        const val AIR = 10
        private const val NOTHING = 0
        private const val OUT = 0f
        private const val OPEN = 0f
        private const val OVER = 1f
    }
}
