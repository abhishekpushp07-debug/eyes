package studio.apps.chat

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.ListMotion
import studio.apps.chat.list.LocalBadgeEffect
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.ThreadCell
import studio.apps.chat.list.threadList
import studio.apps.chat.list.threadRow
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Lexicons
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.kit.tokens.MotionTokens
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ListMotionShotsTest {
    @Test
    fun risingAndFirstAppearanceSettleInBothModes() {
        for (reduced in listOf(false, true)) {
            val motion = ListMotion(if (reduced) MotionTokens.Reduced else MotionTokens.Default, Color.White)
            val cells = List(5) { cell(it) }
            val order = mutableStateOf(cells.dropLast(1))
            val style = sampleStyle()
            val actions = RowActions({})
            val scroll = LazyListState()
            withConversation(content = {
                CompositionLocalProvider(LocalBadgeEffect provides { count -> motion.badge(count) }) {
                    threadList(order, scroll, movement = motion.movement) { row, typing, placement ->
                        val new = row.label.id == cells.last().id
                        threadRow(row, typing, style, actions, placement.then(motion.appear(new)))
                    }
                }
            }) { view ->
                order.value = listOf(cells[3]) + cells.take(3)
                repeat(12) {
                    view.settleChat(1)
                    view.assertSeparatePortraits()
                }
                view.settleChat(18)
                assertEquals(
                    cells[3].id.value,
                    scroll.layoutInfo.visibleItemsInfo
                        .first()
                        .key,
                )
                val names = view.chatNodes().mapNotNull { it.chatLabel()?.substringBefore(',') }
                assertEquals(listOf("Contact 3", "Contact 0", "Contact 1", "Contact 2"), names)
                order.value = order.value + cells.last()
                view.settleChat(16)
                assertTrue(view.chatNodes().any { it.chatLabel()?.startsWith("Contact 4") == true })
            }
        }
    }

    @Test
    fun aPressBelowTheExpandingRowCannotTurnIntoATap() {
        val motion = ListMotion(MotionTokens.Default, Color.White)
        val earlier = cell(0)
        val arrival = cell(1)
        val order = mutableStateOf(listOf(earlier))
        val scroll = LazyListState()
        val style = sampleStyle()
        val opened = mutableListOf<ThreadId>()
        val actions = RowActions(opened::add)
        withConversation(content = {
            threadList(order, scroll, movement = motion.movement) { row, typing, placement ->
                val entry = motion.appear(row.label.id == arrival.id)
                threadRow(row, typing, style, actions, placement.then(entry))
            }
        }) { view ->
            order.value += arrival
            view.settleChat(6)
            val slot = scroll.layoutInfo.visibleItemsInfo.last()
            assertEquals(arrival.id.value, slot.key)
            val point = Offset(view.width / 2f, slot.offset + slot.size * 0.9f)
            val finger = TimelineFinger(view, point)
            view.settleChat(12)
            finger.lift()
            assertTrue(opened.isEmpty())
            TimelineFinger(view, point).lift()
            assertEquals(listOf(arrival.id), opened)
        }
    }

    @Test
    fun placementAndEntryProduceTheExpectedMotionStrips() {
        val strip = Bitmap.createBitmap(STRIP_WIDTH, STRIP_HEIGHT, Bitmap.Config.ARGB_8888)
        try {
            for ((index, reduced) in listOf(false, true).withIndex()) {
                motionRows(strip, index * STRIPS_PER_MODE, reduced)
            }
            Shot.capture("chat-list-motion", ShotConfig(STRIP_WIDTH, STRIP_HEIGHT)) {
                Image(strip.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
            }
        } finally {
            strip.recycle()
        }
    }

    private fun motionRows(
        strip: Bitmap,
        start: Int,
        reduced: Boolean,
    ) {
        val cells = List(5) { cell(it) }
        val order = mutableStateOf(cells.dropLast(1))
        val cast = Cast(emptyList())
        val scroll = LazyListState()
        val actions = RowActions({})
        withConversation(ChatViewport(FRAME_WIDTH, FRAME_HEIGHT), content = {
            StudioTheme(reduceMotion = reduced) {
                val style = rememberChatStyle(cast, Lexicons.defaults)
                Box(Modifier.fillMaxSize().background(Studio.colors.surface0)) {
                    threadList(order, scroll, movement = style.motion.movement) { row, typing, placement ->
                        val appear = style.motion.appear(row.label.id == cells.last().id)
                        threadRow(row, typing, style.row, actions, placement.then(appear))
                    }
                }
            }
        }) { view ->
            view.recordStrip(strip, start, expectMotion = !reduced) { order.value = listOf(cells[3]) + cells.take(3) }
            view.recordStrip(strip, start.inc(), expectMotion = true) { order.value += cells.last() }
        }
    }

    private fun ComposeView.recordStrip(
        strip: Bitmap,
        row: Int,
        expectMotion: Boolean,
        change: () -> Unit,
    ) {
        val frames = mutableListOf(captureChat())
        try {
            change()
            repeat(SAMPLES - 1) {
                settleChat(FRAME_STEP)
                chatNodes()
                frames.add(captureChat())
            }
            val first = frames.first()
            val last = frames.last()
            assertTrue(!first.sameAs(last), "The changed list must paint differently")
            val samples = frames.subList(2, frames.lastIndex)
            val moving = samples.any { !it.sameAs(first) && !it.sameAs(last) }
            assertEquals(expectMotion, moving, "Only animated changes have intermediate painted frames")
            val canvas = Canvas(strip)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            frames.forEachIndexed { index, frame ->
                val x = index * TILE_WIDTH
                val y = row * TILE_HEIGHT
                canvas.drawBitmap(frame, null, Rect(x, y, x + TILE_WIDTH, y + TILE_HEIGHT), paint)
            }
        } finally {
            frames.forEach(Bitmap::recycle)
        }
    }

    private fun ComposeView.assertSeparatePortraits() {
        val frame = captureChat()
        // At x=30 the avatar crosses at most its diameter. Two transparent rows form a longer run.
        var height = 0
        for (y in 0 until frame.height) {
            val color = frame.getPixel(30, y)
            height = if (color != 0 && color != Color.White.toArgb()) height + 1 else 0
            assertTrue(height <= 48, "two portraits overlap during a rise")
        }
        frame.recycle()
    }

    private fun cell(index: Int): ThreadCell {
        val row = sampleRow(index)
        return ThreadCell(row.label.id, mutableStateOf(row), mutableStateOf(false))
    }

    private companion object {
        const val FRAME_WIDTH = 360
        const val FRAME_HEIGHT = 420
        const val TILE_WIDTH = FRAME_WIDTH / 2
        const val TILE_HEIGHT = FRAME_HEIGHT / 2
        const val SAMPLES = 11
        const val FRAME_STEP = 3
        const val STRIPS_PER_MODE = 2
        const val STRIP_WIDTH = TILE_WIDTH * SAMPLES
        const val STRIP_HEIGHT = TILE_HEIGHT * STRIPS_PER_MODE * 2
    }
}
