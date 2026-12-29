package studio.render.scene3d.filament

import android.os.SystemClock
import android.util.Log
import android.view.Surface
import com.google.android.filament.Renderer
import com.google.android.filament.ToneMapper
import com.google.android.filament.gltfio.FilamentAsset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import studio.kernel.AssetId
import studio.render.scene3d.api.SceneViewer
import studio.render.scene3d.api.ViewerState
import studio.render.scene3d.camera.CameraOutput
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

/**
 * What the one live viewer needs, whatever it shows: loop, surface, quality, faults and handles.
 * [R] is what a touch gives. The model and the way it moves lie in the subclasses.
 */
internal abstract class NativeStage<R : Any>(
    private val owner: FilamentScene3d,
    private val asset: AssetId,
    private val lease: EngineHolder<NativeEngine>.Lease,
    private val tone: ToneMapper = ToneMapper.Filmic(),
) : SceneViewer,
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
    private var loader: ModelLoader<AssetId, FilamentAsset>? = null
    private var picker: Picker<R>? = null
    private var lastSurface: Surface? = null
    private var lastTime = IDLE
    private var visible = true
    protected var closed = false
        private set
    protected var reduced = false
        private set

    final override val state: StateFlow<ViewerState> = changes.asStateFlow()
    final override val renderScale: StateFlow<Double> = scale.asStateFlow()
    final override var frameCount = IDLE
        private set
    final override var width = DETACHED
        private set
    final override var height = DETACHED
        private set

    val attempts: Long get() = loop.frames

    fun readHistory(history: Array<Renderer.FrameInfo>): Int = checkNotNull(renderer).readHistory(history)

    /** Read, decode and dress the model with this. It is asked for once, before anything is loaded. */
    protected abstract fun driver(
        native: NativeEngine,
        target: NativeRenderer,
        handles: NativeHandles,
    ): ModelDriver<AssetId, FilamentAsset>

    /** Move on by so many seconds and return whether it moves. Called once a frame, when the model is there. */
    protected abstract fun advance(seconds: Double): Boolean

    protected abstract fun pose(target: NativeRenderer): CameraOutput

    protected abstract fun find(point: Point3?): R?

    /** Before a touch is looked up. */
    protected abstract fun hold()

    /** It moves without a finger and without being asked. */
    protected open val drifts: Boolean get() = false
    protected val effects: Quality get() = quality.current

    protected open fun resized() = Unit

    fun start() {
        faults.guard(SceneFault.ENGINE) {
            allowance(owner.allowance())
            val target = NativeRenderer(lease.instance.engine, handles, tone)
            renderer = target
            val source = driver(lease.instance, target, handles)
            val load =
                ModelLoader(owner.io, { task -> check(owner.handler.post(task)) }, source, loop::invalidate, ::state)
            loader =
                handles.keep(load, Resource.ASSETS) {
                    it.close()
                    check(!it.teardownFailed)
                }
            scheduleDeadline()
            load.load(asset)
        }
    }

    private fun state(next: LoadState<AssetId>) {
        if (closed) return
        when (next) {
            is LoadState.Loading -> changes.value = ViewerState.Loading(next.progress)
            is LoadState.Ready -> Unit
            is LoadState.Failed -> owner.onMain { if (!closed) faults.fail(next.reason) }
        }
    }

    final override fun attach(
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
            resized()
            lastSurface = surface
            scheduleDeadline()
            loop.visible(visible)
            loop.invalidate()
        }
    }

    final override fun detach() {
        if (closed || lastSurface == null) return
        faults.guard(SceneFault.ENGINE) {
            detachSurface()
            renderer?.surfaces?.close()
            faults.surfaceLost(now())
            scheduleDeadline()
        }
    }

    final override fun detachSurface() {
        loop.visible(false)
        lastSurface = null
        width = DETACHED
        height = DETACHED
        picker?.close()
        picker = null
    }

    final override fun visible(visible: Boolean) {
        this.visible = visible
        lastTime = IDLE
        loop.visible(visible && lastSurface != null)
    }

    /** Call after every change of the view. */
    protected fun moved() {
        quality.motion(true, now())
        loop.invalidate()
    }

    override fun reduceMotion(reduce: Boolean) {
        if (reduce == reduced) return
        reduced = reduce
        loop.invalidate()
    }

    final override fun allowance(level: Int) {
        val cuts = QualityCut.entries
        quality.allowance(cuts[cuts.lastIndex - level.coerceIn(cuts.indices)])
        scale.value = quality.current.scale
    }

    protected suspend fun touch(
        x: Float,
        y: Float,
    ): R? {
        val target = renderer ?: return null
        if (!canPick()) return null
        hold()
        return suspendCancellableCoroutine { reply ->
            faults.guard(SceneFault.ENGINE) {
                val surface = FilamentSurface(target.view, owner.handler)
                val next = picker ?: Picker(surface, ::find, loop::invalidate).also { picker = it }
                next.pick(x, y, world) { if (reply.isActive) reply.resume(it) }
            }
            if (closed && reply.isActive) reply.resume(null)
        }
    }

    private fun canPick(): Boolean = !closed && visible && lastSurface != null && state.value == ViewerState.Showing

    private fun frame(time: Long): Boolean {
        var again = false
        faults.guard(SceneFault.ENGINE) {
            val target = renderer ?: return@guard
            if (loader?.pump() != true) return@guard
            val delta = elapsed(time)
            lastTime = time
            val moving = advance(delta)
            quality.motion(moving, now())
            quality.restoreAtMs?.let {
                owner.handler.removeCallbacks(restore)
                owner.handler.postAtTime(restore, it)
            }
            val drawn = target.draw(pose(target), quality.current, time)
            if (drawn) presented()
            again = !drawn || drifts || moving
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

    final override fun failed(reason: SceneFault) {
        changes.value = ViewerState.Failed(asset, reason.name)
    }

    final override fun disableEngine() = owner.disable()

    final override fun releaseViewer() = close()

    // Observers use the terminal Failed state as their one-shot switch to stills.
    final override fun showStills() = Unit

    final override fun log(reason: SceneFault) {
        Log.w(LOG_TAG, reason.name)
    }

    fun replace() {
        close()
        if (changes.value !is ViewerState.Failed) changes.value = ViewerState.Failed(asset, "REPLACED")
    }

    final override fun close() {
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
            lease.close()
        }
    }
}
