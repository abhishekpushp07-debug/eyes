package studio.apps.chat

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.Receipt
import studio.apps.chat.timeline.BubbleInk
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.BubbleStyle
import studio.apps.chat.timeline.Counters
import studio.apps.chat.timeline.LocalTimelineObservation
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.RowLayouts
import studio.apps.chat.timeline.ThreadTicks
import studio.apps.chat.timeline.TickStyle
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.TypingStyle
import studio.apps.chat.timeline.conversationBubble
import studio.apps.chat.timeline.conversationBudget
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.receiptTicks
import studio.apps.chat.timeline.rememberBubblePaths
import studio.apps.chat.timeline.rememberRowLayouts
import studio.apps.chat.timeline.rememberTimelineState
import studio.apps.chat.timeline.typingRow
import java.util.logging.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Synthetic thread length, viewport and hit floor are the phase's measured test inputs.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class TimelinePerfTest {
    private val missing = "Row missing from the prefetched window"
    private val counters = Counters()
    private val ticks = ThreadTicks()
    private val log = Logger.getLogger("TimelinePerf")
    private val items = mutableStateOf(List(2000) { row(it + 1) })
    private val typing = BubbleInput(-1, "", null, "")
    private val textColor = Color.Black.value.toLong()
    private val ink = BubbleInk(Color.White.value.toLong(), textColor, textColor, textColor, textColor)
    private val style = BubbleStyle(BubbleSpec.corners(true, true, 1f), ink, "Synthetic")
    private val dotStyle = TypingStyle(PillStyle(Color.White, TextStyle.Default), Color.Black, "Typing")
    private val receipt = TickStyle(Color.Gray, Color.Blue)
    private var state: LazyListState? = null
    private var scope: CoroutineScope? = null
    private var cache: RowLayouts<TextLayoutResult>? = null

    private fun row(id: Int) = BubbleInput(id.toLong(), "Line ${id % 120}", null, ":${id % 60}")

    @Composable
    private fun content() {
        val rows = Timeline(items.value, { it.key }, { if (it == typing) RowKind.TYPING else RowKind.BUBBLE })
        val list = rememberTimelineState(rows, null)
        state = list
        scope = rememberCoroutineScope()
        val layouts = rememberRowLayouts(360, 0L, conversationBudget, style = { TextStyle(fontSize = 16.sp) })
        if (cache !== layouts) {
            cache = layouts
            prefetch(0)
        }
        val paths = rememberBubblePaths()
        CompositionLocalProvider(LocalTimelineObservation provides counters) {
            conversationTimeline(rows, list) { item ->
                countedRow(item) {
                    val prepared = checkNotNull(layouts.cached(item)) { missing }
                    conversationBubble(prepared, style, paths)
                    DisposableEffect(item.key) { onDispose { ticks.detach(item.key) } }
                    receiptTicks(remember(item.key) { ticks.replace(item.key, Receipt.SENT) }, receipt, true)
                }
            }
        }
    }

    @Composable
    private fun countedRow(
        item: BubbleInput,
        bubble: @Composable () -> Unit,
    ) {
        Row(Modifier.fillMaxWidth().height(64.dp)) {
            if (item == typing) typingRow(null, dotStyle) else bubble()
        }
    }

    private fun prefetch(start: Int) {
        val list = items.value.asReversed()
        val range = list.subList(maxOf(0, start - 10), minOf(start + 20, list.size))
        checkNotNull(cache).prefetch(range)
    }

    @Test
    fun appendReceiptAndTypingHaveLocalEffects() {
        withConversation(content = { content() }) { view ->
            assertTrue(counters.compositions.isNotEmpty())
            counters.reset()
            val next = row(2001)
            checkNotNull(cache).prepare(next)
            items.value += next
            view.layoutChat()
            log.info("append composed=${counters.compositions.size}, measured=${counters.measurements.size}")
            assertEquals(1, counters.compositions.count { it == next.key })
            assertTrue(counters.compositions.size <= 2, "Unexpected append keys ${counters.compositions}")
            assertTrue(counters.compositions.all { it == 2000L || it == 2001L })
            assertTrue(counters.measurements.all { it in 1982L..2001L })
            counters.reset()
            checkNotNull(scope).launch { ticks.changed(2001, Receipt.READ) }
            view.settleChat(15)
            log.info("receipt composed=${counters.compositions.size}")
            assertTrue(counters.compositions.isEmpty())
            assertTrue(counters.measurements.isEmpty())
            items.value += typing
            view.layoutChat()
            log.info("typing composed=${counters.compositions.size}")
            assertEquals(listOf(typing.key), counters.compositions.toList())
            assertTrue(counters.measurements.all { it == typing.key || it in 1983L..2001L })
        }
    }

    @Test
    fun viewportReplayDoesNotMeasureOutsideTheWindow() {
        withConversation(content = { content() }) { view ->
            val previous = counters.compositions.toMutableSet()
            var measured = 0
            var composed = 0
            for (first in 10..1990 step 10) {
                val window = scroll(view, first)
                val entered = window - previous
                assertTrue(counters.compositions.all { it in entered }, "Unexpected compositions at $first")
                assertTrue(counters.measurements.all { it in window }, "Outside measurements at $first")
                composed += counters.compositions.size
                measured += counters.measurements.size
                previous.retainAll(window)
                previous.addAll(counters.compositions)
            }
            val layouts = checkNotNull(cache)
            val total = layouts.textHits + layouts.textMisses
            val ratio = layouts.textHits.toDouble() / total
            log.info("scroll composed=$composed, measured=$measured, glyphHits=${layouts.textHits}/$total")
            assertTrue(composed >= 1980)
            assertTrue(ratio >= 0.95)
        }
    }

    private fun scroll(
        view: ComposeView,
        first: Int,
    ): Set<Long> {
        counters.reset()
        prefetch(first)
        checkNotNull(state).requestScrollToItem(first)
        view.layoutChat()
        assertEquals(first, checkNotNull(state).firstVisibleItemIndex)
        return (maxOf(1L, 1981L - first)..minOf(2000L, 2010L - first)).toSet()
    }
}
