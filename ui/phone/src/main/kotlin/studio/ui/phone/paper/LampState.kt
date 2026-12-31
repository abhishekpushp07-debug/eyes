package studio.ui.phone.paper

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import studio.script.model.story.LampSpot
import studio.script.model.story.PaperLight

/**
 * The lamp over one sheet: a point in the unit circle, y down, as [LampSpot] has it. The finger drags it, the hand that holds
 * the phone tilts it, a button sends it to one of four stops. The stops are the three low lights, and null for overhead.
 * At a stop it stays, however the phone is held, until a finger takes it: a screen reader's page must not change by itself.
 */
@Stable
public class LampState(
    at: Offset = Offset.Zero,
    free: Boolean = true,
) {
    private var hand by mutableStateOf(at.inRim())
    private var lean by mutableStateOf(Offset.Zero)
    private var tilted = Offset.Zero
    private var level = Offset.Zero
    private var held = false
    private var move = NONE

    /** With the shader the lamp stays wherever a finger leaves it. A phone that shows stills has its clearest pictures at the stops. */
    public var free: Boolean by mutableStateOf(free)
        internal set

    /** Read it while drawing. */
    public val at: Offset get() = (hand + lean).inRim()

    /** How much of the dents and the grain shows here. Read it while drawing. */
    internal val shows: Float get() = LampSpot.shows(at.getDistance())

    public val spot: LampSpot get() = LampSpot(at.x.toDouble(), at.y.toDouble())

    /** The low light the sheet stands in now. Both roads ask this one question: what shows, what can be touched, what is said. */
    public val light: PaperLight? by derivedStateOf { spot.takeIf(LampSpot::low)?.side }

    /** The light the lamp came to rest in. What it passes on the way is not worth a word. */
    public var rest: PaperLight? by mutableStateOf(light)
        private set

    /** The finger takes over where the lamp hangs now, tilted as it is. */
    public fun press() {
        move++
        hand = at
        lean = Offset.Zero
        held = true
    }

    /** [by] in parts of the way from the middle to the rim. Turning back works at once, however far the finger went past the rim. */
    public fun drag(by: Offset) {
        hand = (hand + by).inRim()
    }

    /** Let go, the lamp hangs where it is, with stills at the nearest stop, and from there the tilt of the phone takes it on. */
    public suspend fun release(motion: AnimationSpec<Float>?) {
        if (!free && !arrives(light, motion)) return
        level = tilted
        held = false
        rest = light
    }

    /** Sends the lamp to a stop, at once without a [motion]. A finger or another button takes it over on the way. */
    public suspend fun go(
        stop: PaperLight?,
        motion: AnimationSpec<Float>?,
    ) {
        arrives(stop, motion)
    }

    /** False when a finger or another button took the lamp over on the way. */
    private suspend fun arrives(
        stop: PaperLight?,
        motion: AnimationSpec<Float>?,
    ): Boolean {
        press()
        val mine = move
        val from = hand
        val goal = stop?.let(LampSpot::of) ?: LampSpot.OVERHEAD
        val to = Offset(goal.x.toFloat(), goal.y.toFloat())
        try {
            if (motion != null && from != to) {
                animate(START, END, animationSpec = motion) { part, _ -> if (mine == move) hand = lerp(from, to, part) }
            }
        } finally {
            if (mine == move) {
                hand = to
                rest = light
            }
        }
        return mine == move
    }

    /** How far the phone is tilted from the pose it was lifted in, as `HeldTilt` tells it. It adds to where the finger left the lamp. */
    public fun tilt(
        x: Float,
        y: Float,
    ) {
        tilted = Offset(x, y)
        if (!held) lean = tilted - level
    }

    /** The phone is lifted anew, and its tilt will be measured from another pose. The lamp hangs where it hung, and that is where it rests. */
    public fun lift() {
        hand = at
        lean = Offset.Zero
        tilted = Offset.Zero
        level = Offset.Zero
        rest = light
    }

    public companion object {
        private const val NONE = 0
        private const val PLACE = 2
        private const val START = 0f
        private const val END = 1f

        /** What another build of the app wrote may be no place at all. Then the lamp hangs overhead, as on the first day. */
        public val Saver: Saver<LampState, *> =
            Saver<LampState, Any>({ floatArrayOf(it.at.x, it.at.y) }) { kept ->
                val place = (kept as? FloatArray)?.takeIf { it.size == PLACE && it.all(Float::isFinite) }
                place?.let { (x, y) -> LampState(Offset(x, y)) }
            }

        private fun Offset.inRim(): Offset = getDistance().let { if (it > END) this / it else this }
    }
}
