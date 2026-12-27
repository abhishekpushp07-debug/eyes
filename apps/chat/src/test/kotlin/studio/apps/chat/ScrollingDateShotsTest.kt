package studio.apps.chat

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.toSize
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
class ScrollingDateShotsTest {
    private val source = MediaSessionFixture()
    private val config = ShotConfig.PhoneTall
    private val lines =
        listOf(
            "I've finished the first set of prints.",
            "The light in the courtyard turned out better than I expected.",
            READING,
            "I'll leave two boxes under the long table.",
            "The small box has the test prints.",
            "The blue one has the photographs for the exhibition.",
            "Keep them flat if you can.",
            "There's a folder for the gallery on the desk as well.",
            "I almost forgot the labels.",
            "I've put those in a separate envelope.",
            "The dates on the backs are correct.",
            "Please use the smaller frames for the portraits.",
            "And hang the river pictures together.",
            "They make more sense as a pair.",
            "The driver will be outside just after eight.",
            "He knows which entrance to use.",
            "My spare key is inside the little drawer by the front window.",
            "Leave it with the gallery when you're done.",
            "I'll meet you there after lunch.",
        )

    private fun passage(): EpisodePack {
        val actor =
            source.cast.contacts
                .single { it.kind != ContactKind.ME }
                .id
        val player =
            source.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val first = StoryInstant(source.pack.header.date, StoryClock(START_MINUTE))
        val script =
            buildList {
                add(Op.Enter(source.context))
                lines.forEachIndexed { i, line -> add(Op.Say(actor, Body.Text(line), first + i.toLong())) }
                add(Op.Say(player, Body.Text("I'll be there at eight.")))
                add(Op.Lock("End", true))
            }
        return EpisodePack(source.pack.header, script).withAssets(false, emptyList()).withHashes()
    }

    @Test
    fun aHeldDragShowsTheTopDayAboveTheNewDaySeparator() {
        lateinit var frame: Bitmap
        withThread {
            val end = dragThroughMidnight()
            frame = captureChat()
            end(MotionEvent.ACTION_CANCEL)
        }
        frame.captureInstalled("timeline-date", config)
    }

    @Test
    fun heldHeaderDateClearsHistoryWithoutMovingTheReadingLine() {
        withThread {
            val end = dragThroughMidnight()
            val history = timelineNode().boundsInRoot
            val message = messageNode(READING)
            val held = message.boundsInRoot
            assertEquals(message.size.toSize(), held.size)
            val today = placedDays().last().second.boundsInRoot
            assertTrue(held.top >= history.top && held.bottom < today.top)

            // A floating surface can hide the partial row above READING without changing any bounds.
            fun readingStrip(): Bitmap {
                val top = history.top.toInt()
                val height = held.bottom.toInt() - top
                return Bitmap.createBitmap(captureChat(), history.left.toInt(), top, history.width.toInt(), height)
            }
            val visible = readingStrip()

            fun assertReadingPosition() {
                assertEquals(history, timelineNode().boundsInRoot)
                assertEquals(held, messageNode(READING).boundsInRoot)
            }
            end(MotionEvent.ACTION_UP)
            assertDays()
            assertReadingPosition()
            repeat(FADE_FRAMES) {
                settleChat(ONE)
                assertReadingPosition()
            }
            val remaining = placedDays().single()
            assertEquals("Today", remaining.first)
            assertEquals(today, remaining.second.boundsInRoot)
            assertTrue(visible.sameAs(readingStrip()), "Held date changed the first visible lines")
        }
    }

    private fun withThread(check: ComposeView.() -> Unit) {
        val pack = passage()
        source.playing(pack).use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(ZERO)
            val notice =
                session.state.value.director.notices
                    .last()
            session.intent(Intent.Unlock(notice))
            session.intent(Intent.Focus(source.context))
            time.advanceUntilIdle()
            val items =
                session.state.value.view
                    .items(source.context)
            assertEquals(lines.size, items.size)
            val graph = InstalledChat(session, source.title, pack)
            val route =
                AppRoute(
                    source.cast.threads
                        .single()
                        .host,
                    source.thread,
                )
            val plugin = ChatPlugins.forTitle(source.title).single { it.kind == "chat" }
            val viewport = ChatViewport(config.widthDp, config.heightDp, config.fontScale)
            graph.host.use { host ->
                withConversation(viewport, {
                    StudioTheme(reduceMotion = true) { plugin.Screen(route, host) }
                }) { view ->
                    view.settleChat(FRAMES)
                    view.layoutChat()
                    view.check()
                }
            }
        }
    }

    private fun ComposeView.dragThroughMidnight(): (Int) -> Unit {
        val down = SystemClock.uptimeMillis()

        fun send(
            action: Int,
            y: Float,
        ) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, width / HALF, y, NO_MODIFIERS)
            try {
                val consumed = dispatchTouchEvent(event)
                assertTrue(consumed || action == MotionEvent.ACTION_CANCEL)
            } finally {
                event.recycle()
            }
            settleChat()
        }
        send(MotionEvent.ACTION_DOWN, START_Y)
        send(MotionEvent.ACTION_MOVE, START_Y - SLOP)
        // The inline date is partly clipped here. A floating copy would cover it.
        assertDays(timelineNode().boundsInRoot.top)
        send(MotionEvent.ACTION_MOVE, END_Y)
        layoutChat()
        // The first row has left the list. Only the floating label can supply its date.
        assertDays()
        return { send(it, END_Y) }
    }

    private fun ComposeView.assertHeldDate(
        yesterday: SemanticsNode,
        today: SemanticsNode,
    ) {
        val history = timelineNode().boundsInRoot
        val date = yesterday.boundsInRoot
        assertTrue(date.top >= ORIGIN && date.bottom <= history.top, "Header date overlaps history: $date, $history")
        assertTrue(date.left >= ORIGIN && date.right <= width)
        val separator = today.boundsInRoot
        assertTrue(!separator.isEmpty && separator.top >= history.top && separator.bottom <= history.bottom)

        val layouts = mutableListOf<TextLayoutResult>()
        assertTrue(yesterday.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
        val line = layouts.single()
        assertEquals("Yesterday", line.layoutInput.text.text)
        assertTrue(!date.isEmpty && yesterday.computeEffectiveAlpha() > CLEAR)
        assertEquals(line.size.toSize(), date.size)
        assertEquals(ONE, line.lineCount)
        assertEquals("Yesterday".length, line.getLineEnd(FIRST, visibleEnd = true))
        assertTrue(!line.isLineEllipsized(FIRST) && !line.didOverflowHeight)
        // The semantics paragraph spans the slot. Only the rendered line must fit the label.
        assertTrue(line.getLineLeft(FIRST) >= ORIGIN && line.getLineRight(FIRST) <= date.width)
        assertTrue(line.layoutInput.style.color.alpha > CLEAR)
    }

    private fun ComposeView.placedDays() =
        chatNodes()
            .filter { it.layoutInfo.isPlaced }
            .mapNotNull { node ->
                val label =
                    node.config
                        .getOrNull(SemanticsProperties.Text)
                        ?.singleOrNull()
                        ?.text
                if (label == "Yesterday" || label == "Today") label to node else null
            }.sortedBy { it.second.boundsInRoot.top }

    private fun ComposeView.assertDays(clippedAt: Float? = null) {
        val placed = placedDays()
        val dates = placed.map { (label, node) -> label to node.boundsInRoot.top }
        assertEquals(listOf("Yesterday", "Today"), dates.map { it.first })
        if (clippedAt != null) assertEquals(clippedAt, dates.first().second)
        assertTrue(dates.zipWithNext().all { (a, b) -> a.second < b.second })
        if (clippedAt == null) assertHeldDate(placed.first().second, placed.last().second)
    }

    private companion object {
        const val READING = "Can you collect them in the morning?"
        const val ONE = 1
        const val FIRST = 0
        const val ORIGIN = 0f
        const val CLEAR = 0f
        const val FADE_FRAMES = 70
        const val START_MINUTE = 1432
        const val ZERO = 0L
        const val NO_MODIFIERS = 0
        const val FRAMES = 24
        const val HALF = 2f
        const val SLOP = 32f
        const val START_Y = 610f
        const val END_Y = 480f
    }
}
