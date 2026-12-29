package studio.apps.social.reel

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntOffset
import studio.apps.social.PictureSlot
import studio.apps.social.SocialWords
import studio.media.video.api.ClipPlayback
import studio.media.video.host.ClipSurface
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmStrip
import studio.script.model.words.P63Words

private const val FIRST = 0
private const val START = 0f

/** What the page of one reel draws from: the reel, where it stands, and who plays it. */
@Immutable
internal class ReelLook(
    val reel: ReelFace,
    val hand: ReelHand?,
    val clip: ClipPlayback?,
    val playing: Boolean,
)

/** The clip, or the still that belongs to the same frame. A touch holds it still, a pull to the side goes through its time. */
@Composable
internal fun ReelStage(
    look: ReelLook,
    words: SocialWords,
    picture: PictureSlot,
    modifier: Modifier = Modifier,
) {
    val hand = look.hand
    Box(
        modifier.clipToBounds().spoken(look, words).then(
            if (hand ==
                null
            ) {
                Modifier
            } else {
                Modifier.held(hand, look.playing)
            },
        ),
    ) {
        val still = @Composable { Still(look, picture) }
        if (look.clip != null && hand?.runs == true) {
            ClipSurface(look.clip, Modifier.fillMaxSize()) { still() }
        } else {
            still()
        }
    }
}

/** The poster until it has moved, then the strip, and where a moment matters its own sharp picture. */
@Composable
private fun Still(
    look: ReelLook,
    picture: PictureSlot,
) {
    val hand = look.hand
    val film = look.reel.film
    val moved by remember(hand) { derivedStateOf { hand != null && hand.at != FIRST } }
    val sharp by remember(hand) { derivedStateOf { hand?.sharp() } }
    val poster =
        look.reel.post.said.picture
            ?.asset
    if (moved && film != null && hand != null) {
        val cell by remember(hand) { derivedStateOf { film.stills.strip.stillAt(hand.at, film.size.frames) } }
        sharp?.let { picture(it, Modifier.fillMaxSize()) } ?: Cell(film.stills.strip, { cell }, picture)
    } else if (poster != null) {
        picture(poster, Modifier.fillMaxSize())
    }
}

/** One still of the sheet. The sheet lies behind the window and is moved, so a new still loads nothing. */
@Composable
private fun Cell(
    strip: FilmStrip,
    still: () -> Int,
    picture: PictureSlot,
) {
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val wide = constraints.maxWidth
        val high = constraints.maxHeight
        val sheet = Modifier.requiredSize(maxWidth * strip.columns, maxHeight * strip.rows)
        Box(Modifier.wrapContentSize(AbsoluteAlignment.TopLeft, unbounded = true)) {
            val place =
                Modifier.absoluteOffset {
                    IntOffset(
                        -(still() % strip.columns) * wide,
                        -(still() / strip.columns) * high,
                    )
                }
            picture(strip.sheet, place.then(sheet))
        }
    }
}

private fun Modifier.held(
    hand: ReelHand,
    playing: Boolean,
): Modifier =
    pointerInput(hand, playing) { detectTapGestures { if (playing) hand.hold() else hand.go() } }
        .pointerInput(hand) { pulled(hand) }

/** The whole width is the whole clip. It begins where it stood, not under the finger. */
private suspend fun PointerInputScope.pulled(hand: ReelHand) {
    var from = FIRST
    var way = START
    detectHorizontalDragGestures(
        onDragStart = {
            hand.hold()
            from = hand.at
            way = START
        },
    ) { change, by ->
        change.consume()
        way += by / size.width
        hand.to(from + (way * hand.frames).toInt())
    }
}

/**
 * One thing for a screen reader: what the clip shows, held still what stands on this very picture, and the touch that runs or holds it.
 * The words of a picture are for the ear only. In print they would show everybody else where to look.
 */
private fun Modifier.spoken(
    look: ReelLook,
    words: SocialWords,
): Modifier =
    clearAndSetSemantics {
        contentDescription = words[P63Words.A11Y_PICTURE, "words" to look.reel.seen()]
        val hand = look.hand ?: return@clearAndSetSemantics
        if (!look.playing && hand.seen().isNotEmpty()) {
            stateDescription = hand.seen()
            liveRegion = LiveRegionMode.Polite
        }
        if (!hand.runs) return@clearAndSetSemantics
        onClick(words[if (look.playing) P63Words.CLIP_PAUSE else P63Words.CLIP_PLAY]) {
            if (look.playing) hand.hold() else hand.go()
            true
        }
    }

private fun ReelFace.seen(): String =
    post.said.picture
        ?.words
        .orEmpty()
