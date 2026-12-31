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
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import studio.kernel.Lexicon
import studio.kernel.TitleId
import studio.script.model.words.P59Words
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
import studio.ui.kit.components.resetProgressDialog
import studio.ui.kit.icons.Icons

@Composable
@Suppress("LongParameterList")
public fun TitleScreen(
    title: HubTitle,
    onBack: () -> Unit,
    onPlay: (TitleId) -> Unit,
    onRestart: (TitleId) -> Unit,
    onReset: (TitleId) -> Unit,
    onAgain: (TitleId) -> Unit = onPlay,
) {
    var dialog by remember(title.id) { mutableStateOf<Overlay?>(null) }
    val dismiss = { dialog = null }
    val words = Studio.lexicon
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
    val begin = if (title.finished) onAgain else onPlay
    LaunchSurface(title, title.entry.banner ?: title.entry.cover, begin) { launch, origin ->
        // One evening is only told anew. What several evenings have left behind is his, so he is asked before it goes.
        val again = if (title.episodes.size > FIRST) ({ dialog = resetDialog(title, dismiss, launch) }) else launch
        TitlePage(title, onBack, if (title.finished) again else launch, menu, dialog, dismiss, origin) { number ->
            if (number == FIRST) again() else dialog = notAloneDialog(title, number, words, dismiss, again)
        }
    }
}

internal fun resetDialog(
    title: HubTitle,
    dismiss: () -> Unit,
    confirm: () -> Unit,
): SystemDialog = resetProgressDialog(title.entry.name, dismiss, confirm)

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

/** An evening in the middle stands on the choices before it. It says so, and offers the way that there is. */
private fun notAloneDialog(
    title: HubTitle,
    number: Int,
    words: Lexicon,
    dismiss: () -> Unit,
    again: () -> Unit,
): SystemDialog =
    SystemDialog(
        title = title.episodes[number.dec()].name,
        body = words.text(P59Words.NOT_ALONE),
        confirm = DialogAction(words.text(P59Words.PLAY_AGAIN), again),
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
    onEpisode: (Int) -> Unit = {},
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
                if (title.entry.blurb.isNotBlank()) Text(title.entry.blurb, color = colors.onSurfaceMedium)
                if (!title.started) {
                    title.entry.contentNote?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            it,
                            style = Studio.type.bodySmall,
                            color = colors.onSurfaceLow,
                        )
                    }
                }
                PrimaryButton(title.action(), onPlay, Modifier.fillMaxWidth(), enabled = title.episodes.isNotEmpty())
                Text("Episodes", style = Studio.type.header)
                for (index in title.episodes.indices) PlayedRow(title, index, onEpisode)
            }
        }
    }
}

@Composable
private fun HubTitle.action(): String =
    when {
        finished -> Studio.lexicon.text(P59Words.PLAY_AGAIN)
        started -> "Continue"
        else -> "Play"
    }

/** Behind the end every evening is a button. Before it the one button above goes on with the story. */
@Composable
private fun PlayedRow(
    title: HubTitle,
    index: Int,
    onEpisode: (Int) -> Unit,
) {
    if (!title.finished) return EpisodeRow(title, index)
    val again = Studio.lexicon.text(P59Words.PLAY_AGAIN)
    Pressable({ onEpisode(index.inc()) }, Modifier.semantics { onClick(again, null) }) { EpisodeRow(title, index) }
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

private const val FIRST = 1
private const val DIGITS = 2
private const val FULL = 1f
private const val BANNER = 132
