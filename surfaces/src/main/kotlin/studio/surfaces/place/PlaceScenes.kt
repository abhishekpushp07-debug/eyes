package studio.surfaces.place

import studio.render.scene3d.api.PlaceHold
import studio.render.scene3d.api.PlaceLevel
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceStand
import studio.render.scene3d.api.ScenePoint
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.RoomPoint

private const val METRE = 100.0
private const val DISC = 0.3
private const val CROSS = 0.2
private const val ON_THE_FLOOR = 0

/** The place in metres, as the model has it: x to the right of the drawing, y up, z against the top of the drawing. */
internal fun PlaceRef.scene(): PlaceScene {
    val frames = floors.map { it.frame }
    val low = frames.minOf { it.base }
    return PlaceScene(
        asset = id,
        size =
            ScenePoint(
                frames.maxOf { it.width } / METRE,
                (frames.maxOf { it.base + it.height } - low) / METRE,
                frames.maxOf { it.depth } / METRE,
            ),
        levels =
            floors
                .sortedBy { it.frame.base }
                .map { PlaceLevel(it.id, it.frame.base / METRE, it.frame.height / METRE) },
        stands = stands.map { PlaceStand(it.id, point(it.eye), it.facing.toDouble()) },
        holds = holds(),
    )
}

/** Everything that can be touched. A stand is touched on its disc on the floor. */
private fun PlaceRef.holds(): List<PlaceHold> =
    things.spots.map { PlaceHold(it.id, point(it.at), it.reach / METRE) } +
        stands.map { PlaceHold(it.id, point(it.eye.copy(up = ON_THE_FLOOR)), DISC) } +
        things.tape.map { PlaceHold(it.id, point(it.at), CROSS) }

internal fun PlaceRef.point(at: RoomPoint): ScenePoint {
    val base = floors.find { it.id == at.floor }?.frame?.base ?: ON_THE_FLOOR
    return ScenePoint(at.at.x / METRE, (base + at.up) / METRE, -at.at.y / METRE)
}
