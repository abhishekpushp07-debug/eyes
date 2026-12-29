package studio.surfaces.bench

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.drawscope.draw
import androidx.compose.ui.graphics.toPixelMap
import kotlin.math.abs

/** What a part of the screen really paints, for the few things that only the eye is told. */
internal class Ink {
    private var last: PixelMap? = null
    private val seen get() = checkNotNull(last) { "Nothing was drawn" }
    val high: Int get() = seen.height

    val taken: Modifier =
        Modifier.drawWithContent {
            drawContent()
            val picture = ImageBitmap(size.width.toInt(), size.height.toInt())
            draw(this, layoutDirection, Canvas(picture), size) { this@drawWithContent.drawContent() }
            last = picture.toPixelMap()
        }

    /** Whether anything stands in the column [x]. */
    fun column(
        x: Int,
        rows: IntRange,
    ): Boolean = rows.any { seen[x, it].alpha > FAINT }

    /** The rows in which the column [x] is painted otherwise than its ground, as what most of it shows. */
    fun runs(
        x: Int,
        rows: IntRange,
    ): List<Int> {
        val ground =
            rows
                .map { seen[x, it] }
                .groupingBy { it }
                .eachCount()
                .maxBy { it.value }
                .key
        return rows.filter { far(seen[x, it], ground) }
    }

    private fun far(
        one: Color,
        other: Color,
    ) = abs(one.red - other.red) + abs(one.green - other.green) + abs(one.blue - other.blue) > FAINT

    private companion object {
        const val FAINT = 0.3f
    }
}
