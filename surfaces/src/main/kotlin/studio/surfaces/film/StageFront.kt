package studio.surfaces.film

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.kernel.AssetId
import studio.script.model.story.FilmDef
import kotlin.math.abs

private const val NONE = 0
private const val SHAKE = 1

/** The surface can be this much ahead of the clock while a film runs. */
private const val CLOSE = 2

/** What nobody sees in passing. */
private const val LOOSE = 4

/** A picture that was handed over is on the screen after so many turns of it. */
private const val HAND_OVER = 2

/** A still of the strip and the frames it shows, or a [sharp] picture that is kept for them. */
internal data class StageStill(
    val cell: Int,
    val sharp: AssetId?,
    private val shows: IntRange,
) {
    fun distance(frame: Int): Int = maxOf(shows.first - frame, frame - shows.last, NONE)
}

/**
 * What stands on a stage: the window's own picture, or the still, whichever is nearer to the frame that is wanted. A
 * finger that rests shakes by a frame, so what stands there already stays until the other is clearly nearer.
 */
internal class StageFront(
    private val film: FilmDef,
    frame: Int,
) {
    /** Null while the window's own picture is seen. */
    var still: StageStill? by mutableStateOf(film.still(frame, null))
        private set

    /** The picture of the wanted frame is on its way. */
    var waits: Boolean = true
        private set
    private var turns = NONE

    fun look(
        frame: Int,
        pictured: Int?,
    ) {
        val standing = still
        val next = film.still(frame, standing)
        val old = pictured?.let { abs(it - frame) } ?: Int.MAX_VALUE
        val near = next.distance(frame)
        if (standing == null) {
            turns = NONE
            still = next.takeIf { old > LOOSE && old - near > CLOSE }
        } else {
            turns = if (old <= maxOf(near, CLOSE)) turns.inc() else NONE
            still = next.takeIf { turns <= HAND_OVER }
        }
        waits = still != null || old != NONE
    }
}

/** What stands for this frame while no decoder shows it. What is [standing] there already is not changed for a shake. */
internal fun FilmDef.still(
    frame: Int,
    standing: StageStill? = null,
): StageStill {
    val strip = stills.strip
    val begins = { cell: Int -> strip.frameOf(cell, size.frames) }
    val stays = standing?.cell?.takeIf { frame in begins(it) - SHAKE until begins(it.inc()) }
    val cell = stays ?: strip.stillAt(frame, size.frames)
    val mark =
        words.seen.firstOrNull {
            val shake = if (it.still == standing?.sharp) SHAKE else NONE
            it.still != null && frame in it.from - shake..it.to + shake
        }
    if (mark != null) return StageStill(cell, mark.still, mark.from..mark.to)
    return StageStill(cell, stills.poster.takeIf { cell == NONE }, begins(cell)..begins(cell))
}
