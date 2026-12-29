package studio.render.scene3d.filament

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.android.filament.Engine
import com.google.android.filament.Filament
import com.google.android.filament.Texture
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.utils.Utils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.kernel.AssetId
import studio.render.scene3d.api.Availability
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.PlaceScene
import studio.render.scene3d.api.PlaceViewer
import studio.render.scene3d.api.Scene3d
import studio.render.scene3d.api.Viewer3d
import studio.render.scene3d.fake.FakePlace
import studio.render.scene3d.fake.FakeStage
import studio.render.scene3d.fake.FakeViewer3d
import java.util.concurrent.Executor
import java.util.concurrent.Executors

private const val FULL_ALLOWANCE = 4
private const val DISABLED = 0
private const val BASE_SURFACE = -14605011
private const val MAX_FILTER = 4
internal const val LOG_TAG = "Studio3d"

/** The application supplies pack reads. They run on a serial IO executor, never in a frame callback. */
public class FilamentScene3d(
    context: Context,
    internal val readModel: (AssetId) -> ByteArray,
    internal val reference: Boolean = false,
    private val floor: Boolean = false,
    private val policy: ScenePolicy = ScenePolicy(),
) : Scene3d,
    AutoCloseable {
    private val app = context.applicationContext
    private var registered = false
    private var closed = false
    private var viewer: NativeStage<*>? = null
    private val status = MutableStateFlow<Availability>(Availability.NotProbed)
    override val availability: StateFlow<Availability> = status.asStateFlow()
    internal val io: Executor get() = policy.io ?: ProcessEngine.io
    internal val live: Resources get() = ProcessEngine.accounting.live
    internal val handler: Handler get() = ProcessEngine.handler
    internal val assets get() = app.assets
    internal val rigs = LightRigs(policy.rigs.mapNotNullValues()) { Log.w(LOG_TAG, "Using desk for unknown rig") }

    // Retire a failed engine before another viewer opens. Only rejected delivery comes from IO.
    internal fun onMain(action: () -> Unit) {
        if (Thread.currentThread() === handler.looper.thread) action() else handler.post(action)
    }

    internal fun background(token: String): Int = policy.background(token)

    internal fun allowance(): Int = policy.allowance()

    override fun open(model: ModelRef): Viewer3d =
        live { NativeViewer(this, model, it) } ?: FakeViewer3d(model).refused(status.value)

    override fun openPlace(place: PlaceScene): PlaceViewer =
        live { NativePlace(this, place, it) } ?: FakePlace(place).refused(status.value)

    /** One live viewer in a process, whatever it shows: the one before it is closed first. Null when there can be none. */
    private fun <N : NativeStage<*>> live(make: (EngineHolder<NativeEngine>.Lease) -> N): N? {
        if (closed || Looper.myLooper() != Looper.getMainLooper()) return refuse(Refusal.ENGINE)
        return try {
            val manager = app.getSystemService(ActivityManager::class.java)
            val version = manager?.deviceConfigurationInfo?.reqGlEsVersion ?: DISABLED
            val probe = Probe(version, floor, policy.allowFloor, allowance() > DISABLED)
            val holder = ProcessEngine.holder
            val lease =
                holder.open(probe) { ProcessEngine.viewer?.replace() }
                    ?: return refuse(holder.refusal ?: Refusal.ENGINE)
            if (!registered) {
                app.registerComponentCallbacks(callbacks)
                registered = true
            }
            val next = make(lease)
            viewer = next
            ProcessEngine.viewer = next
            status.value = Availability.Ready
            next.start()
            next
        } catch (_: LinkageError) {
            refuse(Refusal.ENGINE, ::disable)
        } catch (_: Exception) {
            refuse(Refusal.ENGINE, ::disable)
        }
    }

    private fun refuse(
        reason: Refusal,
        retire: (() -> Unit)? = null,
    ): Nothing? {
        status.refuse(reason, retire)
        return null
    }

    internal fun disable() {
        ProcessEngine.holder.fail()
        status.value = Availability.Unavailable(Refusal.ENGINE.name)
    }

    internal fun released(session: NativeStage<*>) {
        if (viewer === session) viewer = null
        if (ProcessEngine.viewer === session) ProcessEngine.viewer = null
    }

    override fun close() {
        if (closed) return
        closed = true
        if (registered) app.unregisterComponentCallbacks(callbacks)
        viewer?.close()
        ProcessEngine.holder.trim()
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    private val callbacks =
        object : ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig: Configuration) = Unit

            override fun onLowMemory() = onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)

            override fun onTrimMemory(level: Int) {
                if (closed) return
                if (level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) {
                    ProcessEngine.holder.trimCritical { ProcessEngine.viewer?.critical() }
                } else {
                    ProcessEngine.accounting.trimLow()
                    ProcessEngine.holder.trim()
                }
            }
        }
}

/** What stands in for a viewer that could not be opened says why. */
internal fun <F : FakeStage> F.refused(by: Availability): F = apply { fail((by as Availability.Unavailable).reason) }

internal fun MutableStateFlow<Availability>.refuse(
    reason: Refusal,
    retire: (() -> Unit)? = null,
    log: (String) -> Unit = { Log.w(LOG_TAG, it) },
) {
    val next = Availability.Unavailable(reason.name)
    // Retirement also sets availability, so compare with the status before retiring.
    if (value != next) log(reason.name)
    retire?.invoke()
    value = next
}

public data class ScenePolicy(
    val allowFloor: Boolean = false,
    val allowance: () -> Int = { FULL_ALLOWANCE },
    val background: (token: String) -> Int = { BASE_SURFACE },
    val rigs: Map<String, Map<String, String>> = emptyMap(),
    val io: Executor? = null,
)

private fun Map<String, Map<String, String>>.mapNotNullValues(): Map<String, LightRig> =
    entries.mapNotNull { (name, fields) -> LightRig.parse(fields)?.let { name to it } }.toMap()

internal class NativeEngine(
    val engine: Engine,
    val caps: TextureCaps,
)

/** A process owns one engine. View-scoped handles are returned before the final lease is released. */
internal object ProcessEngine : EngineDriver<NativeEngine> {
    val handler = Handler(Looper.getMainLooper())
    val io: Executor by lazy { Executors.newSingleThreadExecutor() }
    val holder = EngineHolder(Looper.getMainLooper().thread, this, ::later)
    val accounting = Accounting()
    var viewer: NativeStage<*>? = null

    private fun later(
        delay: Long,
        action: () -> Unit,
    ): () -> Unit {
        val task = Runnable(action)
        check(handler.postDelayed(task, delay))
        return { handler.removeCallbacks(task) }
    }

    override fun create(): NativeEngine {
        Filament.init()
        Gltfio.init()
        Utils.init()
        val engine = Engine.create(Engine.Backend.OPENGL)
        var success = false
        try {
            fun supports(format: Texture.InternalFormat) = Texture.isTextureFormatSupported(engine, format)
            val caps =
                TextureCaps(
                    astc = supports(Texture.InternalFormat.RGBA_ASTC_4x4),
                    etc2 = supports(Texture.InternalFormat.ETC2_EAC_SRGBA8),
                    maxAnisotropy = MAX_FILTER,
                    bc3Linear = supports(Texture.InternalFormat.DXT5_RGBA),
                    bc3Srgb = supports(Texture.InternalFormat.DXT5_SRGBA),
                )
            return NativeEngine(engine, caps).also { success = true }
        } finally {
            if (!success) engine.destroy()
        }
    }

    override fun destroy(
        engine: NativeEngine,
        resource: Resource,
    ) {
        when (resource) {
            Resource.VIEWS -> viewer?.replace()
            Resource.SCENES, Resource.ASSETS, Resource.RENDERER, Resource.SWAP_CHAIN -> Unit
            Resource.ENGINE -> check(accounting.releaseIdle { engine.engine.destroy() })
        }
    }
}
