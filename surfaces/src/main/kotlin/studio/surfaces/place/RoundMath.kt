package studio.surfaces.place

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import studio.render.scene3d.api.PicturePoint
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.PlaceStand
import studio.render.scene3d.api.STAND_HORIZON
import studio.render.scene3d.api.ScenePoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

private const val HALF = 0.5
private const val WHOLE = 1.0
private const val FACETS = 96
private const val TURN = PI / HALF

/**
 * One strip for the whole turn around a stand: a column is a direction, a row is a height, and the middle column looks
 * where the stand looks. It is seen through the lens of the still, so that walls stay straight and the round, the still
 * and the model are one picture.
 */
internal class RoundMath(
    stand: PlaceStand,
    private val width: Int,
    private val height: Int,
) {
    private val facing = Math.toRadians(stand.facing)
    private val tall = TURN * height / width

    /** Where a way out of the eye meets the strip, from its upper left corner. The strip has no end to the sides. */
    fun strip(way: ScenePoint): PicturePoint {
        val turned = (atan2(way.x, -way.z) - facing) / TURN
        return PicturePoint((turned + HALF).mod(WHOLE), STAND_HORIZON - way.y / hypot(way.x, way.z) / tall)
    }

    /** The strip is a wheel of flat facets. These are the columns of one. */
    private fun columns(facet: Int): IntRange = facet * width / FACETS until facet.inc() * width / FACETS

    /** The facets in the picture, each with its place on the screen: from its own pixels into [size]. */
    fun seen(
        sight: PlaceSight,
        size: Size,
        draw: (columns: IntRange, onto: Matrix) -> Unit,
    ) {
        val side = atan(tan(Math.toRadians(sight.angle * HALF)) * sight.aspect) + TURN / FACETS
        val onto = Matrix()
        repeat(FACETS) { facet ->
            val columns = columns(facet)
            val from = angle(columns.first, sight)
            if (abs(from) <= side) {
                onto.stand(from, columns.count(), sight, size)
                draw(columns, onto)
            }
        }
    }

    /** From straight ahead to a column, in half a turn to either side. */
    private fun angle(
        column: Int,
        sight: PlaceSight,
    ): Double {
        val turned = column.toDouble() / width + (facing - Math.toRadians(sight.look.heading)) / TURN
        return (turned.mod(WHOLE) - HALF) * TURN
    }

    /** The projection of a facet that begins at the angle [from]. Its depth is what bends the picture. */
    private fun Matrix.stand(
        from: Double,
        count: Int,
        sight: PlaceSight,
        size: Size,
    ) {
        val to = from + TURN * count / width
        val focal = size.height * HALF / tan(Math.toRadians(sight.angle * HALF))
        val depth = cos(from)
        val deeper = (cos(to) - depth) / count
        val centre = size.width * HALF
        val level = size.height * sight.horizon
        set(Matrix.ScaleX, centre * deeper + focal * (sin(to) - sin(from)) / count, depth)
        set(Matrix.SkewY, level * deeper, depth)
        set(Matrix.Perspective0, deeper, depth)
        set(Matrix.ScaleY, focal * tall / height, depth)
        set(Matrix.TranslateX, centre * depth + focal * sin(from), depth)
        set(Matrix.TranslateY, level * depth - focal * STAND_HORIZON * tall, depth)
    }

    private fun Matrix.set(
        cell: Int,
        value: Double,
        depth: Double,
    ) {
        values[cell] = (value / depth).toFloat()
    }
}
