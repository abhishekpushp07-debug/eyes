@file:Suppress("MagicNumber") // Rows, columns and their first pixel.

package studio.surfaces.paper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.View.MeasureSpec
import android.widget.FrameLayout.LayoutParams
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames

/**
 * The pixels of [content] after it has come to rest, and after [play] on its view. The frames are sent from here: the
 * window's own clock sent no second one when certain other tests had run before in the same program.
 */
internal fun pixels(
    size: IntSize,
    play: (View) -> Unit = {},
    content: @Composable () -> Unit,
): Bitmap {
    val picture = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
    val frames = ViewFrames()
    frames.mount { view ->
        // The window would measure at its own size in between.
        view.layoutParams = LayoutParams(size.width, size.height)
        view.setContent { StudioTheme(dark = false, reduceMotion = true, content = content) }
        // The second round draws what the first one measured.
        repeat(2) {
            frames.advance(FRAME)
            view.measure(
                MeasureSpec.makeMeasureSpec(size.width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(size.height, MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, size.width, size.height)
        }
        play(view)
        view.draw(Canvas(picture))
    }
    return picture
}

/** Every place where this picture is not the [other] one, row by row. */
internal fun Bitmap.changes(other: Bitmap): List<Offset> =
    (0 until height).flatMap { y ->
        (0 until width).filter { getPixel(it, y) != other.getPixel(it, y) }.map { Offset(it.toFloat(), y.toFloat()) }
    }

internal fun List<Offset>.tall(): Float = last().y - first().y

private const val FRAME = 32L
