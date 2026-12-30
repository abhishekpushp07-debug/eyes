package studio.apps.social.comments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.apps.social.AnswerWord
import studio.apps.social.Heading
import studio.apps.social.NothingHere
import studio.apps.social.PageBar
import studio.apps.social.PictureSlot
import studio.apps.social.feed.FeedStyle
import studio.apps.social.feed.Knot
import studio.apps.social.feed.PostFace
import studio.apps.social.feed.RailRow
import studio.apps.social.feed.SaidRow
import studio.apps.social.feed.Writer
import studio.apps.social.feed.railLine
import studio.apps.social.feed.rememberRail
import studio.apps.social.preview
import studio.apps.social.rememberOffered
import studio.apps.social.rememberWords
import studio.script.model.ir.PostTarget
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.components.Text
import studio.ui.phone.shell.PageBackHandler

/** Rows of the page itself. A comment brings its own key, so these say what they are. */
private enum class Part { POST, HEADING, NOBODY, COMMENT }

/** [take] is null when the player can neither keep the post nor give it back at this minute. */
@Immutable
internal data class PostPage(
    val post: PostFace,
    val comments: PersistentList<CommentFace> = persistentListOf(),
    val take: Take? = null,
) {
    /** What people wrote went with the post. Then the page does not say that nobody did. */
    val told: Boolean get() = comments.isNotEmpty() || post.print.gone == null
}

/** [keep] takes the id of the post or of a comment, keeps it, and lets it go again. [page] takes the id of a person. */
@Stable
internal class PostActs(
    val keep: (String) -> Unit,
    val page: (String) -> Unit,
    val leave: () -> Unit,
)

/** A post and what was said under it, oldest first, all on one line of minutes. */
@Composable
internal fun PostScreen(
    page: PostPage,
    acts: PostActs,
    picture: PictureSlot,
    modifier: Modifier = Modifier,
) {
    val words = rememberWords()
    val rail = rememberRail()
    val style = remember(words, rail, picture) { FeedStyle(rail, words, picture) }
    PageBackHandler(acts.leave)
    Column(modifier.fillMaxSize().background(Studio.colors.surface0)) {
        PageBar(words, acts.leave) { Text(page.post.stamp.day, Modifier.heading(), Studio.type.header) }
        rememberLazyListState().StudioLazyColumn(reverseLayout = false, modifier = Modifier.fillMaxSize()) {
            item(Part.POST, Part.POST) { Head(page, style, acts) }
            if (page.told) item(Part.HEADING, Part.HEADING) { Heading(words[P63Words.COMMENT_HEADING]) }
            if (page.told && page.comments.isEmpty()) {
                item(Part.NOBODY, Part.NOBODY) { NothingHere(words[P63Words.COMMENT_EMPTY]) }
            }
            items(page.comments, key = { it.id }, contentType = { Part.COMMENT }) {
                CommentRow(it, style, acts.keep)
            }
        }
    }
}

/** The whole of it: every word, and the picture as it was taken. */
@Composable
private fun Head(
    shown: PostPage,
    style: FeedStyle,
    acts: PostActs,
) {
    val post = shown.post
    val words = style.words
    val page = remember(post, words) { words.pageOf(post) }
    Column(Modifier.railLine(style.rail), Arrangement.spacedBy(Studio.dimens.space8)) {
        Pressable({ acts.page(post.from.id) }, Modifier.fillMaxWidth(), description = page) {
            RailRow(style.rail, post.stamp.minute, Knot.BEGIN, Modifier.clearAndSetSemantics {}) {
                Writer(post.from, style.picture)
            }
        }
        SaidRow(post.said, style, whole = true)
        SmallPrintRows(post.print, style)
        shown.take?.let { take ->
            RailRow(style.rail, "", Knot.NONE) { WordButton(words.keeping(take)) { acts.keep(post.id) } }
        }
        val offered = rememberOffered(PostTarget(post.id), words.preview(post.said))
        AnswerWord(offered) { RailRow(style.rail, "", Knot.NONE) { it() } }
    }
}
