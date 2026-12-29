package studio.apps.social.feed

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
internal class FeedRowsTest {
    private val posts = listOf(post("c", "Two"), post("b", ""), post("a", "One"))

    @Test
    fun newPostsWaitAboveTheOneThatWasOnTop() {
        assertEquals(0, waiting(posts, "c"))
        assertEquals(2, waiting(posts, "a"))
    }

    @Test
    fun nothingWaitsWhenTheTopWasTakenAwayOrTheFeedWasEmpty() {
        assertEquals(0, waiting(posts, "gone"))
        assertEquals(0, waiting(posts, null))
        assertEquals(0, waiting(emptyList(), "c"))
    }

    @Test
    fun aDayIsAHeadingOnceAndTheFeedHasAnEnd() {
        assertEquals(listOf("day:c", "post:c", "post:b", "day:a", "post:a", "end"), keys(held = 0))
    }

    @Test
    fun whatWaitsIsNowhereInTheListAndTheRestKeepsItsKeys() {
        assertEquals(listOf("post:b", "day:a", "post:a", "end"), keys(held = 1))
        assertEquals(listOf("end"), feedRows(FeedFace("", persistentListOf()), 0).map(FeedRow::key))
    }

    @Test
    fun aDayThatComesBackDoesNotRepeatAKey() {
        val mixed = listOf(post("c", "One"), post("b", "Two"), post("a", "One"))
        val keys = feedRows(FeedFace("", mixed.toPersistentList()), 0).map(FeedRow::key)
        assertEquals(keys.distinct(), keys)
    }

    private fun keys(held: Int): List<String> = feedRows(FeedFace("", posts.toPersistentList()), held).map(FeedRow::key)

    private fun post(
        id: String,
        day: String,
    ) = PostFace(id, Stamp(day, "10.00"), Person(id, id), Said(id))
}
