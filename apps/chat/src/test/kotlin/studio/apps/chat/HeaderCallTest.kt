package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.thread.sessionHeader
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.words.P64Words
import studio.testkit.VirtualDirector
import studio.ui.phone.call.LocalCalling
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.shell.PhoneNavigator
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The receiver in the header of a conversation. Whom it can reach is the phone's to say. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HeaderCallTest {
    private val sample = ArtworkEpisode()
    private val app = AppId("chat")
    private val me = Contact(ContactId("player"), "Player", kind = ContactKind.ME)
    private val peer = Contact(ContactId("visitor"), "Visitor Lane")
    private val third = Contact(ContactId("other"), "Other")
    private val number = Contact(ContactId("number"), "+44 7700 900123", kind = ContactKind.UNKNOWN_NUMBER)
    private val two = chat("two", peer.name, peer)
    private val other = chat("other", third.name, third)
    private val hidden = chat("hidden", number.name, number)
    private val group = ThreadDef(ThreadId("team"), "Team", ThreadKind.GROUP, "Team", app, listOf(me.id, peer.id))
    private val threads = listOf(two, other, hidden, group)
    private val title = sample.titlePack.copy(cast = Cast(listOf(me, peer, third, number), threads))
    private val called = mutableListOf<ContactId>()

    @Test
    fun theReceiverCallsOnlyWhomTheStoryWaitsFor() {
        headers(peer.id) { receivers, call, none ->
            assertEquals(listOf(call(peer.name), none, none, none), receivers.map { it.chatLabel() })
            assertEquals(
                true,
                receivers
                    .first()
                    .config[SemanticsActions.OnClick]
                    .action
                    ?.invoke(),
            )
            assertEquals(listOf(peer.id), called)
            for (rest in receivers - receivers.first()) assertNull(rest.config.getOrNull(SemanticsActions.OnClick))
        }
    }

    @Test
    fun aHiddenNumberIsCalledWithoutBeingSpoken() =
        headers(number.id) { receivers, call, none ->
            assertEquals(listOf(none, none, call(MASK), none), receivers.map { it.chatLabel() })
        }

    private fun headers(
        waited: ContactId,
        check: (List<SemanticsNode>, call: (String) -> String, none: String) -> Unit,
    ) {
        val plugin = ChatPlugin.fromManifest(app, ChatKind.CHAT, threads)
        val calling = { who: ContactId -> if (who == waited) ({ called += who }) else null }
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, sample.pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time ->
            SessionPhoneHost(time.director, title, Nowhere, Unit) {}.use { host ->
                withConversation(content = {
                    CompositionLocalProvider(LocalCalling provides calling) {
                        Column { for (thread in threads) plugin.sessionHeader(host, thread.id, sampleStyle()) }
                    }
                }) { view ->
                    val none = host.lex.text(LexKeys.CHAT_CALL_DISABLED)
                    val call = { name: String -> host.lex.text(P64Words.CALL_NOW, "name" to name) }
                    assertTrue(peer.name in call(peer.name))
                    val words = setOf(none, call(peer.name), call(third.name), call(MASK), call(number.name))
                    val nodes = view.chatNodes().filter { it.chatLabel() in words }
                    check(nodes.sortedBy { it.boundsInRoot.top }, call, none)
                }
            }
        }
    }

    private fun chat(
        id: String,
        title: String,
        with: Contact,
    ) = ThreadDef(ThreadId(id), title, ThreadKind.CHAT, title, app, listOf(me.id, with.id))

    private object Nowhere : PhoneNavigator<ChatRoute, String> {
        override fun push(route: ChatRoute) = Unit

        override fun back() = Unit

        override fun home() = Unit

        override fun open(
            app: AppId,
            route: ChatRoute,
        ) = Unit

        override fun showSurface(request: String) = Unit
    }

    private companion object {
        const val MASK = "••••"
    }
}
