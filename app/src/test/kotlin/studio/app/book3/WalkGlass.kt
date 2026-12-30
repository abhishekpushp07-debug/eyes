package studio.app.book3

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Rect
import studio.render.scene3d.api.PLACE_BACKDROP
import studio.script.model.pack.TitlePack
import studio.script.model.scene.PlaceRef
import java.io.File
import kotlin.math.abs

private const val STILL_SHAPE = 0.75f
private const val HALF = 0.5f
private const val INSIDE = 1
private const val TILES = 12
private const val CHANNELS = 3
private const val BYTE = 8
private const val WHITE = 0xFF

/** So many of 255 steps a tile may be off, for the marks that lie on a picture. Another stand is off by twenty and more. */
private const val ALIKE = 10

/**
 * What stands in the picture of the room, read off the glass, as "b STILL". The answers cannot tell: they are right
 * over a wrong picture as well.
 */
internal class WalkGlass(
    folder: File,
    title: TitlePack,
    place: PlaceRef,
) {
    private val stills =
        place.stands.associate { stand ->
            val file = title.assets.getValue(checkNotNull(stand.pictures).still.asset.value)
            stand.id to BitmapFactory.decodeFile("$folder/assets/$file").tiles()
        }

    fun sees(
        glass: Bitmap,
        room: Rect,
    ): String {
        val left = room.left.toInt() + INSIDE
        val rim = (room.top.toInt() + INSIDE until room.bottom.toInt() - INSIDE).map { glass.getPixel(left, it) }
        if (rim.first() == PLACE_BACKDROP) return "${DrawnModel.stand()} ${WalkTier.FULL}"
        val seen = glass.middle(room).tiles()
        val (stand, away) = stills.mapValues { (_, still) -> still.awayFrom(seen) }.minBy { it.value }
        // Beside a still there is one colour, a round goes on.
        val tier = if (rim.distinct().size == INSIDE) WalkTier.STILL else WalkTier.ROUND
        return if (away > ALIKE) "${WalkTier.DRAWING}" else "$stand $tier"
    }

    /** Every tier shows the whole still in the middle. */
    private fun Bitmap.middle(room: Rect): Bitmap {
        val width = minOf(room.width, room.height * STILL_SHAPE)
        val height = width / STILL_SHAPE
        val corner = room.center.let { (it.x - width * HALF).toInt() to (it.y - height * HALF).toInt() }
        return Bitmap.createBitmap(this, corner.first, corner.second, width.toInt(), height.toInt())
    }

    private fun List<Double>.awayFrom(other: List<Double>): Double = zip(other) { a, b -> abs(a - b) }.average()

    /** The mean colour of twelve by twelve tiles. */
    private fun Bitmap.tiles(): List<Double> {
        val pixels = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }
        val sums = List(CHANNELS) { DoubleArray(TILES * TILES) }
        val counts = IntArray(TILES * TILES)
        for (at in pixels.indices) {
            val tile = at / width * TILES / height * TILES + at % width * TILES / width
            counts[tile]++
            sums.forEachIndexed { channel, sum -> sum[tile] += (pixels[at] shr channel * BYTE and WHITE).toDouble() }
        }
        return sums.flatMap { sum -> sum.mapIndexed { tile, all -> all / counts[tile] } }
    }
}
