package studio.surfaces.compare

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Region
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.floatOrNull
import kotlin.math.min

/** The same contour is used for display in development and for hit testing at every zoom. */
internal class Place(
    val id: String,
    val label: String,
    val path: Path,
) {
    @Suppress("DEPRECATION")
    private val bounds = RectF().also { path.computeBounds(it, true) }
    val center = ImagePoint(bounds.centerX() / WIDTH, bounds.centerY() / HEIGHT)
    private val region = Region().apply { setPath(path, Region(ORIGIN, ORIGIN, WIDTH, HEIGHT)) }

    fun contains(point: ImagePoint): Boolean = region.contains((point.x * WIDTH).toInt(), (point.y * HEIGHT).toInt())
}

internal fun JsonObject.places(): List<Place> =
    (this["regions"] as? JsonArray).orEmpty().mapNotNull { entry ->
        val row = entry as? JsonObject ?: return@mapNotNull null
        val values = (row["coords"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.floatOrNull }
        val outline = outline(row.label("shape"), values) ?: return@mapNotNull null
        val id = row.label("id")
        Place(id, row.label("altLabel").ifBlank { id }, outline)
    }

private fun List<Float>.isPolygon(): Boolean = size >= POLYGON && size % PAIR == ORIGIN

private fun Path.polygon(values: List<Float>) {
    moveTo(values.first() * WIDTH, values[SECOND] * HEIGHT)
    for (i in PAIR until values.size step PAIR) lineTo(values[i] * WIDTH, values[i.inc()] * HEIGHT)
    close()
}

private fun outline(
    shape: String,
    values: List<Float>,
): Path? {
    if (values.size < CIRCLE) return null
    val x = values.first() * WIDTH
    val y = values[SECOND] * HEIGHT
    val path = Path()
    when {
        shape == "circle" && values.size == CIRCLE -> {
            path.addCircle(x, y, values.last() * min(WIDTH, HEIGHT), Path.Direction.CW)
        }

        shape == "polygon" && values.isPolygon() -> {
            path.polygon(values)
        }

        (shape == "rect" || shape.isEmpty()) && values.size == RECT -> {
            path.addRect(x, y, x + values[PAIR] * WIDTH, y + values.last() * HEIGHT, Path.Direction.CW)
        }

        else -> {
            return null
        }
    }
    return path
}

internal fun reviewImage(
    name: String,
    outlines: List<Place>,
): ImageBitmap {
    val image = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(image)
    canvas.drawColor(Color.rgb(SLATE, BLUE, INK))
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = TEXT
            textAlign = Paint.Align.CENTER
            strokeWidth = STROKE
        }
    canvas.drawText(name, WIDTH / HALF, FOOTER, paint)
    for (place in outlines) {
        paint.style = Paint.Style.STROKE
        canvas.drawPath(place.path, paint)
        paint.style = Paint.Style.FILL
        canvas.drawText(place.label, place.center.x * WIDTH, place.center.y * HEIGHT, paint)
    }
    return image.asImageBitmap()
}

private const val WIDTH = 800
private const val HEIGHT = 600
private const val CIRCLE = 3
private const val POLYGON = 6
private const val RECT = 4
private const val PAIR = 2
private const val SECOND = 1
private const val ORIGIN = 0
private const val HALF = 2f
private const val FOOTER = 560f
private const val TEXT = 22f
private const val STROKE = 2f
private const val SLATE = 39
private const val BLUE = 56
private const val INK = 71
