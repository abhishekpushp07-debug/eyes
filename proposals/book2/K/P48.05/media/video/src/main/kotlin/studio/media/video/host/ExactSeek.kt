package studio.media.video.host

// One serialized owner per paused clip. The host replaces prior work when it polls a new request.
internal class ExactSeek(
    private val clock: FrameClock,
    keyFrames: IntArray,
    initialFrame: Int = 0,
    private val ownsViewer: () -> Boolean = { true },
) {
    companion object {
        // Capture once, even if the first callback arrives after replay on the same viewer.
        fun forDecoder(clock: FrameClock, keyFrames: IntArray, initialFrame: Int, current: () -> Any?): ExactSeek {
            val decoder = current()
            return ExactSeek(clock, keyFrames, initialFrame) { decoder != null && current() === decoder }
        }
    }

    private val keys = keyFrames.copyOf()

    init {
        require(initialFrame in 0 until clock.frameCount)
        require(keys.firstOrNull() == 0)
        val halfSecond = clock.fps / 2
        for (i in 1 until keys.size) {
            require(keys[i] in 1 until clock.frameCount && keys[i] - keys[i - 1] in 1..halfSecond)
        }
        require(clock.frameCount - 1 - keys.last() <= halfSecond)
    }

    class Request(val keyFrame: Int, val target: Int, val scrubbing: Boolean)

    var displayed = initialFrame
        private set
    var target = initialFrame
        private set
    private var pending = false
    private var scrubbing = false
    private var active: Request? = null
    private var retired = false

    // Invalidate callbacks before returning the decoder, even if its refund must wait.
    fun retire() {
        retired = true
        active = null
        pending = false
        target = displayed
    }

    // A nested replacement can disown the viewer before the outer command returns.
    private fun live(): Boolean {
        if (!retired && !ownsViewer()) retire()
        return !retired
    }

    fun seekTo(frame: Int, dragging: Boolean = false) {
        if (!live()) return
        target = frame.coerceIn(0, clock.frameCount - 1)
        scrubbing = dragging
        pending = true
        active = null
    }

    // Always finish outside scrubbing mode, even when the last preview has already arrived.
    fun finishDrag() = seekTo(target)

    fun step(frames: Int) = seekTo((target.toLong() + frames).coerceIn(0, clock.frameCount - 1L).toInt())

    fun poll(): Request? {
        if (!live() || !pending) return null
        pending = false
        val index = keys.binarySearch(target)
        val key = keys[if (index >= 0) index else -index - 2]
        return Request(key, target, scrubbing).also { active = it }
    }

    // Publish only an exact picture from this request, even if an older one had the same target.
    fun accept(request: Request, decodedFrame: Int): Boolean {
        if (!live() || active !== request || decodedFrame != request.target) return false
        displayed = decodedFrame
        active = null
        return true
    }

    var speed = 1f
        private set
    val pitch = 1f

    fun speed(times: Float) {
        if (live() && (times == 0.5f || times == 1f)) speed = times
    }
}
