package studio.apps.social.story

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import kotlinx.collections.immutable.PersistentList
import studio.apps.social.KeptMark
import studio.apps.social.PictureSlot
import studio.apps.social.SocialWords
import studio.apps.social.feed.FeedActs
import studio.kernel.AssetId
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

private const val SINGLE = 1
private const val PAIR = 2
private const val WHOLE = 1f
private const val OUT = 0f
private const val GONE = 0
private const val HOUR = 60
private const val FIRST = 0

/** [left] minutes of [of] remain. [until] is the minute it ends or ended, by itself or because it was taken down when [gone]. */
@Immutable
@Suppress("LongParameterList")
internal data class StoryLife(
    val left: Int,
    val of: Int,
    val until: String,
    val seen: Boolean = false,
    val kept: Boolean = false,
    val gone: Boolean = false,
) {
    val up: Boolean get() = left > GONE

    /** The hour in which one has to decide. */
    val last: Boolean get() = up && !kept && left < HOUR
    val part: Float get() =
        if (kept) {
            WHOLE
        } else if (of > GONE) {
            left.toFloat() / of
        } else {
            OUT
        }
}

/** An ended one has neither picture nor words. It keeps its place and its name. */
@Immutable
internal data class StoryCard(
    val id: String,
    val name: String,
    val life: StoryLife,
    val picture: AssetId? = null,
    val words: String = "",
)

/** [back] is the card he comes back to. It is brought into sight, and a keyboard finds it again. */
@Immutable
internal data class StripFace(
    val cards: PersistentList<StoryCard>,
    val back: String? = null,
)

/** Upright cards as wide as their words need, in large type too: small type grows more than lines do. */
@Composable
internal fun StoryStrip(
    strip: StripFace,
    words: SocialWords,
    picture: PictureSlot,
    acts: FeedActs,
    modifier: Modifier = Modifier,
) {
    val size = Studio.dimens
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(size.space8)) {
        Text(
            words[P63Words.STORY_HEADING],
            Modifier.padding(horizontal = size.space16).heading(),
            Studio.type.label,
            Studio.colors.onSurfaceMedium,
        )
        Cards(strip, words, picture, acts)
    }
}

/** A handful, so a plain row is enough. */
@Composable
private fun Cards(
    strip: StripFace,
    words: SocialWords,
    picture: PictureSlot,
    acts: FeedActs,
) {
    val size = Studio.dimens
    val width = cardWidth()
    val scroll = rememberScrollState()
    val focus = remember { FocusRequester() }
    Row(
        Modifier.horizontalScroll(scroll).padding(horizontal = size.space16),
        horizontalArrangement = Arrangement.spacedBy(size.space12),
    ) {
        for (card in strip.cards) {
            key(card.id) {
                val back = if (card.id == strip.back) Modifier.focusRequester(focus) else Modifier
                StripCard(card, words, picture, back.width(width)) { acts.story(card.id) }
            }
        }
    }
    val at = strip.cards.indexOfFirst { it.id == strip.back }
    if (at < FIRST) return
    val before = (width + size.space12) * at
    val sight = with(LocalDensity.current) { before.roundToPx()..(before + width + size.space32).roundToPx() }
    LaunchedEffect(sight) {
        scroll.show(sight)
        focus.requestFocus()
        acts.returned()
    }
}

/** No further than it takes. Before the first frame nothing has a width, so nothing can be in sight. */
private suspend fun ScrollState.show(sight: IntRange) {
    withFrameNanos {}
    scrollTo(value.coerceIn(minOf(sight.last - viewportSize, sight.first), sight.first))
}

/**
 * A hole is not a button: what is gone does not answer a touch, but it is still read out.
 * The face moves from one to the other with its running line, so that an end can be seen.
 */
@Composable
private fun StripCard(
    card: StoryCard,
    words: SocialWords,
    picture: PictureSlot,
    modifier: Modifier,
    open: () -> Unit,
) {
    val spoken = remember(card, words) { words.spoken(card) }
    val face =
        remember(words, picture) {
            movableContentOf { shown: StoryCard, place: Modifier -> CardFace(shown, words, picture, place) }
        }
    if (card.life.up || card.life.kept) {
        Pressable(open, modifier, description = spoken) { face(card, Modifier.clearAndSetSemantics {}) }
    } else {
        face(card, modifier.clearAndSetSemantics { contentDescription = spoken })
    }
}

@Composable
private fun CardFace(
    card: StoryCard,
    words: SocialWords,
    picture: PictureSlot,
    modifier: Modifier,
) {
    val size = Studio.dimens
    val part = ringPart(card.life)
    val face = lastFace(card, part)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(size.space2)) {
        UprightCard(ringInk(card.life), { part.value }) {
            if (face == null) {
                Hole(words.ended(card.life))
            } else {
                CardContent(face.picture, face.words, picture)
            }
        }
        Text(card.name, Modifier.padding(top = size.space4), Studio.type.label, maxLines = SINGLE)
        Under(card.life, words)
    }
}

/** When the time is up its picture leaves the story at once. Hold the last one until the line has run out. */
@Composable
private fun lastFace(
    card: StoryCard,
    part: State<Float>,
): StoryCard? {
    val there = card.life.up || card.life.kept
    var last by remember(card.id) { mutableStateOf(card.takeIf { there }) }
    if (there) SideEffect { last = card }
    val burning by remember(part) { derivedStateOf { part.value > OUT } }
    return if (there) card else last?.takeIf { burning }
}

@Composable
private fun Under(
    life: StoryLife,
    words: SocialWords,
) {
    val size: Dp = Studio.dimens.space4
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(size)) {
        if (life.kept) KeptMark()
        Text(
            remember(life, words) { words.under(life) },
            style = if (life.last) Studio.type.label else Studio.type.bodySmall,
            color = if (life.last) Studio.colors.onSurfaceHigh else Studio.colors.onSurfaceMedium,
            maxLines = PAIR,
        )
    }
}
