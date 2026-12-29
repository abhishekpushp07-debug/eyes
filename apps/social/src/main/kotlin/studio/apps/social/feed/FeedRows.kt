package studio.apps.social.feed

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.apps.social.story.StoryCard

private const val NONE = 0

@Immutable
internal data class FeedFace(
    val title: String,
    val posts: PersistentList<PostFace>,
    val stories: PersistentList<StoryCard> = persistentListOf(),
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
        val first: String,
    ) : FeedRow {
        override val key get() = "day:$first"
        override val type get() = RowType.DAY
    }

    data class Entry(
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

    /** A feed has an end here, and says so: a reader must know that he has seen everything. */
    data object End : FeedRow {
        override val key = "end"
        override val type = RowType.END
    }
}

internal enum class RowType { STORIES, DAY, WORDS, PICTURE, CLIP, END }

/** How many posts came in above the one that was on top. None wait when that one is gone or was never there. */
internal fun waiting(
    posts: List<PostFace>,
    top: String?,
): Int = posts.indexOfFirst { it.id == top }.coerceAtLeast(NONE)

/** A day is a heading before the first of its posts. A post without a day stays under the last heading. */
internal fun feedRows(
    feed: FeedFace,
    held: Int,
): List<FeedRow> =
    buildList {
        if (feed.stories.isNotEmpty()) add(FeedRow.Stories)
        var day = ""
        for (post in feed.posts.drop(held)) {
            val next = post.stamp.day
            if (next.isNotEmpty() && next != day) {
                add(FeedRow.Day(next, post.id))
                day = next
            }
            add(FeedRow.Entry(post))
        }
        add(FeedRow.End)
    }
