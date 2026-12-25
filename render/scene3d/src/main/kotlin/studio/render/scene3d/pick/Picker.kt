package studio.render.scene3d.pick

import android.opengl.Matrix
import android.os.Handler
import com.google.android.filament.View

internal fun interface VisibleSurface {
    fun request(
        x: Float,
        y: Float,
        result: (Point3?) -> Unit,
    )
}

/** Serial on the renderer thread. Detach invalidates pending replies and resolves the caller. */
internal class Picker<R : Any>(
    private val surface: VisibleSurface,
    parts: List<Hotspot<R>>,
    private val invalidate: () -> Unit,
) : AutoCloseable {
    private val parts = parts.toList()
    private var generation = FIRST_GENERATION
    private var pending: ((R?) -> Unit)? = null
    private var closed = false

    fun pick(
        x: Float,
        y: Float,
        pose: ModelTransform,
        result: (R?) -> Unit,
    ) {
        if (closed || !x.isFinite() || !y.isFinite() || x < ORIGIN || y < ORIGIN) {
            result(null)
            return
        }
        val previous = pending
        val token = ++generation
        pending = result
        previous?.invoke(null)
        if (token != generation) return
        surface.request(x, y) { point ->
            if (token == generation) {
                val callback = pending
                pending = null
                val local = point?.let(pose::toModel)
                callback?.invoke(HotspotMath.hit(local, parts))
            }
        }
        if (!closed) invalidate()
    }

    override fun close() {
        closed = true
        generation++
        val old = pending
        pending = null
        old?.invoke(null)
    }

    private companion object {
        const val FIRST_GENERATION = 0L
        const val ORIGIN = 0f
    }
}

/**
 * Filament's pick callback outlives the originating pose and can even outlive the view.
 * Capture both matrices before enqueueing. Never consult the native objects from the callback.
 */
internal class FilamentSurface(
    private val view: View,
    private val handler: Handler,
) : VisibleSurface {
    override fun request(
        x: Float,
        y: Float,
        result: (Point3?) -> Unit,
    ) {
        val viewport = view.viewport
        val width = viewport.width
        val height = viewport.height
        if (x !in ORIGIN..<width.toFloat() || y !in ORIGIN..<height.toFloat()) return result(null)

        val camera = view.camera ?: return result(null)
        val projection = camera.getProjectionMatrix(DoubleArray(MATRIX))
        val inverse = FloatArray(MATRIX)
        val projected = FloatArray(MATRIX) { projection[it].toFloat() }
        if (!Matrix.invertM(inverse, OFFSET, projected, OFFSET)) return result(null)
        val world = FloatArray(MATRIX)
        val model = camera.getModelMatrix(DoubleArray(MATRIX))
        Matrix.multiplyMM(world, OFFSET, FloatArray(MATRIX) { model[it].toFloat() }, OFFSET, inverse, OFFSET)
        view.pick(x.toInt(), height.dec() - y.toInt(), handler) { hit ->
            val point = if (hit.renderable == NO_ENTITY) null else unproject(world, width, height, hit.fragCoords)
            result(point)
        }
    }

    private fun unproject(
        world: FloatArray,
        width: Int,
        height: Int,
        fragment: FloatArray,
    ): Point3? {
        // fragCoords.z is already reversed from the depth buffer into GL convention.
        val clip =
            floatArrayOf(
                RANGE * fragment[X] / width - ONE,
                RANGE * fragment[Y] / height - ONE,
                RANGE * fragment[Z] - ONE,
                ONE,
            )
        val position = FloatArray(clip.size)
        Matrix.multiplyMV(position, OFFSET, world, OFFSET, clip, OFFSET)
        val w = position[W].toDouble()
        return Point3(position[X] / w, position[Y] / w, position[Z] / w).takeIf(Point3::finite)
    }

    private companion object {
        const val MATRIX = 16
        const val ORIGIN = 0f
        const val NO_ENTITY = 0
        const val OFFSET = 0
        const val X = 0
        const val Y = 1
        const val Z = 2
        const val W = 3
        const val RANGE = 2f
        const val ONE = 1f
    }
}
