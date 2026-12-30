package studio.apps.social.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import studio.apps.social.KeptMark
import studio.apps.social.PictureSlot
import studio.apps.social.SocialWords
import studio.apps.social.read
import studio.kernel.AssetId
import studio.script.model.story.Post
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.action
import studio.ui.kit.a11y.say
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.components.nameInitial
import studio.ui.kit.icons.Icons

private const val SINGLE = 1
private const val LINES = 9
private const val FULL = 1f
private const val TALLEST = Post.TALLEST
private const val WIDEST = Post.WIDEST
private const val PORTRAIT = 1.25f

@Immutable
internal data class Person(
    val id: String,
    val name: String,
    val face: AssetId? = null,
)

/** [day] is a heading of the feed, [minute] stands on the rail. */
@Immutable
internal data class Stamp(
    val day: String,
    val minute: String,
)

/** Who did something, and in which minute. [day] stands only where it was another one than that of the thing it stands under. */
@Immutable
internal data class Signed(
    val from: Person,
    val minute: String,
    val day: String = "",
)

/** [words] is what a player reads who cannot see the picture. */
@Immutable
internal data class Picture(
    val asset: AssetId,
    val ratio: Float,
    val words: String,
)

/** What somebody said in public. [clip] is the length of a moving picture. */
@Immutable
internal data class Said(
    val words: String,
    val picture: Picture? = null,
    val clip: String? = null,
)

/**
 * When something was changed. [day] only when it was not the day of the post: a minute alone would mislead.
 * [before] is what it said until then. It is only known when the player kept it.
 */
@Immutable
internal data class Change(
    val minute: String,
    val day: String = "",
    val before: String = "",
)

/** What the app itself knows. [gone] is when it was taken down. */
@Immutable
internal data class SmallPrint(
    val likes: Long? = null,
    val comments: Int = 0,
    val edited: Change? = null,
    val gone: Change? = null,
    val kept: Boolean = false,
)

/** What stands in the feed: a post, or a line that nobody posted. */
@Immutable
internal sealed interface EntryFace {
    val id: String
    val stamp: Stamp
}

@Immutable
internal data class PostFace(
    override val id: String,
    override val stamp: Stamp,
    val from: Person,
    val said: Said,
    val print: SmallPrint = SmallPrint(),
) : EntryFace

/** "Ann made her page private." The app says it, so it has neither a writer nor a card. */
@Immutable
internal data class NoteFace(
    override val id: String,
    override val stamp: Stamp,
    val words: String,
) : EntryFace

/** Shared by every row of one screen and built once. */
@Stable
internal class FeedStyle(
    val rail: Rail,
    val words: SocialWords,
    val picture: PictureSlot,
)

/** One stop for a finger and for a screen reader. The page of the person is a named action beside it. */
@Composable
internal fun PostCard(
    post: PostFace,
    style: FeedStyle,
    acts: FeedActs,
    modifier: Modifier = Modifier,
) {
    val spoken = remember(post, style) { style.words.spoken(post) }
    val page = remember(post, style) { style.words[P63Words.A11Y_PAGE, "name" to post.from.name] }
    val size = Studio.dimens
    Box(modifier.railLine(style.rail).padding(bottom = size.space16)) {
        Pressable(
            { acts.open(post.id) },
            Modifier.fillMaxWidth().action(page) { acts.page(post.from.id) },
            description = spoken,
        ) {
            Column(
                Modifier.fillMaxWidth().clearAndSetSemantics {},
                verticalArrangement = Arrangement.spacedBy(size.space8),
            ) {
                RailRow(style.rail, post.stamp.minute, Knot.BEGIN) { Writer(post.from, style.picture) }
                SaidRow(post.said, style)
                PrintRow(post.print, style)
            }
        }
    }
}

/** It stands on the rail like every later change, in the quiet hand of the small print. */
@Composable
internal fun NoteRow(
    note: NoteFace,
    style: FeedStyle,
    modifier: Modifier = Modifier,
) {
    val spoken = remember(note, style) { style.words.spoken(note) }
    Box(modifier.railLine(style.rail).padding(bottom = Studio.dimens.space16)) {
        RailRow(
            style.rail,
            note.stamp.minute,
            Knot.CHANGE,
            Modifier.clearAndSetSemantics { contentDescription = spoken },
        ) { Small(note.words) }
    }
}

/** The name is what one reads first. The portrait stands at the far edge. */
@Composable
internal fun Writer(
    person: Person,
    picture: PictureSlot,
) {
    val size = Studio.dimens
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(size.space12)) {
        Text(person.name, Modifier.weight(FULL), Studio.type.header, maxLines = SINGLE)
        Portrait(person, picture, size.space32)
    }
}

/** Upright like the photo on a form, never round. */
@Composable
internal fun Portrait(
    person: Person,
    picture: PictureSlot,
    width: Dp,
) {
    Box(
        Modifier
            .size(width, width * PORTRAIT)
            .clip(RoundedCornerShape(Studio.dimens.space4))
            .background(Studio.colors.surface3),
        contentAlignment = Alignment.Center,
    ) {
        val initial = remember(person.name) { nameInitial(person.name, skipNonAlphanumeric = true) }
        Text(initial, style = Studio.type.label, maxLines = SINGLE)
        person.face?.let { picture(it, Modifier.fillMaxSize()) }
    }
}

/** Words first, then the picture. In the feed both are cut to a glance, the [whole] of it is one touch away. */
@Composable
internal fun SaidRow(
    said: Said,
    style: FeedStyle,
    whole: Boolean = false,
) {
    if (said.words.isNotEmpty()) {
        RailRow(style.rail, "", Knot.NONE) { Text(said.words, maxLines = if (whole) Int.MAX_VALUE else LINES) }
    }
    said.picture?.let { shown ->
        RailRow(style.rail, "", Knot.NONE) {
            val ratio = if (whole) shown.ratio else shown.ratio.coerceIn(TALLEST, WIDEST)
            val spoken = remember(shown, style) { style.words.spoken(shown) }
            val frame = Modifier.fillMaxWidth().aspectRatio(ratio).say(spoken)
            style.picture(shown.asset, frame.clip(RoundedCornerShape(Studio.dimens.space4)))
        }
    }
    said.clip?.let { length ->
        RailRow(style.rail, "", Knot.NONE) { Marked(style.words.clip(length)) { ClipMark() } }
    }
}

@Composable
private fun PrintRow(
    print: SmallPrint,
    style: FeedStyle,
) {
    val words = style.words
    val counts = remember(print, words) { words.counts(print) }
    if (counts.isNotEmpty()) RailRow(style.rail, "", Knot.NONE) { Small(counts) }
    print.edited?.let { RailRow(style.rail, it.minute, Knot.CHANGE) { Small(words.edited(it)) } }
    print.gone?.let { RailRow(style.rail, it.minute, Knot.CHANGE) { Small(words.gone(it)) } }
    if (print.kept) RailRow(style.rail, "", Knot.NONE) { Marked(words[P63Words.KEPT]) { KeptMark() } }
}

@Composable
internal fun Small(text: String) {
    Text(text, style = Studio.type.bodySmall, color = Studio.colors.onSurfaceMedium)
}

@Composable
internal fun Marked(
    text: String,
    mark: @Composable () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Studio.dimens.space4),
    ) {
        mark()
        Small(text)
    }
}

@Composable
internal fun ClipMark() {
    Icon(Icons.Play, null, Modifier.size(Studio.dimens.space12.read), Studio.colors.onSurfaceMedium)
}
