package studio.render.scene3d.camera

import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.render.scene3d.api.PlaceLook
import studio.render.scene3d.api.PlaceMoves
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.PlaceView

private const val LEVEL = 0.0
private const val SECOND = 1e9

/**
 * The same camera on the same rails without a model, for baked pictures. Each of them has one eye, so every step is a
 * cut. In a strip the head [turns] to the sides, before a still it does not move at all.
 */
public class PlacePictures(
    public val place: PlaceScene,
    private val turns: Boolean,
) : PlaceMoves {
    private val camera = PlaceCamera(place)
    private val views = MutableStateFlow(camera.view)
    private val sights = MutableStateFlow(camera.sight())
    private val flicks = Channel<Unit>(Channel.CONFLATED)
    override val view: StateFlow<PlaceView> = views.asStateFlow()
    override val sight: StateFlow<PlaceSight> = sights.asStateFlow()

    private inline fun move(change: PlaceCamera.() -> Unit) {
        camera.cuts = true
        camera.change()
        show()
    }

    private fun show() {
        views.value = camera.view
        // A picture was taken from a stand. It stays as it is while the page goes on to something else.
        if (camera.view is PlaceView.Inside) sights.value = camera.sight()
    }

    /** The size of the picture on the screen. */
    public fun picture(
        width: Int,
        height: Int,
    ): Unit = move { picture(width.toDouble(), height.toDouble()) }

    override fun go(
        view: PlaceView,
        look: PlaceLook?,
    ): Unit = move { go(view, look?.takeIf { turns }?.copy(tilt = LEVEL)) }

    override fun turn(
        dx: Float,
        dy: Float,
    ) {
        if (turns) move { turn(dx.toDouble(), LEVEL) }
    }

    override fun release(
        yawSpeed: Float,
        pitchSpeed: Float,
    ) {
        if (!turns) return
        camera.cuts = false
        camera.release(yawSpeed.toDouble(), LEVEL)
        flicks.trySend(Unit)
    }

    override fun zoom(factor: Float): Unit =
        move {
            val before = view
            zoom(factor.toDouble())
            if (!turns && view != before) reset()
        }

    override fun reset(): Unit = move { reset() }

    /** Let a flick run out, frame by frame, for as long as the picture is on the screen. At rest nothing is asked for. */
    public suspend fun play() {
        for (flick in flicks) {
            var last = withFrameNanos { it }
            while (camera.moving) {
                withFrameNanos { now ->
                    camera.advance((now - last) / SECOND)
                    last = now
                    show()
                }
            }
        }
    }
}
