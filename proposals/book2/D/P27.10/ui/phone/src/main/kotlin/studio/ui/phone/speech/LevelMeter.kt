package studio.ui.phone.speech

import studio.kernel.ContactId
import kotlin.math.PI
import kotlin.math.sin

/** Decorative only. The draw callback receives a bar index, bar count and normalized height. */
internal class MeterBars(speaker: ContactId?) {
    private val phase = ((speaker?.value?.hashCode() ?: 0) * 137 % 997) * (2.0 * PI / 997)

    inline fun draw(
        reduceMotion: Boolean,
        elapsedMs: () -> Long,
        bar: (index: Int, count: Int, height: Float) -> Unit,
    ) {
        if (reduceMotion) {
            bar(0, 1, 0.5f)
            return
        }

        val seconds = elapsedMs().coerceAtLeast(0L) / 1000.0
        val count = 7
        repeat(count) { index ->
            val wave = sin(phase + 11 * seconds + index * 1.3)
            val ripple = sin(phase + 17 * seconds - index * 2.1)
            bar(index, count, (0.6 + 0.25 * wave + 0.15 * ripple).toFloat())
        }
    }
}
