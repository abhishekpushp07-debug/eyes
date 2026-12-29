package studio.apps.chat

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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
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
import studio.ui.testkit.ShotConfig
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/** Ann writes, Gale goes on talking, and then Ann's words change where they stand. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames, pixels and minutes of one evening.
internal class EditInPlaceTest {
    private val base = MediaSessionFixture()
    private val me = base.cast.contacts.first { it.kind == ContactKind.ME }
    private val ann = base.cast.contacts.first { it.kind == ContactKind.PERSON }
    private val gale = Contact(ContactId("gale"), "Gale")
    private val chat = base.cast.threads.single()
    private val group =
        ThreadDef(chat.id, chat.written, ThreadKind.GROUP, chat.title, chat.host, chat.members + gale.id)

    @Test
    fun aChangeGrowsDownAndNothingAboveItMoves() =
        evening(talk(12) + say(ann, OLD, 47) + talk(6), edit(ann, LONG, 52)) { view, change ->
            view.scroll(BACK)
            val before = view.bubbles()
            val old = before.getValue(OLD)
            val seen = change()
            val steps = seen.map { it.row(old) }
            val after = seen.last()
            val now = after.words(LONG)
            val grown = now.bounds.height - old.bounds.height
            assertTrue(grown > 10f, "It has not grown: $grown")
            assertEquals(old.id, now.id)
            assertEquals(setOf(old.bounds.top), steps.map { it.bounds.top }.toSet())
            val heights = steps.map { it.bounds.height }
            assertEquals(heights.sorted(), heights)
            assertTrue(heights.count { it > old.bounds.height && it < now.bounds.height } >= 5, heights.toString())
            val (above, below) = (before - OLD).entries.partition { it.value.bounds.top < old.bounds.top }
            for ((words, row) in above) assertEquals(row.bounds.top, after.getValue(words).bounds.top, words)
            // The others below it are pushed out of sight.
            val next = below.minBy { it.value.bounds.top }
            assertEquals(next.value.bounds.top + grown, after.getValue(next.key).bounds.top)
        }

    @Test
    fun withoutMotionTheNextFrameHasTheNewWords() =
        evening(talk(12) + say(ann, OLD, 47) + talk(6), edit(ann, LONG, 52), still = true) { view, change ->
            view.scroll(BACK)
            val old = view.bubbles().getValue(OLD)
            val steps = change().map { it.row(old) }
            assertEquals(setOf(old.bounds.top), steps.map { it.bounds.top }.toSet())
            val heights = steps.map { it.bounds.height } - old.bounds.height
            assertEquals(1, heights.toSet().size, heights.toString())
            assertTrue(heights.first() > old.bounds.height)
        }

    @Test
    fun atTheNewestEdgeTheRoomComesFromAbove() =
        evening(talk(12) + say(ann, OLD, 47) + talk(2), edit(ann, LONG, 52)) { view, change ->
            val before = view.bubbles()
            val after = change().last()
            val grown = after.words(LONG).bounds.height - before.getValue(OLD).bounds.height
            for ((words, row) in before.filterValues { it.bounds.top > 200f } - OLD) {
                val moved = after.getValue(words).bounds.top - row.bounds.top
                assertEquals(if (row.bounds.top > before.getValue(OLD).bounds.top) 0f else -grown, moved, words)
            }
        }

    @Test
    fun theKeyboardStaysOnTheMessage() =
        evening(talk(12) + say(ann, OLD, 47) + talk(6), edit(ann, LONG, 52)) { view, change ->
            view.scroll(BACK)
            val bubble = view.chatNodes().single { it.chatLabel() == OLD }
            assertTrue(checkNotNull(bubble.config[SemanticsActions.RequestFocus].action)())
            view.layoutChat()
            assertEquals(listOf(OLD), view.focused())
            change().forEach { step -> assertEquals(1, step.count { it.value.focused }) }
            assertEquals(listOf("$LONG\nEdited at 23:52"), view.focused())
        }

    @Test
    fun bothSidesBeforeAndAfter() {
        val lines =
            listOf(say(ann, "The gate is open", 45), say(ann, OLD, 47), say(me, MINE, 48), say(gale, "Fine", 49))
        val changes = listOf(edit(ann, LONG, 52), edit(me, YOURS, 53))
        for (dark in listOf(false, true)) {
            for (scale in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                val config = ShotConfig.PhoneTall.copy(dark = dark, fontScale = scale)
                shot("chat-edited-before", lines, emptyList(), config)
                shot("chat-edited-after", lines, changes, config)
            }
        }
    }

    private fun shot(
        name: String,
        lines: List<Op>,
        changes: List<Op>,
        config: ShotConfig,
    ) = play(lines + changes) { time, graph ->
        time.until(lines.size + changes.size, graph)
        graph.capturePassage(name, AppRoute(chat.host, chat.id), lines.size, config) {}
    }

    /** [said] stands on the screen. Then [change] comes, and every frame after it can be looked at. */
    private fun evening(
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

    private fun play(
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
    private fun MediaSession.until(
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
    private fun ComposeView.scroll(pixels: Float) {
        assertTrue(checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)(0f, pixels))
        settleChat(60)
        layoutChat()
    }

    /** A node follows its row about. This is where it stood at that moment. */
    private data class Row(
        val id: Int,
        val bounds: Rect,
        val focused: Boolean,
    )

    private fun ComposeView.bubbles(): Map<String, Row> =
        chatNodes()
            // A row that has left the screen waits to be used again, where it stood last.
            .filter { SemanticsActions.OnLongClick in it.config && it.layoutInfo.isPlaced }
            .associate { it.chatLabel().orEmpty() to Row(it.id, Rect(it.positionInRoot, it.size.toSize()), it.focused) }

    private fun Map<String, Row>.words(text: String) =
        entries.singleOrNull { it.key.startsWith(text) }?.value ?: fail("No $text in $keys")

    private fun Map<String, Row>.row(before: Row) = values.single { it.id == before.id }

    private val SemanticsNode.focused get() = config.getOrNull(SemanticsProperties.Focused) == true

    private fun ComposeView.focused(): List<String?> = chatNodes().filter { it.focused }.map { it.chatLabel() }

    private fun talk(lines: Int) = List(lines) { say(gale, "Line ${it + 1} of $lines", 40) }

    private fun say(
        from: Contact,
        words: String,
        minute: Int,
    ) = Op.Say(from.id, Body.Text(words), at(minute))

    private fun edit(
        who: Contact,
        words: String,
        minute: Int,
    ) = Op.Sys(SysEvent(Edit.EDITED, mapOf("who" to who.name, Edit.WORDS to words)), at(minute))

    private fun at(minute: Int) = StoryInstant(StoryDate(2030, 3, 14), StoryClock(23 * 60 + minute))

    private object Keys : InputModeManager {
        override val inputMode = InputMode.Keyboard

        override fun requestInputMode(inputMode: InputMode) = inputMode == InputMode.Keyboard
    }

    private companion object {
        const val ALL = 10_000f

        /** So far that the pill to the newest line stands there already. It takes its place from the list. */
        const val BACK = 180f
        const val OLD = "I will be at the gate"
        const val LONG = "I will not be at the gate. Wait at the station, by the clock, until the last train has gone"
        const val MINE = "I am coming alone"
        const val YOURS = "I am not coming alone"
    }
}
