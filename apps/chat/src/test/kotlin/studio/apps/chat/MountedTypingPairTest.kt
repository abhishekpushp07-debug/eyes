package studio.apps.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Dimensions and virtual time steps for the two installed surfaces.
class MountedTypingPairTest {
    private val base = ArtworkEpisode()
    private val app = AppId("chat")
    private val player = Contact(ContactId("player"), "Player", kind = ContactKind.ME)
    private val first = Contact(ContactId("ada"), "Ada")
    private val second = Contact(ContactId("beau"), "Beau")
    private val members = listOf(player, first, second)
    private val thread = ThreadDef(base.thread, "Studio", ThreadKind.GROUP, "Studio", app, members.map { it.id })
    private val title = base.titlePack.copy(cast = Cast(members, listOf(thread)))
    private val threadContext = OpContext.InThread(thread.id)
    private val pack =
        EpisodePack(
            base.pack.header,
            listOf(
                Op.Enter(threadContext),
                Op.Say(first.id, Body.Text("Hello")),
                Op.Sys(SysEvent("typing.start", mapOf("who" to first.name))),
                Op.Sys(SysEvent("typing.start", mapOf("who" to second.name))),
                Op.Sys(SysEvent("typing.stop")),
                Op.Say(player.id, Body.Text("Continue")),
                Op.Lock("End", true),
            ),
        ).withAssets(false, emptyList()).withHashes()

    @Test
    fun bothAuthoredSendersAppearAndClearInTheInstalledListAndThread() {
        playing().use { time ->
            val session = time.director
            time.advanceUntilIdle()
            session.intent(
                Intent.Unlock(
                    session.state.value.director.notices
                        .last(),
                ),
            )
            session.intent(Intent.Focus(threadContext))
            val plugin = ChatPlugins.forTitle(title).single { it.kind == "chat" }
            InstalledChat(session, title, pack).host.use { host ->
                withConversation(ChatViewport(height = 800), content = {
                    StudioTheme(reduceMotion = true) {
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(1f)) { plugin.Screen(AppRoute(app), host) }
                            Box(Modifier.weight(1f)) { plugin.Screen(AppRoute(app, thread.id), host) }
                        }
                    }
                }) { view -> view.assertTypingSequence(time, host.lex) }
            }
        }
    }

    private fun ComposeView.assertTypingSequence(
        time: MediaSession,
        words: Lexicon,
    ) {
        val labels = listOf(first, second).map { words.text(LexKeys.LIVE_TYPING_ONE, "name" to it.name) }
        val both = words.text(LexKeys.LIVE_TYPING_PAIR, "first" to first.name, "second" to second.name)
        val preview = words.text(LexKeys.CHAT_TYPING)
        val session = time.director
        advanceTo(time) {
            session.state.value.director.typing[threadContext]
                ?.second == second.id
        }
        settleChat(1)
        val (list, conversation) = labelsByPane()
        assertTrue(list.any { preview in it })
        assertTrue(conversation.any { both in it })
        assertTrue(labels.all { it in conversation })

        advanceTo(time) {
            val rows =
                session.state.value.view
                    .items(threadContext)
            rows.any { it is Item.Pill && it.event.kind == "typing.stop" }
        }
        settleChat(1)
        val (idleList, idleConversation) = labelsByPane()
        assertTrue(idleList.none { preview in it })
        assertTrue(idleConversation.none { both in it || it in labels })
    }

    private fun ComposeView.labelsByPane(): Pair<List<String>, List<String>> {
        val (list, conversation) = chatNodes().partition { it.boundsInRoot.center.y < height / 2f }
        return list.mapNotNull { it.chatLabel() } to conversation.mapNotNull { it.chatLabel() }
    }

    private fun advanceTo(
        time: MediaSession,
        ready: () -> Boolean,
    ) {
        repeat(200) {
            if (ready()) return
            time.advance(25L)
        }
        error("The authored typing event was not revealed")
    }

    private fun playing(): MediaSession =
        VirtualDirector({ scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
        }, { it.state })
}
