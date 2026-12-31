package studio.apps.chat.timeline

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import studio.apps.chat.hasEarlierEpisodes
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.rememberEarlierEpisodes
import studio.engine.casefile.echoes
import studio.engine.query.CaseFile
import studio.engine.session.HistoryItem
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.words.P72Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.kit.tokens.MotionTokens

private const val BEAT_MS = 700L
private const val FADE_MS = 420
private const val HIDDEN = 0f
private const val SEEN = 1f

/** The evenings before this one: what stood in the conversation, and whom he had named by then. */
@Immutable
internal class Before(
    val rows: List<HistoryItem> = emptyList(),
    val echoes: CaseFile.Echoes? = null,
)

/** Null until both are read, so that no line of an old message comes later than the message. */
@Composable
internal fun rememberBefore(
    playback: ChatPlayback?,
    thread: ThreadId,
): Before? {
    if (playback?.hasEarlierEpisodes != true) return remember { Before() }
    val rows = rememberEarlierEpisodes(playback, thread)
    var echoes by remember(playback) { mutableStateOf<Before?>(null) }
    LaunchedEffect(playback) { echoes = Before(echoes = playback.session.run { echoes(state.value) }) }
    return remember(rows, echoes) { echoes?.let { said -> rows?.let { Before(it, said.echoes) } } }
}

/** "You said so on day four." Where nobody can say when the story began, the date has to do. */
internal fun Lexicon.saidSo(said: CaseFile.Suspicion): String =
    said.day?.let { text(P72Words.SAID_SO, "number" to "$it") }
        ?: text(P72Words.SAID_THEN, "date" to said.date.format())

/**
 * Quiet, under the message that says who it was. Its room comes with the message, so nothing moves. One that [arrives] is
 * seen a beat later: first he reads who it was, and then that he knew.
 */
@Composable
internal fun MessageRow.echo(
    words: Lexicon,
    thread: ThreadDef,
    arrives: Arrival.Enter? = null,
) {
    val said = said?.takeIf { item is Item.Bubble } ?: return
    val fresh = remember(item.seq) { arrives != null && arrives.progress(DisplayClock.monotonicMs()) < SEEN }
    val seen = remember(item.seq) { Animatable(if (fresh) HIDDEN else SEEN) }
    if (fresh) {
        LaunchedEffect(seen) {
            delay(BEAT_MS)
            seen.animateTo(SEEN, MotionTokens.timed(FADE_MS))
        }
    }
    val inset = Studio.dimens.space12
    val start = if (thread.kind == ThreadKind.GROUP) inset + Studio.dimens.space24 else inset
    Text(
        words.saidSo(said),
        Modifier.padding(start, Studio.dimens.space4, inset).graphicsLayer { alpha = seen.value },
        style = Studio.type.label,
        color = Studio.colors.onSurfaceMedium,
    )
}
