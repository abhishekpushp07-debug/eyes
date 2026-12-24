package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ComposerState
import studio.apps.chat.composer.DirectorComposer
import studio.apps.chat.composer.rememberDirectorComposer
import studio.apps.chat.list.Receipt
import studio.apps.chat.live.Receipts
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.TypingSpeaker
import studio.apps.chat.live.rememberChatPlayback
import studio.apps.chat.live.rememberDirectorReceipts
import studio.apps.chat.live.rememberDirectorTyping
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.Lexicons
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test

// The P09 receipt fixture with one outgoing message, one reply and a lifecycle interruption.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class ChatPlaybackTest {
    private val guest = Contact(ContactId("guest"), "Guest")
    private val player = Contact(ContactId("player"), "Player", kind = ContactKind.ME)
    private val thread = ThreadId("chat")
    private val ctx = OpContext.InThread(thread)
    private val definition =
        ThreadDef(thread, "Chat", ThreadKind.CHAT, "Chat", AppId("phone"), listOf(player.id, guest.id))
    private val id = TitleId("sample")
    private val manifest = TitleManifest(id, "Test", 1, EngineApi.CURRENT, seasons = emptyList())
    private val entry = CatalogEntry(id, "Test", 1, "", null, emptyList(), EngineApi.CURRENT)
    private val cast = Cast(listOf(player, guest), listOf(definition))
    private val title = TitlePack(manifest, cast, emptyMap(), entry, emptyMap(), emptyMap(), false)
    private val header = PackHeader(id, SeasonId("one"), 1, "Test", StoryDate(2028, 1, 1), "Test")
    private val option = OptionDef("Pick")
    private val ask = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Pick", null, listOf(option))
    private val time = StoryInstant(20)
    private val actions =
        listOf(
            Op.Enter(ctx),
            Op.Say(player.id, Body.Text("Outgoing line"), time),
            Op.Say(guest.id, Body.Text("Incoming message")),
            Op.Ask(0),
        )
    private val pack = EpisodePack(header, actions, listOf(ask))
    private lateinit var typing: TypingPresence
    private lateinit var field: DirectorComposer
    private lateinit var ticks: Receipts

    @Test
    fun realSignalsResumeAfterLifecyclePauseAndReadDuringTyping() {
        val simulation =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        simulation.use { run ->
            val loop = run.director
            run.advance(0)
            loop.intent(
                Intent.Unlock(
                    loop.state.value.director.notices
                        .single(),
                ),
            )
            run.advance(1)
            withConversation(content = {
                val playback = rememberChatPlayback(loop)
                val fieldState = rememberDirectorComposer(playback, thread, Lexicons.defaults)
                val speakers =
                    rememberDirectorTyping(playback, thread, false, Lexicons.defaults) {
                        TypingSpeaker(guest.id, guest.name, guest.typing)
                    }
                val receipts = rememberDirectorReceipts(playback, thread)
                SideEffect {
                    field = fieldState
                    typing = speakers
                    ticks = receipts
                }
            }) { view ->
                complete(run, view)
            }
        }
    }

    private fun complete(
        run: VirtualDirector<TitleSession, SessionState>,
        view: ComposeView,
    ) {
        val loop = run.director
        check(field.field.value is ComposerState.Composing)
        loop.playFrom(loop.state.value, Input.Send) { accepted, body -> check(accepted && body == null) }
        run.advance(0)
        view.settleChat()
        check(
            field.field.value is ComposerState.Ready &&
                loop.state.value.view
                    .items(ctx)
                    .isEmpty(),
        )
        loop.playFrom(loop.state.value, Input.Send) { accepted, body -> check(accepted && body == null) }
        run.advance(0)
        ticks.sent(1, time)
        ticks.showPreview(1)
        while (ctx !in loop.state.value.director.typing && run.nowMs < 10_000) run.advance(10)
        view.settleChat()
        check(typing.preview.value && ticks.preview.value == Receipt.READ)
        check(ticks.info(1)?.read == null)
        pause(view)
        restart(run, view)
    }

    private fun pause(view: ComposeView) {
        val lifecycle = (view.context as ComponentActivity).lifecycle as LifecycleRegistry
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        view.settleChat()
        check(!typing.preview.value && field.field.value == ComposerState.Idle)
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        view.settleChat()
        check(typing.preview.value)
    }

    private fun restart(
        run: VirtualDirector<TitleSession, SessionState>,
        view: ComposeView,
    ) {
        val loop = run.director
        run.advanceUntilIdle()
        view.settleChat()
        check(!typing.preview.value)
        check(
            loop.state.value.view
                .items(ctx)
                .size == 2,
        )
        val old = ticks
        loop.intent(Intent.StartEpisode(pack.header.episode))
        run.advance(0)
        view.settleChat()
        check(old !== ticks && ticks.preview.value == null && ticks.info(1) == null)
    }
}
