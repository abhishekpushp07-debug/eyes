package studio.surfaces.bench

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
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
@Suppress("MagicNumber")
internal class Ink {
    private var last: PixelMap? = null
    private var turn by mutableIntStateOf(0)
    private val seen get() = checkNotNull(last) { "Nothing was drawn" }
    val high: Int get() = seen.height

    val taken: Modifier =
        Modifier.drawWithContent {
            drawContent()
            check(turn >= 0)
            val picture = ImageBitmap(size.width.toInt(), size.height.toInt())
            draw(this, layoutDirection, Canvas(picture), size) { this@drawWithContent.drawContent() }
            last = picture.toPixelMap()
        }

    /** What only repaints itself does not paint its surroundings anew: asks for that, with the next frame. */
    fun again() = turn++

    operator fun get(
        x: Int,
        y: Int,
    ): Color = seen[x, y]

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
        val ground = ground(x, rows)
        return rows.filter { apart(seen[x, it], ground) > FAINT }
    }

    /** How far the clearest of what the column [x] shows stands out from its ground, 0 to 3. */
    fun clear(
        x: Int,
        rows: IntRange,
    ): Float = ground(x, rows).let { ground -> rows.maxOf { apart(seen[x, it], ground) } }

    private fun ground(
        x: Int,
        rows: IntRange,
    ): Color =
        rows
            .map { seen[x, it] }
            .groupingBy { it }
            .eachCount()
            .maxBy { it.value }
            .key

    private fun apart(
        one: Color,
        other: Color,
    ) = abs(one.red - other.red) + abs(one.green - other.green) + abs(one.blue - other.blue)

    private companion object {
        const val FAINT = 0.3f
    }
}
