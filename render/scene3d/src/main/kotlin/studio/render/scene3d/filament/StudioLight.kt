package studio.render.scene3d.filament

import com.google.android.filament.Box
import com.google.android.filament.Colors
import com.google.android.filament.IndexBuffer
import com.google.android.filament.LightManager
import com.google.android.filament.Material
import com.google.android.filament.RenderableManager
import com.google.android.filament.VertexBuffer
import com.google.android.filament.utils.KTX1Loader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.sin

private const val NO_ROTATION = 0f
private const val UNIT = 1f
private const val CHANNELS = 3
private const val FIRST = 0
private const val ONE = 1
private const val QUAD = 4
private const val EXTENT = 5f
private const val INDICES = 6
private const val FLOATS = QUAD * CHANNELS
private const val THIRD: Short = 2
private const val LAST: Short = 3
private const val START: Short = 0
private const val NEXT: Short = 1

internal data class LightFiles(
    val environment: ByteArray,
    val ground: ByteArray,
)

internal fun ByteArray.direct(): ByteBuffer =
    ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder()).apply {
        put(this@direct)
        flip()
    }

internal class StudioLight(
    renderer: NativeRenderer,
    handles: NativeHandles,
    private val rig: LightRig,
    shadows: Int,
    files: LightFiles,
) {
    private val engine = renderer.engine
    private val key =
        handles.keep(engine.entityManager.create(), Resource.ASSETS) {
            engine.destroyEntity(it)
            engine.entityManager.destroy(it)
        }

    init {
        val environment = rig.environment
        val bundle = KTX1Loader.createIndirectLight(engine, files.environment.direct())
        val cube = bundle.cubemap
        val light = bundle.indirectLight
        val texture = RigTexture(handles, ProcessEngine.accounting) { cube?.let(engine::destroyTexture) }
        texture.indirect { light?.let(engine::destroyIndirectLight) }
        checkNotNull(cube)
        texture.track(environment.id, files.environment.size.toLong())
        val indirect = checkNotNull(light)
        val theta = Math.toRadians(environment.rotation)
        val c = cos(theta).toFloat()
        val s = sin(theta).toFloat()
        val z = NO_ROTATION
        indirect.setRotation(floatArrayOf(c, z, -s, z, UNIT, z, s, z, c))
        indirect.intensity = environment.intensityLux.toFloat()
        renderer.scene.indirectLight = indirect
        val options = LightManager.ShadowOptions()
        options.mapSize = shadows
        options.shadowBulbRadius = rig.key.shadowRadius.toFloat()
        val colour = Colors.cct(rig.key.kelvin.toFloat(), FloatArray(CHANNELS))
        LightManager
            .Builder(LightManager.Type.DIRECTIONAL)
            .intensity(rig.key.lux.toFloat())
            .color(colour)
            .castShadows(true)
            .shadowOptions(options)
            .build(engine, key)
        renderer.scene.addEntity(key)
    }

    fun rotate(
        yaw: Double,
        pitch: Double,
    ) {
        val direction = rig.direction(yaw, pitch)
        val manager = engine.lightManager
        val instance = manager.getInstance(key)
        manager.setDirection(instance, direction.x.toFloat(), direction.y.toFloat(), direction.z.toFloat())
    }
}

/** A transparent receiver contributes just the key's shadow. Its shader is precompiled with matc. */
internal fun receiver(
    renderer: NativeRenderer,
    handles: NativeHandles,
    bytes: ByteArray,
    box: Box,
) {
    val engine = renderer.engine
    val group = Resource.ASSETS
    val material = Material.Builder().payload(bytes.direct()).build(engine)
    handles.keep(material, group, engine::destroyMaterial)
    val vertices =
        VertexBuffer
            .Builder()
            .bufferCount(ONE)
            .vertexCount(QUAD)
            .attribute(VertexBuffer.VertexAttribute.POSITION, FIRST, VertexBuffer.AttributeType.FLOAT3)
            .build(engine)
    handles.keep(vertices, group, engine::destroyVertexBuffer)
    vertices.setBufferAt(engine, FIRST, corners(box))
    val indices =
        IndexBuffer
            .Builder()
            .indexCount(
                INDICES,
            ).bufferType(IndexBuffer.Builder.IndexType.USHORT)
            .build(engine)
    handles.keep(indices, group, engine::destroyIndexBuffer)
    val triangle = ByteBuffer.allocateDirect(INDICES * Short.SIZE_BYTES).order(ByteOrder.nativeOrder()).asShortBuffer()
    triangle.put(shortArrayOf(START, THIRD, NEXT, START, LAST, THIRD)).flip()
    indices.setBuffer(engine, triangle)
    val entity = renderer.entity()
    RenderableManager
        .Builder(ONE)
        .geometry(FIRST, RenderableManager.PrimitiveType.TRIANGLES, vertices, indices)
        .material(FIRST, material.defaultInstance)
        .receiveShadows(true)
        .castShadows(false)
        .culling(false)
        .build(engine, entity)
    renderer.scene.addEntity(entity)
}

private fun corners(box: Box): ByteBuffer {
    val buffer = ByteBuffer.allocateDirect(FLOATS * Float.SIZE_BYTES).order(ByteOrder.nativeOrder())
    val x = box.centerX
    val y = box.centerY - box.halfExtentY
    val z = box.centerZ
    val side = maxOf(box.halfExtentX, box.halfExtentZ, box.halfExtentY) * EXTENT
    buffer.asFloatBuffer().apply {
        put(x - side).put(y).put(z - side)
        put(x + side).put(y).put(z - side)
        put(x + side).put(y).put(z + side)
        put(x - side).put(y).put(z + side)
    }
    return buffer
}
