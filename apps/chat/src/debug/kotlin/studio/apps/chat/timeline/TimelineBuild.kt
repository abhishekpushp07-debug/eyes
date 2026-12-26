package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf

/** Use one collector per debug journey, outside the activity that may be recreated. */
public val LocalRenderedFallbacks: androidx.compose.runtime.ProvidableCompositionLocal<RenderedFallbacks?> =
    staticCompositionLocalOf { null }

/** Retain just the rendered wire and its identity, never the item, label or host. */
public data class FallbackUse(
    val playback: Long,
    val episode: Int,
    val row: Int,
    val lane: String,
    val kind: String,
)

public class RenderedFallbacks {
    private val uses = mutableSetOf<FallbackUse>()

    internal val recorder =
        FallbackRecorder { playback, episode, row, lane, kind ->
            uses.add(FallbackUse(playback, episode, row, lane, kind))
        }

    public fun snapshot(): Set<FallbackUse> = uses.toSet()
}

@Stable
internal object TimelineBuild {
    const val COUNTERS = true

    @Composable
    fun recorder(): FallbackRecorder? = LocalRenderedFallbacks.current?.recorder
}
