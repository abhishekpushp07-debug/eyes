package studio.render.scene3d.camera

import studio.render.scene3d.api.PlaceLevel
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.ScenePoint

private const val A_FINGER = 0.01

/** Which levels are seen. One that is lifted off takes its stands and its things with it. */
internal class PlaceLevels(
    private val place: PlaceScene,
) {
    /** The highest one that the player wants to see from outside. */
    var highest: String? = place.levels.lastOrNull()?.id
        private set

    fun choose(id: String) {
        if (place.levels.any { it.id == id }) highest = id
    }

    fun shown(
        view: PlaceView,
        eye: ScenePoint,
    ): List<PlaceLevel> =
        when (view) {
            PlaceView.Outside -> {
                upTo(highest)
            }

            is PlaceView.Above -> {
                upTo(view.level)
            }

            // Nobody falls through a floor on the way in: what lies above comes back when the eye is under it.
            is PlaceView.Inside -> {
                val feet = place.stands.find { it.id == view.stand }?.eye ?: eye
                place.levels.filter { it.base <= feet.y || eye.y < it.base }
            }
        }

    /** The level on which a point lies is among them. */
    fun hold(
        levels: List<PlaceLevel>,
        point: ScenePoint,
    ): Boolean = (place.levels.lastOrNull { it.base <= point.y + A_FINGER } ?: place.levels.firstOrNull()) in levels

    private fun upTo(id: String?): List<PlaceLevel> = place.levels.take(place.levels.indexOfFirst { it.id == id }.inc())
}
