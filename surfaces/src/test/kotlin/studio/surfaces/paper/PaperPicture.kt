@file:Suppress("MagicNumber") // Rows, columns and their first pixel.

package studio.surfaces.paper

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup.LayoutParams
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.IntSize
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import studio.ui.kit.StudioTheme
import java.time.Duration

/** The pixels of [content] after it has come to rest, and after [play] on its view. */
internal fun pixels(
    size: IntSize,
    play: (View) -> Unit = {},
    content: @Composable () -> Unit,
): Bitmap =
    Robolectric.buildActivity(ComponentActivity::class.java).setup().use { owner ->
        val view = ComposeView(owner.get())
        // The window would measure at its own size in between.
        owner.get().setContentView(view, LayoutParams(size.width, size.height))
        view.setContent { StudioTheme(dark = false, reduceMotion = true, content = content) }
        // The second round draws what the first one measured. It is a new frame, and a frame comes only when time goes by.
        repeat(2) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(FRAME))
            view.measure(
                MeasureSpec.makeMeasureSpec(size.width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(size.height, MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, size.width, size.height)
        }
        play(view)
        Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

/** Every place where this picture is not the [other] one, row by row. */
internal fun Bitmap.changes(other: Bitmap): List<Offset> =
    (0 until height).flatMap { y ->
        (0 until width).filter { getPixel(it, y) != other.getPixel(it, y) }.map { Offset(it.toFloat(), y.toFloat()) }
    }

internal fun List<Offset>.tall(): Float = last().y - first().y

private const val FRAME = 32L
