package studio.surfaces.timeline

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** What the night still does by itself after the fingers are lifted. The next touch stops it. */
@Stable
internal class NightGlide(
    private val view: NightView,
    private val scope: CoroutineScope,
    private val still: Boolean,
) {
    private var job: Job? = null

    fun stop() {
        job?.cancel()
    }

    /** Goes to [end] and keeps the minute under the finger where it is. */
    fun to(end: LaneAxis) {
        val start = view.axis ?: return
        if (still || start == end) {
            stop()
            return view.look(end)
        }
        run {
            AnimationState(NOTHING).animateTo(ALL, tween(GLIDES, easing = FastOutSlowInEasing)) {
                view.look(start.toward(end, value.toDouble()))
            }
        }
    }

    /** Runs on at [speed] dp a second until it is spent or the night ends. */
    fun fling(speed: Double) {
        if (still) return
        run {
            var before = NOTHING
            AnimationState(NOTHING, speed.toFloat()).animateDecay(exponentialDecay()) {
                val old = view.axis ?: return@animateDecay
                val next = old.pan((value - before).toDouble())
                before = value
                if (next == old && value != NOTHING) cancelAnimation() else view.look(next)
            }
        }
    }

    private fun run(way: suspend () -> Unit) {
        stop()
        job = scope.launch { way() }
    }

    companion object {
        const val GLIDES = 260
        private const val NOTHING = 0f
        private const val ALL = 1f
    }
}
