package studio.apps.social.reel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontStyle
import studio.apps.social.AnswerWord
import studio.apps.social.KeptMark
import studio.apps.social.PictureSlot
import studio.apps.social.SocialWords
import studio.apps.social.feed.PostFace
import studio.apps.social.feed.counts
import studio.apps.social.feed.edited
import studio.apps.social.preview
import studio.apps.social.rememberOffered
import studio.script.model.ir.PostTarget
import studio.script.model.story.FilmDef
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons

private const val PART = 0.6f
private const val TALLEST = 0.5f
private const val WIDEST = 1.6f
private const val TURNED = 180f
private const val STRAIGHT = 0f
private const val FULL = 1f
private const val ONE = 1
private const val HALF = 2f
private const val CLEAR = 0f

/**
 * The picture above, everything that is written below it on plain ground and never over it. The words take the room they need, the picture
 * has all the rest, and neither moves when the clip is held still. When there are too many words they scroll, and the hands stay with the
 * picture.
 */
@Composable
internal fun ReelPage(
    look: ReelLook,
    words: SocialWords,
    acts: ReelActs,
    picture: PictureSlot,
) {
    val size = Studio.dimens
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val most = maxHeight * PART
        Column(Modifier.fillMaxSize().padding(bottom = size.space8), Arrangement.spacedBy(size.space8)) {
            Box(Modifier.weight(FULL).fillMaxWidth(), Alignment.Center) {
                ReelStage(look, words, picture, Modifier.aspectRatio(look.reel.shape()))
            }
            if (look.hand != null) TimeLine(look.hand, look.reel.kept)
            Column(Modifier.heightIn(max = most), Arrangement.spacedBy(size.space8)) {
                if (look.hand != null) Under(look, look.hand, words, acts, Modifier.heightIn(max = most / HALF))
                Words(look, words, acts, Modifier.weight(FULL, fill = false))
            }
        }
    }
}

@Composable
private fun Words(
    look: ReelLook,
    words: SocialWords,
    acts: ReelActs,
    place: Modifier,
) {
    val size = Studio.dimens
    Column(place.verticalScroll(rememberScrollState()), Arrangement.spacedBy(size.space8)) {
        Told(look, words)
        AnswerWord(rememberOffered(PostTarget(look.reel.post.id), words.preview(look.reel.post.said))) {
            Box(Modifier.fillMaxWidth().padding(horizontal = size.space16)) { it() }
        }
        Print(look.reel.post, words) { acts.open(look.reel.post.id, look.hand?.at) }
    }
}

private fun ReelFace.shape(): Float {
    val own = film?.size?.let { it.width.toFloat() / it.height } ?: post.said.picture?.ratio
    return (own ?: FULL).coerceIn(TALLEST, WIDEST)
}

/** How far it is, with a mark for each picture he has. */
@Composable
private fun TimeLine(
    hand: ReelHand,
    kept: Set<Int>,
) {
    val ground = Studio.colors.surface2
    val ink = Studio.colors.accent
    val pin = Studio.colors.pin
    Canvas(Modifier.fillMaxWidth().height(Studio.dimens.space4)) {
        drawRect(ground)
        drawRect(ink, Offset.Zero, Size(size.width * hand.part, size.height))
        for (frame in kept) drawCircle(pin, size.height, Offset(size.width * hand.partOf(frame), size.height / HALF))
    }
}

/** Once it stands still, the hands come: one picture back, one on, and at the far edge this one to keep. No arrow moves when it is kept. */
@Composable
private fun Under(
    look: ReelLook,
    hand: ReelHand,
    words: SocialWords,
    acts: ReelActs,
    most: Modifier,
) {
    val size = Studio.dimens
    look.reel.film
        ?.takeIf { it.words.heard.isNotEmpty() }
        ?.let { Box(most.verticalScroll(rememberScrollState())) { Heard(it, hand) } }
    val place = Modifier.fillMaxWidth().heightIn(min = size.minTouchTarget).padding(horizontal = size.space4)
    Row(place, Arrangement.SpaceBetween, Alignment.CenterVertically) {
        if (look.playing) return@Row
        Row(verticalAlignment = Alignment.CenterVertically) {
            Step(words[P63Words.CLIP_BACK], TURNED) { hand.step(-ONE) }
            Text(hand.time(), style = Studio.type.mono, maxLines = ONE)
            Step(words[P63Words.CLIP_FORWARD], STRAIGHT) { hand.step(ONE) }
        }
        val has = hand.at in look.reel.kept
        if (look.reel.take || has) Take(has, words) { acts.keep(look.reel.post.id, hand.at) }
    }
}

/** The one verb of this app in one word: the minute beside it says which picture is meant. A screen reader says it whole. */
@Composable
private fun Take(
    has: Boolean,
    words: SocialWords,
    keep: () -> Unit,
) {
    val spoken = words[if (has) P63Words.RELEASE else P63Words.CLIP_FRAME]
    Pressable(keep, Modifier.padding(horizontal = Studio.dimens.space12), description = spoken) {
        Row(
            Modifier.clearAndSetSemantics {},
            Arrangement.spacedBy(Studio.dimens.space4),
            Alignment.CenterVertically,
        ) {
            if (has) KeptMark()
            val word = words[if (has) P63Words.RELEASE else P63Words.KEEP]
            Text(word, style = Studio.type.label, color = Studio.colors.accent, maxLines = ONE)
        }
    }
}

@Composable
private fun Step(
    label: String,
    angle: Float,
    step: () -> Unit,
) = Pressable(step, description = label) { Icon(Icons.Chevron, null, Modifier.rotate(angle), Studio.colors.accent) }

/** What is said in it. The longest line keeps the place free, so that nothing moves when somebody speaks. */
@Composable
private fun Heard(
    film: FilmDef,
    hand: ReelHand,
) {
    val across = Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space16)
    val style = Studio.type.body.copy(fontStyle = FontStyle.Italic)
    val longest =
        remember(film) {
            film.words.heard
                .maxBy { it.text.length }
                .text
        }
    val line by remember(film, hand) {
        derivedStateOf {
            film.words.heard
                .firstOrNull { hand.at in it.from..it.to }
                ?.text
        }
    }
    Box {
        Text(longest, across.alpha(CLEAR).clearAndSetSemantics {}, style)
        line?.let { Text(it, across, style, Studio.colors.onSurfaceMedium) }
    }
}

/** What its writer wrote. Where there is nothing to go through either, also what is to be seen in it, for then the eyes miss it too. */
@Composable
private fun Told(
    look: ReelLook,
    words: SocialWords,
) {
    val across = Modifier.fillMaxWidth().padding(horizontal = Studio.dimens.space16)
    val said = look.reel.post.said
    if (said.words.isNotEmpty()) Text(said.words, across)
    if (look.hand?.runs == true) return
    Text(words[if (look.hand == null) P63Words.CLIP_FAILED else P63Words.CLIP_BY_HAND], across, Studio.type.label)
    if (look.hand != null) return
    Text(said.picture?.words.orEmpty(), across, color = Studio.colors.onSurfaceMedium)
}

/** The numbers under it. They open into what people wrote. */
@Composable
private fun Print(
    post: PostFace,
    words: SocialWords,
    open: () -> Unit,
) {
    val size = Studio.dimens
    val line = listOfNotNull(words.counts(post.print), post.print.edited?.let(words::edited)).filter { it.isNotEmpty() }
    if (line.isEmpty() && !post.print.kept) return
    Pressable(open, Modifier.fillMaxWidth().padding(horizontal = size.space16)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(size.space4), Alignment.CenterVertically) {
            if (post.print.kept) KeptMark()
            Text(
                line.reduceOrNull(words::joined).orEmpty(),
                style = Studio.type.bodySmall,
                color = Studio.colors.accent,
            )
        }
    }
}
