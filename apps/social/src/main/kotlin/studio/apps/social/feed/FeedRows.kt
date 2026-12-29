package studio.apps.social.feed

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.apps.social.story.StoryCard

private const val NONE = 0

/** [back] is the story he looked at last, so that he comes back to its card. */
@Immutable
internal data class FeedFace(
    val title: String,
    val entries: PersistentList<EntryFace>,
    val stories: PersistentList<StoryCard> = persistentListOf(),
    val back: String? = null,
)

internal sealed interface FeedRow {
    val key: String
    val type: RowType

    data object Stories : FeedRow {
        override val key = "stories"
        override val type = RowType.STORIES
    }

    data class Day(
        val label: String,
        val oldest: String,
    ) : FeedRow {
        override val key get() = "day:$oldest"
        override val type get() = RowType.DAY
    }

    data class Post(
        val post: PostFace,
    ) : FeedRow {
        override val key get() = "post:${post.id}"
        override val type get() =
            when {
                post.said.clip != null -> RowType.CLIP
                post.said.picture != null -> RowType.PICTURE
                else -> RowType.WORDS
            }
    }

    data class Note(
        val note: NoteFace,
    ) : FeedRow {
        override val key get() = "note:${note.id}"
        override val type get() = RowType.NOTE
    }

    /** A feed has an end here, and says so: a reader must know that he has seen everything. */
    data object End : FeedRow {
        override val key = "end"
        override val type = RowType.END
    }
}

internal enum class RowType { STORIES, DAY, WORDS, PICTURE, CLIP, NOTE, END }

/** How many lines came in above the one that was on top. None wait when that one is gone or was never there. */
internal fun waiting(
    entries: List<EntryFace>,
    top: String?,
): Int = entries.indexOfFirst { it.id == top }.coerceAtLeast(NONE)

/** What has no day of its own was written after the line below it, so it has the day of that one. */
internal fun <T, D : Any> List<T>.days(of: (T) -> D?): List<D?> {
    var below: D? = null
    return asReversed().map { line -> (of(line) ?: below).also { below = it } }.asReversed()
}

/**
 * A day is a heading before the first of its lines. The heading takes its key from the oldest line of its day, so that it
 * stays the same one when a newer line comes under it.
 */
internal fun feedRows(
    feed: FeedFace,
    held: Int,
): List<FeedRow> {
    val entries = feed.entries.drop(held)
    val days = entries.days { entry -> entry.stamp.day.ifEmpty { null } }
    return buildList {
        if (feed.stories.isNotEmpty()) add(FeedRow.Stories)
        entries.forEachIndexed { n, entry ->
            val day = days[n]
            if (day != null && day != days.getOrNull(n.dec())) {
                val same = days.subList(n, days.size).takeWhile { it == day }
                add(FeedRow.Day(day, entries[n + same.lastIndex].id))
            }
            add(entry.row())
        }
        add(FeedRow.End)
    }
}

private fun EntryFace.row(): FeedRow =
    when (this) {
        is PostFace -> FeedRow.Post(this)
        is NoteFace -> FeedRow.Note(this)
    }
