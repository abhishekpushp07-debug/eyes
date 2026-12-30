package studio.app.book3

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import studio.render.scene3d.api.PLACE_BACKDROP
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.ScenePoint
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.PlanPoint
import java.io.File

private const val METRE = 100.0
private const val PIECES = 24
private const val FIRST = 0
private const val LINE = 2f
private const val INK = 0xFF6B7780.toInt()
private const val PALE = 0xFFA9B3BA.toInt()
private const val WIDTH = 360
private const val HEIGHT = 640
private const val GAP = 8
private const val LETTERS = 26f
private const val CAPTION = 64
private const val QUALITY = 100

/** What the tiers are called on the sheet. The first row says that nobody has drawn its model. */
private val captions =
    mapOf(
        WalkTier.FULL to
            "FULL. This computer has no graphics card: the grey lines are the walls and the things of the drawing, " +
            "seen through the camera of the model. On a phone the model stands there.",
        WalkTier.ROUND to "ROUND. The baked picture that he turns.",
        WalkTier.STILL to "STILL. The rounds cannot be read, one still for every stand.",
        WalkTier.DRAWING to "DRAWING. Nothing of the room can be read, neither its model nor a picture.",
    )

/** Stations in columns, tiers in rows. It is looked at and never compared: half of what it shows belongs to others. */
internal fun walkSheet(rows: Map<WalkTier, List<Bitmap>>) {
    val width = rows.values.maxOf { it.size } * (WIDTH + GAP) + GAP
    val sheet = Bitmap.createBitmap(width, rows.size * (HEIGHT + CAPTION), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(sheet)
    canvas.drawColor(Color.WHITE)
    val pen = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { textSize = LETTERS }
    for ((tier, stations) in rows) {
        val top = tier.ordinal * (HEIGHT + CAPTION) + CAPTION
        canvas.drawText(captions.getValue(tier), GAP.toFloat(), (top - GAP).toFloat(), pen)
        stations.forEachIndexed { index, seen ->
            val left = index * (WIDTH + GAP) + GAP
            canvas.drawBitmap(seen, null, Rect(left, top, left + WIDTH, top + HEIGHT), pen)
        }
    }
    val file = File("build/reports/place-walk.png")
    file.parentFile?.mkdirs()
    file.outputStream().use { check(sheet.compress(Bitmap.CompressFormat.PNG, QUALITY, it)) }
}

/** Lines of the drawing where the model would stand. Marks, words and buttons are the real ones and stay on top. */
internal fun Bitmap.withLines(
    place: PlaceRef,
    tier: WalkTier,
): Bitmap {
    if (tier != WalkTier.FULL) return this
    val seen = copy(Bitmap.Config.ARGB_8888, true)
    val pixels = IntArray(width * height)
    seen.getPixels(pixels, FIRST, width, FIRST, FIRST, width, height)
    if (pixels.none { it == PLACE_BACKDROP }) return this
    val model = DrawnModel.model
    val stand = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val pen = Pen(Canvas(stand), model.sight.value, width, model.height)
    place.floors.forEach(pen::floor)
    val lines = IntArray(pixels.size).also { stand.getPixels(it, FIRST, width, FIRST, FIRST, width, height) }
    for (at in pixels.indices) if (pixels[at] == PLACE_BACKDROP && lines[at] != FIRST) pixels[at] = lines[at]
    seen.setPixels(pixels, FIRST, width, FIRST, FIRST, width, height)
    return seen
}

private class Pen(
    private val canvas: Canvas,
    private val sight: PlaceSight,
    private val width: Int,
    private val height: Int,
) {
    private val ink = Paint().apply { strokeWidth = LINE }

    fun floor(plan: FloorPlan) {
        val top = plan.frame.height
        for (wall in plan.walls) {
            for (up in listOf(FIRST, top)) line(plan.at(wall.from, up), plan.at(wall.to, up), PALE)
            line(plan.at(wall.from, FIRST), plan.at(wall.from, top), PALE)
        }
        for (mark in plan.marks) {
            val corners = mark.outline.map { plan.at(it, FIRST) }
            corners.forEachIndexed { index, from -> line(from, corners[index.inc() % corners.size], INK) }
        }
    }

    private fun FloorPlan.at(
        point: PlanPoint,
        up: Int,
    ) = ScenePoint(point.x / METRE, (frame.base + up) / METRE, -point.y / METRE)

    /** In pieces, so that a line that begins behind the eye is seen from where it comes into the picture. */
    private fun line(
        from: ScenePoint,
        to: ScenePoint,
        color: Int,
    ) {
        ink.color = color
        val way = (FIRST..PIECES).map { sight.project(from + (to - from) * (it.toDouble() / PIECES)) }
        for ((a, b) in way.zipWithNext()) {
            if (a == null || b == null) continue
            canvas.drawLine(a.x.across, a.y.down, b.x.across, b.y.down, ink)
        }
    }

    private val Double.across get() = (this * width).toFloat()
    private val Double.down get() = (this * height).toFloat()
}
