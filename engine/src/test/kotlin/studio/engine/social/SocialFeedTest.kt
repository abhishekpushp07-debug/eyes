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
    private val first =
        SocialTable(
            post = listOf(Post("gate", pc(0), likes = listOf(Tally(day(1, 21), 4), Tally(day(2, 7), 90)))),
            story = listOf(Story("sleeve", pc(2), minutes = 600, watchers = listOf(Watcher(bo, day(1, 22, 30))))),
            reel = listOf(Reel("cart", pc(4), AssetId("cart-clip"), AssetId("cart-poster"), "The cart rolls past.")),
            comment = listOf(Comment(pc(1), on = "gate", id = "where"), Comment(pc(3), on = "sleeve")),
        )
    private val second = SocialTable(comment = listOf(Comment(pc(0, 2), on = "gate")))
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
    ) = source(lines.take(count), minute, first, second, kept = kept).feed()

    @Test
    fun twoEpisodesMakeOneFeedNewestFirst() {
        val feed = at(lines.size)
        val ids = feed.entries.map { (it as? Social.PostView)?.id ?: "note" }
        assertEquals(listOf("line-2-3", "line-2-2", "note", "cart", "gate", "line-1--1"), ids)
        val gate = feed.entries.filterIsInstance<Social.PostView>().single { it.id == "gate" }
        assertEquals(listOf("Where is Kay?", "Still nobody?"), gate.comments.map { it.words })
        assertEquals(
            listOf("where", "line-2-1"),
            gate.comments.map { it.id },
            "a list with two of one name stops the phone",
        )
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
    fun withoutAMinuteTheLaterEveningStandsAbove() {
        val lines =
            listOf(line(1, null, "one"), line(2, null, "two"), line(1, null, "three", episode = 2))
        val feed = source(lines, null).feed()
        assertEquals(listOf("three", "two", "one"), feed.entries.map { (it as Social.PostView).words })
    }

    /** Right under a line with a clock it was said after that one, and before the next. */
    @Test
    fun aLineWithoutAClockStandsWhereItWasSaid() {
        val said = listOf(day(1, 20), null, day(1, 21), null)
        val lines = said.mapIndexed { n, clock -> line(n.inc(), clock, "$n") } + line(1, day(2, 7), "4", episode = 2)
        val feed = source(lines, day(2, 7)).feed()
        assertEquals(listOf("4", "3", "2", "1", "0"), feed.entries.map { (it as Social.PostView).words })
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
        assertEquals(
            listOf(bo),
            at(4, day(1, 22, 30))
                .stories
                .single()
                .watchers
                .map { it.who },
            "in its own minute",
        )
    }

    @Test
    fun withoutATableEveryLineIsAPlainPost() {
        val feed = source(lines, day(2, 7)).feed()
        val newestFirst = lines.asReversed()
        assertEquals(newestFirst.map { it.place }, feed.entries.map { it.place })
        val said = newestFirst.map { (it.item as? Item.Bubble)?.body }
        assertEquals(said, feed.entries.map { (it as? Social.PostView)?.line?.body })
        assertTrue(feed.stories.isEmpty() && feed.kept.isEmpty())
    }

    @Test
    fun whatIsKeptIsListedOnceWithItsWords() {
        val feed = at(lines.size, kept = setOf(PlayerPin(pond, 3, 1), PlayerPin(pond, 2, 1), PlayerPin(pond, 3, 2)))
        assertEquals(listOf("Same minute", "Look at this sleeve", "Where is Kay?"), feed.kept.map { it.words })
    }
}
