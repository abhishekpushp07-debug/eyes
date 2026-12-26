package studio.render.scene3d.filament

import com.google.android.filament.Box
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import studio.kernel.AssetId
import studio.render.scene3d.api.ModelRef
import studio.render.scene3d.api.RegionId
import studio.render.scene3d.camera.CameraLimits
import studio.render.scene3d.camera.OrbitCamera
import studio.render.scene3d.camera.Sphere
import studio.render.scene3d.pick.Hotspot
import studio.render.scene3d.pick.Point3
import kotlin.math.hypot

private const val SETTLE = 24.0
private const val LIGHT_TEXTURE = 1
private const val SCENE_ENTITIES = 3
private const val GROUND_MATERIAL = 1
private const val MODEL_COUNT = 1
private const val POSITION_X = 12
private const val POSITION_Y = 13
private const val POSITION_Z = 14
private const val MATRIX = 16
private const val NO_ENTITY = 0

internal class NativeModel(
    private val owner: FilamentScene3d,
    private val model: ModelRef,
    private val renderer: NativeRenderer,
    private val native: NativeEngine,
    private val handles: NativeHandles,
) : ModelDriver<AssetId, FilamentAsset> {
    private val engine = native.engine
    private val preflight = ModelPreflight(native.caps, owner.reference)
    private val rig = owner.rigs.resolve(model.rig)
    private val provider =
        handles.keep(UbershaderProvider(engine), Resource.ASSETS) {
            it.destroyMaterials()
            it.destroy()
        }
    private val loader =
        handles.keep(AssetLoader(engine, provider, engine.entityManager), Resource.ASSETS) { it.destroy() }
    private val resources = handles.keep(ResourceLoader(engine), Resource.ASSETS) { it.destroy() }
    private var files: LightFiles? = null
    private var textures: TexturePlan? = null
    private var accounted: Accounting.Viewer? = null
    private var started = false

    override val failure: SceneFault get() = if (started) SceneFault.RESOURCE else preflight.failure
    var camera: OrbitCamera? = null
        private set
    var parts = emptyList<Hotspot<RegionId>>()
        private set

    override fun read(id: AssetId): ByteArray {
        val bytes = owner.readModel(id)
        textures = preflight.inspect(bytes)
        val environment = owner.assets.open("rigs/${rig.environment.id}.ktx").use { it.readBytes() }
        val ground = owner.assets.open("ground.filamat").use { it.readBytes() }
        files = LightFiles(environment, ground)
        return bytes
    }

    override fun create(bytes: ByteArray): FilamentAsset = checkNotNull(loader.createAsset(bytes.direct()))

    override fun startResources(asset: FilamentAsset) {
        check(asset.resourceUris.isEmpty())
        val light = checkNotNull(files)
        val pixels = checkNotNull(textures)
        val shadowSize = Quality(owner.reference, QualityCut.NONE, true).shadowSize
        renderer.illuminate(rig, owner.background(rig.backgroundToken), shadowSize, light)
        account(asset, light, pixels)
        started = true
        check(resources.asyncBeginLoad(asset))
    }

    private fun account(
        asset: FilamentAsset,
        light: LightFiles,
        pixels: TexturePlan,
    ) {
        val accounting = ProcessEngine.accounting
        val id = rig.environment.id
        val rigSize = Resources(textures = LIGHT_TEXTURE, textureBytes = light.environment.size.toLong())
        // The engine holds no idle rig textures. A close immediately trims this one-use entry.
        accounting.cacheRig(id, rigSize) { }
        val live =
            Resources(
                MODEL_COUNT,
                pixels.formats.size,
                asset.instance.materialInstances.size + GROUND_MATERIAL,
                asset.entities.size + SCENE_ENTITIES,
                pixels.bytes,
            )
        accounted = accounting.track(id, live) { loader.destroyAsset(asset) }
    }

    override fun updateResources(asset: FilamentAsset): Float {
        resources.asyncUpdateLoad()
        return resources.asyncGetLoadProgress()
    }

    override fun publishAndFrame(asset: FilamentAsset) {
        val bounds = asset.boundingBox
        val sphere = bounds.sphere()
        val opening = orbit(sphere)
        parts =
            model.hotspots.map {
                val entity = asset.getFirstEntityByName(it.node)
                check(entity != NO_ENTITY)
                val manager = engine.transformManager
                val transform = manager.getWorldTransform(manager.getInstance(entity), FloatArray(MATRIX))
                val x = transform[POSITION_X].toDouble()
                val y = transform[POSITION_Y].toDouble()
                val z = transform[POSITION_Z].toDouble()
                Hotspot(it.region, Point3(x, y, z), it.radiusMm)
            }
        check(asset.renderableEntities.isNotEmpty())
        renderer.scene.addEntities(asset.renderableEntities)
        renderer.floor(checkNotNull(files).ground, bounds)
        files = null
        asset.releaseSourceData()
        camera = opening
    }

    private fun orbit(sphere: Sphere): OrbitCamera {
        val pose = model.camera
        val limits =
            CameraLimits(
                pose.nearest * sphere.radius,
                pose.farthest * sphere.radius,
                pose.pitchRange.bottom,
                pose.pitchRange.top,
            )
        return OrbitCamera(limits, pose.yaw, pose.pitch, pose.distance * sphere.radius, SETTLE).also {
            it.place(sphere)
        }
    }

    private fun Box.sphere(): Sphere {
        val ground = hypot(halfExtentX.toDouble(), halfExtentZ.toDouble())
        return Sphere(centerX.toDouble(), centerY.toDouble(), centerZ.toDouble(), hypot(ground, halfExtentY.toDouble()))
    }

    override fun destroy(asset: FilamentAsset) {
        try {
            if (started) resources.asyncCancelLoad()
        } finally {
            val live = accounted
            if (live == null) loader.destroyAsset(asset) else live.close()
            ProcessEngine.accounting.trimLow()
            resources.evictResourceData()
            files = null
        }
    }
}
