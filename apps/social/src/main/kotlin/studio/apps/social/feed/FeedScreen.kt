package studio.apps.social.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import studio.apps.social.PictureSlot
import studio.apps.social.SocialWords
import studio.apps.social.story.StoryStrip
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.a11y.liveRegion
import studio.ui.kit.components.Icon
import studio.ui.kit.components.Pressable
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.shell.reportPhoneHeader

private const val TOP = 0
private const val NONE = 0
private const val SINGLE = 1
private const val FULL = 1f

/** Where a touch leads. Each takes the id of what was touched. */
@Stable
internal class FeedActs(
    val open: (String) -> Unit,
    val page: (String) -> Unit,
    val story: (String) -> Unit,
    val search: () -> Unit,
)

/** What came in while he reads waits above, and a word says so. Nothing under his thumb moves. */
@Composable
internal fun FeedScreen(
    feed: FeedFace,
    acts: FeedActs,
    picture: PictureSlot,
    modifier: Modifier = Modifier,
    scroll: LazyListState = rememberLazyListState(),
) {
    val lexicon = Studio.lexicon
    val rail = rememberRail()
    val style = remember(lexicon, rail, picture) { FeedStyle(rail, SocialWords(lexicon), picture) }
    val newest = feed.posts.firstOrNull()?.id
    var top by rememberSaveable { mutableStateOf(newest) }
    val held = waiting(feed.posts, top)
    if (held == NONE) SideEffect { top = newest }
    val scope = rememberCoroutineScope()
    Column(modifier.fillMaxSize().background(Studio.colors.surface0)) {
        Header(feed.title, style.words, acts.search) {
            if (held > NONE) {
                Newer(style.words, held) {
                    top = newest
                    scope.launch { scroll.scrollToItem(TOP) }
                }
            }
        }
        FeedList(feed, held, style, acts, scroll)
    }
}

/** The word about newer posts stands here, where it covers nothing and moves nothing. */
@Composable
private fun Header(
    title: String,
    words: SocialWords,
    onSearch: () -> Unit,
    newer: @Composable () -> Unit,
) {
    val size = Studio.dimens
    Row(
        Modifier
            .fillMaxWidth()
            .reportPhoneHeader()
            .padding(start = size.space16, end = size.space4, top = size.space8, bottom = size.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(FULL).heading(), Studio.type.title, maxLines = SINGLE)
        newer()
        Pressable(
            onSearch,
            description = words[P63Words.SEARCH],
        ) { Icon(Icons.Search, null, tint = Studio.colors.accent) }
    }
}

@Composable
private fun FeedList(
    feed: FeedFace,
    held: Int,
    style: FeedStyle,
    acts: FeedActs,
    scroll: LazyListState,
) {
    val rows = remember(feed, held) { feedRows(feed, held) }
    scroll.StudioLazyColumn(reverseLayout = false, modifier = Modifier.fillMaxSize()) {
        items(rows, key = { it.key }, contentType = { it.type }) { row ->
            when (row) {
                FeedRow.Stories -> StoryStrip(feed.stories, style.words, style.picture, acts.story)
                is FeedRow.Day -> DayHeading(row.label)
                is FeedRow.Entry -> PostCard(row.post, style, acts)
                FeedRow.End -> FeedEnd(feed.posts.isEmpty(), style)
            }
        }
    }
}

@Composable
private fun DayHeading(label: String) {
    val size = Studio.dimens
    Text(
        label,
        Modifier
            .fillMaxWidth()
            .padding(start = size.space16, end = size.space16, top = size.space24, bottom = size.space8)
            .heading(),
        Studio.type.label,
        Studio.colors.onSurfaceMedium,
    )
}

@Composable
private fun FeedEnd(
    empty: Boolean,
    style: FeedStyle,
) {
    val key = if (empty) P63Words.FEED_EMPTY else P63Words.FEED_END
    RailRow(style.rail, "", Knot.CHANGE, Modifier.padding(vertical = Studio.dimens.space8)) {
        Text(style.words[key], style = Studio.type.bodySmall, color = Studio.colors.onSurfaceMedium)
    }
}

@Composable
private fun Newer(
    words: SocialWords,
    count: Int,
    onShow: () -> Unit,
) {
    val size = Studio.dimens
    Pressable(onShow, Modifier.liveRegion(polite = true)) {
        Row(
            Modifier.padding(horizontal = size.space8),
            horizontalArrangement = Arrangement.spacedBy(size.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(size.space8).background(Studio.colors.accent, Studio.shapes.pill))
            Text(
                words.counted(count.toLong(), P63Words.FEED_NEWER_ONE, P63Words.FEED_NEWER_COUNT),
                style = Studio.type.label,
                color = Studio.colors.accent,
            )
        }
    }
}
