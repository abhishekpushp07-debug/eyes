package studio.apps.social.reel

import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentSetOf
import studio.apps.social.PageBar
import studio.apps.social.PictureSlot
import studio.apps.social.SignedLine
import studio.apps.social.feed.PostFace
import studio.apps.social.feed.Signed
import studio.apps.social.rememberWords
import studio.apps.social.story.rememberTurner
import studio.apps.social.story.turnedUpAndDown
import studio.media.video.api.ClipPlayback
import studio.media.video.api.PlaybackState
import studio.media.video.api.VideoEngine
import studio.script.model.story.FilmDef
import studio.ui.kit.Studio

private const val FULL = 1f
private const val FIRST = 0

/**
 * A post whose picture can move. Without a [film] its poster and its words are all of it. [take]: this evening its pictures can be kept,
 * [kept] are the ones he has, by the number of their frame.
 */
@Immutable
internal data class ReelFace(
    val post: PostFace,
    val film: FilmDef? = null,
    val take: Boolean = false,
    val kept: PersistentSet<Int> = persistentSetOf(),
)

/** [open] goes to what people wrote below it, from the frame he is at. [keep] takes the picture of one frame, or gives it back. */
@Stable
internal class ReelActs(
    val open: (String, Int?) -> Unit,
    val keep: (String, Int) -> Unit,
    val leave: () -> Unit,
)

/** Where he comes in: at the beginning of a reel, or at the one picture of it that he kept. */
@Immutable
internal data class ReelPlace(
    val id: String,
    val frame: Int? = null,
)

/** One reel fills the page, the next lies under it. None joins while he is here. */
@Composable
internal fun ReelScreen(
    reels: PersistentList<ReelFace>,
    first: ReelPlace,
    acts: ReelActs,
    video: VideoEngine?,
    picture: PictureSlot,
) {
    val words = rememberWords()
    val order = remember { reels.map { it.post.id } }
    val deck = remember(video) { ReelDeck(video, reels.map { it.film }) }
    val pager = remember { PagerState(order.indexOf(first.id).coerceAtLeast(FIRST)) { order.size } }
    val starts = startsByItself()
    LaunchedEffect(deck, pager.settledPage) {
        deck.rest(
            pager.settledPage,
            starts && order[pager.settledPage] != first.held,
        )
    }
    DisposableEffect(deck) { onDispose(deck::leave) }
    val here = reels.at(order, pager.currentPage) ?: return
    Column(Modifier.fillMaxSize().background(Studio.colors.surface0).turnedUpAndDown(rememberTurner(pager))) {
        PageBar(words, acts.leave) { SignedLine(Signed(here.post.from, here.post.stamp.minute)) }
        VerticalPager(pager, Modifier.weight(FULL), key = order::get) { page ->
            reels.at(order, page)?.let { reel ->
                val clip = deck.at(page)
                val hand =
                    remember(reel.film, clip) {
                        reel.film?.let { film ->
                            ReelHand(film, clip).also { it.opens(first, reel) }
                        }
                    }
                val playing = hand?.let { ticks(it, clip) } == true
                ReelPage(ReelLook(reel, hand, clip, playing), words, acts, picture)
            }
        }
    }
}

private val ReelPlace.held: String? get() = id.takeIf { frame != null }

private fun ReelHand.opens(
    place: ReelPlace,
    reel: ReelFace,
) {
    if (place.id == reel.post.id && place.frame != null) to(place.frame)
}

private fun List<ReelFace>.at(
    order: List<String>,
    page: Int,
): ReelFace? = order.getOrNull(page)?.let { id -> firstOrNull { it.post.id == id } }

/** True while it plays, and then the hand goes with the clock, a frame of the phone at a time. */
@Composable
private fun ticks(
    hand: ReelHand,
    clip: ClipPlayback?,
): Boolean {
    if (clip == null) return false
    val state by clip.state.collectAsState()
    val playing = state == PlaybackState.Playing
    LaunchedEffect(hand, playing) {
        hand.read()
        while (playing) withFrameNanos { hand.read() }
    }
    return playing
}

/** With a screen reader or without motion he starts it himself. */
@Composable
private fun startsByItself(): Boolean {
    val context = LocalContext.current
    val listens =
        remember(context) {
            context.getSystemService(AccessibilityManager::class.java)?.isTouchExplorationEnabled ==
                true
        }
    return !listens && !Studio.reduceMotion
}
