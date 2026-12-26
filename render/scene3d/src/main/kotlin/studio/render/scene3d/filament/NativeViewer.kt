package studio.render.scene3d.filament

import android.os.SystemClock
import android.util.Log
import android.view.Surface
import com.google.android.filament.Renderer
import com.google.android.filament.gltfio.FilamentAsset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import studio.kernel.AssetId
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.RegionId
import studio.render.scene3d.api.Viewer3d
import studio.render.scene3d.api.ViewerState
import studio.render.scene3d.camera.OrbitCamera
import studio.render.scene3d.host.AndroidClock
import studio.render.scene3d.host.RenderLoop
import studio.render.scene3d.host.SwapChainOwner
import studio.render.scene3d.pick.FilamentSurface
import studio.render.scene3d.pick.ModelTransform
import studio.render.scene3d.pick.Picker
import studio.render.scene3d.pick.Point3
import kotlin.coroutines.resume

private const val START = 0f
private const val DETACHED = 0
private const val IDLE = 0L
private const val SECOND = 1_000_000_000.0
private const val TURN_RATE = 4.0
private const val HALF = 180.0
private const val NORMAL = 1.0
private const val ZERO = 0.0
private const val MAX_STEP = 0.05
private val world =
    ModelTransform(
        Point3(NORMAL, ZERO, ZERO),
        Point3(ZERO, NORMAL, ZERO),
        Point3(ZERO, ZERO, NORMAL),
        Point3(ZERO, ZERO, ZERO),
    )

internal class NativeViewer(
    private val owner: FilamentScene3d,
    private val model: ModelRef,
    private val lease: EngineHolder<NativeEngine>.Lease,
) : Viewer3d,
    FaultSink {
    private val changes = MutableStateFlow<ViewerState>(ViewerState.Loading(START))
    private val loop = RenderLoop(AndroidClock(), ::frame)
    private val quality = QualityController(owner.reference, loop::invalidate)
    private val scale = MutableStateFlow(quality.current.scale)
    private val faults = Faults(now(), this)
    private val deadline = Runnable { faults.checkDeadline(now()) }
    private val restore = Runnable { quality.restore(now()) }
    private val handles = NativeHandles()
    private var renderer: NativeRenderer? = null
    private var driver: NativeModel? = null
    private var loader: ModelLoader<AssetId, FilamentAsset>? = null
    private var picker: Picker<RegionId>? = null
    private var lastSurface: Surface? = null
    private var lastTime = IDLE
    private var visible = true
    private var closed = false
    private var reduced = false
    private var turning = model.idleTurn

    override val state: StateFlow<ViewerState> = changes.asStateFlow()
    override val renderScale: StateFlow<Double> = scale.asStateFlow()
    override var frameCount = IDLE
        private set
    override var width = DETACHED
        private set
    override var height = DETACHED
        private set

    val attempts: Long get() = loop.frames

    fun readHistory(history: Array<Renderer.FrameInfo>): Int = checkNotNull(renderer).readHistory(history)

    fun start() {
        faults.guard(SceneFault.ENGINE) {
            allowance(owner.allowance())
            val target = NativeRenderer(lease.instance.engine, handles)
            renderer = target
            val source = NativeModel(owner, model, target, lease.instance, handles)
            driver = source
            val load =
                ModelLoader(owner.io, { task -> check(owner.handler.post(task)) }, source, loop::invalidate, ::state)
            loader =
                handles.keep(load, Resource.ASSETS) {
                    it.close()
                    check(!it.teardownFailed)
                }
            scheduleDeadline()
            load.load(model.asset)
        }
    }

    private fun state(next: LoadState<AssetId>) {
        if (closed) return
        when (next) {
            is LoadState.Loading -> changes.value = ViewerState.Loading(next.progress)
            is LoadState.Ready -> Unit
            is LoadState.Failed -> owner.handler.post { if (!closed) faults.fail(driver?.failure ?: SceneFault.MODEL) }
        }
    }

    override fun attach(
        surface: Surface,
        width: Int,
        height: Int,
    ) {
        if (closed) return
        val size = SwapChainOwner.dimensions(width, height, NORMAL) ?: return
        faults.guard(SceneFault.ENGINE) {
            faults.surfaceRestored(now())
            val surfaces = renderer?.surfaces ?: return@guard
            if (surface === lastSurface) surfaces.resize(size) else surfaces.attach(surface, size)
            this.width = size.width
            this.height = size.height
            lastSurface = surface
            scheduleDeadline()
            loop.visible(visible)
            loop.invalidate()
        }
    }

    override fun detach() {
        if (closed || lastSurface == null) return
        faults.guard(SceneFault.ENGINE) {
            detachSurface()
            renderer?.surfaces?.close()
            faults.surfaceLost(now())
            scheduleDeadline()
        }
    }

    override fun detachSurface() {
        loop.visible(false)
        lastSurface = null
        width = DETACHED
        height = DETACHED
        picker?.close()
        picker = null
    }

    override fun visible(visible: Boolean) {
        this.visible = visible
        lastTime = IDLE
        loop.visible(visible && lastSurface != null)
    }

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
        quality.motion(true, now())
        loop.invalidate()
    }

    override fun reduceMotion(reduce: Boolean) {
        if (reduce == reduced) return
        reduced = reduce
        if (reduce) driver?.camera?.stop()
        loop.invalidate()
    }

    override fun allowance(level: Int) {
        val cuts = QualityCut.entries
        quality.allowance(cuts[cuts.lastIndex - level.coerceIn(cuts.indices)])
        scale.value = quality.current.scale
    }

    override suspend fun pick(
        x: Float,
        y: Float,
    ): RegionId? {
        val target = renderer ?: return null
        val active = driver ?: return null
        if (!canPick()) return null
        turning = false
        active.camera?.stop()
        return suspendCancellableCoroutine { reply ->
            faults.guard(SceneFault.ENGINE) {
                val surface = FilamentSurface(target.view, owner.handler)
                val next = picker ?: Picker(surface, active.parts, loop::invalidate).also { picker = it }
                next.pick(x, y, world) { if (reply.isActive) reply.resume(it) }
            }
            if (closed && reply.isActive) reply.resume(null)
        }
    }

    private fun canPick(): Boolean = !closed && visible && lastSurface != null && state.value == ViewerState.Showing

    private fun readyCamera(): OrbitCamera? = if (loader?.pump() == true) driver?.camera else null

    private fun frame(time: Long): Boolean {
        var again = false
        faults.guard(SceneFault.ENGINE) {
            val orbit = readyCamera() ?: return@guard
            val delta = elapsed(time)
            lastTime = time
            val auto = turning && !reduced && quality.current.idleTurn
            if (auto) orbit.orbit(delta * TURN_RATE, ZERO, HALF)
            val moving = orbit.advance(delta)
            quality.motion(moving, now())
            quality.restoreAtMs?.let {
                owner.handler.removeCallbacks(restore)
                owner.handler.postAtTime(restore, it)
            }
            val drawn = renderer?.draw(orbit, quality.current, time) == true
            if (drawn) presented()
            again = !drawn || auto || moving
        }
        return !closed && again
    }

    private fun elapsed(time: Long): Double =
        if (lastTime == IDLE) ZERO else ((time - lastTime) / SECOND).coerceIn(ZERO, MAX_STEP)

    private fun presented() {
        frameCount++
        if (changes.value == ViewerState.Showing) return
        faults.presented(now())
        if (!closed) changes.value = ViewerState.Showing
        scheduleDeadline()
    }

    private fun scheduleDeadline() {
        owner.handler.removeCallbacks(deadline)
        faults.deadline?.let { owner.handler.postAtTime(deadline, it) }
    }

    private fun now(): Long = SystemClock.uptimeMillis()

    fun critical() = faults.fail(SceneFault.CRITICAL_MEMORY)

    override fun failed(reason: SceneFault) {
        changes.value = ViewerState.Failed(model.asset, reason.name)
    }

    override fun disableEngine() = owner.disable()

    override fun releaseViewer() = close()

    // Observers use the terminal Failed state as their one-shot switch to stills.
    override fun showStills() = Unit

    override fun log(reason: SceneFault) {
        Log.w(LOG_TAG, reason.name)
    }

    fun replace() {
        close()
        if (changes.value !is ViewerState.Failed) changes.value = ViewerState.Failed(model.asset, "REPLACED")
    }

    override fun close() {
        if (closed) return
        closed = true
        loop.close()
        owner.handler.removeCallbacks(deadline)
        owner.handler.removeCallbacks(restore)
        detachSurface()
        owner.released(this)
        try {
            handles.close()
        } catch (_: IllegalStateException) {
            faults.teardownFailed()
        } finally {
            renderer = null
            loader = null
            driver = null
            lease.close()
        }
    }
}
