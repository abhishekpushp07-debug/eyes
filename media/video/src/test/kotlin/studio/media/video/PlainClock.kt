package studio.media.video

import studio.media.video.api.ClipRef
import kotlin.math.ceil

/** The same rules once more, written as plainly as can be. All films last whole seconds, all waits are even. */
@Suppress("MagicNumber") // A second has a thousand.
internal class PlainClock(
    var clip: ClipRef,
    private var loop: Boolean,
) {
    private val waiting = mutableListOf<Pair<ClipRef, Boolean>>()
    private val length get() = clip.frameCount * 1_000 / clip.fps
    private var at = 0
    private var ended = false
    var running = false
    var half = false

    fun frame() = minOf(at * clip.fps / 1_000, clip.frameCount - 1)

    fun pass(ms: Int) {
        var left = if (half) ms / 2 else ms
        while (running && left > 0) {
            val here = minOf(left, length - at)
            at += here
            left -= here
            if (at == length) turn()
        }
    }

    private fun turn() {
        if (waiting.isEmpty() && !loop) {
            running = false
            ended = true
            return
        }
        at = 0
        val next = waiting.removeFirstOrNull() ?: return
        clip = next.first
        loop = next.second
    }

    fun play() {
        if (ended) at = 0
        ended = false
        running = true
    }

    fun standsOn(frame: Int) = !running && !ended && frame.coerceIn(0, clip.frameCount - 1) == frame()

    fun seek(frame: Int) {
        stand(frame)
        ended = false
    }

    fun stand(frame: Int) {
        at = ceil(frame.coerceIn(0, clip.frameCount - 1) * 1_000.0 / clip.fps).toInt()
    }

    fun next(
        clip: ClipRef,
        loop: Boolean,
        visible: Boolean,
    ) {
        waiting += clip to loop
        if (!ended) return
        turn()
        ended = false
        running = visible
    }
}
