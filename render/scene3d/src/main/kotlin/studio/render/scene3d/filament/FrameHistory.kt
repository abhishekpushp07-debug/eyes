package studio.render.scene3d.filament

import com.google.android.filament.Renderer
import studio.render.scene3d.api.Viewer3d

/** Opt-in benchmark reader. No sampling or history allocation on the player path. Main thread only. */
public class FrameHistory(
    viewer: Viewer3d,
) {
    private val source = viewer as NativeViewer
    private val history = Array(CAPACITY) { Renderer.FrameInfo() }
    private val initial = source.frameCount
    private val attempts = source.attempts
    private val frames = FrameCosts(System.nanoTime())
    private var sampled = initial
    private var submitted = UNSET
    public var skipped: Long = UNSET
        private set

    /** Read overlapping batches. Filament exposes up to 16 entries, newest first, after GPU completion. */
    public fun poll() {
        if (source.frameCount - sampled >= BATCH) {
            sampled = source.frameCount
            collect()
        }
    }

    public fun stop() {
        frames.end = System.nanoTime()
        submitted = source.frameCount - initial
        skipped = source.attempts - attempts - submitted
    }

    /** The following pinches advance native history. Include delayed orbit records, never pinch frames. */
    public fun finish(): List<Long> {
        collect()
        return frames.complete(submitted)
    }

    private fun collect() {
        frames.read(history, source.readHistory(history))
    }

    private companion object {
        const val CAPACITY = 16
        const val BATCH = 4
        const val UNSET = -1L
    }
}

internal class FrameCosts(
    private val from: Long,
) {
    var end = Long.MAX_VALUE
    private val costs = ArrayList<Long>()
    private var last = Int.MIN_VALUE

    fun read(
        history: Array<Renderer.FrameInfo>,
        count: Int,
    ) {
        for (index in count.dec() downTo FIRST) {
            val frame = history[index]
            if (frame.frameId <= last || frame.beginFrame !in from until end) continue
            last = frame.frameId
            // Pipelined stages overlap. Take the bottleneck duration, never the vsync gap or a smoothed value.
            val front = frame.endFrame - frame.beginFrame
            val back = frame.backendEndFrame - frame.backendBeginFrame
            val gpu = frame.gpuFrameDuration
            if (minOf(front, back, gpu) > INVALID) costs += maxOf(front, back, gpu)
        }
    }

    fun complete(submitted: Long): List<Long> {
        check(costs.size.toLong() == submitted) { "Incomplete Filament timings: ${costs.size}/$submitted" }
        return costs
    }

    private companion object {
        const val FIRST = 0
        const val INVALID = 0L
    }
}
