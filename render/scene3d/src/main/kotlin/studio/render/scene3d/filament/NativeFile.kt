package studio.render.scene3d.filament

import com.google.android.filament.Engine
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import studio.kernel.AssetId

private const val ONE = 1

/** What every model out of a file needs: a decoder, its textures and an entry in the accounts. */
internal abstract class NativeFile(
    protected val engine: Engine,
    handles: NativeHandles,
) : ModelDriver<AssetId, FilamentAsset> {
    private val provider =
        handles.keep(UbershaderProvider(engine), Resource.ASSETS) {
            it.destroyMaterials()
            it.destroy()
        }
    private val loader =
        handles.keep(AssetLoader(engine, provider, engine.entityManager), Resource.ASSETS) { it.destroy() }
    private val resources = handles.keep(ResourceLoader(engine), Resource.ASSETS) { it.destroy() }
    private var accounted: Accounting.Viewer? = null
    private var started = false

    /** What is wrong with the file, when it is refused before anything native was made of it. */
    protected abstract val refusal: SceneFault
    final override val failure: SceneFault get() = if (started) SceneFault.RESOURCE else refusal

    final override fun create(bytes: ByteArray): FilamentAsset = checkNotNull(loader.createAsset(bytes.direct()))

    /** Enter the model with [extra] handles of its surroundings into the accounts and send its textures on their way. */
    protected fun begin(
        asset: FilamentAsset,
        pixels: TexturePlan,
        extra: Resources = Resources(),
        rig: String? = null,
    ) {
        val own =
            Resources(
                ONE,
                pixels.formats.size,
                asset.instance.materialInstances.size,
                asset.entities.size,
                pixels.bytes,
            )
        accounted = ProcessEngine.accounting.track(rig, own + extra) { loader.destroyAsset(asset) }
        started = true
        check(resources.asyncBeginLoad(asset))
    }

    final override fun updateResources(asset: FilamentAsset): Float {
        resources.asyncUpdateLoad()
        return resources.asyncGetLoadProgress()
    }

    override fun destroy(asset: FilamentAsset) {
        try {
            if (started) resources.asyncCancelLoad()
        } finally {
            val live = accounted
            if (live == null) {
                loader.destroyAsset(asset)
            } else {
                live.close()
                ProcessEngine.accounting.trimLow()
            }
            resources.evictResourceData()
        }
    }
}
