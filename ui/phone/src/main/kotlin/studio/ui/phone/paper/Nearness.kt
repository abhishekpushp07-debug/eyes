package studio.ui.phone.paper

import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import studio.ui.phone.media.ZoomState

/** How close a sheet was brought, and how far it was pushed in parts of the sheet. It outlives Back and a phone that is turned. */
internal class Nearness(
    private var scale: Float = WHOLE,
    private var pushed: Offset = Offset.Zero,
) {
    private var zoom: ZoomState? = null

    /** The same sheet in a room of this size, as wide as [ratio] of its height. */
    fun on(
        room: IntSize,
        ratio: Float,
    ): ZoomState {
        look()
        val next = ZoomState(IntSize((room.height * ratio).toInt(), room.height), room)
        val sheet = next.geometry.fitted
        next.onGesture(room.toSize().center, Offset(pushed.x * sheet.x, pushed.y * sheet.y), scale)
        zoom = next
        return next
    }

    /** In a room without any height lies no sheet, and nobody has moved it there. */
    private fun look() {
        val now = zoom?.geometry?.takeIf { it.fitted.x > NONE && it.fitted.y > NONE } ?: return
        scale = now.scale
        pushed = Offset(now.offset.x / now.fitted.x, now.offset.y / now.fitted.y)
    }

    companion object {
        private const val NONE = 0f
        private const val WHOLE = 1f
        private const val PARTS = 3

        /** What another build of the app wrote may be no place at all. Then the sheet lies whole, as on the first day. */
        val Saver: Saver<Nearness, *> =
            Saver<Nearness, Any>({ near ->
                near.look()
                near.run { arrayListOf(scale, pushed.x, pushed.y) }
            }) { kept ->
                val parts = (kept as? List<*>).orEmpty().filterIsInstance<Float>().filter(Float::isFinite)
                if (parts.size == PARTS) {
                    parts.let { (scale, x, y) -> Nearness(scale.coerceAtLeast(WHOLE), Offset(x, y)) }
                } else {
                    null
                }
            }
    }
}
