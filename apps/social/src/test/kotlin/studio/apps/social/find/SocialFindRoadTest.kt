package studio.apps.social.find

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.RunningPhone
import studio.apps.social.ann
import studio.apps.social.at
import studio.apps.social.ben
import studio.apps.social.evening
import studio.apps.social.lineAt
import studio.apps.social.me
import studio.apps.social.played
import studio.apps.social.pond
import studio.apps.social.press
import studio.apps.social.said
import studio.apps.social.say
import studio.apps.social.square
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.Post
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** He remembers a word and looks for it. The own line at the end holds the evening open. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class SocialFindRoadTest {
    private val pack =
        evening(
            Op.Enter(OpContext.InThread(pond)),
            say(ann, BRIEF, 19),
            say(ann, HOME, 20),
            say(ben, ASKS, 20, 5),
            say(ann, NIGHT, 21),
            say(ben, BOAT, 22),
            Op.Sys(SysEvent(Edit.DELETED), at(22, 30)),
            say(me, MINE, 23),
            Op.Lock("Night", true),
            social =
                SocialTable(
                    post = listOf(Post("home", lineAt(2))),
                    story = listOf(Story("brief", lineAt(1), minutes = 30), Story("night", lineAt(4), minutes = 600)),
                    comment = listOf(Comment(lineAt(3), on = "home", id = "asks")),
                ),
            edits = EditTable(listOf(Edit(lineAt(6), lineAt(5)))),
        )

    private fun looking(
        background: CoroutineContext = EmptyCoroutineContext,
        check: RunningPhone.() -> Unit,
    ) = played(pack, background = background) {
        turnTo(OpContext.InApp(square))
        touch("Search")
        check()
    }

    @Test
    fun aWordLeadsToACommentAndBackToWhatHeFound() =
        looking {
            assertTrue(field().focused(), "the keyboard comes with the page")
            assertFalse(sees(HOME) || sees("Found"))
            write("light")
            assertTrue(sees("Found: 1") && sees("$ASKS Comment to Ann"), "${screen.said()}")
            touch(ASKS)
            assertTrue(sees("Comments") && sees(HOME))
            touch("Back")
            assertTrue(sees("Found: 1") && sees(ASKS))
            assertEquals("light", field().config.getOrNull(SemanticsProperties.EditableText)?.text)
            assertFalse(field().focused(), "now he reads")
            touch("Back")
            assertTrue(sees("Square") && sees(HOME))
            screen.press("Search")
            repeat(3) {
                screen.advance(16)
                assertFalse(sees(ASKS) || sees("Found"), "a new search begins with nothing, from its first picture")
            }
        }

    @Test
    fun thePhonesOwnWayBackLeadsToTheFeed() =
        looking {
            write("light")
            screen.back()
            settle()
            assertTrue(sees("Square") && sees(HOME), "${screen.said()}")
        }

    @Test
    fun aBlankIsNoWord() =
        looking {
            write("  ")
            assertFalse(sees("nowhere") || sees("Found") || sees(HOME), "${screen.said()}")
        }

    /** A long feed takes its time, and the letters under his thumb do not wait for it. */
    @Test
    fun whileThePhoneLooksHeCanWriteOn() {
        val asked = ArrayDeque<Runnable>()
        val away =
            object : CoroutineDispatcher() {
                override fun dispatch(
                    context: CoroutineContext,
                    block: Runnable,
                ) {
                    asked += block
                }
            }
        looking(away) {
            write("li")
            write("light")
            assertEquals("light", field().config.getOrNull(SemanticsProperties.EditableText)?.text)
            assertFalse(sees(ASKS) || sees("Found"), "${screen.said()}")
            while (asked.isNotEmpty()) asked.removeFirst().run()
            settle()
            assertTrue(sees("Found: 1") && sees(ASKS), "${screen.said()}")
        }
    }

    @Test
    fun whatHeTypesFollowsEveryLetterNewestFirst() =
        looking {
            write("ann")
            assertEquals(listOf(NIGHT, HOME), order(NIGHT, HOME, ASKS))
            assertTrue(sees("Found: 2"))
            write("ann home")
            assertTrue(sees("Found: 1") && sees(HOME) && !sees(NIGHT))
            screen.press("Clear")
            settle()
            assertFalse(sees("Found") || sees(HOME) || sees("Clear"), "${screen.said()}")
            assertTrue(field().focused(), "one touch, and he writes again")
        }

    @Test
    fun aStoryThatIsUpOpensAndOneThatIsOverStandsNowhere() =
        looking {
            write("moment")
            assertTrue(sees("“moment” appears nowhere") && !sees(BRIEF), "it ended at half past seven")
            write("boat")
            assertTrue(sees("“boat” appears nowhere") && !sees(BOAT), "he took it down")
            write("sleeping")
            touch(NIGHT)
            assertTrue(sees("Keep") && sees(NIGHT))
        }

    /** The page is open while the story goes on. */
    @Test
    fun aLineThatComesWhileHeLooksIsFound() =
        looking {
            write("well")
            assertTrue(sees("New post"), "his words wait below, and they are no answer to this page")
            assertTrue(sees("“well” appears nowhere"))
            screen.press("Post")
            settle()
            assertTrue(sees("Found: 1"), "${screen.said()}")
        }

    private fun RunningPhone.order(vararg words: String): List<String> =
        screen.said().mapNotNull { said -> words.find { it in said } }

    private fun RunningPhone.field(): SemanticsNode =
        screen.nodes().first { it.config.getOrNull(SemanticsActions.SetText) != null }

    private fun SemanticsNode.focused() = config.getOrNull(SemanticsProperties.Focused) == true

    private fun RunningPhone.write(words: String) {
        val set = checkNotNull(field().config.getOrNull(SemanticsActions.SetText)?.action)
        check(set(AnnotatedString(words)))
        settle()
    }

    private companion object {
        const val BRIEF = "Only for a moment."
        const val HOME = "Home by nine."
        const val ASKS = "Is the light on?"
        const val NIGHT = "Never sleeping again."
        const val BOAT = "The last boat is the best one."
        const val MINE = "Sleep well."
    }
}
