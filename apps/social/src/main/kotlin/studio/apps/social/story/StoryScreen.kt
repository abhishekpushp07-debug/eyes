package studio.apps.social.story

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import studio.apps.social.PageBar
import studio.apps.social.PictureSlot
import studio.apps.social.SignedLine
import studio.apps.social.SocialWords
import studio.apps.social.comments.CommentFace
import studio.apps.social.feed.FeedStyle
import studio.apps.social.feed.Said
import studio.apps.social.feed.Signed
import studio.apps.social.feed.rememberRail
import studio.apps.social.rememberWords
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.QuietButton
import studio.ui.kit.icons.Icons
import studio.ui.phone.shell.PageBackHandler

private const val FIRST = 0
private const val ONE = 1
private const val FULL = 1f
private const val TURNED = 180f
private const val STRAIGHT = 0f
private const val GONE = 0

/** [said] is null once it has ended, unless the player kept it. One of an earlier evening cannot be taken any more. */
@Immutable
@Suppress("LongParameterList")
internal data class StoryFace(
    val id: String,
    val by: Signed,
    val life: StoryLife,
    val said: Said? = null,
    val watched: PersistentList<Signed> = persistentListOf(),
    val take: Boolean = true,
    val comments: PersistentList<CommentFace> = persistentListOf(),
)

/** [look] says which one he is looking at now, [keep] keeps it, or a comment under it, and lets it go again. */
@Stable
internal class StoryActs(
    val look: (String) -> Unit,
    val keep: (String) -> Unit,
    val leave: () -> Unit,
)

/**
 * The stories that were up when the first one was opened. None joins and none drops out while he turns the pages.
 * The one he looks at stays as it was until he turns away, also when its time runs out.
 * When [first] itself is over there is nothing to open: nobody is led to the story of somebody else.
 */
@Stable
internal class StoryDeck(
    stories: List<StoryFace>,
    first: String,
) {
    private val opened = stories.filter { it.said != null }.takeIf { up -> up.any { it.id == first } }.orEmpty()
    private var open by mutableStateOf<StoryFace?>(null)
    val size: Int get() = opened.size
    val start: Int = opened.indexOfFirst { it.id == first }

    fun at(
        page: Int,
        stories: List<StoryFace>,
    ): StoryFace {
        val old = opened[page]
        val now = stories.firstOrNull { it.id == old.id } ?: old.ended()
        val last = open?.takeIf { it.id == now.id && now.said == null }
        return if (last == null) now else now.copy(said = last.said, comments = last.comments.untouched())
    }

    fun look(face: StoryFace) {
        open = face
    }

    /** They are read to the end, but the story does not have them any more. */
    private fun List<CommentFace>.untouched() = map { it.copy(take = null) }.toPersistentList()

    private fun StoryFace.ended() = copy(said = null, life = life.copy(left = GONE, kept = false))
}

/** Nothing runs here. He looks as long as he wants, and turns by touch, by swipe or by key. */
@Composable
internal fun StoryScreen(
    stories: PersistentList<StoryFace>,
    first: String,
    acts: StoryActs,
    picture: PictureSlot,
    modifier: Modifier = Modifier,
) {
    val words = rememberWords()
    val rail = rememberRail()
    val style = remember(words, rail, picture) { FeedStyle(rail, words, picture) }
    val deck = remember { StoryDeck(stories, first) }
    PageBackHandler(acts.leave)
    if (deck.size == GONE) {
        LaunchedEffect(acts) { acts.leave() }
        return
    }
    val pager = remember(deck) { PagerState(deck.start) { deck.size } }
    val here = deck.at(pager.settledPage, stories)
    SideEffect { deck.look(here) }
    LaunchedEffect(here.id) { acts.look(here.id) }
    val turner = rememberTurner(pager)
    val shown = deck.at(pager.currentPage, stories)
    Column(modifier.fillMaxSize().background(Studio.colors.surface0).turnedByKeys(turner)) {
        PageBar(words, acts.leave) { SignedLine(shown.by) }
        HorizontalPager(pager, Modifier.weight(FULL)) { page ->
            StoryPage(deck.at(page, stories), style, acts.keep)
        }
        Hands(shown, words, turner) { acts.keep(shown.id) }
    }
}

/** Turns by one page in either direction and stops at the ends. */
@Stable
internal class Turner(
    private val pager: PagerState,
    private val scope: CoroutineScope,
    private val motion: FiniteAnimationSpec<Float>?,
) {
    fun can(by: Int): Boolean = pager.targetPage + by in FIRST until pager.pageCount

    fun turn(by: Int) {
        val page = pager.targetPage + by
        if (page !in FIRST until pager.pageCount) return
        scope.launch {
            if (motion == null) pager.scrollToPage(page) else pager.animateScrollToPage(page, animationSpec = motion)
        }
    }
}

@Composable
internal fun rememberTurner(pager: PagerState): Turner {
    val scope = rememberCoroutineScope()
    val motion = if (Studio.reduceMotion) null else Studio.motion.appOpen.spec
    return remember(pager, scope, motion) { Turner(pager, scope, motion) }
}

/** "Keep" is a word. It stands between the two ways to turn, and is missing when there is nothing to decide. */
@Composable
private fun Hands(
    story: StoryFace,
    words: SocialWords,
    turner: Turner,
    keep: () -> Unit,
) {
    val size = Studio.dimens
    Row(
        Modifier.fillMaxWidth().padding(horizontal = size.space4, vertical = size.space8),
        Arrangement.SpaceBetween,
        Alignment.CenterVertically,
    ) {
        Turn(words[P63Words.STORY_PREVIOUS], turner.can(-ONE), TURNED) { turner.turn(-ONE) }
        Box(Modifier.defaultMinSize(minHeight = size.minTouchTarget), Alignment.Center) {
            val key = if (story.life.kept) P63Words.RELEASE else P63Words.KEEP
            if (story.life.up && story.take) QuietButton(words[key], keep)
        }
        Turn(words[P63Words.STORY_NEXT], turner.can(ONE), STRAIGHT) { turner.turn(ONE) }
    }
}

@Composable
private fun Turn(
    label: String,
    there: Boolean,
    angle: Float,
    turn: () -> Unit,
) {
    if (there) {
        Pressable(turn, description = label) { Icon(Icons.Chevron, null, Modifier.rotate(angle), Studio.colors.accent) }
    } else {
        Box(Modifier.defaultMinSize(Studio.dimens.minTouchTarget, Studio.dimens.minTouchTarget))
    }
}
