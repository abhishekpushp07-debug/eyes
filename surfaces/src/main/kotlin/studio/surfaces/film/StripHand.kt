package studio.surfaces.film

import androidx.compose.animation.core.AnimationScope
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import studio.ui.kit.tokens.MotionTokens

/** The strip under a finger. It lies finer than by whole frames, so it follows the finger and not the film. */
internal class StripHand(
    frames: Int,
    private val scope: CoroutineScope,
) {
    private val last = frames.toFloat() - ALMOST
    private var held by mutableFloatStateOf(ZERO)
    private var frame: () -> Int = { held.toInt() }
    private var onFrame: (Int) -> Unit = {}
    private var runs: () -> Boolean = { false }
    private var still = false
    private var rolling: Job? = null

    fun holds(
        frame: () -> Int,
        onFrame: (Int) -> Unit,
        runs: () -> Boolean,
        still: Boolean,
    ) {
        this.frame = frame
        this.onFrame = onFrame
        this.runs = runs
        this.still = still
    }

    /** What lies under the line, in frames. */
    fun place(frame: Int): Float = if (held.toInt() == frame) held else frame.toFloat()

    /** The first touch. Whoever listens stops the film with it. */
    fun grab(): Float {
        rolling?.cancel()
        onFrame(frame())
        held = place(frame())
        return held
    }

    fun take(place: Float) {
        held = place.coerceIn(ZERO, last)
        val next = held.toInt()
        if (next != frame()) onFrame(next)
    }

    /** Let go with a swing, in frames a second. */
    fun roll(speed: Float) {
        if (!still) move { AnimationState(held, speed).animateDecay(exponentialDecay()) { follow() } }
    }

    /** To what was touched. */
    fun glide(place: Float) {
        val there = place.coerceIn(ZERO, last)
        if (still) return take(there)
        move { AnimationState(held).animateTo(there, MotionTokens.timed(GLIDE_MS)) { follow() } }
    }

    private fun move(animation: suspend () -> Unit) {
        rolling = scope.launch { animation() }
    }

    /** A strip that rolls gives way to everything else that moves the film. */
    private fun AnimationScope<Float, AnimationVector1D>.follow() {
        if (runs() || frame() != held.toInt()) return cancelAnimation()
        take(value)
        if (value !in ZERO..last) cancelAnimation()
    }
}

private const val ZERO = 0f

/** As far as it goes without being the next frame. */
private const val ALMOST = 0.01f
private const val GLIDE_MS = 220
