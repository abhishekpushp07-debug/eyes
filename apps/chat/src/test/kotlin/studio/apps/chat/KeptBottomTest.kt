package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.BottomRequest
import studio.apps.chat.composer.LiveSending
import studio.apps.chat.composer.ProjectedBottom
import studio.apps.chat.composer.SessionControls
import studio.apps.chat.composer.rememberBottom
import studio.engine.director.DirectorState
import studio.engine.director.Gate
import studio.engine.director.RevealedWorld
import studio.engine.director.Silence
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.World
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertSame

/**
 * What stands under a chat is made once. Whatever forbids it takes it away, and when that ends it is there again
 * (decision 161).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Parts of one small evening.
internal class KeptBottomTest {
    private val fixture = ArtworkEpisode()
    private val chat = OpContext.InThread(fixture.thread)
    private val unasked = RevealedWorld(World.start(fixture.titlePack, fixture.pack), 0)

    private inner class Page(
        val open: SessionState,
    ) : LifecycleOwner {
        override val lifecycle =
            LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        var awake = { lifecycle.currentState == Lifecycle.State.RESUMED }
        var frame by mutableStateOf(open)
        var request by mutableStateOf(BottomRequest(fixture.thread))
        var hand by mutableIntStateOf(0)
        var bottom: ProjectedBottom? = null
        lateinit var view: ComposeView
        val replies: List<String> get() =
            bottom
                ?.tray
                ?.options
                .orEmpty()
                .map { it.label }

        fun draws(change: Page.() -> Unit) {
            change()
            view.layoutChat()
        }
    }

    private fun page(
        kind: Presentation = Presentation.REPLY,
        first: Page.() -> Unit = {},
        check: Page.() -> Unit,
    ) {
        val question = InteractionDef(kind, null, Resolution.COMMIT, "Pick", null, REPLIES.map { OptionDef(it) })
        val ops = listOf(Op.Enter(chat), Op.Ask(0), Op.Lock("End", true))
        val pack = EpisodePack(fixture.pack.header, ops, listOf(question))
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, fixture.titlePack, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            val session = time.director
            session.intent(Intent.Unlock())
            time.advance(1_000)
            session.intent(Intent.Focus(chat))
            time.advance(1_000)
            val host = InstalledChat(session, fixture.titlePack, pack).host
            val page = Page(session.state.value).apply(first)
            withConversation(content = {
                CompositionLocalProvider(LocalLifecycleOwner provides page) {
                    val playback = remember { checkNotNull(host.chatPlayback()) }
                    val scope = rememberCoroutineScope()
                    val controls = remember { SessionControls(playback, scope, { page.awake() }) { 0 } }
                    val sender =
                        remember(page.hand) {
                            LiveSending(playback, fixture.thread, controls, host.services) { true }
                        }
                    page.bottom = sender.rememberBottom(page.frame, page.request)
                }
            }) { view ->
                page.view = view
                page.check()
            }
        }
    }

    private fun Page.director(change: DirectorState.() -> DirectorState) {
        frame = open.copy(director = open.director.change())
    }

    private val forbids =
        mapOf<String, Page.() -> Unit>(
            "a silence" to { director { copy(silence = Silence(chat, 1)) } },
            "a gate" to { director { copy(gate = Gate(1, "tomorrow")) } },
            "a line still to come" to { director { copy(revealed = revealed + 1) } },
            "a fault" to { frame = open.copy(status = SessionStatus.FAULTED) },
            "no question yet" to { frame = open.copy(view = unasked) },
            "a marked message" to { request = request.copy(selected = true) },
        )

    @Test
    fun whateverForbidsTheRepliesTakesThemAwayAndTheyComeBack() {
        for ((what, comes) in forbids) {
            page(first = comes) {
                repeat(2) {
                    assertEquals(emptyList(), replies, what)
                    draws {
                        frame = open
                        request = request.copy(selected = false)
                    }
                    assertEquals(REPLIES, replies, what)
                    draws(comes)
                }
            }
        }
    }

    /** He looks at another app for a moment. If the bar under the chat went and came, the whole chat would jump. */
    @Test
    fun whatStandsThereStaysWhileThePageSleeps() {
        for (kind in listOf(Presentation.REPLY, Presentation.TOOL)) {
            page(kind) {
                val before = assertNotNull(bottom)
                assertNotNull(before.request.interaction, "$kind")
                for (state in listOf(Lifecycle.State.STARTED, Lifecycle.State.CREATED, Lifecycle.State.RESUMED)) {
                    draws { lifecycle.currentState = state }
                    assertSame(before, bottom, "$kind while the page is $state")
                }
            }
        }
    }

    /** Whatever once said "not now", the next look asks again. */
    @Test
    fun nothingIsNeverKept() =
        page(first = { awake = { false } }) {
            assertEquals(emptyList(), replies)
            draws {
                awake = { true }
                frame = open.copy(committedInputs = 1)
            }
            assertEquals(REPLIES, replies)
        }

    @Test
    fun aNewHandHasRepliesOfItsOwn() =
        page {
            val before = assertNotNull(bottom)
            draws { hand++ }
            assertNotSame(before, bottom)
            assertEquals(REPLIES, replies)
        }

    private companion object {
        val REPLIES = listOf("Yes.", "No.")
    }
}
