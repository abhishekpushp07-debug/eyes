package studio.render.scene3d.pick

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
