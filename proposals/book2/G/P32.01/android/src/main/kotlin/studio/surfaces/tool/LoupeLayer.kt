package studio.surfaces.tool

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.toSize
import kotlin.math.abs

/** One immutable picture and transform per mounted layer. Only drawing observes motion. */
internal class LoupeLayer(
    private val state: LoupeState,
    private val picture: Bitmap,
    private val shader: Boolean = true,
) {
    init {
        require(abs(state.sourceSize.width - picture.width) < 0.5f)
        require(abs(state.sourceSize.height - picture.height) < 0.5f)
    }

    private var cross by mutableStateOf(Offset.Unspecified)

    /** Replace the frame's tap detector. The callback selects a normalized image point only. */
    fun attach(select: (Offset) -> Unit): Modifier =
        Modifier.pointerInput(this, select) {
            awaitEachGesture {
                try {
                    val selected = state.normalized(track())
                    if (selected != Offset.Unspecified) select(selected)
                } finally {
                    state.cancel()
                    cross = Offset.Unspecified
                }
            }
        }.graphicsLayer().drawWithCache {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val sample = if (shader) BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) else null
            val matrix = Matrix()
            val rect = RectF()
            val circle = Path()
            onDrawWithContent {
                drawContent()
                if (cross == Offset.Unspecified || state.viewport != size) return@onDrawWithContent
                val canvas = drawContext.canvas.nativeCanvas
                val (cx, cy) = state.center
                val scale = state.lensScale
                val origin = state.center - cross * scale
                rect.set(origin.x, origin.y, origin.x + picture.width * scale, origin.y + picture.height * scale)
                circle.rewind()
                circle.addCircle(cx, cy, state.radius, Path.Direction.CW)
                val saved = canvas.save()
                try {
                    canvas.clipPath(circle)
                    canvas.drawColor(Color.BLACK)
                    val clip = canvas.save()
                    canvas.clipRect(rect)
                    if (sample == null) {
                        canvas.drawBitmap(picture, null, rect, paint)
                    } else {
                        matrix.setScale(scale, scale)
                        matrix.postTranslate(origin.x, origin.y)
                        sample.setLocalMatrix(matrix)
                        paint.shader = sample
                        canvas.drawRect(rect, paint)
                        paint.shader = null
                    }
                    canvas.restoreToCount(clip)
                    canvas.drawCross(cx, cy, state.radius / 6f, paint)
                } finally {
                    canvas.restoreToCount(saved)
                }
            }
        }

    private suspend fun AwaitPointerEventScope.track(): Offset {
        val down = awaitFirstDown()
        if (size.toSize() != state.viewport || state.tap(down.position) == Offset.Unspecified) return Offset.Unspecified
        down.consume()
        var last = down.position
        val tap = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            do {
                val change = awaitPointerEvent().changes.singleOrNull() ?: return@withTimeoutOrNull Offset.Unspecified
                if (change.id != down.id || change.isConsumed || size.toSize() != state.viewport ||
                    (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                ) return@withTimeoutOrNull Offset.Unspecified
                last = change.position
                if (!change.pressed) {
                    change.consume()
                    break
                }
                if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.isConsumed }) {
                    return@withTimeoutOrNull Offset.Unspecified
                }
            } while (true)
            state.tap(last)
        }
        if (tap != null) return tap
        state.press(down.position)
        state.drag(last)
        cross = state.focus
        while (true) {
            val change = awaitPointerEvent().changes.singleOrNull() ?: return Offset.Unspecified
            if (change.id != down.id || change.isConsumed || size.toSize() != state.viewport ||
                !change.position.x.isFinite() || !change.position.y.isFinite()
            ) return Offset.Unspecified
            state.drag(change.position)
            change.consume()
            if (!change.pressed) return state.lift()
            cross = state.focus
        }
    }

    private fun Canvas.drawCross(x: Float, y: Float, length: Float, paint: Paint) {
        for (width in 3 downTo 1 step 2) {
            paint.strokeWidth = width.toFloat()
            paint.color = if (width == 1) Color.WHITE else Color.BLACK
            drawLine(x - length, y, x + length, y, paint)
            drawLine(x, y - length, x, y + length, paint)
        }
    }
}
