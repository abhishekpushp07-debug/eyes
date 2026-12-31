package studio.apps.social

import android.os.Looper
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import org.junit.After
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.apps.social.reel.ReelSamples
import studio.engine.social.Social
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.CommentTarget
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PostTarget
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Comment
import studio.script.model.story.Edit
import studio.script.model.story.EditTable
import studio.script.model.story.Post
import studio.script.model.story.Reel
import studio.script.model.story.SocialTable
import studio.script.model.story.Story
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Whatever stands on a page can be handed in there: a post, a reel, a story, and what somebody wrote under one of them. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class HandInTest {
    private val film = ReelSamples.film()
    private val before = RuntimeEnvironment.getFontScale()

    @After
    fun back() = RuntimeEnvironment.setFontScale(before)

    /** The way in which the story asks. */
    private var way: Pair<Presentation, String?> = Presentation.TOOL to "search"

    private fun ask(
        prompt: String,
        target: Target,
    ) = InteractionDef(
        way.first,
        way.second,
        Resolution.RETRY,
        prompt,
        null,
        listOf(OptionDef("That one", result = ChoiceResult.RIGHT, targets = listOf(target))),
    )

    private fun evening(vararg answers: Target): EpisodePack {
        val asks = answers.indices.flatMap { listOf(say(ann, "Which is it, number $it?", 21, it), Op.Ask(it)) }
        val told =
            evening(
                Op.Enter(OpContext.InThread(pond)),
                say(ann, HOME, 20),
                say(ben, ASKS, 20, 5),
                say(ann, NIGHT, 20, 10),
                say(ben, UNDER, 20, 11),
                say(ann, VISIT, 20, 15),
                say(ann, HATE, 20, 20),
                Op.Sys(SysEvent(Edit.DELETED), at(20, 21)),
                Op.Enter(OpContext.InThread(talk)),
                *asks.toTypedArray(),
                say(ann, "Thank you.", 22),
                Op.Lock("Night", true),
                social =
                    SocialTable(
                        post = listOf(Post("home", lineAt(1)), Post("regret", lineAt(6))),
                        story = listOf(Story("night", lineAt(3), minutes = 600)),
                        reel = listOf(Reel("visit", lineAt(5), film.id, film.stills.poster, FILM)),
                        comment =
                            listOf(
                                Comment(lineAt(2), on = "home", id = "asks"),
                                Comment(lineAt(4), on = "night", id = "under"),
                            ),
                    ),
                edits = EditTable(listOf(Edit(lineAt(7), lineAt(6)))),
                films = listOf(film),
            )
        val questions = answers.mapIndexed { at, target -> ask("Question $at", target) }
        return EpisodePack(told.header, told.ops, questions, direction = told.direction, tables = told.tables)
    }

    private fun asked(
        vararg answers: Target,
        check: RunningPhone.() -> Unit,
    ) = played(evening(*answers)) {
        turnTo(OpContext.InApp(square))
        waits(0)
        check()
    }

    /** He looked into the chat, and has the feed before him again on the same page. */
    private fun RunningPhone.waits(question: Int?) {
        turnTo(OpContext.InThread(talk))
        assertEquals(question?.let { "Question $it" }, frame.interaction?.prompt, "${screen.said()}")
        turnTo(OpContext.InApp(square))
    }

    private fun RunningPhone.uses() = screen.nodes().filter { USE in it.said() && !it.boundsInRoot.isEmpty }

    /** The phone asks once more whether he means it, and does not take a double tap for a yes. */
    private fun RunningPhone.means() {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(TAPS))
        settle()
        val yes = screen.nodes().filter { "Confirm" in it.said() }
        assertTrue(yes.any { it.whole() }, "He cannot reach the yes: ${yes.map { it.boundsInRoot }}")
        touch("Confirm")
        settle()
    }

    private fun SemanticsNode.whole() =
        boundsInRoot.run { width >= FINGER && height >= FINGER && right <= WIDE && bottom <= HIGH }

    private fun RunningPhone.handIn() {
        val use = uses()
        assertTrue(use.any { it.whole() }, "He cannot reach the word: ${use.map { it.boundsInRoot }} ${screen.said()}")
        val word = use.last { it.whole() }
        val press = word.config.getOrNull(SemanticsActions.OnClick)?.action
        assertTrue(checkNotNull(press)())
        settle()
        means()
    }

    @Test
    fun aReelIsHandedInWhereItPlays() =
        asked(PostTarget("visit")) {
            follow(pond, row(VISIT))
            handIn()
            waits(null)
        }

    @Test
    fun aStoryIsHandedInWhereItIsRead() =
        asked(PostTarget("night")) {
            follow(pond, row(NIGHT))
            handIn()
            waits(null)
        }

    @Test
    fun asAnActAndWithAToolThatLiesAsideHeHandsItInTheSameWay() {
        for (other in listOf(Presentation.ACTION to null, Presentation.TOOL to "clock")) {
            way = other
            asked(PostTarget("home")) {
                follow(pond, row(HOME))
                handIn()
                waits(null)
            }
            asked(CommentTarget("asks")) {
                follow(pond, row(HOME))
                assertTrue(checkNotNull(deed(ASKS))())
                settle()
                means()
                waits(null)
            }
        }
    }

    /** The page still lies open from the first question. The word on it belongs to the second one now. */
    @Test
    fun theSamePageAnswersTheNextQuestionToo() =
        asked(PostTarget("home"), PostTarget("home")) {
            follow(pond, row(HOME))
            handIn()
            waits(1)
            handIn()
            waits(null)
        }

    /** He had touched the word for the first question and not said yes. The next question does not take that for its own. */
    @Test
    fun anotherPostRightAfterTheFirst() =
        asked(PostTarget("home"), PostTarget("visit")) {
            follow(pond, row(HOME))
            handIn()
            waits(1)
            follow(pond, row(VISIT))
            handIn()
            waits(null)
        }

    @Test
    fun whatSheTookDownOffersNothing() =
        asked(PostTarget("home")) {
            val feed = Social.feed(frame, square).entries.filterIsInstance<Social.PostView>()
            val gone = feed.single { it.id == "regret" }
            follow(pond, gone.line.place.seq)
            assertTrue(sees("Taken down") && !sees(HATE), "${screen.said()}")
            assertEquals(emptyList(), uses(), "${screen.said()}")
        }

    /** Asked for a comment, a post does not offer itself, and the other way round. */
    @Test
    fun onlyTheKindThatIsAskedForOffersItself() {
        asked(CommentTarget("asks")) {
            for (words in listOf(HOME, NIGHT, VISIT)) {
                follow(pond, row(words))
                assertEquals(emptyList(), uses(), words)
            }
        }
        asked(PostTarget("home")) {
            follow(pond, row(HOME))
            touch(ASKS)
            assertEquals(1, uses().size, "the word of the post alone: ${screen.said()}")
            assertNull(deed(ASKS), "nobody asks for a comment")
        }
    }

    /** Whoever only hears the phone takes the action of the comment, also of one that is closed and stands under a story. */
    @Test
    fun theReadersActionOnACommentHandsItIn() {
        for ((id, on, words) in listOf(Triple("asks", HOME, ASKS), Triple("under", NIGHT, UNDER))) {
            asked(CommentTarget(id)) {
                follow(pond, row(on))
                assertTrue(checkNotNull(deed(words)) { "No action on $words: ${screen.said()}" }())
                settle()
                means()
                waits(null)
            }
        }
    }

    private fun RunningPhone.deed(words: String): (() -> Boolean)? =
        screen
            .nodes()
            .filter { node -> node.said().any { words in it } }
            .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .firstOrNull { it.label == USE }
            ?.action

    /** Letters twice as large on a narrow phone: the word and the yes are there, whole and as large as a finger. */
    @Test
    fun withTheLargestLettersEveryPageStillHandsIn() {
        RuntimeEnvironment.setFontScale(LARGEST)
        for ((id, words) in listOf("home" to HOME, "visit" to VISIT, "night" to NIGHT)) {
            asked(PostTarget(id)) {
                follow(pond, row(words))
                handIn()
                waits(null)
            }
        }
    }

    private companion object {
        const val HOME = "Shop is shut."
        const val ASKS = "Which hook?"
        const val NIGHT = "Never sleeping again."
        const val UNDER = "Me neither."
        const val VISIT = "Look what I found."
        const val HATE = "I hate them all."
        const val FILM = "Hands count coins into a bag."
        const val USE = "Use as answer"
        const val TAPS = 1_000L
        const val FINGER = 47.5f
        const val WIDE = 360.5f
        const val HIGH = 640.5f
        const val LARGEST = 2f
    }
}
