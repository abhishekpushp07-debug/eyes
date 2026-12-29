package studio.engine.social

import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.ir.Moment
import studio.script.model.ir.SysEvent
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What was put up can change or come down, and what the player kept before that keeps the words of then. */
@Suppress("MagicNumber")
internal class SocialEditTest {
    private val rewritten = day(1, 20, 20)
    private val table =
        SocialTable(
            post = listOf(Post("gate", pc(0))),
            story = listOf(Story("sleeve", pc(4), minutes = 60)),
            comment = listOf(Comment(pc(1), "gate"), Comment(pc(5), "sleeve")),
        )
    private val edits = listOf(Edit(pc(2), pc(0)), Edit(pc(3), pc(1)))
    private val lines =
        listOf(
            line(1, day(1, 20), "Home by nine"),
            line(2, day(1, 20, 5), "I saw you leave", bo),
            change(3, rewritten, Edit.EDITED, Edit.WORDS to "Home by ten"),
            change(4, day(1, 20, 25), Edit.DELETED),
            line(5, day(1, 20, 30), "Sleeve"),
            line(6, day(1, 20, 35), "Nice", bo),
        )
    private val post = PlayerPin(pond, 1, 1)
    private val comment = PlayerPin(pond, 2, 1)

    private fun change(
        seq: Int,
        at: StoryInstant,
        kind: String,
        vararg fields: Pair<String, String>,
    ) = FeedLine(PlayerPin(pond, seq, 1), pc(seq - 1), Item.Pill(seq, at, SysEvent(kind, mapOf(*fields))))

    private fun feed(
        minute: StoryInstant = day(1, 20, 40),
        vararg kept: PlayerPin,
    ) = FeedSource(lines.worded(edits, Cast(emptyList())), listOf(table), minute, kept.toSet()).feed()

    @Test
    fun aPostSaysWhatItSaysNowAndACommentThatCameDownSaysNothing() {
        val post = feed().entries.single() as Social.PostView
        assertEquals("Home by ten", post.words)
        assertEquals(Social.Change(rewritten, gone = false), post.line.change)
        val gone = post.comments.single()
        assertNull(gone.line.body)
        assertTrue(gone.line.change?.gone == true)
        assertFalse("I saw you leave" in feed().toString())
    }

    @Test
    fun whatTheFeedSaysNowAndWhatThePlayerTookStandSideBySide() {
        val before = feed(kept = arrayOf(post))
        assertEquals("Home by nine", before.kept.single().words)
        val now = before.entries.single() as Social.PostView
        assertEquals("Home by ten", now.words)
        assertTrue(now.line.kept)
        assertEquals(post.copy(seq = 3), now.line.keep, "to keep it now is to keep the new words")
        val both = feed(kept = arrayOf(post, now.line.keep))
        assertEquals(listOf("Home by nine", "Home by ten"), both.kept.map { it.words })
        assertEquals(
            rewritten,
            both.kept
                .first()
                .line.change
                ?.at,
        )
    }

    @Test
    fun aCommentThatCameDownIsStillWithHimWhoKeptIt() {
        val feed = feed(kept = arrayOf(comment))
        assertEquals("I saw you leave", feed.kept.single().words)
        assertTrue(
            feed.kept
                .single()
                .line.change
                ?.gone == true,
        )
        val post = feed.entries.single() as Social.PostView
        assertNull(
            post.comments
                .single()
                .line.body,
        )
    }

    @Test
    fun aKeptCommentIsStillThereWhenItsStoryEnded() {
        val nice = PlayerPin(pond, 6, 1)
        assertEquals(listOf("Nice"), feed(kept = arrayOf(nice)).kept.map { it.words })
        assertEquals(listOf("Nice"), feed(day(1, 23), nice).kept.map { it.words })
    }

    @Test
    fun aLinkToAnyLineOfAPostLeadsToThePost() {
        val feed = feed()
        val home: Social.Thing = feed.entries.single() as Social.PostView
        for (line in listOf(post, post.copy(seq = 3), comment)) assertEquals(home, feed.at(line))
        assertNull(feed.at(post.copy(seq = 99)))
        assertNull(feed.at(post.copy(episode = 2)), "the same number in another episode is another line")
    }

    /** Three wordings of one post. Each line that gave it words, and one picture of it, is a way to it. */
    @Test
    fun everyWordingLeadsToThePostAndHoldsWhatHeTook() {
        val twice =
            listOf(
                line(1, day(1, 20), "Home by nine"),
                change(2, rewritten, Edit.EDITED, Edit.WORDS to "Home by ten"),
                change(3, day(1, 20, 25), Edit.EDITED, Edit.WORDS to "Home by eleven"),
            ).worded(listOf(Edit(pc(1), pc(0)), Edit(pc(2), pc(0))), Cast(emptyList()))
        val ten = post.copy(seq = 2)
        val feed = FeedSource(twice, listOf(table), day(1, 20, 40), setOf(ten)).feed()
        val home = feed.entries.single() as Social.PostView
        assertTrue(home.line.kept, "he has it, in the words between")
        assertEquals(
            ten,
            feed.kept
                .single()
                .line.keep,
            "to give it back is to give back these words",
        )
        assertEquals("Home by ten", feed.kept.single().words)
        val picture = post.copy(part = Moment(AssetId("clip"), 7))
        for (pin in listOf(post, ten, post.copy(seq = 3), picture)) assertEquals(home, feed.at(pin), "$pin")
    }
}
