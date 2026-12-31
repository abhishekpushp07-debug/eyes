package studio.apps.social.live

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.Dp
import studio.apps.social.Heading
import studio.apps.social.PictureSlot
import studio.apps.social.SocialWords
import studio.apps.social.TitleBar
import studio.apps.social.comments.CommentRow
import studio.apps.social.feed.FeedStyle
import studio.apps.social.feed.rememberArrivals
import studio.apps.social.feed.rememberRail
import studio.apps.social.rememberWords
import studio.apps.social.story.Hole
import studio.script.model.StreamEffect
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.components.Text

private const val FULL = 1f
private const val WIDE = 16f / 9f
private const val PART = 0.7f

/** So much stays for what people write, also when his own words stand open below: the heading and two lines in large type. */
private const val LINES = 3
private const val TIMES = " × "
private const val LINE = "line"

/** The picture comes from outside, and so does what happens to it. */
internal typealias StageSlot = @Composable (StreamEffect?, Modifier) -> Unit

private val noPicture: PictureSlot = { _, _ -> }

/** Nobody can stop it here and nobody can bring it back. What was written in the room stays below, to be read again. */
@Composable
internal fun StreamPage(
    room: RoomFace,
    keep: (String) -> Unit,
    modifier: Modifier = Modifier,
    stage: StageSlot = { effect, place -> Field(effect, place) },
) {
    val words = rememberWords()
    Column(modifier.fillMaxSize().background(Studio.colors.surface0)) {
        TitleBar(room.title)
        if (room.state == RoomState.Idle) {
            val place = Modifier.padding(Studio.dimens.space16)
            Text(words[P63Words.STREAM_IDLE], place, color = Studio.colors.onSurfaceMedium)
        } else {
            BoxWithConstraints(Modifier.weight(FULL)) {
                val part =
                    minOf(
                        maxHeight * PART,
                        maxHeight - Studio.dimens.minTouchTarget * LINES,
                    ).coerceAtLeast(Dp.Hairline)
                Column(Modifier.fillMaxSize()) {
                    Show(room, words, Modifier.heightIn(max = part), stage)
                    Said(room, words, keep)
                }
            }
        }
    }
}

/** The stage and what the app knows of it. Where large type needs more room than there is, the newest line stays in sight. */
@Composable
private fun Show(
    room: RoomFace,
    words: SocialWords,
    modifier: Modifier,
    stage: StageSlot,
) {
    val size = Studio.dimens
    val scroll = rememberScrollState()
    val state = room.state
    Column(
        modifier.verticalScroll(scroll).padding(horizontal = size.space16),
        Arrangement.spacedBy(size.space8),
    ) {
        Stage(room, words, stage)
        if (state is RoomState.Live) {
            Text(room.name, Modifier.heading(), Studio.type.header)
            LiveLine(state, words)
            Beats(state)
        }
    }
    LaunchedEffect(state) {
        withFrameNanos {}
        scroll.scrollTo(scroll.maxValue)
    }
}

/**
 * It is the same place from the beginning to the end, so whoever cannot see it hears each change of it, in the words that
 * stand below. When it is over there is the empty frame, as with a story.
 */
@Composable
private fun Stage(
    room: RoomFace,
    words: SocialWords,
    stage: StageSlot,
) {
    val state = room.state
    val seen = words.seen(room)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(WIDE)
            .clip(RoundedCornerShape(Studio.dimens.space4))
            .clearAndSetSemantics {
                liveRegion = LiveRegionMode.Polite
                if (seen.isNotEmpty()) contentDescription = seen
            },
        Alignment.Center,
    ) {
        if (state is RoomState.Live) {
            stage(state.effect, Modifier.fillMaxSize())
        } else {
            Box(
                Modifier.fillMaxSize().frame().padding(Studio.dimens.space24),
                Alignment.Center,
            ) { Hole(seen, Studio.type.body) }
        }
    }
}

/** The state is a sentence. What the room throws in is counted at the far edge, or below where type is large, and does not fly. */
@Composable
private fun LiveLine(
    state: RoomState.Live,
    words: SocialWords,
) {
    val size = Studio.dimens
    val beside = Arrangement.spacedBy(size.space8)
    FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Arrangement.spacedBy(size.space4)) {
        Row(horizontalArrangement = beside, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(size.space8).background(Studio.colors.accent, Studio.shapes.pill))
            Text(words.live(state), style = Studio.type.label)
        }
        Row(horizontalArrangement = beside) {
            for (cheer in state.cheers) {
                val spoken = Modifier.clearAndSetSemantics { contentDescription = words.spoken(cheer) }
                Text(cheer.times.toString() + TIMES + cheer.sign, spoken, Studio.type.label)
            }
        }
    }
}

/** What the picture shows, as far as it has come. */
@Composable
private fun Beats(state: RoomState.Live) {
    state.beats.forEachIndexed { n, beat ->
        val newest = n == state.beats.lastIndex
        Text(
            beat,
            style = Studio.type.header,
            color = if (newest) Studio.colors.onSurfaceHigh else Studio.colors.onSurfaceMedium,
        )
    }
}

/** The newest stands at the lower edge and comes in by itself, unless he has gone up to read. The heading tells it. */
@Composable
private fun Said(
    room: RoomFace,
    words: SocialWords,
    keep: (String) -> Unit,
) {
    if (room.said.isEmpty() && room.state is RoomState.Ended) return
    val rail = rememberRail()
    val style = remember(rail, words) { FeedStyle(rail, words, noPicture) }
    val rows = remember(room.said) { room.said.asReversed() }
    val newest = rows.firstOrNull()?.id
    val scroll = rememberLazyListState()
    val arrivals = rememberArrivals(newest, scroll)
    SideEffect { arrivals.shown(newest) }
    Heading(
        words[P63Words.STREAM_ROOM],
        Modifier.clearAndSetSemantics {
            heading()
            liveRegion = LiveRegionMode.Polite
            contentDescription = words.newest(room.said)
        },
    )
    scroll.StudioLazyColumn(reverseLayout = true, modifier = arrivals.watch()) {
        items(rows, key = { it.id }, contentType = { LINE }) { CommentRow(it, style, keep) }
    }
}

/** Stands in when no picture is bound to the broadcast. The words of the lines say what it shows. */
@Composable
private fun Field(
    effect: StreamEffect?,
    modifier: Modifier,
) {
    val colors = Studio.colors
    val ground = Modifier.background(colors.surface3)
    val look =
        when (effect) {
            null -> ground
            StreamEffect.LightsDown -> ground.background(colors.scrim).frame()
            StreamEffect.WhiteOut -> Modifier.background(colors.paper)
            StreamEffect.Cut -> Modifier.frame()
        }
    Box(modifier.then(look))
}

@Composable
private fun Modifier.frame(): Modifier {
    val size = Studio.dimens
    return border(size.outline, Studio.colors.outline, RoundedCornerShape(size.space4))
}
