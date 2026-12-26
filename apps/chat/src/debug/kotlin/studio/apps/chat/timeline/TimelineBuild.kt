package studio.apps.chat.timeline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import studio.apps.chat.chatPlayback
import studio.engine.world.Item
import studio.script.model.ir.Body
import studio.ui.phone.plugin.AppPluginHost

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

    internal fun record(use: FallbackUse) {
        uses.add(use)
    }

    public fun snapshot(): Set<FallbackUse> = uses.toSet()
}

@Stable
internal object TimelineBuild {
    const val COUNTERS = true

    @Composable
    fun record(
        host: AppPluginHost,
        item: Item,
    ) {
        val collector = LocalRenderedFallbacks.current ?: return
        val playback = host.chatPlayback() ?: return
        val frame = playback.session.state.value
        val episode = LocalRowEpisode.current ?: frame.episode.episode
        val use =
            when (item) {
                is Item.Pill -> {
                    FallbackUse(frame.playback, episode, item.seq, "event", item.event.kind)
                }

                is Item.Bubble -> {
                    val media = item.body as? Body.Media ?: return
                    FallbackUse(frame.playback, episode, item.seq, "body", media.kind)
                }

                else -> {
                    return
                }
            }
        SideEffect { if (host.chatPlayback() === playback) collector.record(use) }
    }
}
