package studio.apps.social

import androidx.compose.runtime.Composer
import androidx.compose.runtime.CompositionTracer
import androidx.compose.runtime.InternalComposeTracingApi
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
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
import kotlin.test.assertTrue

/** How each page is found again. Numeric literals are scenario inputs. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@OptIn(InternalComposeTracingApi::class)
internal class PagesTest {
    private val pack =
        evening(
            Op.Enter(OpContext.InThread(pond)),
            say(ann, BEFORE, 20),
            Op.Sys(SysEvent(Edit.EDITED, mapOf(Edit.WORDS to HOME)), at(20, 5)),
            *Array(STORIES) { say(if (it == 0) ben else ann, "Lamp ${it + 1}", 21, it) },
            say(me, MINE, 22),
            Op.Lock("Night", true),
            social =
                SocialTable(
                    post = listOf(Post("home", lineAt(1))),
                    story = List(STORIES) { Story("lamp$it", lineAt(it + 3), minutes = 600) },
                ),
            edits = EditTable(listOf(Edit(lineAt(2), lineAt(1)))),
        )

    /** He keeps the words before, and when he has put up his own the others are changed. */
    private val changed =
        evening(
            Op.Enter(OpContext.InThread(pond)),
            say(ann, BEFORE, 20),
            say(me, MINE, 21),
            Op.Sys(SysEvent(Edit.EDITED, mapOf(Edit.WORDS to HOME)), at(21, 5)),
            Op.Lock("Night", true),
            edits = EditTable(listOf(Edit(lineAt(3), lineAt(1)))),
        )

    private val answering =
        evening(
            Op.Enter(OpContext.InThread(pond)),
            say(ann, HOME, 20),
            say(ben, BEFORE, 20, 30),
            say(me, MINE, 21),
            say(me, LATER, 22),
            Op.Lock("Night", true),
            social = SocialTable(post = listOf(Post("home", lineAt(1))), comment = listOf(Comment(lineAt(3), "home"))),
        )

    private fun evening(check: RunningPhone.() -> Unit) =
        played(pack) {
            turnTo(OpContext.InApp(square))
            check()
        }

    @Test
    fun whatHeOpenedStandsOpenUntilHeLeavesThePage() =
        played(changed) {
            turnTo(OpContext.InApp(square))
            touch(BEFORE)
            touch("Keep")
            touch("Post")
            assertTrue(sees(HOME) && !sees(BEFORE), "${screen.said()}")
            touch("Edited at")
            assertTrue(sees(BEFORE))
            touch("Open the page of Ann")
            touch("Back")
            assertTrue(sees("Comments") && sees(BEFORE), "as he left it: ${screen.said()}")
            touch("Back")
            touch(HOME)
            assertTrue(sees("Comments") && !sees(BEFORE), "he comes to it anew: ${screen.said()}")
        }

    @Test
    fun aStoryIsSeenFromTheMomentHeLooks() =
        evening {
            touch("Story by Ben")
            touch("Back")
            assertTrue(
                screen.said().single { "by Ben" in it || "Ben’s story" in it }.contains("seen"),
                "${screen.said()}",
            )
        }

    @Test
    fun theStripStandsAtTheStoryHeLookedAtLast() =
        evening {
            screen.press(screen.said().first { "Story by" in it })
            settle()
            repeat(STORIES.dec()) { touch("Next story") }
            assertFalse(sees("Next story"))
            touch("Back")
            val last = screen.places("Story by Ann, seen. 10 hours left.").single()
            assertTrue(last.width > 0f, "what is out of sight has no width: ${screen.said()}")
        }

    @Test
    fun whenThePhoneIsTurnedHeIsWhereHeWas() =
        evening {
            touch(HOME)
            touch("Open the page of Ann")
            rotate()
            assertTrue(sees("1 post") && !sees("Square"), "${screen.said()}")
            touch("Back")
            assertTrue(sees("Comments") && sees(HOME))
            touch("Back")
            assertTrue(sees("Square"))
        }

    /** The evening begins anew, and what he has open has not been posted yet. */
    @Test
    fun aPageOfWhatIsNotToldYetLeadsBackToTheFeed() =
        evening {
            touch(HOME)
            assertTrue(sees("Comments"))
            time.director.intent(Intent.StartEpisode(1))
            settle()
            time.director.intent(Intent.Unlock())
            settle()
            assertTrue(sees("Square") && !sees("Comments"), "${screen.said()}")
        }

    /** The same words mean something else as an answer to the page he has open. So they say where they go. */
    @Test
    fun hisWordsSayWhereTheyGoWhateverPageIsOpen() =
        played(answering) {
            turnTo(OpContext.InApp(square))
            touch(BEFORE)
            assertTrue(sees("Comments") && sees("Comment to Ann") && sees(MINE), "under Ben's post: ${screen.said()}")
            touch("Post")
            assertTrue(sees("New post") && sees(LATER), "${screen.said()}")
            touch("Post")
            assertFalse(sees("New post") || sees("Comment to Ann"), "nothing waits any more")
        }

    /** He writes something and takes it back. It never goes anywhere, so nothing says where, and nothing puts it up. */
    @Test
    fun whatIsDeletedAgainGoesNowhere() {
        val almost =
            evening(
                Op.Enter(OpContext.InThread(pond)),
                say(ann, HOME, 20),
                Op.Sys(SysEvent("draft.deleted", mapOf("text" to MINE))),
                say(me, LATER, 22),
                Op.Lock("Night", true),
            )
        played(almost, pace = Pace.NORMAL) {
            time.director.intent(Intent.Focus(OpContext.InApp(square)))
            val lines = mutableSetOf<String>()
            repeat(LONG) {
                time.advance(LETTER)
                screen.advance(FRAME)
                if (frame.director.draft == null) return@repeat
                screen.advance(FRAME)
                lines += screen.said().filter { it.isNotEmpty() && MINE.startsWith(it) }
                assertFalse(sees("New post") || "Post" in screen.said(), "${screen.said()}")
            }
            assertTrue(MINE in lines && lines.size > 3, "$lines")
        }
    }

    /** Every letter is a frame of the story. The feed behind the line has nothing to do with it. */
    @Test
    fun whileSomebodyTypesThePagesAreNotDrawnAnew() =
        played(pack, pace = Pace.NORMAL) {
            time.director.intent(Intent.Focus(OpContext.InApp(square)))
            val lines = mutableSetOf<String>()
            val drawn = Drawn()
            Composer.setTracer(drawn)
            try {
                repeat(LONG) {
                    time.advance(LETTER)
                    screen.advance(FRAME)
                    val line = screen.said().firstOrNull { it.isNotEmpty() && MINE.startsWith(it) } ?: return@repeat
                    if (lines.isEmpty()) drawn.names.clear()
                    lines += line
                }
            } finally {
                Composer.setTracer(null)
            }
            assertTrue(lines.size > 3, "he types: $lines")
            assertTrue(drawn.names.any { "DraftLine" in it }, "it listens")
            assertEquals(emptyList(), drawn.names.filter { "FeedScreen" in it || "Pages" in it })
        }

    /** The name of every composable that runs while this listens. */
    private class Drawn : CompositionTracer {
        val names = mutableSetOf<String>()

        override fun isTraceInProgress() = true

        override fun traceEventStart(
            key: Int,
            dirty1: Int,
            dirty2: Int,
            info: String,
        ) {
            names += info
        }

        override fun traceEventEnd() = Unit
    }

    private companion object {
        const val BEFORE = "Home by nine"
        const val HOME = "Home by ten"
        const val LATER = "Good night, all."
        const val STORIES = 8
        const val MINE = "Sleep well"
        const val LONG = 4_000
        const val LETTER = 32L
        const val FRAME = 16L
    }
}
