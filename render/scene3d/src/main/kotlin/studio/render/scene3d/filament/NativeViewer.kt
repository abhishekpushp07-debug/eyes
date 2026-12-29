package studio.render.scene3d.filament

import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.RegionId
import studio.render.scene3d.api.Viewer3d
import studio.render.scene3d.camera.CameraOutput
import studio.render.scene3d.camera.OrbitCamera
import studio.render.scene3d.pick.HotspotMath
import studio.render.scene3d.pick.Point3

private const val TURN_RATE = 4.0
private const val HALF = 180.0
private const val STILL = 0.0

/** An object in the hand. */
internal class NativeViewer(
    private val owner: FilamentScene3d,
    private val model: ModelRef,
    lease: EngineHolder<NativeEngine>.Lease,
) : NativeStage<RegionId>(owner, model.asset, lease),
    Viewer3d {
    private var driver: NativeModel? = null
    private var turning = model.idleTurn
    override val drifts: Boolean get() = turning && !reduced && effects.idleTurn

    override fun driver(
        native: NativeEngine,
        target: NativeRenderer,
        handles: NativeHandles,
    ) = NativeModel(owner, model, target, native, handles).also { driver = it }

    override fun orbit(
        dx: Float,
        dy: Float,
    ) = move { orbit(dx.toDouble(), dy.toDouble(), width.toDouble()) }

    override fun release(
        yawSpeed: Float,
        pitchSpeed: Float,
    ) = move { if (reduced) stop() else release(yawSpeed.toDouble(), pitchSpeed.toDouble()) }

    override fun zoom(factor: Float) = move { zoom(factor.toDouble()) }

    override fun pan(
        dx: Float,
        dy: Float,
    ) = move { pan(dx * distance / width, -dy * distance / height) }

    override fun reset() = move { reset(animated = !reduced) }

    private inline fun move(change: OrbitCamera.() -> Unit) {
        if (closed) return
        val orbit = driver?.camera ?: return
        turning = false
        orbit.change()
        moved()
    }

    override fun reduceMotion(reduce: Boolean) {
        if (reduce) driver?.camera?.stop()
        super.reduceMotion(reduce)
    }

    override fun advance(seconds: Double): Boolean {
        val orbit = driver?.camera ?: return false
        if (drifts) orbit.orbit(-seconds * TURN_RATE, STILL, HALF)
        return orbit.advance(seconds)
    }

    override fun pose(target: NativeRenderer): CameraOutput {
        val orbit = checkNotNull(driver?.camera)
        target.light(orbit.yaw, orbit.pitch)
        return orbit.view()
    }

    override suspend fun pick(
        x: Float,
        y: Float,
    ): RegionId? = touch(x, y)

    override fun hold() {
        turning = false
        driver?.camera?.stop()
    }

    override fun find(point: Point3?): RegionId? = HotspotMath.hit(point, driver?.parts.orEmpty())
}
