package studio.apps.social

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.AnnotatedString
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.apps.social.reel.ReelSamples
import studio.engine.session.Intent
import studio.script.model.StreamCount
import studio.script.model.StreamDef
import studio.script.model.StreamTable
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.Account
import studio.script.model.story.Comment
import studio.script.model.story.Post
import studio.script.model.story.Reel
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import studio.ui.testkit.audit.JourneyAudit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Decisions 167 and 171: on the smallest phone, in the largest print, with words twice as long as the longest of our practice
 * titles, whatever leads on or out keeps its place on every page, and he can draw each page to its last word.
 */
@Suppress("MagicNumber")
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
internal class LongPagesTest(
    private val print: Float,
) {
    private val before = RuntimeEnvironment.getFontScale()
    private val audit = JourneyAudit(setOf("feed", "post", "person", "story", "reel"), print)
    private val film = ReelSamples.film()
    private val evening =
        evening(
            Op.Enter(OpContext.InThread(pond)),
            say(ann, HOME, 20),
            say(ben, ASKS, 20, 5),
            say(ann, NIGHT, 21),
            say(ann, VISIT, 22),
            say(me, MINE, 23),
            Op.Lock("Night", true),
            social =
                SocialTable(
                    post = listOf(Post("home", lineAt(1))),
                    story = listOf(Story("night", lineAt(3), minutes = 600)),
                    reel = listOf(Reel("visit", lineAt(4), film.id, film.stills.poster, SHOWS)),
                    comment = listOf(Comment(lineAt(2), on = "home", id = "asks")),
                    account = listOf(Account(ann.id, ABOUT)),
                ),
            films = listOf(film),
        )

    @BeforeTest
    fun enlarge() = RuntimeEnvironment.setFontScale(print)

    @AfterTest
    fun back() = RuntimeEnvironment.setFontScale(before)

    @Test
    fun whatLeadsOnOrOutKeepsItsPlaceAndEachPageGoesToItsLastWord() {
        played(evening) {
            turnTo(OpContext.InApp(square))
            assertEquals(568, screen.view.height)
            holds("feed", HOME, "Post")
            touch(HOME)
            holds("post", ASKS, "Back", "Post")
            lookDownTo("Open the page of Ann", down = false)
            touch("Open the page of Ann")
            holds("person", HOME, "Back")
            touch("Back")
            touch("Back")
            lookDownTo("Story by Ann", down = false)
            touch("Story by Ann")
            holds("story", NIGHT, "Back", "Keep")
            touch("Back")
            lookDownTo(VISIT)
            touch(VISIT)
            holds("reel", VISIT, "Back", "Keep this frame")
        }
        audit.verify(emptyMap())
    }

    @Test
    fun whatHeLooksForDoesToo() {
        val found = JourneyAudit(setOf("search"), print)
        played(evening) {
            turnTo(OpContext.InApp(square))
            touch("Search")
            val field = screen.nodes().single { SemanticsActions.SetText in it.config }
            assertTrue(checkNotNull(field.config[SemanticsActions.SetText].action)(AnnotatedString("lamp")))
            settle()
            holds("search", HOME, "Back", audit = found)
        }
        found.verify(emptyMap())
    }

    @Test
    fun theRoomDoesToo() {
        val room = JourneyAudit(setOf("room"), print)
        val live = SysEvent("app.notice", mapOf("app" to "Beam", "text" to "Ann is live · 61 watching"))
        val pack =
            evening(
                Op.Enter(OpContext.InThread(booth)),
                Op.Sys(live, at(23, 30)),
                say(ben, ASKS, 23, 31),
                say(ben, SHOWS, 23, 32),
                say(me, MINE, 23, 33),
                Op.Lock("Night", true),
                streams = StreamTable(listOf(StreamDef(beam, lineAt(1), counts = listOf(StreamCount(lineAt(1), 61))))),
            )
        played(pack, beam) {
            time.director.intent(Intent.Focus(OpContext.InApp(beam)))
            settle()
            holds("room", SHOWS, audit = room)
        }
        room.verify(emptyMap())
    }

    private fun RunningPhone.holds(
        page: String,
        last: String,
        vararg ways: String,
        audit: JourneyAudit = this@LongPagesTest.audit,
    ) {
        audit.observe(page, screen.view, dark = true)
        inPlace(page, ways)
        // His own words can be taller than what is left of the page above them, and they scroll by themselves.
        val lists = screen.nodes().filter { SemanticsProperties.VerticalScrollAxisRange in it.config }
        repeat(40) { lists.forEach { drawUp(it) } }
        inPlace("$page at its end", ways)
        val words = screen.nodes().firstOrNull { node -> node.said().any { last in it } }
        checkNotNull(words) { "$page ends without '$last': ${screen.said()}" }
        val end = words.positionInRoot.y + words.size.height
        assertTrue(end <= screen.view.height, "$page: the last word ends at $end of ${screen.view.height}")
    }

    private fun RunningPhone.drawUp(list: SemanticsNode) {
        val range = list.config[SemanticsProperties.VerticalScrollAxisRange]
        if (range.value() >= range.maxValue()) return
        assertTrue(checkNotNull(list.config[SemanticsActions.ScrollBy].action)(0f, list.size.height / 2f))
        settle()
    }

    private fun RunningPhone.inPlace(
        page: String,
        ways: Array<out String>,
    ) {
        for (way in ways) {
            val node = screen.nodes().firstOrNull { way in it.said() }
            checkNotNull(node) { "$page has no '$way': ${screen.said()}" }
            val whole = node.boundsInRoot.height >= node.size.height && node.boundsInRoot.width >= node.size.width
            assertTrue(whole && node.size.height >= 48, "$page: '$way' at ${node.boundsInRoot} of ${node.size}")
        }
    }

    companion object {
        /** 176 letters, twice the longest line of our practice titles. */
        private fun long(start: String) =
            "$start ${"and nobody on the bridge saw the lamp go out ".repeat(5)}".take(175).trimEnd() + "."

        private val HOME = long("Home by nine")
        private val ASKS = long("Is the light on")
        private val NIGHT = long("Never sleeping again")
        private val VISIT = long("Look who came by tonight")
        private val ABOUT = long("Teaches the small ones")
        private val SHOWS = long("A man crosses the room")
        private val MINE = long("Sleep well").take(104)

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "print {0}")
        fun prints(): List<Float> = listOf(1f, 1.5f, 2f)
    }
}
