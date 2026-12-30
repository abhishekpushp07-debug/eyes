package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.story.Edit
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertTrue
import kotlin.test.fail

/** One evening in a group, on the screen, frame by frame: what stood where before a message changed, and after. */
@Suppress("MagicNumber") // Frames, pixels and minutes of one evening.
internal abstract class EditedEvening {
    protected val base = MediaSessionFixture()
    protected val me = base.cast.contacts.first { it.kind == ContactKind.ME }
    protected val ann = base.cast.contacts.first { it.kind == ContactKind.PERSON }
    protected val gale = Contact(ContactId("gale"), "Gale")
    protected val chat = base.cast.threads.single()
    protected val group =
        ThreadDef(chat.id, chat.written, ThreadKind.GROUP, chat.title, chat.host, chat.members + gale.id)

    /** [said] stands on the screen. Then [change] comes, and every frame after it can be looked at. */
    protected fun evening(
        said: List<Op>,
        change: Op,
        still: Boolean = false,
        check: (ComposeView, () -> List<Map<String, Row>>) -> Unit,
    ) = play(said + change + talk(1)) { time, graph ->
        time.until(said.size, graph)
        val plugin = ChatPlugins.forTitle(graph.host.title).single { it.kind == "chat" }
        withConversation(content = {
            CompositionLocalProvider(LocalInputModeManager provides Keys) {
                StudioTheme(reduceMotion = still) { plugin.Screen(AppRoute(chat.host, chat.id), graph.host) }
            }
        }) { view ->
            view.settleChat(60)
            view.scroll(-ALL)
            check(view) {
                time.until(said.size.inc(), graph)
                List(20) {
                    view.settleChat(1)
                    view.bubbles()
                }
            }
        }
    }

    protected fun play(
        ops: List<Op>,
        check: (MediaSession, InstalledChat) -> Unit,
    ) {
        val title = base.title.copy(cast = Cast(base.cast.contacts + gale, listOf(group)))
        val pack = EpisodePack(base.pack.header, listOf(Op.Enter(base.context)) + ops + Op.Lock("", true)).withHashes()
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time: MediaSession ->
            time.director.intent(Intent.Unlock())
            time.director.intent(Intent.Focus(base.context))
            time.advance(0)
            val graph = InstalledChat(time.director, title, pack)
            check(time, graph)
            graph.host.close()
        }
    }

    /** The clock runs until so many lines have come, and no further. What he says himself he sends himself. */
    protected fun MediaSession.until(
        lines: Int,
        graph: InstalledChat,
    ) {
        fun come() =
            director.state.value.view
                .items(base.context)
                .size
        repeat(4_000) {
            if (come() >= lines) return
            val ready =
                graph.host.session
                    .currentConversation(chat.id)
                    .timeline.ready != null
            if (ready) director.intent(Intent.Play(Input.Send))
            advance(50)
        }
        fail("Only ${come()} of $lines lines have come")
    }

    /** The list lies with its newest line at the bottom. A minus goes there. */
    protected fun ComposeView.scroll(pixels: Float) {
        assertTrue(checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)(0f, pixels))
        settleChat(60)
        layoutChat()
    }

    protected fun ComposeView.finger(
        action: Int,
        y: Float,
    ) {
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(now, now, action, width / 2f, y, 0)
        dispatchTouchEvent(event)
        event.recycle()
        settleChat(1)
        layoutChat()
    }

    /** A node follows its row about. This is where it stood at that moment. */
    protected data class Row(
        val id: Int,
        val bounds: Rect,
        val focused: Boolean,
    )

    protected fun ComposeView.bubbles(): Map<String, Row> =
        chatNodes()
            // A row that has left the screen waits to be used again, where it stood last.
            .filter { SemanticsActions.OnLongClick in it.config && it.layoutInfo.isPlaced }
            .associate { it.chatLabel().orEmpty() to Row(it.id, Rect(it.positionInRoot, it.size.toSize()), it.focused) }

    protected fun Map<String, Row>.words(text: String) =
        entries.singleOrNull { it.key.startsWith(text) }?.value ?: fail("No $text in $keys")

    protected fun Map<String, Row>.row(before: Row) = values.single { it.id == before.id }

    protected val SemanticsNode.focused get() = config.getOrNull(SemanticsProperties.Focused) == true

    protected fun ComposeView.focused(): List<String?> = chatNodes().filter { it.focused }.map { it.chatLabel() }

    protected fun talk(lines: Int) = List(lines) { say(gale, "Line ${it + 1} of $lines", 40) }

    protected fun say(
        from: Contact,
        words: String,
        minute: Int,
    ) = Op.Say(from.id, Body.Text(words), at(minute))

    protected fun edit(
        who: Contact,
        words: String,
        minute: Int,
    ) = Op.Sys(SysEvent(Edit.EDITED, mapOf("who" to who.name, Edit.WORDS to words)), at(minute))

    protected fun at(minute: Int) = StoryInstant(StoryDate(2030, 3, 14), StoryClock(23 * 60 + minute))

    private object Keys : InputModeManager {
        override val inputMode = InputMode.Keyboard

        override fun requestInputMode(inputMode: InputMode) = inputMode == InputMode.Keyboard
    }

    protected companion object {
        const val ALL = 10_000f

        /** So far that the pill to the newest line stands there already. It takes its place from the list. */
        const val BACK = 180f
        const val OLD = "I will be at the gate"
        const val LONG = "I will not be at the gate. Wait at the station, by the clock, until the last train has gone"
        const val MINE = "I am coming alone"
        const val YOURS = "I am not coming alone"
    }
}
