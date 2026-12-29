package studio.render.scene3d.fake

import studio.render.scene3d.api.LightMode
import studio.render.scene3d.api.ModelRefV2
import studio.render.scene3d.api.RegionId
import studio.render.scene3d.api.Scene3d
import studio.render.scene3d.api.ViewPose
import studio.render.scene3d.api.Viewer3d
import studio.render.scene3d.api.Viewer3dV2
import studio.render.scene3d.api.ViewerState
import kotlin.math.hypot
import kotlin.math.roundToInt

public class FakeScene3dV2(
    private val scene: FakeScene3d = FakeScene3d(),
) : Scene3d by scene {
    public fun open(model: ModelRefV2): FakeViewer3dV2 {
        val base = model.base.copy(hotspots = model.base.hotspots.toList())
        return FakeViewer3dV2(model.copy(base = base, states = model.states.toList()), scene.open(base))
    }
}

/** The original fake owns frame signals, surface lifetime and availability. */
public class FakeViewer3dV2 internal constructor(
    private val model: ModelRefV2,
    private val host: FakeViewer3d,
) : Viewer3dV2, Viewer3d by host {
    private val camera = model.base.camera
    private val home = ViewPose(
        host.yaw.toFloat(), host.pitch.toFloat(), host.distance.toFloat(), model.states.firstOrNull(), 0f, 45f,
    )
    private var current = home
    private var visible = true
    private val active get() = !host.closed && state.value !is ViewerState.Failed
    private val ready get() = active && visible && width > 0 && state.value == ViewerState.Showing

    init {
        if (model.states.any { it.isBlank() } || model.states.distinct().size != model.states.size ||
            model.longestMetres?.let { !it.isFinite() || it <= 0f } == true ||
            !home.yaw.isFinite() || !home.distance.isFinite() || home.distance <= 0f
        ) host.fail("model")
    }

    public fun attach(width: Int, height: Int): Unit = host.attach(width, height)
    public fun firstFrame(): Unit = host.firstFrame()
    public fun fail(reason: String): Unit = host.fail(reason)

    override fun visible(visible: Boolean) {
        this.visible = visible
        host.visible(visible)
    }

    override fun pose(): ViewPose = current

    override fun state(id: String) {
        if (active && id in model.states) current = current.copy(state = id)
    }

    override fun light(azimuth: Float, elevation: Float) {
        if (active && model.light == LightMode.HELD && azimuth in 0f..360f && elevation in 5f..80f) {
            current = current.copy(lightAzimuth = azimuth, lightElevation = elevation)
        }
    }

    override fun restore(pose: ViewPose) {
        if (!active || !pose.yaw.isFinite() || !pose.distance.isFinite() || pose.distance <= 0f) return
        if (pose.pitch !in camera.pitchRange.bottom.toFloat()..camera.pitchRange.top.toFloat() ||
            pose.distance !in camera.nearest.toFloat()..camera.farthest.toFloat()
        ) return
        if (pose.state == null && model.states.isNotEmpty()) return
        if (pose.state != null && pose.state !in model.states) return
        if (pose.lightAzimuth !in 0f..360f || pose.lightElevation !in 5f..80f) return
        if (model.light == LightMode.FIXED &&
            (pose.lightAzimuth != home.lightAzimuth || pose.lightElevation != home.lightElevation)
        ) return
        current = pose
    }

    override fun reset() {
        if (active) {
            host.reset()
            current = home
        }
    }

    override fun orbit(dx: Float, dy: Float) {
        if (!active || width <= 0 || !dx.isFinite() || !dy.isFinite()) return
        val yaw = current.yaw + dx.toDouble() / width * 180.0
        val pitch = current.pitch + dy.toDouble() / width * 180.0
        current = current.copy(
            yaw = (((yaw + 180.0).mod(360.0)) - 180.0).toFloat(),
            pitch = pitch.coerceIn(camera.pitchRange.bottom, camera.pitchRange.top).toFloat(),
        )
    }

    override fun zoom(factor: Float) {
        if (!active || !factor.isFinite() || factor <= 0f) return
        val distance = current.distance.toDouble() * factor
        current = current.copy(distance = distance.coerceIn(camera.nearest, camera.farthest).toFloat())
    }

    override suspend fun pick(x: Float, y: Float): RegionId? {
        val spots = model.base.hotspots
        if (!ready || spots.isEmpty() || !x.isFinite() || !y.isFinite()) return null
        if (hypot(x - width * 0.5, y - height * 0.5) > 0.18 * minOf(width, height)) return null
        val index = (current.yaw.mod(360f) / 360.0 * spots.size).roundToInt().mod(spots.size)
        return spots[index].region
    }

    override suspend fun snapshot(width: Int, height: Int): IntArray? {
        if (!ready || width <= 0 || height <= 0 || width.toLong() * height > 1_048_576L) return null
        // Pose-dependent ARGB test pattern, never a rendering or a golden.
        val seed = 31 * model.base.asset.value.hashCode() + current.hashCode()
        return IntArray(width * height) { (seed + it) or 0xff000000.toInt() }
    }
}
