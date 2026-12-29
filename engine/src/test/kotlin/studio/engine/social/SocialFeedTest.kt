package studio.engine.social

import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.story.Comment
import studio.script.model.story.Post
import studio.script.model.story.Reel
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.script.model.story.Tally
import studio.script.model.story.Watcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class SocialFeedTest {
    private val before = SocialTable(posts = listOf(Post("old", -1)))
    private val first =
        SocialTable(
            posts = listOf(Post("gate", 0, likes = listOf(Tally(day(1, 21), 4), Tally(day(2, 7), 90)))),
            stories = listOf(Story("sleeve", 2, minutes = 600, watchers = listOf(Watcher(bo, day(1, 22, 30))))),
            reels = listOf(Reel("cart", 4, AssetId("cart-clip"), AssetId("cart-poster"), "The cart rolls past.")),
            comments = listOf(Comment("where", 1, on = "gate"), Comment("nice", 3, on = "sleeve")),
        )
    private val second = SocialTable(comments = listOf(Comment("late", 0, on = "gate")))
    private val lines =
        listOf(
            line(-1, day(1, 9), "Last winter"),
            line(1, day(1, 20), "Closing shift"),
            line(2, day(1, 20, 5), "Where is Kay?", bo),
            line(3, day(1, 22, 10), "Look at this sleeve"),
            line(4, day(1, 22, 20), "Nice", bo),
            line(5, day(1, 23), "The cart"),
            pill(6, day(1, 23, 1)),
            line(1, day(2, 7), "Still nobody?", bo, episode = 2),
            line(2, day(2, 7), "Good morning", bo, episode = 2),
            line(3, day(2, 7), "Same minute", episode = 2),
        )

    private fun at(
        count: Int,
        minute: StoryInstant? = lines[count - 1].item.at,
        kept: Set<PlayerPin> = emptySet(),
    ) = source(lines.take(count), minute, 0 to before, 1 to first, 2 to second, kept = kept).feed()

    @Test
    fun twoEpisodesMakeOneFeedNewestFirst() {
        val feed = at(lines.size)
        val ids = feed.entries.map { (it as? Social.PostView)?.id ?: "note" }
        assertEquals(listOf("line-2-3", "line-2-2", "note", "cart", "gate", "old"), ids)
        val gate = feed.entries.filterIsInstance<Social.PostView>().single { it.id == "gate" }
        assertEquals(listOf("Where is Kay?", "Still nobody?"), gate.comments.map { it.words })
        assertEquals(90, gate.likes)
        assertEquals(
            AssetId("cart-clip"),
            feed.entries
                .filterIsInstance<Social.PostView>()
                .single {
                    it.id == "cart"
                }.reel
                ?.clip,
        )
        val story = feed.stories.single()
        assertEquals(listOf("Nice"), story.comments.map { it.words })
        assertEquals(listOf(bo), story.watchers.map { it.who })
    }

    @Test
    fun nothingOfALaterLineShowsAtAnyMoment() {
        val texts = lines.map { ((it.item as? Item.Bubble)?.body as? Body.Text)?.text }
        for (count in 1..lines.size) {
            val printed = at(count).toString()
            texts.forEachIndexed { index, text ->
                if (text != null) assertEquals(index < count, text in printed, "'$text' after $count lines")
            }
        }
    }

    @Test
    fun aNumberStandsFromItsMinuteOn() {
        assertNull((at(2).entries.first() as Social.PostView).likes)
        assertTrue(
            at(4)
                .stories
                .single()
                .watchers
                .isEmpty(),
        )
    }

    @Test
    fun withoutATableEveryLineIsAPlainPost() {
        val feed = source(lines, day(2, 7)).feed()
        assertEquals(lines.size, feed.entries.size)
        assertTrue(feed.stories.isEmpty() && feed.kept.isEmpty())
    }

    @Test
    fun whatIsKeptIsListedOnceWithItsWords() {
        val feed = at(lines.size, kept = setOf(PlayerPin(pond, 3, 1), PlayerPin(pond, 2, 1), PlayerPin(pond, 3, 2)))
        assertEquals(listOf("Same minute", "Look at this sleeve", "Where is Kay?"), feed.kept.map { it.words })
    }
}
