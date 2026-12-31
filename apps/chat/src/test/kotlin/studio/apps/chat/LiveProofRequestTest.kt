package studio.apps.chat

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import kotlinx.collections.immutable.persistentSetOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.BottomRequest
import studio.apps.chat.composer.LiveSending
import studio.apps.chat.composer.LocalInventory
import studio.apps.chat.composer.rememberLiveProof
import studio.apps.chat.composer.rememberSessionControls
import studio.apps.chat.proof.ConversationProof
import studio.apps.chat.proof.ProofPresentation
import studio.engine.director.RevealedWorld
import studio.engine.query.Pins
import studio.engine.query.Selectors.ProofChoice
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * He takes a paper from the board to this chat. The chat may stand there already, or the phone may be paused when he
 * comes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Parts of one small evening.
internal class LiveProofRequestTest :
    ProofSessionFixture(),
    ProofPresentation {
    private var wanted by mutableStateOf<ProofChoice?>(null)
    private val told = mutableListOf<ThreadId>()
    private var picking = false
    private var picker: ConversationProof? = null

    /** What the page draws when it is not what the story says now. */
    private var drawn by mutableStateOf<SessionState?>(null)
    private var chat = context.id
    private var behind = false

    /** The same chat asks for a paper twice. */
    override val program =
        super.program.run {
            val again = listOf(ops.first { it is Op.Say }, Op.Ask(1), ops.last())
            EpisodePack(header, ops.dropLast(1) + again, interactions + interactions, pins = pins)
        }

    override fun requestedProof(thread: ThreadId): ProofChoice? = wanted

    override fun onConversationReady(thread: ThreadId) {
        told += thread
    }

    @Composable
    override fun Picker(
        proof: ConversationProof,
        inventory: Pins,
        unrelated: () -> Unit,
        quote: @Composable () -> Unit,
        content: @Composable () -> Unit,
    ) {
        picker = proof
        content()
    }

    @Composable
    override fun Pin(
        key: String,
        inventory: Pins,
    ) = BasicText(key)

    private fun mounted(
        before: VirtualDirector<TitleSession, SessionState>.() -> Unit = {},
        check: VirtualDirector<TitleSession, SessionState>.(ComposeView) -> Unit,
    ) = exercise { time, _ ->
        time.before()
        val session = time.director
        val host = InstalledChat(session, title(), program, tools = ChatTools(proof = this)).host
        val inventory = mutableStateOf<Pins?>(Pins(persistentSetOf(pin), persistentSetOf(), persistentSetOf()))
        withConversation(content = {
            // As the page does it: every frame of the evening draws what stands under the chat again.
            val live by session.state.collectAsState()
            if (behind) {
                behind = false
                doesBehindThePage(time, Intent.Pause)
                SideEffect { doesBehindThePage(time, Intent.Resume) }
            }
            CompositionLocalProvider(LocalInventory provides inventory) {
                val playback = remember { checkNotNull(host.chatPlayback()) }
                val controls = rememberSessionControls(playback)
                val sender = remember(controls) { LiveSending(playback, chat, controls, host.services) { true } }
                val bottom = rememberUpdatedState(BottomRequest(chat))
                val proof = rememberLiveProof(host, drawn ?: live, rememberUpdatedState(sender), bottom) {}
                picking = proof != null
                proof?.Conversation(host, false, rememberUpdatedState(live), bottom) {}
            }
        }) { time.check(it) }
    }

    /** Another thread is faster than the page: what is drawn is a moment old. */
    private fun doesBehindThePage(
        time: VirtualDirector<TitleSession, SessionState>,
        intent: Intent,
    ) = thread {
        time.director.intent(intent)
        time.advance(0)
    }.join()

    @Test
    fun aRequestThatComesWhileTheChatStandsThereOpensThePicker() =
        mounted { view ->
            assertFalse(picking)
            asksForIt(view)
            assertTrue(picking)
            // The picker has taken it over, so there is no request any more, and the picker stays.
            wanted = null
            view.layoutChat()
            assertTrue(picking)
        }

    @Test
    fun aChatThatWasPausedWhenHeCameIsReadyWhenItGoesOn() =
        mounted({
            director.intent(Intent.Pause)
            advanceUntilIdle()
        }) { view ->
            assertEquals(emptyList(), told)
            director.intent(Intent.Resume)
            advanceUntilIdle()
            view.layoutChat()
            assertEquals(listOf(context.id), told)
        }

    /** The page draws the open chat, and the story stands still just then. It is told as soon as the story hears it. */
    @Test
    fun readyIsToldOnceTheStoryCanHearIt() {
        mounted({
            drawn = director.state.value
            director.intent(Intent.Pause)
            advanceUntilIdle()
        }) { view ->
            assertEquals(emptyList(), told, "the story would not hear it")
            director.intent(Intent.Resume)
            advanceUntilIdle()
            view.layoutChat()
            assertEquals(listOf(context.id), told)
        }
    }

    private fun VirtualDirector<TitleSession, SessionState>.asksForIt(view: ComposeView) {
        wanted =
            director.selectors
                .proofChoices(pin.value)
                .first()
        view.layoutChat()
    }

    /** The picker belongs to the moment he asked for it, to an open chat and to the chat of the message. */
    @Test
    fun thePickerGoesWithTheMomentItWasAskedFor() =
        mounted { view ->
            asksForIt(view)
            assertTrue(picking)
            wanted = null
            val open = director.state.value
            drawn = open.copy(director = open.director.copy(locked = true))
            view.layoutChat()
            assertFalse(picking, "the phone is locked")
            drawn = open
            view.layoutChat()
            assertTrue(picking)
            drawn = open.copy(view = RevealedWorld(World.start(title(), program), 0))
            view.layoutChat()
            assertFalse(picking, "the story has moved on")
        }

    /** What he took for the first question is used up. Kept any longer, it would stand before the second one for good. */
    @Test
    fun theNextQuestionOfTheChatHasItsOwnRequest() =
        mounted { view ->
            asksForIt(view)
            director.intent(Intent.Play(Input.Present(0, pin)))
            advanceUntilIdle()
            assertEquals(
                1,
                director.state.value.interaction
                    ?.index,
            )
            asksForIt(view)
            val picker = checkNotNull(picker)
            assertTrue(picker.useFromDetail(pin.value))
            assertEquals(director.anchorLine(), picker.quote, "the paper lies on the question that is open")
        }

    @Test
    fun aMessageOfAnotherChatIsNotPickedHere() {
        chat = ThreadId("elsewhere")
        mounted({
            val open = director.state.value
            drawn = open.copy(director = open.director.copy(focus = OpContext.InThread(chat)))
        }) { view ->
            asksForIt(view)
            assertFalse(picking)
        }
    }

    /** Paused and going on again gives back an equal state. No other frame comes, so the drawn one has to be enough. */
    @Test
    fun aChatThatIsAMomentBehindTheStoryIsReadyToo() {
        behind = true
        mounted { assertEquals(listOf(context.id), told) }
    }
}
