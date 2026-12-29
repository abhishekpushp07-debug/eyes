package studio.surfaces.place

import studio.render.scene3d.api.PicturePoint
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceSight
import studio.script.model.ir.ImageRegion
import studio.script.model.scene.StandPicture
import kotlin.math.hypot

private const val PAIR = 2
private const val ODD = 1

/**
 * What a finger at [at] means in a baked picture: the regions around it in their order, the smallest first, and then the
 * points close to it. A region ends at the seam of a round, but its point is found from both sides. Only what the
 * picture really shows has a region.
 */
internal fun StandPicture.names(
    at: PicturePoint,
    close: List<String>,
): List<String> {
    val shown = regions.map { it.id }.toSet()
    return (regions.filter { it.holds(at) }.map { it.id } + close.filter { it in shown }).distinct()
}

internal fun StandShot.names(
    place: PlaceScene,
    sight: PlaceSight,
    finger: PicturePoint,
    reach: Double,
): List<String> = picture.names(round?.strip(sight.through(finger)) ?: finger, place.close(sight, finger, reach))

/** The things whose point lies within [reach] of a finger, the nearest first. Both are parts of the picture's height. */
internal fun PlaceScene.close(
    sight: PlaceSight,
    finger: PicturePoint,
    reach: Double,
): List<String> =
    holds
        .mapNotNull { hold ->
            val point = sight.project(hold.at) ?: return@mapNotNull null
            hold.id to hypot((point.x - finger.x) * sight.aspect, point.y - finger.y)
        }.filter { (_, away) -> away <= reach }
        .sortedBy { (_, away) -> away }
        .map { (id) -> id }

private fun ImageRegion.holds(at: PicturePoint): Boolean =
    when (shape) {
        "rect" -> {
            val (left, top, width, height) = coords
            at.x in left..left + width && at.y in top..top + height
        }

        "circle" -> {
            val (x, y, radius) = coords
            hypot(at.x - x, at.y - y) <= radius
        }

        else -> {
            corners().let { it.zip(it.drop(ODD) + it.take(ODD)) }.count { (a, b) -> at.leftOf(a, b) } % PAIR == ODD
        }
    }

private fun ImageRegion.corners(): List<PicturePoint> = coords.chunked(PAIR) { (x, y) -> PicturePoint(x, y) }

/** Whether an edge is met on the way to the right. An odd number of them means inside. */
private fun PicturePoint.leftOf(
    a: PicturePoint,
    b: PicturePoint,
): Boolean = (a.y > y) != (b.y > y) && x < (b.x - a.x) * (y - a.y) / (b.y - a.y) + a.x
