package studio.apps.social.profile

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.apps.social.feed.Person
import studio.apps.social.feed.PostFace
import studio.apps.social.feed.Said
import studio.apps.social.feed.SmallPrint
import studio.apps.social.feed.days
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant

private const val MIDNIGHT = 0
private const val DAY = 1_440L
private const val NEXT = 1L
private const val NONE = 0

/** [posts] counts what stands there now. [followers] is null when nobody has given a number. */
@Immutable
internal data class About(
    val person: Person,
    val words: String = "",
    val posts: Int = NONE,
    val followers: Long? = null,
)

/** A post and its day. Without one it has the day of the post before it. */
@Immutable
internal data class DatedPost(
    val post: PostFace,
    val date: StoryDate?,
)

/** What the player has, in the words of the moment he took it. [print] says what became of it since, [leads] whether it opens. */
@Immutable
internal data class KeptFace(
    val id: String,
    val said: Said,
    val print: SmallPrint = SmallPrint(kept = true),
    val leads: Boolean = true,
)

/** The page of one person: newest first, as in the feed. */
@Immutable
internal data class PersonPage(
    val about: About,
    val posts: PersistentList<DatedPost> = persistentListOf(),
    val kept: PersistentList<KeptFace> = persistentListOf(),
)

internal sealed interface PageRow {
    val key: String

    data class Month(
        val label: String,
        val after: String,
    ) : PageRow {
        override val key get() = "month:$after"
    }

    /** [number] stands where a minute stands in the feed, [name] is for the ear. */
    @Immutable
    data class Day(
        val number: String,
        val name: String,
        val posts: PersistentList<PostFace>,
    ) : PageRow {
        override val key get() = "day:${posts.last().id}"
    }

    data class Gap(
        val days: Long,
        val after: String,
    ) : PageRow {
        override val key get() = "gap:$after"
    }
}

/** A diary. The days on which nothing was posted are counted between the others, so that one can see them. */
internal fun pageRows(posts: List<DatedPost>): List<PageRow> {
    val days = mutableListOf<Pair<StoryDate?, MutableList<PostFace>>>()
    for ((post, date) in posts.map { it.post }.zip(posts.days { it.date })) {
        val same = days.isNotEmpty() && date == days.last().first
        if (same) days.last().second += post else days += date to mutableListOf(post)
    }
    return buildList {
        var later: StoryDate? = null
        for ((date, day) in days) {
            val quiet = quietDays(date, later)
            if (quiet > NONE) add(PageRow.Gap(quiet, day.first().id))
            if (date != null && date.month() != later?.month()) add(PageRow.Month(date.month(), day.first().id))
            add(PageRow.Day(date?.day?.toString().orEmpty(), date?.format().orEmpty(), day.toPersistentList()))
            later = date
        }
    }
}

private fun quietDays(
    earlier: StoryDate?,
    later: StoryDate?,
): Long {
    if (earlier == null || later == null) return NONE.toLong()
    val midnight = StoryClock(MIDNIGHT)
    return (StoryInstant(later, midnight) - StoryInstant(earlier, midnight)) / DAY - NEXT
}

/** "Mar 2030", as the dates of this phone are written. */
private fun StoryDate.month(): String = format().substringAfter(' ')
