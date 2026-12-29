package studio.surfaces.leak

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import studio.engine.query.Ledgers

/** Where the strip is: at rest, under a finger, or on its way from the one to the other. */
@Stable
internal class StripTravel(
    private val state: LeakState,
) {
    /** Where he let go of it, and how much of the way it has gone since. */
    private var from by mutableFloatStateOf(START)
    var part by mutableFloatStateOf(END)

    private var rest = START
    private var height = START
    private var messages = emptyMap<Ledgers.Version, ClosedFloatingPointRange<Float>>()

    /** The page has been laid out: here it belongs, and there his messages stand. */
    fun settle(
        rest: Float,
        height: Float,
        messages: Map<Ledgers.Version, ClosedFloatingPointRange<Float>>,
    ) {
        this.rest = rest
        this.height = height
        this.messages = messages
    }

    /** Its upper edge, now. */
    fun top(): Float = from + (rest - from) * part

    /** It stays where it is until somebody pulls it, or [part] runs to its end. */
    fun take() {
        from = top()
        part = START
    }

    fun pull(by: Float) {
        from += by
    }

    /** The message under its middle takes it, and no other. */
    fun drop() {
        val middle = top() + height / HALF
        val hit = messages.entries.find { middle in it.value }
        if (hit == null) state.lift() else state.lay(hit.key)
    }

    companion object {
        const val START = 0f
        const val END = 1f
        private const val HALF = 2f
    }
}
