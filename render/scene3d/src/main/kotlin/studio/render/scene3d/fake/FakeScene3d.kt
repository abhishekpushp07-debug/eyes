package studio.render.scene3d.fake

import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.kernel.AssetId
import studio.render.scene3d.api.Availability
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.RegionId
import studio.render.scene3d.api.Scene3d
import studio.render.scene3d.api.SceneViewer
import studio.render.scene3d.api.Viewer3d
import studio.render.scene3d.api.ViewerState
import studio.render.scene3d.camera.CameraLimits
import studio.render.scene3d.camera.OrbitCamera
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val NO_SURFACE = 0
private const val NO_FRAMES = 0L
private const val NO_PROGRESS = 0f
private const val FULL_SIZE = 1.0
private const val DEGREES = 360.0
private const val MIDPOINT = 0.5
private const val TARGET_RADIUS = 0.18
private const val SETTLE = 24.0
private const val REDUCED = 0.7
private const val MIN_ALLOWANCE = 0

public class FakeScene3d(
    initial: Availability = Availability.Ready,
) : Scene3d {
    private val status = MutableStateFlow(initial)
    override val availability: StateFlow<Availability> = status.asStateFlow()
    public var lastViewer: FakeViewer3d? = null
        private set
    public var lastPlace: FakePlace? = null
        private set

    override fun open(model: ModelRef): FakeViewer3d {
        val viewer = FakeViewer3d(model)
        lastViewer = viewer
        start(viewer)
        return viewer
    }

    override fun openPlace(place: PlaceScene): FakePlace {
        val viewer = FakePlace(place)
        lastPlace = viewer
        start(viewer)
        return viewer
    }

    private fun start(viewer: FakeStage) {
        when (val availability = status.value) {
            is Availability.Unavailable -> viewer.fail(availability.reason)
            Availability.NotProbed, Availability.Ready -> status.value = Availability.Ready
        }
    }
}

/** What every fake viewer does without a renderer. The first frame and a failure come only when a test says so. */
public abstract class FakeStage internal constructor(
    private val asset: AssetId,
) : SceneViewer {
    private val changes = MutableStateFlow<ViewerState>(ViewerState.Loading(NO_PROGRESS))
    private val scale = MutableStateFlow(FULL_SIZE)
    private var visible = true
    internal var reduced: Boolean = false
        private set
    internal val shown: Boolean
        get() = !closed && visible && width > NO_SURFACE && changes.value == ViewerState.Showing

    final override val state: StateFlow<ViewerState> = changes.asStateFlow()
    final override val renderScale: StateFlow<Double> = scale.asStateFlow()
    final override var width: Int = NO_SURFACE
        private set
    final override var height: Int = NO_SURFACE
        private set
    final override var frameCount: Long = NO_FRAMES
        private set
    public var closed: Boolean = false
        private set

    final override fun attach(
        surface: Surface,
        width: Int,
        height: Int,
    ): Unit = attach(width, height)

    public open fun attach(
        width: Int,
        height: Int,
    ) {
        if (closed || minOf(width, height) <= NO_SURFACE) return
        this.width = width
        this.height = height
    }

    final override fun detach() {
        width = NO_SURFACE
        height = NO_SURFACE
    }

    public fun firstFrame() {
        if (closed || !visible || changes.value is ViewerState.Failed) return
        frameCount++
        changes.value = ViewerState.Showing
    }

    public fun fail(reason: String) {
        if (closed) return
        detach()
        changes.value = ViewerState.Failed(asset, reason)
    }

    final override fun visible(visible: Boolean) {
        this.visible = visible
    }

    override fun reduceMotion(reduce: Boolean) {
        reduced = reduce
    }

    final override fun allowance(level: Int) {
        scale.value = if (level <= MIN_ALLOWANCE) REDUCED else FULL_SIZE
    }

    final override fun close() {
        closed = true
        detach()
    }
}

/** Parts occupy successive faces around the yaw axis. */
public class FakeViewer3d internal constructor(
    private val model: ModelRef,
) : FakeStage(model.asset),
    Viewer3d {
    private val camera =
        with(model.camera) {
            runCatching {
                val limits = CameraLimits(nearest, farthest, pitchRange.bottom, pitchRange.top)
                OrbitCamera(limits, yaw, pitch, distance, SETTLE)
            }.getOrNull()
        }

    public val yaw: Double get() = camera?.yaw ?: model.camera.yaw
    public val pitch: Double get() = camera?.pitch ?: model.camera.pitch
    public val distance: Double get() = camera?.distance ?: model.camera.distance

    init {
        if (camera == null) fail("camera")
    }

    override fun orbit(
        dx: Float,
        dy: Float,
    ) {
        if (!closed) camera?.orbit(dx.toDouble(), dy.toDouble(), width.toDouble())
    }

    override fun release(
        yawSpeed: Float,
        pitchSpeed: Float,
    ) {
        if (!closed && !reduced) camera?.release(yawSpeed.toDouble(), pitchSpeed.toDouble())
    }

    override fun zoom(factor: Float) {
        if (!closed) camera?.zoom(factor.toDouble())
    }

    override fun pan(
        dx: Float,
        dy: Float,
    ) {
        if (!closed) camera?.pan(dx.toDouble() / width, dy.toDouble() / height)
    }

    override fun reset() {
        if (!closed) camera?.reset(animated = false)
    }

    override fun reduceMotion(reduce: Boolean) {
        super.reduceMotion(reduce)
        if (reduce) camera?.stop()
    }

    override suspend fun pick(
        x: Float,
        y: Float,
    ): RegionId? {
        if (!shown) return null
        val radius = TARGET_RADIUS * minOf(width, height)
        val offset = hypot(x - width * MIDPOINT, y - height * MIDPOINT)
        if (!offset.isFinite() || offset > radius || model.hotspots.isEmpty()) return null
        val index = (yaw / DEGREES * model.hotspots.size).roundToInt().mod(model.hotspots.size)
        return model.hotspots[index].region
    }
}
