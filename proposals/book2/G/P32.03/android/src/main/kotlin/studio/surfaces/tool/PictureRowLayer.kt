package studio.surfaces.tool

import android.graphics.Bitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/** One mounted scan and transform. Append the divider after this modifier so it gets first refusal on Main. */
internal fun <L : Any, T : Any> PictureRows<L, T>.pictureRowLayer(
    state: LoupeState,
    picture: Bitmap,
    hit: (Double, Double) -> L?,
    tap: (Offset) -> Unit,
    select: (T) -> Unit,
): Modifier {
    val layer = LoupeLayer(state, picture)
    var held = false
    // Lift clears the cross before calling back. Observe it before Main without taking a second gesture.
    return Modifier.pointerInput(layer) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                held = state.visible
            }
        }
    }.then(layer.attach { point ->
        if (held) longPress(point.x.toDouble(), point.y.toDouble(), hit)?.let(select)
        else tap(point)
    })
}
