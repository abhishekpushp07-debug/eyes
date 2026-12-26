package studio.apps.chat.timeline

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import studio.apps.chat.chatPlayback
import studio.engine.world.Item
import studio.ui.phone.plugin.AppPluginHost

private const val ORIGIN = 0

/** Archived rows reuse the same local sequence numbers as the current episode. */
private val LocalRowEpisode = staticCompositionLocalOf<Int?> { null }

/** Only the committed row identity crosses the source-set boundary. */
internal fun interface FallbackRecorder {
    fun record(
        playback: Long,
        episode: Int,
        row: Int,
        lane: String,
        kind: String,
    )
}

@Composable
internal fun recordFallback(
    host: AppPluginHost,
    row: Int,
    lane: String,
    kind: String,
) {
    if (!TimelineBuild.COUNTERS) return
    val recorder = TimelineBuild.recorder() ?: return
    val playback = host.chatPlayback() ?: return
    val frame = playback.session.state.value
    val episode = LocalRowEpisode.current ?: frame.episode.episode
    val run = frame.playback
    SideEffect {
        if (host.chatPlayback() === playback) recorder.record(run, episode, row, lane, kind)
    }
}

/** Debug tooling can instrument the same keyed slots as the phone without observing the message payload. */
internal val LocalTimelineObservation = staticCompositionLocalOf<Counters?> { null }

/** Sample before draw can fill a cold row. Later redraws must not hide the original miss. */
@Composable
internal fun observePreparation(
    key: Long,
    isPrepared: () -> Boolean,
) {
    val counters = LocalTimelineObservation.current ?: return
    val ready = isPrepared()
    SideEffect { counters.prepared.putIfAbsent(key, ready) }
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

@Composable
internal inline fun withRowEpisode(
    messages: RevealedRows,
    model: MessageRow,
    crossinline draw: @Composable () -> Unit,
) {
    val history = if (TimelineBuild.COUNTERS && model.item is Item.Pill) messages.historyAt(model.index) else null
    if (history == null) {
        draw()
    } else {
        CompositionLocalProvider(LocalRowEpisode provides history.episode) { draw() }
    }
}
