package studio.surfaces.paper

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import studio.script.model.story.PaperBox
import studio.ui.phone.shell.writtenList

/** One place of a trait on its sheet. */
internal class Spot(
    val trait: String,
    val index: Int,
    val box: PaperBox,
)

/** How a sheet lies in its window: as wide as the window at first, then as large as two fingers make it. Lengths are pixels. */
@Stable
internal class SheetPose {
    var scale by mutableFloatStateOf(FITS)
        private set
    var at by mutableStateOf(Offset.Zero)
        private set

    /** The corner of the window on the screen. */
    var corner = Offset.Zero
    private var window = Size.Zero
    private var ratio = FITS

    /** The eyes rest on the middle of the window, so what lies there stays there when the phone is turned. */
    fun lie(
        window: Size,
        ratio: Float,
    ) {
        val old = this.window
        val turned = old.width > START && old.width != window.width
        val moved = if (turned) window.center - (old.center - at) * (window.width / old.width) else at
        this.window = window
        this.ratio = ratio
        keep(moved)
    }

    /** What lies between the fingers stays between them. */
    fun move(
        centre: Offset,
        pan: Offset,
        zoom: Float,
    ) {
        val next = (scale * zoom).coerceIn(FITS, LARGEST)
        val moved = centre - (centre - at) * (next / scale) + pan
        scale = next
        keep(moved)
    }

    /** Where a place of the sheet is seen in the window. */
    fun box(place: PaperBox): Rect {
        val wide = window.width * scale
        val tall = wide / ratio
        val corner = at + Offset((place.x * wide).toFloat(), (place.y * tall).toFloat())
        return Rect(corner, Size((place.width * wide).toFloat(), (place.height * tall).toFloat()))
    }

    /**
     * The place under the finger, or the nearest one within its [reach]. Boxes of neighbours overlap: there the trait that is
     * waited for comes first, then the one whose middle is nearest.
     */
    fun nearest(
        finger: Offset,
        spots: List<Spot>,
        reach: Float,
        awaited: String?,
    ): Spot? =
        spots
            .map { it to box(it.box) }
            .filter { (_, box) -> box.away(finger) <= reach }
            .minWithOrNull(
                compareBy(
                    { (_, box) -> box.away(finger) },
                    { (spot, _) -> spot.trait != awaited },
                    { (_, box) -> (box.center - finger).getDistance() },
                ),
            )?.first

    /** The sheet never leaves its window. One that is smaller lies in the middle. */
    private fun keep(to: Offset) {
        val wide = window.width * scale
        at = Offset(kept(to.x, wide, window.width), kept(to.y, wide / ratio, window.height))
    }

    companion object {
        private const val FITS = 1f
        private const val LARGEST = 5f

        /**
         * A page that was brought closer is still close when he comes back. The window it lay in is kept beside it, so that the
         * middle stays the middle on a phone that was turned meanwhile.
         */
        val Saver =
            writtenList<SheetPose>({ it.run { listOf(scale, at.x, at.y, window.width, window.height) } }) { kept ->
                val lay = kept.filterIsInstance<Float>().filter(Float::isFinite)
                if (lay.size == kept.size && lay.size == LAY) lay.pose() else null
            }
        private const val LAY = 5

        private fun List<Float>.pose(): SheetPose {
            val (scale, x, y, width, height) = this
            return SheetPose().also {
                it.scale = scale.coerceIn(FITS, LARGEST)
                it.at = Offset(x, y)
                it.window = Size(width.coerceAtLeast(START), height.coerceAtLeast(START))
            }
        }
    }
}

private fun kept(
    to: Float,
    length: Float,
    room: Float,
): Float = if (length <= room) (room - length) * HALF else to.coerceIn(room - length, START)

internal fun Rect.away(finger: Offset): Float =
    (finger - Offset(finger.x.coerceIn(left, right), finger.y.coerceIn(top, bottom))).getDistance()

private const val START = 0f
private const val HALF = 0.5f
