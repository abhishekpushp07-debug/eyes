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
import studio.render.scene3d.camera.PlaceCamera

private const val HERE = 0.0

/** A place without a renderer. It looks through the real camera, but every movement is a cut. */
public class FakePlace internal constructor(
    private val place: PlaceScene,
) : FakeStage(place.asset),
    PlaceViewer {
    private val camera = PlaceCamera(place).apply { cuts = true }
    private val views = MutableStateFlow(camera.view)
    private val sights = MutableStateFlow(camera.sight())
    override val view: StateFlow<PlaceView> = views.asStateFlow()
    override val sight: StateFlow<PlaceSight> = sights.asStateFlow()

    /** The highest level that is shown. */
    public var level: String? = place.levels.lastOrNull()?.id
        private set
    public var tape: Boolean = false
        private set

    private inline fun move(change: PlaceCamera.() -> Unit) {
        if (closed) return
        camera.change()
        views.value = camera.view
        sights.value = camera.sight()
    }

    override fun attach(
        width: Int,
        height: Int,
    ) {
        super.attach(width, height)
        move { picture(width.toDouble(), height.toDouble()) }
    }

    override fun go(
        view: PlaceView,
        look: PlaceLook?,
    ): Unit = move { go(view, look) }

    override fun turn(
        dx: Float,
        dy: Float,
    ): Unit = move { turn(dx.toDouble(), dy.toDouble()) }

    override fun release(
        yawSpeed: Float,
        pitchSpeed: Float,
    ): Unit = Unit

    override fun zoom(factor: Float): Unit = move { zoom(factor.toDouble()) }

    override fun reset(): Unit = move { reset() }

    override fun level(id: String) {
        if (!closed && place.levels.any { it.id == id }) level = id
    }

    override fun tape(shown: Boolean) {
        if (!closed) tape = shown
    }

    override suspend fun pick(
        x: Float,
        y: Float,
    ): List<String> =
        if (shown) {
            place.inFront(
                sights.value,
                PicturePoint(x.toDouble() / width, y.toDouble() / height),
            )
        } else {
            emptyList()
        }
}

/** The holds whose reach the way of the finger goes through, the nearest first. */
private fun PlaceScene.inFront(
    sight: PlaceSight,
    finger: PicturePoint,
): List<String> {
    val way = sight.through(finger)
    val length = way dot way
    return holds
        .map { it to ((it.at - sight.eye) dot way) / length }
        .filter { (hold, along) ->
            val aside = hold.at - sight.eye - way * along
            along > HERE && (aside dot aside) <= hold.reach * hold.reach
        }.sortedBy { (_, along) -> along }
        .map { (hold) -> hold.id }
}
