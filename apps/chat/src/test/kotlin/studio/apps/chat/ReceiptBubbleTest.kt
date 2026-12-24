package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.Receipt
import studio.apps.chat.live.Receipts
import studio.apps.chat.timeline.BubbleInk
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.BubbleReceipts
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.BubbleStyle
import studio.apps.chat.timeline.Counters
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.ThreadTicks
import studio.apps.chat.timeline.TickLayer
import studio.apps.chat.timeline.TickStyle
import studio.apps.chat.timeline.receiptBubble
import studio.apps.chat.timeline.receiptTicks
import studio.apps.chat.timeline.rememberBubblePaths
import studio.apps.chat.timeline.rememberRowLayouts
import studio.engine.director.DirectorState
import studio.kernel.StoryInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import studio.engine.director.Receipt as SignalReceipt

// Probe pixels at mdpi, including a held row during late registration and reveal rollback.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class ReceiptBubbleTest {
    private fun sample(key: Long) = BubbleInput(key, "Sample $key", null, "09:00")

    private val sent = persistentMapOf(1 to SignalReceipt.SENT, 2 to SignalReceipt.SENT, 3 to SignalReceipt.SENT)
    private val initial = DirectorState(locked = false, revealed = 3, receipts = sent)
    private val owner = Receipts(ThreadTicks(), initial)
    private val ticks = BubbleReceipts(owner, TickStyle(Color.Gray, Color.Blue))
    private val counters = Counters()
    private var compositions = 0
    private var glyphMeasures = 0
    private lateinit var scope: CoroutineScope
    private lateinit var target: Rect

    @Test
    fun visibleAndOffscreenChangesAffectOnlyTheActiveGlyphPixels() {
        for (key in 1L..3L) owner.sent(key, StoryInstant(50))
        owner.showPreview(3)
        withConversation(content = { rows() }) { view ->
            val before = view.captureChat()
            val count = compositions
            val measured = glyphMeasures
            assertTrue(count > 0 && measured > 0 && counters.measurements.isNotEmpty())
            counters.reset()
            val updated = sent.putting(1, SignalReceipt.READ)
            val delivered = view.advance(initial.copy(receipts = updated.putting(3, SignalReceipt.DELIVERED)))
            val read = view.advance(initial.copy(receipts = updated.putting(3, SignalReceipt.READ)))
            val first = glyphChanges(before, delivered)
            val second = glyphChanges(delivered, read)
            assertEquals(Receipt.READ, owner.status(1))
            assertEquals(Receipt.READ, owner.preview.value)
            assertNull(owner.info(3)?.read)
            assertEquals(count, compositions)
            assertEquals(measured, glyphMeasures)
            assertTrue(counters.measurements.isEmpty())
            println("receipt_pixels=$first,$second outside=0 row_recompositions=0 row_remeasures=0")
        }
    }

    @Test
    fun lateRegistrationAndRewindNeverLeaveTheOldTickBehind() {
        withConversation(ChatViewport(scale = 1.5f), content = { rows() }) { view ->
            val empty = view.captureChat()
            owner.sent(3, StoryInstant(50))
            view.settleChat()
            val registered = view.captureChat()
            glyphChanges(empty, registered)
            val rewound = view.advance(initial.copy(revealed = 2))
            assertTrue(empty.sameAs(rewound))
            val resumed = view.advance(initial)
            assertTrue(registered.sameAs(resumed))
        }
    }

    @Test
    fun messagesSkinSuppressesEvenALiveOutgoingReceipt() {
        withConversation(content = {
            CompositionLocalProvider(LocalChatSkin provides Skin.forKind(ChatKind.MESSAGES)) { rows() }
        }) { view ->
            val empty = view.captureChat()
            owner.sent(3, StoryInstant(50))
            val read = view.advance(initial.copy(receipts = sent.putting(3, SignalReceipt.READ)))
            assertTrue(empty.sameAs(read))
        }
    }

    @Test
    fun retiringAnOldNodeCannotDetachAReplacementWithTheSameSequence() {
        owner.sent(3, StoryInstant(50))
        val retired = owner.observe(3)
        val current = owner.observe(3)
        owner.release(3, retired)
        owner.detach(3)
        assertNull(owner.attach(3))
        withConversation(content = {
            scope = rememberCoroutineScope()
            Row {
                receiptTicks(retired, ticks.style, true)
                receiptTicks(current, ticks.style, true)
            }
        }) { view ->
            val before = view.captureChat()
            val read = view.advance(initial.copy(receipts = sent.putting(3, SignalReceipt.READ)))
            assertEquals(0, before.getPixel(11, 3))
            assertEquals(0, read.getPixel(11, 3))
            assertNotEquals(before.getPixel(33, 3), read.getPixel(33, 3))
            owner.release(3, current)
            val empty = view.advance(initial)
            assertEquals(0, empty.getPixel(29, 3))
        }
    }

    @Test
    fun reservingTicksLeavesStyleAndTheOldConstructorIntact() {
        val input = BubbleInput(7, "Sample", null, "09:00", 5)
        assertEquals(input, input.copy(style = 5))
        val styles = mutableSetOf<Int>()
        withConversation(content = {
            val cache =
                rememberRowLayouts(360, 0, RowCacheBudget(4, 16), style = {
                    styles.add(it.style)
                    TextStyle(fontSize = (12 + it.style).sp)
                })
            val plain = cache.prepare(input)
            assertSame(plain, cache.cached(input))
            val stamped = cache.prepare(input, ticks = true)
            assertNull(cache.cached(input))
            assertSame(stamped, cache.cached(input, ticks = true))
            assertSame(plain.body, stamped.body)
            assertTrue(stamped.layout.size.width >= plain.layout.size.width + 21)
            assertEquals(5, stamped.input.style)
            cache.prepare(input.copy(style = 6))
            assertNull(cache.cached(input, ticks = true))
        }) { assertEquals(setOf(5, 6), styles) }
    }

    @Test
    fun interruptedFadesCannotSettleAnotherTransitionOrReviveTheRetiredLayer() {
        owner.sent(3, StoryInstant(50))
        val retired = owner.observe(3)
        val reference = TickLayer(Receipt.READ)
        val replacement = mutableStateOf(TickLayer(null))
        withConversation(content = {
            scope = rememberCoroutineScope()
            Row {
                receiptTicks(retired, ticks.style, true)
                receiptTicks(reference, ticks.style, true)
                receiptTicks(replacement.value, ticks.style, true)
            }
        }) { view ->
            val empty = view.captureChat().glyph(36)
            val delivery =
                scope.launch {
                    owner.update(
                        initial.copy(receipts = sent.putting(3, SignalReceipt.DELIVERED)),
                    )
                }
            view.settleChat(4)
            val read = scope.launch { owner.update(initial.copy(receipts = sent.putting(3, SignalReceipt.READ))) }
            view.settleChat(4)
            assertTrue(delivery.isCompleted && read.isActive)
            val middle = view.captureChat()
            assertFalse(middle.glyph(0).sameAs(middle.glyph(18)))
            replacement.value = owner.observe(3)
            owner.release(3, retired)
            read.cancel()
            view.settleChat(15)
            val after = view.captureChat()
            assertFalse(retired.hasReceipt)
            assertTrue(replacement.value.hasReceipt)
            assertTrue(empty.sameAs(after.glyph(0)))
            assertTrue(after.glyph(18).sameAs(after.glyph(36)))
            println("superseded_fades=1 retired_fades=1 stale_glyphs=0")
        }
    }

    private fun Bitmap.glyph(x: Int): Bitmap = Bitmap.createBitmap(this, x, 0, 18, 12)

    @Test
    fun mixedPrefetchAndGenericWarmupReuseTheReservedStampWithoutRemeasuring() {
        val rows = listOf(sample(2), sample(3))
        val outgoing = rows.last()
        withConversation(content = {
            val cache = rememberRowLayouts(360, 0, RowCacheBudget(4, 16), style = { TextStyle(fontSize = 16.sp) })
            cache.prefetch(rows) { it.key == outgoing.key }
            val first = checkNotNull(cache.cached(rows.first()))
            val last = checkNotNull(cache.cached(outgoing, ticks = true))
            assertNull(cache.cached(outgoing))
            val misses = cache.textMisses
            cache.prefetch(rows)
            cache.prefetch(rows) { it.key == outgoing.key }
            assertSame(first, cache.cached(rows.first()))
            assertSame(last, cache.cached(outgoing, ticks = true))
            assertEquals(misses, cache.textMisses)
            cache.prefetch(rows) { false }
            assertNull(cache.cached(outgoing, ticks = true))
            assertSame(last.body, checkNotNull(cache.cached(outgoing)).body)
            assertEquals(misses, cache.textMisses)
        }) { println("mixed_prefetch_rows=2 warmup_misses=0") }
    }

    @Composable
    private fun rows() {
        scope = rememberCoroutineScope()
        val ink = BubbleInk(Color.White.value.toLong(), 0, Color.Black.value.toLong(), Color.Black.value.toLong(), 0)
        val style = BubbleStyle(BubbleSpec.corners(true, true, 1f), ink, "Sample", onComposed = { compositions++ })
        val paths = rememberBubblePaths()
        val cache =
            rememberRowLayouts(360, 0, RowCacheBudget(4, 16), style = {
                glyphMeasures++
                TextStyle(fontSize = 16.sp)
            })
        Column {
            for (key in 2L..3L) {
                val input = sample(key)
                val bubble = cache.prepare(input, ticks = true)
                val layout = bubble.layout
                assertTrue(layout.meta.x + bubble.meta.size.width + 21 <= layout.size.width - 10)
                val position = Modifier.onGloballyPositioned { if (key == 3L) target = it.boundsInRoot() }
                receiptBubble(bubble, style, paths, ticks, counters.measure(key, position))
            }
        }
    }

    private fun ComposeView.advance(frame: DirectorState): Bitmap {
        scope.launch { owner.update(frame) }
        settleChat(15)
        return captureChat()
    }

    private fun glyphChanges(
        before: Bitmap,
        after: Bitmap,
    ): Int {
        val right = target.right.toInt() - 10
        val bottom = target.bottom.toInt() - 7
        var count = 0
        for (y in 0 until before.height) {
            for (x in 0 until before.width) {
                if (before.getPixel(x, y) == after.getPixel(x, y)) continue
                assertTrue(x in right - 18 until right && y in bottom - 12 until bottom)
                count++
            }
        }
        assertTrue(count > 0)
        return count
    }
}
