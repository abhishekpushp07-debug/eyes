package studio.apps.social

import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.drawToBitmap
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.apps.social.live.RoomSamples
import studio.apps.social.live.StreamPage
import studio.apps.social.reel.ReelSamples
import studio.media.video.api.VideoEngine
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.story.Account
import studio.script.model.story.Comment
import studio.script.model.story.Post
import studio.script.model.story.Reel
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.ui.kit.StudioTheme
import studio.ui.testkit.audit.JourneyAudit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every page of the running app, reached by what a screen reader can press, at the three sizes of print. */
@Suppress("MagicNumber")
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class SocialA11yTest(
    private val print: Float,
) {
    private val before = RuntimeEnvironment.getFontScale()
    private val audit =
        JourneyAudit(setOf("feed", "post", "comment", "person", "story", "reel", "held", "search", "room"), print)
    private val film = ReelSamples.film()
    private val pack =
        evening(
            Op.Enter(OpContext.InThread(pond)),
            say(ann, HOME, 20),
            say(ben, ASKS, 20, 5),
            say(ann, NIGHT, 21),
            say(ann, VISIT, 22),
            say(ben, BOAT, 22, 30),
            say(me, "Sleep well", 23),
            Op.Lock("Night", true),
            social =
                SocialTable(
                    post = listOf(Post("home", lineAt(1))),
                    story = listOf(Story("night", lineAt(3), minutes = 600)),
                    reel = listOf(Reel("visit", lineAt(4), film.id, film.stills.poster, FILM)),
                    comment = listOf(Comment(lineAt(2), on = "home", id = "asks")),
                    account = listOf(Account(ann.id, "Teaches the small ones.")),
                ),
            films = listOf(film),
        )

    @BeforeTest
    fun enlarge() = RuntimeEnvironment.setFontScale(print)

    @AfterTest
    fun back() = RuntimeEnvironment.setFontScale(before)

    private fun evening(
        video: VideoEngine? = null,
        still: Boolean = false,
        check: RunningPhone.() -> Unit,
    ) = played(pack, video = video, still = still) {
        turnTo(OpContext.InApp(square))
        check()
    }

    private fun RunningPhone.look(page: String) = audit.observe(page, screen.view, dark = true)

    @Test
    fun nothingIsCutOffTooSmallOrWithoutAName() {
        evening(FakeVideoEngine({ 0L }, 1)) {
            look("feed")
            follow(pond, row(HOME))
            look("post")
            touch(ASKS)
            look("comment")
            touch("Open the page of Ann")
            look("person")
            follow(pond, row(NIGHT))
            look("story")
            follow(pond, row(VISIT))
            look("reel")
            touch(FILM)
            look("held")
            touch("Back")
            touch("Search")
            look("search")
        }
        lookIntoTheRoom()
        audit.verify(emptyMap())
    }

    private fun lookIntoTheRoom() =
        onScreen({ StudioTheme { spokenIn(ENGLISH) { StreamPage(RoomSamples.live, {}) } } }) {
            advance(SETTLED)
            audit.observe("room", view, dark = true)
        }

    @Test
    fun aPostIsReadBeforeItsCommentsAndThePageBeforeBoth() =
        evening {
            assertOrder("Square", "Story by Ann. ", BOAT)
            follow(pond, row(HOME))
            assertOrder("Back", HOME, "Comments", ASKS)
            follow(pond, row(VISIT))
            assertOrder("Back", FILM, "One frame on", VISIT)
        }

    @Test
    fun whatAFingerDoesHasAName() =
        evening(FakeVideoEngine({ 0L }, 1)) {
            follow(pond, row(HOME))
            assertTrue("Keep" in names(ASKS), "hold a comment: ${names(ASKS)}")
            follow(pond, row(VISIT))
            assertEquals(listOf("Hold still"), names(FILM), "touch the picture")
            touch(FILM)
            assertEquals(listOf("Play"), names(FILM))
            assertTrue(sees("One frame on") && sees("One frame back"), "pull it sideways")
        }

    /** What he keeps closes its ring, at once or in its time. The clip has no player here: with one it starts by itself only with motion. */
    @Test
    fun withoutMotionEveryPageIsAtOnceWhatItBecomes() {
        val moved = pages(still = false)
        val still = pages(still = true)
        assertEquals(PAGES, moved.distinctBy { it.toList() }.size, "every page is another one")
        for (page in moved.indices) assertTrue(moved[page].contentEquals(still[page]), "page $page")
    }

    private fun pages(still: Boolean) =
        buildList {
            evening(still = still) {
                fun see() = add(screen.view.drawToBitmap().pixels())
                for (words in listOf(null, HOME, VISIT, NIGHT)) {
                    follow(pond.takeIf { words != null }, words?.let(::row))
                    see()
                }
                touch("Keep")
                see()
                follow(pond, row(HOME))
                touch("Open the page of Ann")
                see()
            }
        }

    private fun Bitmap.pixels() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }

    private fun RunningPhone.names(words: String): List<String> {
        val config = screen.node(screen.said().first { words in it }).config
        val touches = listOf(SemanticsActions.OnClick, SemanticsActions.OnLongClick).map { config.getOrNull(it)?.label }
        return (touches + config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }).filterNotNull()
    }

    private fun RunningPhone.assertOrder(vararg words: String) {
        val said = screen.said()
        val places = words.map { word -> said.indexOfFirst { word in it } }
        assertTrue(places.none { it < 0 } && places == places.sorted(), "${words.toList()} stand at $places in $said")
    }

    companion object {
        private const val HOME = "Home by nine"
        private const val ASKS = "Is the light on?"
        private const val NIGHT = "Never sleeping again"
        private const val VISIT = "Look who came by tonight"
        private const val FILM = "A man crosses the room"
        private const val PAGES = 6
        private const val SETTLED = 64L
        private const val BOAT = "The last boat is the best one"

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "print {0}")
        fun prints(): List<Float> = listOf(1f, 1.5f, 2f)
    }
}
