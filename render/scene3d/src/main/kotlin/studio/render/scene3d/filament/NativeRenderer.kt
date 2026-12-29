package studio.render.scene3d.filament

import android.view.Surface
import com.google.android.filament.Camera
import com.google.android.filament.ColorGrading
import com.google.android.filament.Colors
import com.google.android.filament.Engine
import com.google.android.filament.Renderer
import com.google.android.filament.SwapChain
import com.google.android.filament.ToneMapper
import com.google.android.filament.View
import com.google.android.filament.Viewport
import studio.render.scene3d.camera.CameraOutput
import studio.render.scene3d.host.RenderSize
import studio.render.scene3d.host.SurfaceDriver
import studio.render.scene3d.host.SwapChainOwner

/** Register each handle as it is created, including those created during partial initialisation. */
internal class NativeHandles : AutoCloseable {
    private val owned = Resource.entries.associateWith { ArrayDeque<() -> Unit>() }

    fun <T> keep(
        value: T,
        group: Resource,
        destroy: (T) -> Unit,
    ): T {
        owned.getValue(group).addFirst { destroy(value) }
        return value
    }

    override fun close() {
        var complete = true
        for (group in owned.values) {
            while (group.isNotEmpty()) {
                val release = group.removeFirst()
                try {
                    release()
                } catch (_: LinkageError) {
                    complete = false
                } catch (_: Exception) {
                    complete = false
                }
            }
        }
        check(complete)
    }
}

/** Register both native releases before accounting can fail. A light still owns its cubemap. */
internal class RigTexture(
    handles: NativeHandles,
    private val accounting: Accounting,
    destroy: () -> Unit,
) {
    private var releaseLight: (() -> Unit)? = null
    private var tracked = false
    private var released = false

    init {
        handles.keep(destroy, Resource.ASSETS) { release ->
            val indirect = releaseLight
            releaseLight = null
            indirect?.invoke()
            release()
            released = true
            if (tracked) accounting.trimLow()
        }
    }

    fun indirect(destroy: () -> Unit) {
        releaseLight = destroy
    }

    fun track(
        id: String,
        bytes: Long,
    ) {
        val size = Resources(textures = LIGHT_TEXTURE, textureBytes = bytes)
        accounting.cacheRig(id, size) { check(released) }
        tracked = true
    }

    private companion object {
        const val LIGHT_TEXTURE = 1
    }
}

internal class NativeRenderer(
    val engine: Engine,
    private val handles: NativeHandles,
    tone: ToneMapper,
) : SurfaceDriver<Surface, SwapChain> {
    val view = handles.keep(engine.createView(), Resource.VIEWS, engine::destroyView)
    val scene = handles.keep(engine.createScene(), Resource.SCENES, engine::destroyScene)
    private val renderer = handles.keep(engine.createRenderer(), Resource.RENDERER, engine::destroyRenderer)
    val surfaces = handles.keep(SwapChainOwner(this), Resource.SWAP_CHAIN) { it.close() }
    private val camera = engine.createCamera(entity())
    private var projection: RenderSize? = null
    private var swap: SwapChain? = null
    private var activeQuality: Quality? = null
    private var lights: StudioLight? = null

    init {
        view.scene = scene
        view.camera = camera
        view.shadowType = View.ShadowType.PCSS
        val grading = ColorGrading.Builder().toneMapper(tone).build(engine)
        view.colorGrading = handles.keep(grading, Resource.ASSETS, engine::destroyColorGrading)
    }

    fun entity(): Int =
        handles.keep(engine.entityManager.create(), Resource.ASSETS) {
            engine.destroyEntity(it)
            engine.entityManager.destroy(it)
        }

    fun illuminate(
        rig: LightRig,
        argb: Int,
        shadows: Int,
        files: LightFiles,
    ) {
        clear(channel(argb, RED), channel(argb, GREEN), channel(argb, BLUE))
        camera.setExposure(APERTURE, Math.scalb(EXPOSURE, -rig.exposureEv.toInt()), ISO)
        lights = StudioLight(this, handles, rig, shadows, files)
    }

    /** Behind a picture that keeps its colours the background must be the very colour of the screen around it. */
    fun backdrop(argb: Int) = clear(linear(argb, RED), linear(argb, GREEN), linear(argb, BLUE))

    private fun clear(
        red: Double,
        green: Double,
        blue: Double,
    ) {
        val options = Renderer.ClearOptions()
        options.clear = true
        options.setClearColor(red, green, blue, OPAQUE)
        renderer.clearOptions = options
    }

    private fun linear(
        color: Int,
        shift: Int,
    ): Double {
        val value = channel(color, shift).toFloat()
        return Colors.toLinear(value, value, value, FloatArray(CHANNELS)).first().toDouble()
    }

    fun light(
        yaw: Double,
        pitch: Double,
    ) {
        lights?.rotate(yaw, pitch)
    }

    fun floor(
        ground: ByteArray,
        box: com.google.android.filament.Box,
    ) {
        receiver(this, handles, ground, box)
    }

    private fun channel(
        color: Int,
        shift: Int,
    ): Double = ((color ushr shift) and BYTE_MASK).toDouble() / BYTE_MASK

    fun readHistory(history: Array<Renderer.FrameInfo>): Int = renderer.getFrameInfoHistory(history)

    fun draw(
        pose: CameraOutput,
        quality: Quality,
        time: Long,
    ): Boolean {
        val surface = swap ?: return false
        val size = projection ?: return false
        if (activeQuality != quality) applyQuality(quality)
        camera.lookAt(pose.eye, pose.target, pose.up)
        val side = pose.right(size.aspect)
        camera.setProjection(PERSPECTIVE, -side, side, pose.bottom, pose.top, pose.near, pose.far)
        if (!renderer.beginFrame(surface, time)) return false
        try {
            renderer.render(view)
        } finally {
            renderer.endFrame()
            surfaces.frameSubmitted()
        }
        return true
    }

    private fun applyQuality(quality: Quality) {
        view.antiAliasing = if (quality.fxaa) View.AntiAliasing.FXAA else View.AntiAliasing.NONE
        view.multiSampleAntiAliasingOptions =
            View.MultiSampleAntiAliasingOptions().apply {
                enabled = quality.samples > SINGLE
                sampleCount = quality.samples
            }
        // A baked picture has its shadows and its glow in it.
        val lit = lights != null
        view.ambientOcclusionOptions =
            View.AmbientOcclusionOptions().apply { enabled = lit && quality.ambientOcclusion }
        view.bloomOptions =
            View.BloomOptions().apply {
                strength = quality.bloomStrength.toFloat()
                enabled = lit && strength > NO_BLOOM
            }
        view.dynamicResolutionOptions =
            View.DynamicResolutionOptions().apply {
                enabled = true
                minScale = quality.dynamicFloor.toFloat()
                maxScale = FULL_SCALE
            }
        activeQuality = quality
    }

    override fun create(surface: Surface): SwapChain = engine.createSwapChain(surface).also { swap = it }

    override fun viewportAndProjection(
        chain: SwapChain,
        size: RenderSize,
    ) {
        projection = size
        view.viewport = Viewport(OFFSET, OFFSET, size.width, size.height)
    }

    override fun flushAndWait() {
        engine.flushAndWait()
    }

    override fun destroy(chain: SwapChain) {
        swap = null
        engine.destroySwapChain(chain)
    }

    private companion object {
        const val OFFSET = 0
        const val RED = 16
        const val GREEN = 8
        const val BLUE = 0
        const val OPAQUE = 1.0
        const val BYTE_MASK = 255
        const val EXPOSURE = 1f
        const val APERTURE = 1f
        const val ISO = 100f
        const val CHANNELS = 3
        val PERSPECTIVE = Camera.Projection.PERSPECTIVE
        const val SINGLE = 1
        const val NO_BLOOM = 0f
        const val FULL_SCALE = 1f
    }
}
