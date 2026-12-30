package studio.apps.social.story

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import kotlinx.collections.immutable.PersistentList
import studio.apps.social.AnswerWord
import studio.apps.social.Heading
import studio.apps.social.KeptMark
import studio.apps.social.PictureSlot
import studio.apps.social.SocialWords
import studio.apps.social.Turned
import studio.apps.social.comments.CommentFace
import studio.apps.social.comments.CommentRow
import studio.apps.social.feed.FeedStyle
import studio.apps.social.feed.Knot
import studio.apps.social.feed.RailRow
import studio.apps.social.feed.Said
import studio.apps.social.feed.Signed
import studio.apps.social.feed.Small
import studio.apps.social.feed.railLine
import studio.apps.social.feed.spoken
import studio.apps.social.preview
import studio.apps.social.rememberOffered
import studio.apps.social.unfolds
import studio.kernel.AssetId
import studio.script.model.ir.PostTarget
import studio.script.model.story.Story
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.a11y.say
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text

private const val PART = 0.72f
private const val WITH_COMMENTS = 0.5f
private const val UPRIGHT = 0.74f
private const val TALLEST = Story.TALLEST
private const val WIDEST = Story.WIDEST
private const val SINGLE = 1

/** The picture in its line, its words under it on plain ground, then what the app knows and what people wrote. */
@Composable
internal fun StoryPage(
    story: StoryFace,
    style: FeedStyle,
    keep: (String) -> Unit,
) {
    val size = Studio.dimens
    val words = style.words
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Words need no height of their own. A picture does: it may hold what he looks for.
        val short = story.comments.isNotEmpty() && story.said?.picture == null
        val tall = maxHeight * if (short) WITH_COMMENTS else PART
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = size.space16),
            Arrangement.spacedBy(size.space12),
            Alignment.CenterHorizontally,
        ) {
            Framed(story, words, tall, style.picture)
            val said = story.said
            if (said?.picture != null && said.words.isNotEmpty()) {
                Text(said.words, Modifier.fillMaxWidth().padding(horizontal = size.space16))
            }
            StateLine(story, words)
            AnswerWord(rememberOffered(PostTarget(story.id), words.preview(said))) {
                Box(Modifier.fillMaxWidth().padding(horizontal = size.space16)) { it() }
            }
            if (story.watched.isNotEmpty()) Watchers(story.watched, style)
            if (story.comments.isNotEmpty()) Comments(story.comments, style, keep)
        }
    }
}

@Composable
private fun Framed(
    story: StoryFace,
    words: SocialWords,
    tall: Dp,
    picture: PictureSlot,
) {
    val size = Studio.dimens
    val part = ringPart(story.life)
    val shown = story.said?.picture
    val shape =
        if (story.said != null && shown == null) {
            Modifier.fillMaxWidth().heightIn(min = tall)
        } else {
            val ratio = shown?.ratio?.coerceIn(TALLEST, WIDEST) ?: UPRIGHT
            Modifier.heightIn(max = tall).aspectRatio(ratio)
        }
    val ring = Modifier.burningRing(ringInk(story.life), size.space16) { part.value }
    Box(
        Modifier
            .padding(horizontal = size.space16)
            .then(shape)
            .then(ring)
            .padding(size.space8),
        Alignment.Center,
    ) {
        val inside = Modifier.clip(RoundedCornerShape(size.space12))
        when {
            story.said == null -> Hole(words.ended(story.life))
            shown == null -> Written(story.said, inside.heightIn(min = tall - size.space16))
            else -> Seen(shown.asset, inside, words.spoken(shown), picture)
        }
    }
}

@Composable
private fun Seen(
    asset: AssetId,
    modifier: Modifier,
    spoken: String,
    picture: PictureSlot,
) {
    Box(modifier.fillMaxSize().say(spoken)) { picture(asset, Modifier.fillMaxSize()) }
}

/** A story of words only. It grows with them and is never cut off. */
@Composable
private fun Written(
    said: Said,
    modifier: Modifier,
) {
    val size = Studio.dimens
    Box(modifier.fillMaxWidth().background(Studio.colors.surface2).padding(size.space16), Alignment.CenterStart) {
        Text(said.words, style = Studio.type.header)
    }
}

/** How long it is still up, or why it is still here. A change of it is read out by itself. */
@Composable
private fun StateLine(
    story: StoryFace,
    words: SocialWords,
) {
    val size = Studio.dimens
    val life = story.life
    val line = remember(story, words) { words.state(story) }
    if (line.isEmpty()) return
    val urgent = life.last || (!life.up && !life.kept)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = size.space16).liveRegion(polite = true),
        Arrangement.spacedBy(size.space4),
        Alignment.CenterVertically,
    ) {
        if (life.kept) KeptMark()
        Text(
            line,
            style = if (urgent) Studio.type.label else Studio.type.bodySmall,
            color = if (urgent) Studio.colors.onSurfaceHigh else Studio.colors.onSurfaceMedium,
        )
    }
}

/** As under a post: each at its minute, and each can be kept. */
@Composable
private fun Comments(
    comments: PersistentList<CommentFace>,
    style: FeedStyle,
    keep: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Heading(style.words[P63Words.COMMENT_HEADING])
        for (comment in comments) key(comment.id) { CommentRow(comment, style, keep) }
    }
}

/** A number that opens into minutes and names. */
@Composable
private fun Watchers(
    watched: PersistentList<Signed>,
    style: FeedStyle,
) {
    val size = Studio.dimens
    val words = style.words
    val rail = style.rail
    var open by rememberSaveable { mutableStateOf(false) }
    val count = words.counted(watched.size.toLong(), P63Words.STORY_WATCHED_ONE, P63Words.STORY_WATCHED_COUNT)
    Column(Modifier.fillMaxWidth()) {
        Pressable({ open = !open }, Modifier.padding(horizontal = size.space16).unfolds(open) { open = !open }) {
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(size.space8), Alignment.CenterVertically) {
                Text(count, style = Studio.type.label, color = Studio.colors.accent)
                Turned(open)
            }
        }
        if (open) {
            Column(Modifier.railLine(rail).padding(vertical = size.space8), Arrangement.spacedBy(size.space8)) {
                for (one in watched) {
                    RailRow(rail, one.minute, Knot.BEGIN) {
                        Column {
                            Text(one.from.name, maxLines = SINGLE)
                            if (one.day.isNotEmpty()) Small(one.day)
                        }
                    }
                }
            }
        }
    }
}
