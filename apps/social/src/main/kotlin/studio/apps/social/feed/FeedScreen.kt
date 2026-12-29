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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch
import studio.apps.social.PictureSlot
import studio.apps.social.SocialWords
import studio.apps.social.rememberWords
import studio.apps.social.story.StoryStrip
import studio.apps.social.story.StripFace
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

private const val NONE = 0
private const val SINGLE = 1
private const val FULL = 1f

/** Where a touch leads. Each takes the id of what was touched. Without [search] there is no button for it. */
@Stable
internal class FeedActs(
    val open: (String) -> Unit,
    val page: (String) -> Unit,
    val story: (String) -> Unit,
    val search: (() -> Unit)? = null,
)

/** What came in while he reads waits above, and a word says so. */
@Composable
internal fun FeedScreen(
    feed: FeedFace,
    acts: FeedActs,
    picture: PictureSlot,
    modifier: Modifier = Modifier,
    scroll: LazyListState = rememberLazyListState(),
) {
    val words = rememberWords()
    val rail = rememberRail()
    val style = remember(words, rail, picture) { FeedStyle(rail, words, picture) }
    val arrivals = rememberArrivals(feed.entries, scroll)
    val held = arrivals.waiting(feed.entries)
    val scope = rememberCoroutineScope()
    Column(modifier.fillMaxSize().background(Studio.colors.surface0)) {
        Header(feed.title, style.words, acts.search) {
            if (held > NONE) {
                Newer(style.words, feed.entries.take(held).count { it is PostFace }) {
                    scope.launch { arrivals.show(feed.entries.firstOrNull()?.id) }
                }
            }
        }
        val rows = remember(feed, held) { feedRows(feed, held) }
        scroll.StudioLazyColumn(reverseLayout = false, modifier = Modifier.fillMaxSize().then(arrivals.watch())) {
            items(rows, key = { it.key }, contentType = { it.type }) { row ->
                FeedRowView(row, feed, style, acts, if (Studio.reduceMotion) Modifier else Modifier.animateItem())
            }
        }
    }
}

/** The word about newer posts stands here, where it covers nothing and moves nothing. */
@Composable
private fun Header(
    title: String,
    words: SocialWords,
    onSearch: (() -> Unit)?,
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
        if (onSearch != null) {
            Pressable(onSearch, description = words[P63Words.SEARCH]) {
                Icon(Icons.Search, null, tint = Studio.colors.accent)
            }
        }
    }
}

/** With motion on, a row gives way to a newer one instead of jumping. */
@Composable
private fun FeedRowView(
    row: FeedRow,
    feed: FeedFace,
    style: FeedStyle,
    acts: FeedActs,
    modifier: Modifier,
) {
    when (row) {
        FeedRow.Stories -> {
            StoryStrip(
                StripFace(feed.stories, feed.back),
                style.words,
                style.picture,
                acts.story,
                modifier,
            )
        }

        is FeedRow.Day -> {
            DayHeading(row.label, modifier)
        }

        is FeedRow.Post -> {
            PostCard(row.post, style, acts, modifier)
        }

        is FeedRow.Note -> {
            NoteRow(row.note, style, modifier)
        }

        FeedRow.End -> {
            FeedEnd(feed.entries.isEmpty(), style, modifier)
        }
    }
}

@Composable
private fun DayHeading(
    label: String,
    modifier: Modifier,
) {
    val size = Studio.dimens
    Text(
        label,
        modifier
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
    modifier: Modifier,
) {
    val key = if (empty) P63Words.FEED_EMPTY else P63Words.FEED_END
    RailRow(style.rail, "", Knot.CHANGE, modifier.padding(vertical = Studio.dimens.space8)) {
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
                words.newer(count),
                style = Studio.type.label,
                color = Studio.colors.accent,
            )
        }
    }
}
