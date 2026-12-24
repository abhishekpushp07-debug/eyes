package studio.ui.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.kernel.TitleId
import studio.ui.kit.Studio
import studio.ui.kit.components.BottomSheet
import studio.ui.kit.components.DialogAction
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Overlay
import studio.ui.kit.components.OverlayHost
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.PrimaryButton
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.SystemDialog
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

@Composable
public fun TitleScreen(
    title: HubTitle,
    onBack: () -> Unit,
    onPlay: (TitleId) -> Unit,
    onRestart: (TitleId) -> Unit,
    onReset: (TitleId) -> Unit,
) {
    var dialog by remember(title.id) { mutableStateOf<Overlay?>(null) }
    val dismiss = { dialog = null }
    val menu = {
        dialog =
            BottomSheet("Story options") {
                if (!title.finished && title.progress.currentEpisode != null) {
                    QuietButton("Restart episode", {
                        dialog = restartDialog(title, dismiss) { onRestart(title.id) }
                    })
                }
                QuietButton("Reset all progress", {
                    dialog = resetDialog(title, dismiss) { onReset(title.id) }
                })
            }
    }
    LaunchSurface(title, title.entry.banner ?: title.entry.cover, onPlay) { launch, origin ->
        TitlePage(title, onBack, launch, menu, dialog, dismiss, origin)
    }
}

internal fun resetDialog(
    title: HubTitle,
    dismiss: () -> Unit,
    confirm: () -> Unit,
): SystemDialog =
    SystemDialog(
        title = "Reset all progress?",
        body = "This deletes every choice and save for ${title.entry.name}. You’ll start again at episode 1.",
        confirm =
            DialogAction("Reset") {
                dismiss()
                confirm()
            },
        secondary = DialogAction("Cancel", dismiss),
    )

internal fun restartDialog(
    title: HubTitle,
    dismiss: () -> Unit,
    confirm: () -> Unit,
): SystemDialog =
    SystemDialog(
        title = "Restart episode ${title.reached}?",
        body = "Your choices in this episode will be lost. Earlier episodes will stay as you left them.",
        confirm =
            DialogAction("Restart") {
                dismiss()
                confirm()
            },
        secondary = DialogAction("Cancel", dismiss),
    )

@Composable
@Suppress("LongParameterList")
internal fun TitlePage(
    title: HubTitle,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onMore: () -> Unit,
    dialog: Overlay?,
    onDismiss: () -> Unit,
    origin: Modifier = Modifier,
) {
    val d = Studio.dimens
    val colors = Studio.colors
    OverlayHost(dialog, onDismiss, Modifier.background(colors.surface0)) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(
                        max = d.maxContentWidth,
                    ).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(d.space16),
                verticalArrangement = Arrangement.spacedBy(d.space12),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Pressable(onBack, description = "Back") { Icon(Icons.Back, null) }
                    if (title.started || title.progress.unreadable) {
                        Pressable(onMore, description = "Story options") { Icon(Icons.More, null) }
                    }
                }
                HubArtwork(title, title.entry.banner ?: title.entry.cover, origin.fillMaxWidth().height(BANNER.dp))
                Text(title.entry.name, style = Studio.type.title)
                Text(title.subtitle, color = colors.onSurfaceMedium)
                if (!title.started) {
                    title.entry.contentNote?.let {
                        Text(
                            it,
                            style = Studio.type.bodySmall,
                            color = colors.onSurfaceLow,
                        )
                    }
                }
                val action = if (title.started && !title.finished) "Continue" else "Play"
                PrimaryButton(action, onPlay, Modifier.fillMaxWidth(), enabled = title.episodes.isNotEmpty())
                Text("Episodes", style = Studio.type.header)
                for (index in title.episodes.indices) EpisodeRow(title, index)
            }
        }
    }
}

private val HubTitle.subtitle: String
    get() =
        entry.blurb.ifBlank {
            when {
                episodes.isEmpty() -> "No episodes installed"
                episodes.singleOrNull() != null -> "1 episode"
                else -> "${episodes.size} episodes"
            }
        }

@Composable
private fun EpisodeRow(
    title: HubTitle,
    index: Int,
) {
    val colors = Studio.colors
    val d = Studio.dimens
    val number = index.inc()
    val locked = number > title.reached
    Row(
        Modifier.fillMaxWidth().background(colors.surface1, Studio.shapes.card).padding(d.space12),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(d.space12),
    ) {
        Text(number.toString().padStart(DIGITS, '0'), style = Studio.type.mono, color = colors.onSurfaceMedium)
        if (locked) {
            Icon(Icons.Lock, "Locked", tint = colors.onSurfaceLow)
        } else {
            val episode = title.episodes[index]
            Column(Modifier.weight(FULL)) {
                Text(episode.name, style = Studio.type.label)
                title.dates[episode.id]?.let { Text(it, style = Studio.type.meta, color = colors.onSurfaceMedium) }
            }
            val state =
                when {
                    number <= title.progress.finishedEpisodes -> "Done"
                    number == title.progress.currentEpisode -> "In progress"
                    else -> "Not started"
                }
            Text(state, style = Studio.type.meta, color = colors.accent)
        }
    }
}

private const val DIGITS = 2
private const val FULL = 1f
private const val BANNER = 132
