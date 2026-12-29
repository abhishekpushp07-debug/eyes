package studio.engine.social

import studio.engine.world.Item
import studio.engine.world.PlayerPin
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.ir.SysEvent
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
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
            posts = listOf(Post("gate", 0)),
            stories = listOf(Story("sleeve", 4, minutes = 60)),
            comments = listOf(Comment("seen", 1, "gate"), Comment("nice", 5, "sleeve")),
        )
    private val edits = EditTable(listOf(Edit(2, 0), Edit(3, 1)))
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
    ) = FeedLine(PlayerPin(pond, seq, 1), seq - 1, Item.Pill(seq, at, SysEvent(kind, mapOf(*fields))))

    private fun feed(
        minute: StoryInstant = day(1, 20, 40),
        keptAt: Map<PlayerPin, Int> = emptyMap(),
    ) = FeedSource(lines.worded(mapOf(1 to edits), Cast(emptyList())), mapOf(1 to table), minute) { keptAt[it.place] }
        .feed()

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
    fun whatWasKeptBeforeSaysTheOldWordsAndWhatWasKeptAfterTheNew() {
        fun words(at: Int) = feed(keptAt = mapOf(post to at)).kept.single()
        assertEquals("Home by nine", words(2).words)
        assertEquals("Home by ten", words(3).words)
        assertEquals(rewritten, words(2).line.change?.at)
        val taken = feed(keptAt = mapOf(comment to 2)).kept.single()
        assertEquals("I saw you leave", taken.words)
        assertTrue(taken.line.change?.gone == true)
    }

    @Test
    fun aKeptCommentIsStillThereWhenItsStoryEnded() {
        val nice = mapOf(PlayerPin(pond, 6, 1) to 6)
        assertEquals(listOf("Nice"), feed(keptAt = nice).kept.map { it.words })
        assertEquals(listOf("Nice"), feed(day(1, 23), nice).kept.map { it.words })
    }
}
