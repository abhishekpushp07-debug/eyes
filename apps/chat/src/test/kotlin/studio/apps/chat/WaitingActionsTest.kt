package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.liveConversation
import studio.apps.chat.composer.showsDeferredProof
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // One synthetic prompt and two explicit focus states.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class WaitingActionsTest {
    private val base = ArtworkEpisode()
    private val cast = base.titlePack.cast
    private val first = cast.threads.single()
    private val second = ThreadDef(ThreadId("second"), "Other", ThreadKind.CHAT, "Other", first.host, first.members)
    private val title = base.titlePack.copy(cast = Cast(cast.contacts, listOf(first, second)))
    private val player = base.start.player
    private val sender = cast.contacts.first { it.id != player }.id
    private val prompt =
        InteractionDef(
            Presentation.PROOF,
            null,
            Resolution.PATIENCE,
            "Give evidence",
            null,
            listOf(OptionDef("Show")),
        )

    private fun episode(thread: ThreadId): EpisodePack {
        val operations =
            listOf(
                Op.Enter(OpContext.InThread(first.id)),
                Op.Say(sender, Body.Text("Which one?")),
                Op.Ask(0),
                Op.Enter(OpContext.InThread(thread)),
                Op.Say(player, Body.Text("Waiting message")),
                Op.Lock("Done", true),
            )
        return EpisodePack(base.pack.header, operations, listOf(prompt)).withAssets(false, emptyList()).withHashes()
    }

    private fun playing(pack: EpisodePack): MediaSession =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    @Test
    fun sameChatShowsTheSetAsideProofAndSendTogether() {
        checkPrompt(first.id, DirectorMode.IDLE)
    }

    @Test
    fun anotherChatsWaitingLineCannotHideTheOriginalProof() {
        checkPrompt(second.id, DirectorMode.WAITING_FOCUS)
    }

    private fun checkPrompt(
        thread: ThreadId,
        expected: DirectorMode,
    ) {
        val pack = episode(thread)
        playing(pack).use { time ->
            val owner = time.director
            owner.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(0L)
            owner.intent(
                Intent.Unlock(
                    owner.state.value.director.notices
                        .last(),
                ),
            )
            time.advanceUntilIdle()
            owner.intent(Intent.Play(Input.Dismiss(0)))
            time.advance(0L)
            val state = owner.state.value
            assertNull(state.lastRejection)
            assertEquals(expected, state.director.mode)
            assertTrue(state.showsDeferredProof(first.id))
            assertFalse(state.showsDeferredProof(second.id))
            val graph = InstalledChat(owner, title, pack)
            val sheets = mutableListOf<SurfaceRequest>()
            val routes =
                object : PhoneNavigator<AppRoute, SurfaceRequest> by graph {
                    override fun showSurface(request: SurfaceRequest) {
                        sheets.add(request)
                    }
                }
            val host = SessionPhoneHost(owner, title, routes, graph.services) {}
            withConversation(content = {
                StudioTheme { liveConversation(host, first.id) {} }
            }) { view ->
                view.settleChat(12)
                view.layoutChat()
                checkSend(view, thread == first.id)
                SemanticDriver(view).tap(prompt.prompt)
                assertEquals(assertNotNull(state.interaction), sheets.single().interaction)
                assertEquals(state.committedInputs, owner.state.value.committedInputs)
            }
        }
    }

    private fun checkSend(
        view: ComposeView,
        sameThread: Boolean,
    ) {
        val nodes = view.chatNodes()
        val send = nodes.single { it.chatLabel() == "Send" }.config
        assertEquals(sameThread, send.getOrNull(SemanticsActions.OnClick)?.action != null)
        assertEquals(!sameThread, send.contains(SemanticsProperties.Disabled))
        assertEquals(sameThread, nodes.any { it.chatLabel()?.contains("Waiting message") == true })
    }
}
