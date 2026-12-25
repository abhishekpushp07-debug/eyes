package studio.apps.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.Counters
import studio.apps.chat.timeline.LocalTimelineObservation
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.shell.HistoryPlace
import studio.ui.phone.shell.LocalHistoryPlace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MessengerTimelineTest {
    private val fixture = MediaSessionFixture()
    private val thread = fixture.cast.threads.single()
    private val sender =
        fixture.cast.contacts
            .single { it.kind == ContactKind.PERSON }
            .id
    private val player =
        fixture.cast.contacts
            .single { it.kind == ContactKind.ME }
            .id
    private val lines = List(HISTORY) { Op.Say(sender, Body.Text("Line $it")) }
    private val response = Op.Say(sender, Body.Text("A reply with enough text to fill several lines. ".repeat(PAIR)))
    private val tail = listOf(response, Op.Say(player, Body.Text("Continue")), Op.Lock("End", true))
    private val counters = Counters()
    private val place = HistoryPlace()

    @Test
    fun typingAndItsReplacementMoveOlderMessagesAcrossFrames() =
        conversation { time, view ->
            val start = view.anchor()
            time.until { fixture.context in it.director.typing }
            val dots = view.glide(start)
            assertTrue(counters.compositions.none { it > START })
            counters.reset()
            time.until { it.view.items(fixture.context).size > HISTORY }
            view.glide(dots)
            verifyAppend(time)
        }

    @Test
    fun aMessageBetweenFramesGlidesWithoutRecomposingTheWindow() =
        conversation { time, view ->
            val start = view.anchor()
            time.until { it.view.items(fixture.context).size > HISTORY }
            view.glide(start)
            verifyAppend(time)
        }

    @Test
    fun aDifferentSenderComposesOnlyTheNewRow() =
        conversation(sent = true) { time, view ->
            val start = view.anchor()
            time.until { it.view.items(fixture.context).size > HISTORY }
            view.glide(start)
            val row =
                time.director.state.value.view
                    .items(fixture.context)
                    .last()
            assertEquals(listOf(row.seq.toLong()), counters.compositions.filter { it > START })
        }

    @Test
    fun typingGlidesBeforeTheThreadCanScroll() =
        conversation(count = PAIR) { time, view ->
            val start = view.anchor()
            time.until { fixture.context in it.director.typing }
            val dots = view.glide(start)
            time.until { it.view.items(fixture.context).size > PAIR }
            view.glide(dots)
            verifyAppend(time)
        }

    @Test
    fun readingOlderMessagesIsReportedUntilTheReturnToTheNewest() {
        conversation { _, view ->
            assertFalse(place.reading)
            view.scroll(HISTORY_PX)
            assertTrue(place.reading)
            view.scroll(-HISTORY_PX)
            assertFalse(place.reading)
            view.scroll(HISTORY_PX)
        }
        assertFalse(place.reading, "A closed conversation still counts as read")
    }

    private fun ComposeView.scroll(pixels: Float) {
        val list = chatNodes().single { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }
        assertTrue(list.config[SemanticsActions.ScrollBy].action?.invoke(START.toFloat(), pixels) == true)
        settleChat(FRAMES)
    }

    private fun verifyAppend(time: MediaSession) {
        val rows =
            time.director.state.value.view
                .items(fixture.context)
        val key = rows.last().seq.toLong()
        val previous = rows[rows.size - PAIR].seq.toLong()
        val composed = counters.compositions.filter { it > START }
        assertEquals(ONE, composed.count { it == key }, composed.toString())
        // A second line by the same person also changes the preceding bubble's tail.
        assertTrue(composed.size <= PAIR && composed.all { it == key || it == previous }, composed.toString())
    }

    private fun ComposeView.anchor(): Float =
        chatNodes().single { it.chatLabel()?.contains("Line ${HISTORY - PAIR}") == true }.boundsInRoot.top

    private fun ComposeView.glide(start: Float): Float {
        val positions =
            List(FRAMES) {
                settleChat(ONE)
                anchor()
            }
        val end = positions.last()
        assertEquals(start, positions.first(), positions.toString())
        assertTrue(end < start, positions.toString())
        assertTrue(positions.distinct().size >= MIN_POSITIONS, positions.toString())
        assertTrue(positions.zipWithNext().all { (a, b) -> a >= b }, positions.toString())
        val list = chatNodes().single { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }
        assertEquals(BOTTOM, list.config[SemanticsProperties.VerticalScrollAxisRange].value())
        return end
    }

    private fun conversation(
        sent: Boolean = false,
        count: Int = HISTORY,
        check: (MediaSession, ComposeView) -> Unit,
    ) {
        val history = if (sent) lines.dropLast(ONE) + Op.Say(player, Body.Text("Sent")) else lines
        val pack = EpisodePack(fixture.pack.header, listOf(Op.Enter(fixture.context)) + history.takeLast(count) + tail)
        fixture.playing(pack).use { time ->
            val session = time.director
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(fixture.context))
            if (sent) {
                time.until { it.director.ready != null }
                session.intent(Intent.Play(Input.Send))
            }
            time.until { it.view.items(fixture.context).size == count }
            val frame = session.state.value
            val last = frame.view.items(fixture.context).last()
            session.intent(Intent.Read(thread.id, last.seq, frame.playback))
            time.advance(START)
            val graph = InstalledChat(session, fixture.title, pack)
            val plugin = ChatPlugins.forTitle(fixture.title).single { it.kind == "chat" }
            val route = AppRoute(thread.host, thread.id)
            graph.host.use {
                withConversation(content = {
                    StudioTheme(reduceMotion = false) {
                        CompositionLocalProvider(
                            LocalTimelineObservation provides counters,
                            LocalHistoryPlace provides place,
                        ) {
                            plugin.Screen(route, graph.host)
                        }
                    }
                }) { view ->
                    assertTrue(counters.compositions.size >= minOf(WINDOW, count))
                    counters.reset()
                    check(time, view)
                }
            }
        }
    }

    private fun MediaSession.until(reached: (SessionState) -> Boolean) {
        val deadline = nowMs + TIMEOUT_MS
        while (!reached(director.state.value)) {
            check(nowMs < deadline)
            advance(STEP_MS)
        }
    }

    private companion object {
        const val HISTORY = 24
        const val WINDOW = 6
        const val START = 0L
        const val BOTTOM = 0f
        const val ONE = 1
        const val PAIR = 2
        const val FRAMES = 30
        const val HISTORY_PX = 400f
        const val MIN_POSITIONS = 5
        const val TIMEOUT_MS = 120_000L
        const val STEP_MS = 10L
    }
}
