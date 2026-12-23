package studio.render.scene3d.host

private const val NO_FRAMES = 0L

/** Post is one-shot and asynchronous. All operations run on the surface owner thread. */
internal interface FrameClock {
    fun post(frame: (Long) -> Unit)

    fun remove(frame: (Long) -> Unit)
}

internal class RenderLoop(
    private val clock: FrameClock,
    private val drawAndContinue: (frameTimeNanos: Long) -> Boolean,
) : AutoCloseable {
    private val frame: (Long) -> Unit = ::onFrame
    private var visible = false
    private var dirty = false
    private var pending = false
    private var closed = false

    var frames = NO_FRAMES
        private set

    fun invalidate() {
        if (closed) return
        dirty = true
        update()
    }

    fun visible(value: Boolean) {
        visible = value
        update()
    }

    private fun update() {
        val request = visible && dirty && !closed
        if (pending == request) return
        pending = request
        if (request) clock.post(frame) else clock.remove(frame)
    }

    private fun onFrame(timeNanos: Long) {
        if (!pending) return
        pending = false
        dirty = false
        // A texture or interaction may invalidate again inside draw.
        if (drawAndContinue(timeNanos)) dirty = true
        frames++
        update()
    }

    override fun close() {
        closed = true
        update()
    }
}
