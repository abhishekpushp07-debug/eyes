package studio.render.scene3d.filament

import com.google.android.filament.ToneMapper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.render.scene3d.api.PlaceLook
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceSight
import studio.render.scene3d.api.PlaceView
import studio.render.scene3d.api.PlaceViewer
import studio.render.scene3d.api.ViewerState
import studio.render.scene3d.camera.CameraOutput
import studio.render.scene3d.camera.PlaceCamera
import studio.render.scene3d.camera.PlaceLevels
import studio.render.scene3d.pick.Hotspot
import studio.render.scene3d.pick.HotspotMath
import studio.render.scene3d.pick.Point3

private const val MM_PER_METRE = 1000.0
private const val STILL = 0.0

/** A place that can be turned, entered and seen from above. Its colours reach the screen as they were baked. */
internal class NativePlace(
    private val owner: FilamentScene3d,
    private val place: PlaceScene,
    lease: EngineHolder<NativeEngine>.Lease,
) : NativeStage<List<String>>(owner, place.asset, lease, ToneMapper.Linear()),
    PlaceViewer {
    private val camera = PlaceCamera(place)
    private val levels = PlaceLevels(place)
    private var room: NativeRoom? = null
    private var tape = false
    private val views = MutableStateFlow(camera.view)
    private val sights = MutableStateFlow(camera.sight())
    override val view: StateFlow<PlaceView> = views.asStateFlow()
    override val sight: StateFlow<PlaceSight> = sights.asStateFlow()
    private val seen get() = levels.shown(camera.view, camera.sight().eye)

    override fun driver(
        native: NativeEngine,
        target: NativeRenderer,
        handles: NativeHandles,
    ) = NativeRoom(owner, place, target, native, handles).also { room = it }

    override fun resized() = camera.picture(width.toDouble(), height.toDouble())

    private inline fun move(change: PlaceCamera.() -> Unit) {
        if (closed) return
        // Nobody sees a movement before the first frame.
        camera.cuts = reduced || state.value != ViewerState.Showing
        camera.stands = seen.let { shown -> place.stands.filter { levels.hold(shown, it.eye) } }
        camera.change()
        views.value = camera.view
        moved()
    }

    override fun go(
        view: PlaceView,
        look: PlaceLook?,
    ) = move { go(view, look) }

    override fun turn(
        dx: Float,
        dy: Float,
    ) = move { turn(dx.toDouble(), dy.toDouble()) }

    override fun release(
        yawSpeed: Float,
        pitchSpeed: Float,
    ) = move { release(yawSpeed.toDouble(), pitchSpeed.toDouble()) }

    override fun zoom(factor: Float) = move { zoom(factor.toDouble()) }

    override fun reset() = move { reset() }

    override fun level(id: String) = move { levels.choose(id) }

    override fun tape(shown: Boolean) = move { tape = shown }

    override fun advance(seconds: Double): Boolean {
        val moving = camera.advance(seconds)
        room?.show(seen, tape)
        return moving
    }

    override fun pose(target: NativeRenderer): CameraOutput = camera.view(camera.sight().also { sights.value = it })

    override suspend fun pick(
        x: Float,
        y: Float,
    ): List<String> = touch(x, y).orEmpty()

    /** A finger that lands stops the head. */
    override fun hold() = camera.turn(STILL, STILL)

    override fun find(point: Point3?): List<String> {
        val holds = seen.let { shown -> place.holds.filter { levels.hold(shown, it.at) } }
        return HotspotMath.hits(
            point,
            holds.map {
                Hotspot(
                    it.id,
                    Point3(it.at.x, it.at.y, it.at.z),
                    it.reach * MM_PER_METRE,
                )
            },
        )
    }
}
