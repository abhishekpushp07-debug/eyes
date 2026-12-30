package studio.apps.social

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.social.Social
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.Account
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Five roads through the running app: the feed, a post, a story, a person, and a link from elsewhere. The own line at the end holds the evening open. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class SocialRoadsTest {
    private val pack =
        evening(
            Op.Enter(OpContext.InThread(pond)),
            say(ann, BRIEF, 19),
            say(ann, HOME, 20),
            say(ben, ASKS, 20, 5),
            say(ann, NIGHT, 21),
            say(ben, BOAT, 22),
            say(me, MINE, 23),
            Op.Lock("Night", true),
            social =
                SocialTable(
                    post = listOf(Post("home", lineAt(2))),
                    story = listOf(Story("brief", lineAt(1), minutes = 30), Story("night", lineAt(4), minutes = 600)),
                    comment = listOf(Comment(lineAt(3), on = "home", id = "asks")),
                    account = listOf(Account(ann.id, "Teaches the small ones.")),
                ),
        )

    private fun evening(check: RunningPhone.() -> Unit) =
        played(pack) {
            turnTo(OpContext.InApp(square))
            assertTrue(sees("Square") && sees(BOAT))
            check()
        }

    @Test
    fun aPostOpensWithItsCommentsAndBothCanBeKept() =
        evening {
            touch(HOME)
            assertTrue(sees("Comments") && sees(ASKS))
            assertFalse(sees(BOAT))
            touch("Keep")
            assertEquals(listOf(HOME), kept())
            touch(ASKS)
            screen.press("Keep")
            settle()
            assertEquals(setOf(HOME, ASKS), kept().toSet())
            touch("Back")
            assertTrue(sees("Square") && sees("Kept"))
        }

    @Test
    fun aPersonIsReachedFromAPostAndBackLeadsTheWayHeCame() =
        evening {
            touch(HOME)
            touch("Keep")
            touch("Open the page of Ann")
            assertTrue(sees("Teaches the small ones.") && sees("1 post") && sees("What you kept"))
            assertFalse(sees(BOAT), "the posts of others are not hers")
            touch("Back")
            assertTrue(sees("Comments"))
            touch("Back")
            assertTrue(sees("Square"))
        }

    @Test
    fun theShelfLeadsToAStory() =
        evening {
            touch("Story by Ann. ")
            touch("Keep")
            touch("Back")
            touch(HOME)
            touch("Open the page of Ann")
            touch(NIGHT)
            assertTrue(sees("Let go"))
            touch("Back")
            assertTrue(sees("What you kept"))
        }

    @Test
    fun aLinkLeadsToAPostToACommentUnderItAndToAStory() =
        evening {
            val (post, comment, story) = listOf(HOME, ASKS, NIGHT).map(::row)
            for (at in listOf(post, comment)) {
                follow(pond, at)
                assertTrue(sees("Comments") && sees(ASKS), "$at: ${screen.said()}")
                touch("Back")
                assertTrue(sees("Square") && sees(BOAT))
            }
            follow(pond, story)
            assertTrue(sees(NIGHT) && sees("Next story").not() && sees("Keep"))
            touch("Back")
            assertTrue(sees("Square"))
        }

    /** Ann thinks better of it at 22.30. Whoever comes now sees that she did, and Ben's story is not hers. */
    @Test
    fun aStoryThatWasTakenDownSaysSoAndOpensNothing() {
        val table =
            SocialTable(
                story = listOf(Story("night", lineAt(1), minutes = 600), Story("boat", lineAt(2), minutes = 600)),
            )
        val pack =
            evening(
                Op.Enter(OpContext.InThread(pond)),
                say(ann, NIGHT, 21),
                say(ben, BOAT, 22),
                Op.Sys(SysEvent(Edit.DELETED), at(22, 30)),
                say(me, MINE, 23),
                Op.Lock("Night", true),
                social = table,
                edits = EditTable(listOf(Edit(lineAt(3), lineAt(1)))),
            )
        played(pack) {
            turnTo(OpContext.InApp(square))
            assertTrue(sees("Ann’s story was taken down at 22:30."), "${screen.said()}")
            assertFalse(sees(NIGHT) || sees("Story by Ann"))
            follow(
                pond,
                Social
                    .feed(frame, square)
                    .stories
                    .last()
                    .line.place.seq,
            )
            assertFalse(sees("Next story") || sees("Story before") || sees("Keep"), "${screen.said()}")
            assertEquals(emptyList(), kept())
        }
    }

    @Test
    fun whatStandsUnderAStoryIsReadAndKeptThere() {
        val table =
            SocialTable(
                story = listOf(Story("night", lineAt(1), minutes = 600)),
                comment = listOf(Comment(lineAt(2), on = "night", id = "asks")),
            )
        val pack =
            evening(
                Op.Enter(OpContext.InThread(pond)),
                say(ann, NIGHT, 21),
                say(ben, ASKS, 21, 5),
                say(me, MINE, 23),
                Op.Lock("Night", true),
                social = table,
            )
        played(pack) {
            turnTo(OpContext.InApp(square))
            follow(pond, row(ASKS))
            assertTrue(sees(NIGHT) && sees(ASKS), "${screen.said()}")
            touch(ASKS)
            screen.places("Keep").let { assertEquals(2, it.size, "the comment's and the story's") }
            touch("Keep")
            assertEquals(listOf(ASKS), kept())
        }
    }

    @Test
    fun anUnknownPlaceOpensTheFeed() =
        evening {
            val over =
                Social
                    .feed(frame, square)
                    .stories
                    .single { it.id == "brief" }
                    .line.place.seq
            for ((thread, at) in listOf(pond to 999, pond to over, talk to 1, pond to null, null to null)) {
                follow(pond, row(HOME))
                assertTrue(sees("Comments"), "${screen.said()}")
                follow(thread, at)
                assertTrue(sees("Square") && sees(BOAT), "$thread $at")
            }
        }

    private fun RunningPhone.kept(): List<String?> = Social.feed(frame, square).kept.map { it.words() }

    private companion object {
        const val BRIEF = "Only for a moment"
        const val HOME = "Home by nine"
        const val ASKS = "Is the light on?"
        const val NIGHT = "Never sleeping again"
        const val MINE = "Sleep well"
        const val BOAT = "The last boat is the best one"
    }
}
