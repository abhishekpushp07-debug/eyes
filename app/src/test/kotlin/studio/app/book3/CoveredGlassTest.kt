package studio.app.book3

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import studio.app.ActivityFrames
import studio.app.FrameApp
import studio.app.RootState
import studio.app.SlicePlayer
import studio.app.chat
import studio.app.labels
import studio.app.visibleAtCheckpoint
import studio.engine.director.TimePolicy
import studio.engine.session.CallState
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.engine.session.call
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.words.P62Words
import studio.script.model.words.P64Words
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** He sits at the bench with a voice note, and in the story behind it something happens that cannot wait for him. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class CoveredGlassTest {
    @get:Rule val frames = ActivityFrames()

    /** The phone rings over everything. When nobody has taken it, the bench stands there as he left it. */
    @Test
    @Config(application = RingingPhone::class)
    fun aCallComesOverTheBenchAndTheBenchIsThereAgain() =
        atTheBench {
            pass("the ring") { state.call is CallState.Ringing }
            settle(A_WHILE)
            assertTrue(sees(word(P64Words.ANSWER)), "Nobody sees that somebody calls: ${words()}")
            assertTrue(!benchIsOpen(), "The bench still lies over the call")
            pass("the end of the ring") { state.call == CallState.Idle }
            settle(A_WHILE)
            assertTrue(benchIsOpen(), "The bench is gone: ${words()}")
        }

    /** Back belongs to the call that stands in front, and not to the page that nobody sees behind it. */
    @Test
    @Config(application = RingingPhone::class)
    fun backMakesTheCallSmallAndLeavesTheBenchBehindIt() =
        atTheBench {
            pass("the ring") { state.call is CallState.Ringing }
            settle(A_WHILE)
            activity.onBackPressedDispatcher.onBackPressed()
            settle(A_WHILE)
            assertTrue(state.call is CallState.Ringing)
            assertTrue(benchIsOpen(), "Back closed the bench behind the call: ${words()}")
        }

    /** He turns the phone while it rings. The call is still in front, and the bench is there again after it. */
    @Test
    @Config(application = RingingPhone::class)
    fun aPhoneThatIsBuiltAnewUnderACallShowsTheCallAndThenTheBench() =
        atTheBench {
            pass("the ring") { state.call is CallState.Ringing }
            settle(A_WHILE)
            owner.recreate()
            advanceUntil("the phone again") { host.state.value is RootState.InTitle && host.title.value != null }
            settle(A_WHILE)
            assertTrue(state.call is CallState.Ringing, "${state.call}")
            assertTrue(sees(word(P64Words.ANSWER)), "Nobody sees that somebody calls: ${words()}")
            assertTrue(!benchIsOpen(), "The bench lies over the call")
            pass("the end of the ring") { state.call == CallState.Idle }
            settle(A_WHILE)
            assertTrue(benchIsOpen(), "The bench is gone: ${words()}")
        }

    /** A question with eight seconds waits for him behind the page, however long he listens. */
    @Test
    @Config(application = AskingPhone::class)
    fun aQuestionBehindTheBenchKeepsAllItsTime() =
        atTheBench {
            pass("the question") { state.interaction != null }
            repeat(A_MINUTE) { step() }
            assertNull(state.director.deadline)
            assertNotNull(state.interaction)
            val inputs = state.committedInputs
            press(
                "back",
                nodes().last {
                    word(LexKeys.CHAT_BACK) in it.labels() &&
                        it.config.contains(SemanticsActions.OnClick)
                },
            )
            settle(A_WHILE)
            assertTrue(!benchIsOpen())
            step()
            assertEquals(FUSE_MS, assertNotNull(state.director.deadline).totalMs)
            assertEquals(inputs, state.committedInputs)
        }

    /** A tool opens by itself, and he would never learn of it behind the page. */
    @Test
    @Config(application = ToolPhone::class)
    fun aQuestionForAToolClosesTheBench() =
        atTheBench {
            pass("the question") { state.interaction != null }
            settle(A_WHILE)
            assertTrue(!benchIsOpen(), "The bench lies over the question: ${words()}")
        }

    /** Nobody scrolls back to a scene. It waits until he looks at his phone again, and the bench stays open so long. */
    @Test
    @Config(application = ScenePhone::class)
    fun aSceneWaitsUntilHeLooksUpFromTheBench() =
        atTheBench {
            repeat(A_MINUTE) { step() }
            assertNull(state.director.scene, "It began where nobody sees it")
            assertTrue(benchIsOpen())
            val back = nodes().last { word(LexKeys.CHAT_BACK) in it.labels() && SemanticsActions.OnClick in it.config }
            press("back", back)
            for (beat in BEATS) pass(beat) { sees(beat) }
            assertTrue(!benchIsOpen())
        }

    private fun atTheBench(play: SlicePlayer.() -> Unit) =
        SlicePlayer(frames).use { phone ->
            phone.boot(NOTES)
            phone.runsAsTold()
            phone.pass("the lock") {
                phone.state.director.notices
                    .isNotEmpty()
            }
            phone.session.intent(Intent.Unlock())
            phone.chat(ThreadId("una"))
            phone.pass("the note") { phone.handle() != null }
            assertTrue(checkNotNull(phone.handle())())
            phone.settle(A_WHILE)
            assertTrue(phone.benchIsOpen(), "The bench does not open: ${phone.words()}")
            phone.play()
        }

    private fun word(key: String) = Words.of("en").text(key)

    /** He has met a countdown in this title before, so nobody asks him about his time. */
    private fun SlicePlayer.runsAsTold() {
        val settings = host.graph.settings
        host.scope.launch {
            settings.update { it.copy(timePolicy = TimePolicy.Standard, countdownsMet = it.countdownsMet + NOTES) }
        }
        advanceUntil("the clock") { NOTES in settings.state.value.countdownsMet }
    }

    /** The pull on a voice note, as a screen reader offers it. */
    private fun SlicePlayer.handle(): (() -> Boolean)? =
        nodes()
            .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .firstOrNull { it.label == word(P62Words.APART) }
            ?.action

    /** Its page is called after the note: who sent it, and when. */
    private fun SlicePlayer.benchIsOpen() =
        seen().mapNotNull { it.config.getOrNull(SemanticsProperties.PaneTitle) }.any { OWNER in it && ":" in it }

    private fun SlicePlayer.seen() = nodes().filter(SemanticsNode::visibleAtCheckpoint)

    private fun SlicePlayer.words() = seen().flatMap { it.labels() }.distinct()

    private fun SlicePlayer.acts() =
        nodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }.map { it.label }

    private fun SlicePlayer.sees(word: String) = seen().any { node -> node.labels().any { it.startsWith(word) } }

    private fun SlicePlayer.pass(
        what: String,
        there: () -> Boolean,
    ) {
        var steps = NONE
        while (!there()) {
            check(steps++ < A_MINUTE * TWO) { "Never came: $what. ${words()} ${acts()} ${state.director}" }
            step()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun SlicePlayer.step() {
        ShadowSystemClock.advanceBy(Duration.ofMillis(STEP_MS))
        (RuntimeEnvironment.getApplication() as FrameApp).tasks.scheduler.advanceTimeBy(STEP_MS)
        frames.step()
    }

    /** The first notes of the small title, and then the story takes another way. */
    internal abstract class Phone : FrameApp() {
        abstract val question: Map<String, JsonPrimitive>
        abstract val before: List<SysEvent>
        open val roles: List<String> = emptyList()
        open val tool: String? = null
        open val scene: List<Op> = emptyList()

        override fun source(): PackSource {
            val packs = super.source()
            return object : PackSource by packs {
                override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> =
                    packs.episode(key).map { if (key.title == NOTES) it.turned() else it }
            }
        }

        private fun EpisodePack.turned(): EpisodePack {
            val kept = ops.take(ops.indexOfFirst { it is Op.Ask })
            val una = kept.filterIsInstance<Op.Say>().last().from
            val after = listOf(Op.Say(una, Body.Text("Never mind.")), Op.Lock("End", true))
            val line = listOf(kept.first { it is Op.Enter }, Op.Say(una, Body.Text("Are you there?")))
            val back = if (scene.isEmpty()) emptyList() else line
            val story = kept + scene + back + before.map(Op::Sys) + Op.Ask(NONE) + after
            val options = listOf("Yes", "No").map { OptionDef(it) }
            val present = if (tool == null) Presentation.DIALOG else Presentation.TOOL
            val told =
                question + if (roles.isEmpty()) emptyMap() else mapOf("call" to JsonArray(roles.map(::JsonPrimitive)))
            return EpisodePack(
                header,
                story,
                listOf(InteractionDef(present, tool, Resolution.COMMIT, "Now?", null, options)),
                direction =
                    direction.filterKeys { (it.substringAfterLast('.').toIntOrNull() ?: NONE) < kept.size } +
                        ("choice.${story.indexOf(Op.Ask(NONE))}" to JsonObject(told)),
                tables = tables,
            )
        }
    }

    internal class RingingPhone : Phone() {
        override val before = listOf(SysEvent("call.incoming", mapOf("kind" to "voice", "who" to OWNER)))
        override val roles = listOf("answer", "ringout")
        override val question = mapOf("deadline" to JsonPrimitive(RING_S), "onTimeout" to JsonPrimitive(LAST))
    }

    internal class AskingPhone : Phone() {
        override val before = emptyList<SysEvent>()
        override val question = mapOf("deadline" to JsonPrimitive(FUSE_S), "onTimeout" to JsonPrimitive(LAST))
    }

    internal class ToolPhone : Phone() {
        override val before = emptyList<SysEvent>()
        override val question = emptyMap<String, JsonPrimitive>()
        override val tool = "search"
    }

    internal class ScenePhone : Phone() {
        override val before = emptyList<SysEvent>()
        override val question = emptyMap<String, JsonPrimitive>()
        override val scene = listOf(Op.Enter(OpContext.InScene)) + BEATS.map { Op.Narrate(listOf(it)) }
    }

    private companion object {
        val BEATS = listOf("The lamp on the stairs goes out.", "Somebody holds the rail.")
        val NOTES = TitleId("p62")
        const val LAST = 1
        const val OWNER = "Una"
        const val STEP_MS = 100L
        const val A_WHILE = 40
        const val A_MINUTE = 600
        const val RING_S = 12
        const val FUSE_S = 8
        const val FUSE_MS = 8_000L
        const val NONE = 0
        const val TWO = 2
    }
}
