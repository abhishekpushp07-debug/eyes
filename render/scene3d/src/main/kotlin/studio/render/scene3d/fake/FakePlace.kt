package studio.render.scene3d.fake

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.render.scene3d.api.PicturePoint
import studio.render.scene3d.api.PlaceLook
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.PlaceViewer
import studio.render.scene3d.api.ScenePoint

private const val NO_SURFACE = 0
private const val HERE = 0.0
private const val NORTH = 0.0
private const val HALF = 0.5
private const val DOWN = -45.0
private const val AWAY = 3.0
private const val ANGLE = 45.0
private const val SQUARE = 1.0
private const val TURN = 360.0

/** A place without a renderer. What a finger touches is worked out from the numbers of the place alone. */
public class FakePlace internal constructor(
    private val place: PlaceScene,
) : FakeStage(place.asset),
    PlaceViewer {
    private val views = MutableStateFlow<PlaceView>(PlaceView.Outside)
    private val sights = MutableStateFlow(outside())
    override val view: StateFlow<PlaceView> = views.asStateFlow()
    override val sight: StateFlow<PlaceSight> = sights.asStateFlow()

    /** The highest level that is shown. */
    public var level: String? = place.levels.lastOrNull()?.id
        private set
    public var tape: Boolean = false
        private set

    override fun go(
        view: PlaceView,
        look: PlaceLook?,
    ) {
        if (closed) return
        val next =
            when (view) {
                is PlaceView.Inside -> place.stands.find { it.id == view.stand }?.still ?: return
                is PlaceView.Above -> outside().takeIf { place.levels.any { it.id == view.level } } ?: return
                PlaceView.Outside -> outside()
            }
        views.value = view
        sights.value = next.copy(look = look ?: next.look)
    }

    override fun turn(
        dx: Float,
        dy: Float,
    ) {
        val now = sights.value
        if (closed || width == NO_SURFACE || views.value !is PlaceView.Inside) return
        val heading = (now.look.heading - dx / width * now.angle * now.aspect).mod(TURN)
        sights.value = now.copy(look = now.look.copy(heading = heading))
    }

    override fun release(
        yawSpeed: Float,
        pitchSpeed: Float,
    ): Unit = Unit

    override fun zoom(factor: Float): Unit = Unit

    override fun reset(): Unit = go(views.value)

    override fun level(id: String) {
        if (!closed && place.levels.any { it.id == id }) level = id
    }

    override fun tape(shown: Boolean) {
        if (!closed) tape = shown
    }

    override suspend fun pick(
        x: Float,
        y: Float,
    ): String? =
        if (shown) place.inFront(sights.value, PicturePoint(x.toDouble() / width, y.toDouble() / height)) else null

    private fun outside(): PlaceSight {
        val size = place.size
        val middle = ScenePoint(size.x * HALF, size.y * HALF, -size.z * HALF)
        val look = PlaceLook(NORTH, DOWN)
        return PlaceSight(middle - look.ahead * (AWAY * maxOf(size.x, size.y, size.z)), look, ANGLE, SQUARE)
    }
}

/** The nearest hold whose reach the way of the finger goes through. */
private fun PlaceScene.inFront(
    sight: PlaceSight,
    finger: PicturePoint,
): String? {
    val way = sight.through(finger)
    val length = way dot way
    return holds
        .map { it to ((it.at - sight.eye) dot way) / length }
        .filter { (hold, along) ->
            val aside = hold.at - sight.eye - way * along
            along > HERE && (aside dot aside) <= hold.reach * hold.reach
        }.minByOrNull { (_, along) -> along }
        ?.first
        ?.id
}
