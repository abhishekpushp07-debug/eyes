package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.edit.worded
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
import studio.script.model.ThreadDef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.story.Edit
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals

/** One thread of two people in which a message gets new words, played as far as a test wants it. */
@Suppress("MagicNumber") // Counts of lines and moments of one clock.
internal abstract class ChangedThread {
    protected val base = MediaSessionFixture()
    protected val context = base.context
    protected val peer = base.cast.contacts.first { it.kind != ContactKind.ME }
    protected val player = base.cast.contacts.first { it.kind == ContactKind.ME }
    protected val chat = base.cast.threads.single()
    protected val evidence = base.words.text(LexKeys.EVIDENCE_TITLE)

    protected fun play(
        thread: ThreadDef,
        ops: List<Op>,
        ask: InteractionDef? = null,
        test: (MediaSession, InstalledChat) -> Unit,
    ) {
        val title = base.title.copy(cast = Cast(base.cast.contacts, listOf(thread)))
        val script = listOf(Op.Enter(context)) + ops + Op.Lock("", true)
        val pack = EpisodePack(base.pack.header, script, listOfNotNull(ask))
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time: MediaSession ->
            time.director.intent(Intent.Unlock())
            time.director.intent(Intent.Focus(context))
            time.advance(0)
            val chat = InstalledChat(time.director, title, pack)
            test(time, chat)
            chat.host.close()
        }
    }

    protected fun InstalledChat.shown(check: (ComposeView) -> Unit) {
        val plugin = ChatPlugins.forTitle(host.title).single { it.kind == "chat" }
        withConversation(content = {
            StudioTheme(reduceMotion = true) { plugin.Screen(AppRoute(chat.host, chat.id), host) }
        }) { view ->
            view.settleChat(SETTLED)
            view.layoutChat()
            check(view)
        }
    }

    /** The clock runs until so many lines have come, and no further. */
    protected fun MediaSession.until(lines: Int) {
        repeat(STEPS) {
            if (director.state.value.view
                    .items(context)
                    .size < lines
            ) {
                advance(STEP_MS)
            }
        }
        assertEquals(
            lines,
            director.state.value.view
                .items(context)
                .size,
        )
    }

    protected fun MediaSession.shown(): List<Item.Bubble> =
        director.state.value.view
            .worded(context)
            .map { it as Item.Bubble }

    protected fun say(words: String) = Op.Say(peer.id, Body.Text(words))

    protected fun edit(
        words: String,
        who: Contact = peer,
    ) = Op.Sys(SysEvent(Edit.EDITED, mapOf("who" to who.name, Edit.WORDS to words)))

    protected companion object {
        const val OLD = "The blue gate"
        const val NEW = "The red gate"
        const val SETTLED = 30
        const val STEP_MS = 50L
        const val STEPS = 2_000
    }
}
