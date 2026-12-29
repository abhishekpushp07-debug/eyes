package studio.engine.social

import studio.script.model.story.Comment
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.script.model.story.Tally
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.TimeSource

@Suppress("MagicNumber")
internal class SocialBudgetTest {
    @Test
    fun twoHundredPostsWithSixHundredCommentsFitIntoAFrame() {
        val lines = List(800) { line(it + 1, day(1 + it / 160, 8, it % 160), "Line $it") }
        val posts =
            List(200) { Post("post-$it", it * 4, listOf(Tally(day(1, 8), it.toLong()), Tally(day(2, 8), it + 9L))) }
        val comments = List(600) { Comment("said-$it", it / 3 * 4 + it % 3 + 1, on = "post-${it / 3}") }
        val table = 1 to SocialTable(posts, comments = comments)
        val now = day(9, 8)
        val times =
            List(200) {
                val mark = TimeSource.Monotonic.markNow()
                val feed = source(lines, now, table).feed()
                val spent = mark.elapsedNow().inWholeMicroseconds
                assertEquals(200, feed.entries.size)
                assertEquals(3, (feed.entries.first() as Social.PostView).comments.size)
                spent
            }.sorted()
        System.out.appendLine(
            "P63.23 feed of 200 posts and 600 comments: median ${times[100]} us, slowest ${times.last()} us",
        )
        assertTrue(times[100] < 4_000, "median ${times[100]} us")
    }
}
