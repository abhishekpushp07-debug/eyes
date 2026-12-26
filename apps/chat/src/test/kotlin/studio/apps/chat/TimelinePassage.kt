package studio.apps.chat

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.apps.chat.timeline.Counters
import studio.apps.chat.timeline.LocalTimelineObservation
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.ir.EpisodePack
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.EvidenceAnchors
import studio.ui.phone.plugin.LocalEvidenceAnchors
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.fail

/** The director advances independently of the display, including while a finger is on the screen. */
internal class TimelinePassage(
    val fixture: MediaSessionFixture,
    val time: MediaSession,
    private val pack: EpisodePack,
    val counters: Counters? = null,
) {
    val session = time.director
    val items get() =
        session.state.value.view
            .items(fixture.context)

    fun open() {
        session.intent(Intent.Unlock())
        session.intent(Intent.Focus(fixture.context))
    }

    fun readThrough(count: Int) {
        val frame = session.state.value
        session.intent(Intent.Read(fixture.thread, items[count.dec()].seq, frame.playback))
        time.advance(NOW)
    }

    fun until(reached: (SessionState) -> Boolean) {
        val deadline = time.nowMs + TIMEOUT_MS
        val failure = "No matching story state after ${items.size} rows within ${TIMEOUT_MS}ms"
        while (!reached(session.state.value)) {
            assertTrue(time.nowMs < deadline, failure)
            time.advance(STEP_MS)
        }
    }

    fun reveal(count: Int) = until { items.count { it is Item.Bubble } >= count }

    fun mount(
        viewport: ChatViewport = ChatViewport(),
        dark: Boolean = false,
        reduced: Boolean = false,
        anchors: EvidenceAnchors? = null,
        inspect: (ComposeView, InstalledChat) -> Unit,
    ) {
        val title = fixture.title
        val route =
            AppRoute(
                fixture.cast.threads
                    .single()
                    .host,
                fixture.thread,
            )
        val plugin = ChatPlugins.forTitle(title).single { it.kind == "chat" }
        val picker = if (pack.pins.isEmpty()) null else ProofShotPicker(pack, session.selectors)
        val graph = InstalledChat(session, title, pack, tools = ChatTools(proof = picker))
        graph.host.use { host ->
            withConversation(viewport, {
                StudioTheme(dark = dark, reduceMotion = reduced) {
                    CompositionLocalProvider(
                        LocalTimelineObservation provides counters,
                        LocalEvidenceAnchors provides anchors,
                        LocalStudioLexicon provides host.lex,
                    ) {
                        plugin.Screen(route, host)
                    }
                }
            }) { view -> inspect(view, graph) }
        }
    }

    private companion object {
        const val NOW = 0L
        const val STEP_MS = 10L
        const val TIMEOUT_MS = 180_000L
    }
}

internal fun ComposeView.timelineNode(): SemanticsNode =
    chatNodes().single { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) && !it.boundsInRoot.isEmpty }

internal fun ComposeView.messageNode(body: String): SemanticsNode =
    chatNodes().singleOrNull { it.chatLabel()?.contains(body) == true && !it.boundsInRoot.isEmpty }
        ?: fail("Expected one '$body' in ${visibleLabels()}")

internal fun ComposeView.timelineText(label: String): SemanticsNode =
    chatNodes().single { node ->
        !node.boundsInRoot.isEmpty &&
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .any { it.text == label }
    }

private const val ALERT_SETTLE_FRAMES = 32
private const val ALERT_SWIPE_PX = 80f

private fun ComposeView.currentAlert() =
    chatNodes()
        .single { it.layoutInfo.isPlaced && it.config.contains(SemanticsProperties.LiveRegion) }
        .boundsInRoot

internal fun ComposeView.openFirstContactAfterAlert(lex: Lexicon) {
    val search = messageNode(lex.text(LexKeys.CHAT_SEARCH)).boundsInRoot
    val title = timelineText(lex.text(LexKeys.CHAT_TITLE)).boundsInRoot
    val alert = currentAlert()
    assertTrue(!alert.isEmpty && alert.top >= maxOf(search.bottom, title.bottom))
    val row = chatNodes().first { it.layoutInfo.isPlaced && it.config.contains(SemanticsActions.OnLongClick) }
    assertEquals(alert.bottom, row.boundsInRoot.top)
    val rowId = row.id
    TimelineFinger(this, search.center).lift()
    settleChat()
    val swipe = TimelineFinger(this, currentAlert().center)
    swipe.moveBy(-ALERT_SWIPE_PX)
    swipe.lift()
    settleChat(ALERT_SETTLE_FRAMES)
    val first = messageNode("Arrival")
    assertEquals(rowId, first.id)
    // Search can move the header. The same contact now occupies the banner’s old slot relative to it.
    val currentTitle = timelineText(lex.text(LexKeys.CHAT_TITLE)).boundsInRoot
    assertEquals(alert.top - title.bottom, first.boundsInRoot.top - currentTitle.bottom)
    TimelineFinger(this, first.boundsInRoot.center).lift()
}

/** Dispatch through the host so lazy scrolling, row selection and the follow policy share the same gesture. */
internal class TimelineFinger(
    private val view: ComposeView,
    private var at: Offset,
) {
    private val down = SystemClock.uptimeMillis()

    init {
        send(MotionEvent.ACTION_DOWN)
    }

    fun moveBy(dy: Float) {
        at = at.copy(y = at.y + dy)
        send(MotionEvent.ACTION_MOVE)
    }

    fun lift() = send(MotionEvent.ACTION_UP)

    private fun send(action: Int) {
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, at.x, at.y, NO_MODIFIERS)
        try {
            assertTrue(view.dispatchTouchEvent(event))
        } finally {
            event.recycle()
        }
        view.settleChat(ONE_FRAME)
    }

    private companion object {
        const val NO_MODIFIERS = 0
        const val ONE_FRAME = 1
    }
}
