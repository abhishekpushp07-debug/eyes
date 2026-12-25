package studio.apps.chat.timeline

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout

private const val ORIGIN = 0

/** Debug tooling can instrument the same keyed slots as the phone without observing the message payload. */
internal val LocalTimelineObservation = staticCompositionLocalOf<Counters?> { null }

/** Sample before draw can fill a cold row. Later redraws must not hide the original miss. */
@Composable
internal fun <T : Any> RowLayouts<T>.observePreparation(
    input: BubbleInput,
    ticks: Boolean,
) {
    val counters = LocalTimelineObservation.current ?: return
    val ready = cached(input, ticks) != null
    SideEffect { counters.prepared.putIfAbsent(input.key, ready) }
}

/** Count the row body itself. A wrapper around a stable content lambda can skip when that lambda invalidates. */
@Composable
internal fun Modifier.observedRow(key: Long): Modifier {
    if (!TimelineBuild.COUNTERS) return this
    val counters = LocalTimelineObservation.current ?: return this
    SideEffect { counters.compositions.add(key) }
    return counters.measure(key, this)
}

/** The release build folds both instrumentation branches away. The probe never holds row contents. */
internal class Counters {
    val compositions = mutableListOf<Long>()
    val measurements = mutableListOf<Long>()
    val prepared = mutableMapOf<Long, Boolean>()

    fun reset() {
        compositions.clear()
        measurements.clear()
        prepared.clear()
    }

    val observe: @Composable (Long, @Composable () -> Unit) -> Unit = { key, draw ->
        SideEffect { compositions.add(key) }
        Box(measure(key, Modifier)) { draw() }
    }

    fun measure(
        key: Long,
        modifier: Modifier,
    ): Modifier {
        if (!TimelineBuild.COUNTERS) return modifier
        return modifier.layout { measurable, constraints ->
            measurements.add(key)
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { placeable.place(ORIGIN, ORIGIN) }
        }
    }
}
