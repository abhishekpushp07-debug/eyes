package studio.apps.social.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import studio.apps.social.Heading
import studio.apps.social.PageBar
import studio.apps.social.PictureSlot
import studio.apps.social.SocialWords
import studio.apps.social.feed.FeedStyle
import studio.apps.social.feed.Knot
import studio.apps.social.feed.Portrait
import studio.apps.social.feed.RailRow
import studio.apps.social.feed.Small
import studio.apps.social.feed.railLine
import studio.apps.social.feed.rememberRail
import studio.apps.social.rememberWords
import studio.script.model.words.P63Words
import studio.ui.kit.Studio
import studio.ui.kit.a11y.heading
import studio.ui.kit.a11y.say
import studio.ui.kit.components.StudioLazyColumn
import studio.ui.kit.components.Text
import studio.ui.phone.shell.PageBackHandler

private const val FULL = 1f

/** Rows that stand there once. The others bring a key from their day. */
private enum class Part { ABOUT, KEPT, NOBODY, DIARY }

/** [open] takes the id of a post, [kept] of something on the shelf. */
@Stable
internal class PersonActs(
    val open: (String) -> Unit,
    val kept: (String) -> Unit,
    val leave: () -> Unit,
)

/** Not a wall of pictures but a diary: what one looks for here is a day. */
@Composable
internal fun ProfileScreen(
    page: PersonPage,
    acts: PersonActs,
    picture: PictureSlot,
    modifier: Modifier = Modifier,
) {
    val words = rememberWords()
    val rail = rememberRail()
    val style = remember(words, rail, picture) { FeedStyle(rail, words, picture) }
    val rows = remember(page.posts) { pageRows(page.posts) }
    PageBackHandler(acts.leave)
    Column(modifier.fillMaxSize().background(Studio.colors.surface0)) {
        PageBar(words, acts.leave) { Text(page.about.person.name, Modifier.heading(), Studio.type.header) }
        rememberLazyListState().StudioLazyColumn(reverseLayout = false, modifier = Modifier.fillMaxSize()) {
            item(Part.ABOUT, Part.ABOUT) { AboutRow(page.about, words, picture) }
            if (page.kept.isNotEmpty()) {
                item(Part.KEPT, Part.KEPT) { Shelf(page.kept, words, picture, acts.kept) }
            }
            if (rows.isEmpty()) {
                item(Part.NOBODY, Part.NOBODY) {
                    val place = Modifier.padding(top = Studio.dimens.space24)
                    RailRow(rail, "", Knot.CHANGE, place) { Small(words[P63Words.PAGE_EMPTY]) }
                }
            }
            items(rows, key = { it.key }, contentType = { Part.DIARY }) { DiaryRow(it, style, acts.open) }
        }
    }
}

/** What he says of himself, and then what the app counts. */
@Composable
private fun AboutRow(
    about: About,
    words: SocialWords,
    picture: PictureSlot,
) {
    val size = Studio.dimens
    val counts = remember(about, words) { words.counts(about) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = size.space16, vertical = size.space8),
        Arrangement.spacedBy(size.space16),
        Alignment.CenterVertically,
    ) {
        Portrait(about.person, picture, size.minTouchTarget)
        Column(Modifier.weight(FULL), Arrangement.spacedBy(size.space4)) {
            if (about.words.isNotEmpty()) Text(about.words)
            Small(counts)
        }
    }
}

@Composable
private fun DiaryRow(
    row: PageRow,
    style: FeedStyle,
    open: (String) -> Unit,
) {
    when (row) {
        is PageRow.Month -> {
            Heading(row.label)
        }

        is PageRow.Gap -> {
            val quiet = style.words.counted(row.days, P63Words.PAGE_GAP_ONE, P63Words.PAGE_GAP_COUNT)
            RailRow(
                style.rail,
                "",
                Knot.NONE,
                Modifier.railLine(style.rail, broken = true).padding(vertical = Studio.dimens.space8),
            ) {
                Small(quiet)
            }
        }

        is PageRow.Day -> {
            DayRow(row, style, open)
        }
    }
}

/** The day stands on the rail like a minute, and what was posted then beside it. */
@Composable
private fun DayRow(
    day: PageRow.Day,
    style: FeedStyle,
    open: (String) -> Unit,
) {
    val dated = day.number.isNotEmpty()
    val spoken = if (dated) Modifier.say(day.name).heading() else Modifier
    val place = Modifier.railLine(style.rail).padding(bottom = Studio.dimens.space16)
    RailRow(style.rail, day.number, if (dated) Knot.BEGIN else Knot.NONE, place.then(spoken)) {
        Tiles(day.posts, style, open)
    }
}
