package studio.apps.social

import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.apps.social.reel.ReelSamples
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStorage
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.Comment
import studio.script.model.story.Post
import studio.script.model.story.Reel
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.ui.testkit.audit.JourneyAudit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The second of this phase: the story was there last night, and this morning it is gone. What he did not keep is an empty ring
 * that says since when. What he kept he still has. Each page names the night, on the small phone and in the largest print too.
 */
@Suppress("MagicNumber")
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
internal class MorningAfterTest(
    private val print: Float,
) {
    private val before = RuntimeEnvironment.getFontScale()
    private val audit = JourneyAudit(setOf("feed", "kept", "reel"), print)
    private val film = ReelSamples.film()
    private val night =
        evening(
            Op.Enter(OpContext.InThread(pond)),
            say(ann, HOME, 20),
            say(ben, ASKS, 20, 5),
            say(ann, NIGHT, 21, 40),
            say(ben, BOAT, 22),
            say(ann, VISIT, 23),
            // The evening waits until he has sent this one.
            say(me, "Sleep well", 23, 30),
            Op.Lock("Night", true),
            social =
                SocialTable(
                    post = listOf(Post("home", lineAt(1))),
                    story = listOf(Story("night", lineAt(3), minutes = 120), Story("boat", lineAt(4), minutes = 600)),
                    reel = listOf(Reel("visit", lineAt(5), film.id, film.stills.poster, "A man crosses the room")),
                    comment = listOf(Comment(lineAt(2), on = "home", id = "asks")),
                ),
            films = listOf(film),
        )
    private val morning =
        evening(
            Op.Enter(OpContext.InThread(pond)),
            Op.Say(ben.id, Body.Text("Coffee first"), at(9, 0) + 1_440),
            Op.Say(me.id, Body.Text("Me too"), at(9, 30) + 1_440),
            Op.Lock("Day", true),
            episode = 2,
        )

    @BeforeTest
    fun enlarge() = RuntimeEnvironment.setFontScale(print)

    @AfterTest
    fun back() = RuntimeEnvironment.setFontScale(before)

    @Test
    fun whatHeDidNotKeepIsGoneAndEachPageSaysSinceWhichNight() {
        val disk = Disk()
        played(night, next = NextDay(morning) { SessionStorage(AtomicStore(disk), disk) }) {
            turnTo(OpContext.InApp(square))
            assertTrue(sees("Story by Ann") && sees("Story by Ben"), "${screen.said()}")
            touch("Story by Ben")
            touch("Keep")
            touch("Back")
            turnTo(OpContext.InApp(square))
            assertTrue(sees("Sleep well") && sees("Post"), "${screen.said()}")
            touch("Post")
            time.director.intent(Intent.StartEpisode(2))
            time.advanceUntilIdle()
            settle()
            time.director.intent(Intent.Unlock())
            turnTo(OpContext.InApp(square))
            look("feed", "gone since last night, 23:40")
            assertFalse(sees(NIGHT) || sees("Story by Ann"), "${screen.said()}")
            touch("Story by Ben")
            look("kept", "last night, 22:00", "Up until this morning, 08:00. Only you have it now.")
            touch("Back")
            lookDownTo(VISIT)
            touch(VISIT)
            look("reel", "last night, 23:00")
        }
        audit.verify(emptyMap())
    }

    private fun RunningPhone.look(
        page: String,
        vararg words: String,
    ) {
        for (word in words) assertTrue(sees(word), "$page does not say '$word': ${screen.said()}")
        audit.observe(page, screen.view, dark = true)
    }

    companion object {
        private const val HOME = "Home by nine"
        private const val ASKS = "Is the light on?"
        private const val NIGHT = "Never sleeping again"
        private const val BOAT = "The last boat is the best one"
        private const val VISIT = "Look who came by tonight"

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "print {0}")
        fun prints(): List<Float> = listOf(1f, 1.5f, 2f)
    }
}
