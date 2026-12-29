package studio.apps.social.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import kotlinx.collections.immutable.PersistentList
import studio.apps.social.Heading
import studio.apps.social.KeptMark
import studio.apps.social.PictureSlot
import studio.apps.social.SocialWords
import studio.apps.social.feed.ClipMark
import studio.apps.social.feed.FeedStyle
import studio.apps.social.feed.Marked
import studio.apps.social.feed.PostFace
import studio.apps.social.feed.Small
import studio.apps.social.feed.changes
import studio.apps.social.feed.clip
import studio.apps.social.feed.spoken
import studio.apps.social.story.CardContent
import studio.apps.social.story.StoryLife
import studio.apps.social.story.UprightCard
import studio.apps.social.story.cardWidth
import studio.apps.social.story.ringInk
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

private const val LINES = 3
private const val NARROWEST = 0.74f
private const val WIDEST = 1.5f
private const val TALL = 2

private const val OUT = 0

/** It has no time left to run, and stays. */
private val held = StoryLife(left = OUT, of = OUT, until = "", kept = true)

/** What was posted on one day, side by side. What was taken down since leaves its frame. */
@Composable
internal fun Tiles(
    posts: PersistentList<PostFace>,
    style: FeedStyle,
    open: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gap = Arrangement.spacedBy(Studio.dimens.space8)
    FlowRow(modifier, gap, gap) {
        for (post in posts) {
            key(post.id) {
                val spoken = remember(post, style) { style.words.spoken(post) }
                Pressable({ open(post.id) }, description = spoken) {
                    Tile(post, style, Modifier.clearAndSetSemantics {})
                }
            }
        }
    }
}

@Composable
private fun Tile(
    post: PostFace,
    style: FeedStyle,
    modifier: Modifier,
) {
    val size = Studio.dimens
    val said = post.said
    val corner = RoundedCornerShape(size.space4)
    val shown = said.picture
    when {
        shown != null -> {
            Column(modifier.firstLineAt(size.space16), Arrangement.spacedBy(size.space4)) {
                val frame =
                    Modifier
                        .height(
                            size.minTouchTarget * TALL,
                        ).aspectRatio(shown.ratio.coerceIn(NARROWEST, WIDEST))
                style.picture(shown.asset, frame.clip(corner).background(Studio.colors.surface3))
                said.clip?.let { Marked(style.words.clip(it)) { ClipMark() } }
            }
        }

        said.words.isNotEmpty() -> {
            Text(said.words, modifier.fillMaxWidth(), maxLines = LINES)
        }

        else -> {
            val frame = modifier.border(size.outline, Studio.colors.outline, corner)
            Box(frame.padding(size.space12)) { Small(style.words[P63Words.GONE]) }
        }
    }
}

/** A picture has no first line. The day beside it stands at its upper edge, whatever is written below. */
private fun Modifier.firstLineAt(depth: Dp): Modifier =
    layout { measurable, constraints ->
        val placed = measurable.measure(constraints)
        layout(placed.width, placed.height, mapOf(FirstBaseline to depth.roundToPx())) { placed.place(IntOffset.Zero) }
    }

/** What the player has of this person, also what stands nowhere else any more. */
@Composable
internal fun Shelf(
    kept: PersistentList<KeptFace>,
    words: SocialWords,
    picture: PictureSlot,
    open: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val size = Studio.dimens
    val width = cardWidth()
    Column(modifier.fillMaxWidth()) {
        Heading(words[P63Words.PAGE_KEPT])
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = size.space16),
            Arrangement.spacedBy(size.space12),
        ) {
            for (one in kept) {
                key(one.id) {
                    val spoken = remember(one, words) { words.spoken(one) }
                    if (one.leads) {
                        Pressable({ open(one.id) }, Modifier.width(width), description = spoken) {
                            ShelfCard(one, words, picture, Modifier.clearAndSetSemantics {})
                        }
                    } else {
                        val said = Modifier.clearAndSetSemantics { contentDescription = spoken }
                        ShelfCard(one, words, picture, said.width(width))
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfCard(
    kept: KeptFace,
    words: SocialWords,
    picture: PictureSlot,
    modifier: Modifier,
) {
    val size = Studio.dimens
    val since = remember(kept, words) { words.changes(kept.print.copy(kept = false)) }
    Column(modifier, Arrangement.spacedBy(size.space4)) {
        UprightCard(ringInk(held), { held.part }) {
            CardContent(kept.said.picture?.asset, kept.said.words, picture)
        }
        kept.said.clip?.let { Marked(words.clip(it)) { ClipMark() } }
        Marked(words[P63Words.KEPT]) { KeptMark() }
        for (change in since) Small(change)
    }
}
