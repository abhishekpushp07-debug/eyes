package studio.apps.social

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.social.Social
import studio.kernel.AppId
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The mounted app in a running story: nothing is touched except where the test says so. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class SocialPluginTest {
    private val ops =
        arrayOf(
            Op.Enter(OpContext.InThread(pond)),
            say(ann, FIRST, 20),
            say(me, MINE, 21),
            say(ann, LATER, 22),
            Op.Enter(OpContext.InThread(talk)),
            say(ann, WHISPER, 22),
            Op.Lock("Night", true),
        )
    private val pack = evening(*ops)
    private val withStory =
        evening(*ops, social = SocialTable(story = listOf(Story("night", lineAt(1), minutes = 600))))

    @Test
    fun postsComeIntoTheOpenFeedAndOnlyTheOwnOneWaitsForATouch() =
        played(pack) {
            assertEquals(0, socialApp(sampleTitle, time.director).badge(frame))
            turnTo(OpContext.InApp(square))
            assertTrue(sees(FIRST))
            assertTrue(sees(MINE), "the own words stand ready at the foot of the feed")
            assertFalse(sees(LATER))
            assertEquals(1, frame.view.revealed, "the story stands still at the own words")
            screen.press("Post")
            settle()
            assertEquals(3, frame.view.revealed)
            assertTrue(sees(MINE) && sees(LATER))
            assertFalse(sees("Post"), "nothing is left to put up")
            assertFalse(sees("<"), "every word of the app is there")
            assertFalse(sees(WHISPER), "a chat line waits in its chat")
            assertEquals(0, socialApp(sampleTitle, time.director).badge(frame))
        }

    @Test
    fun aStoryIsOpenedAndKeptWithOneTouchAndGivenBackWithTheNext() =
        played(withStory) {
            turnTo(OpContext.InApp(square))
            touch("Story by Ann")
            assertEquals(
                setOf("night"),
                frame.viewState.player.watched
                    .toSet(),
            )
            assertTrue(sees(FIRST) && sees("Keep"))
            touch("Keep")
            assertEquals(
                FIRST,
                Social
                    .feed(frame, square)
                    .kept
                    .single()
                    .words(),
            )
            touch("Let go")
            assertTrue(Social.feed(frame, square).kept.isEmpty())
            touch("Back")
            assertTrue(sees("Square") && sees("seen"))
            assertEquals(1, frame.view.revealed, "to look and to keep is no step of the story")
        }

    @Test
    fun awayFromTheFeedNothingIsTakenAndTheBadgeCountsOnlyWhatWasRevealed() =
        played(pack) {
            turnTo(null)
            assertFalse(sees(FIRST))
            assertEquals(0, socialApp(sampleTitle, time.director).badge(frame))
        }

    @Test
    fun anAppOfAnotherTitleOrKindStaysDark() =
        played(pack) {
            val host = SessionPhoneHost(time.director, sampleTitle, Nowhere, Unit) {}
            onScreen({ StudioTheme { socialApp(sampleTitle, time.director).Screen(AppRoute(AppId("chat")), host) } }) {
                advance(64L)
                assertTrue(said().isEmpty())
            }
            onScreen({ StudioTheme { socialApp(null).Screen(AppRoute(square), host) } }) {
                advance(64L)
                assertTrue(said().isEmpty())
            }
        }

    private companion object {
        const val FIRST = "Home by nine"
        const val MINE = "Sleep well"
        const val LATER = "Lights out"
        const val WHISPER = "Did you see it?"
    }
}
