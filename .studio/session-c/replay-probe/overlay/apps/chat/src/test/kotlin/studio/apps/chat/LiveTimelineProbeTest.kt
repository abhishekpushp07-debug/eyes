package studio.apps.chat

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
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
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.RowLayouts
import studio.apps.chat.timeline.ThreadTicks
import studio.apps.chat.timeline.TickStyle
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.TypingStyle
import studio.apps.chat.timeline.conversationBubble
import studio.apps.chat.timeline.conversationTimeline
import studio.apps.chat.timeline.receiptTicks
import studio.apps.chat.timeline.rememberBubblePaths
import studio.apps.chat.timeline.rememberRowLayouts
import studio.apps.chat.timeline.rememberTimelineState
import studio.apps.chat.timeline.typingRow
import studio.engine.FirstRight
import studio.engine.forTitle
import studio.engine.referenceId
import studio.engine.vm.Block
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ir.Body
import studio.testkit.EngineDriver
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

// Fixed diagnostic geometry, typography, and frame counts. Only aggregate observations leave this class.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class LiveTimelineProbeTest {
    private val counters = Counters()
    private val ticks = ThreadTicks()
    private val items = mutableStateOf(emptyList<BubbleInput>())
    private val typing = BubbleInput(-1, "", null, "")
    private val textColor = Color.Black.value.toLong()
    private val ink = BubbleInk(Color.White.value.toLong(), textColor, textColor, textColor, textColor)
    private val style = BubbleStyle(BubbleSpec.corners(true, true, 1f), ink, "Message")
    private val dotStyle = TypingStyle(PillStyle(Color.White, TextStyle.Default), Color.Black, "Typing")
    private val receipt = TickStyle(Color.Gray, Color.Blue)
    private val observations = mutableListOf<String>()
    private var state: LazyListState? = null
    private var scope: CoroutineScope? = null
    private var cache: RowLayouts<TextLayoutResult>? = null

    private fun runEpisode(): World {
        val reference = ReplayReference.load()
        val driver = EngineDriver.forTitle(referenceId)
        driver.start(1)
        repeat(reference.size) {
            val input = checkNotNull(FirstRight(driver.fixture, driver.step))
            driver.apply(input)
            reference.verifyWorld(driver.world)
        }
        check(driver.block == Block.Ended)
        observations += "rechecked_prefixes=${reference.size}"
        return driver.world
    }

    // Choose the longest delivered text history ending in a real outgoing bubble.
    private fun rows(world: World): List<BubbleInput> =
        world.threads.values
            .map { thread ->
                val bubbles = thread.items.filterIsInstance<Item.Bubble>().filter { it.body is Body.Text }
                bubbles.take(bubbles.indexOfLast { it.from == world.player } + 1)
            }.maxBy { it.size }
            .map { item ->
                val direction = if (item.from == world.player) 1 else 0
                BubbleInput(
                    item.seq.toLong(),
                    (item.body as Body.Text).text,
                    null,
                    item.at
                        ?.clock
                        ?.format()
                        .orEmpty(),
                    direction,
                )
            }

    private fun timeline() = Timeline(items.value, { it.key }, { if (it == typing) RowKind.TYPING else RowKind.BUBBLE })

    @Composable
    private fun content() {
        val rows = timeline()
        val list = rememberTimelineState(rows, null)
        state = list
        scope = rememberCoroutineScope()
        val layouts = rememberRowLayouts(360, 0L, RowCacheBudget(40, 256), style = { TextStyle(fontSize = 16.sp) })
        if (cache !== layouts) {
            cache = layouts
            layouts.prefetch(items.value.asReversed().take(21))
        }
        val paths = rememberBubblePaths()
        conversationTimeline(rows, list) { item ->
            countedRow(item) {
                conversationBubble(checkNotNull(layouts.cached(item)), style, paths)
                if (item.style == 1) {
                    DisposableEffect(item.key) { onDispose { ticks.detach(item.key) } }
                    receiptTicks(ticks.attach(item.key, Receipt.SENT), receipt, true)
                }
            }
        }
    }

    @Composable
    private fun countedRow(
        item: BubbleInput,
        bubble: @Composable () -> Unit,
    ) {
        counters.observe(item.key)
        Row(counters.measure(item.key, Modifier.fillMaxWidth().heightIn(min = 48.dp))) {
            if (item == typing) typingRow(null, dotStyle) else bubble()
        }
    }

    private fun visible() = checkNotNull(state).layoutInfo.visibleItemsInfo

    private fun capture(name: String) {
        val rows = timeline()
        val layouts = checkNotNull(cache)
        val indices = visible().map { it.index }
        val window =
            rows.window(indices.min()..indices.max(), 288) { index ->
                val item = rows[index]
                if (item == typing) 48 else maxOf(48, checkNotNull(layouts.cached(item)).layout.size.height)
            }
        val allowed = window.mapTo(mutableSetOf(), rows::key)
        val outside = counters.measurements.count { it !in allowed }
        observations += "${name}_visible=${indices.size}"
        observations += "${name}_composed=${counters.compositions.size}"
        observations += "${name}_measured=${counters.measurements.size}"
        observations += "${name}_measured_outside=$outside"
        check(outside == 0 && counters.compositions.all { it in allowed })
        counters.reset()
    }

    @Test
    fun realDeliveredTextUsesBoundedTimeline() {
        val all = rows(runEpisode())
        check(all.size >= 12 && all.last().style == 1)
        observations += "sample_rows=${all.size}"
        items.value = all.dropLast(1)
        withConversation(ChatViewport(360, 288), content = { content() }) { view ->
            check(counters.compositions.isNotEmpty())
            capture("initial")
            append(view, all)
            readReceipt(view, all.last())
            typingProbe(view, all)
            scroll(view)
            val layouts = checkNotNull(cache)
            observations += "glyph_hits=${layouts.textHits}"
            observations += "glyph_lookups=${layouts.textHits + layouts.textMisses}"
            observations += "retained_rows=${layouts.retainedRows}"
        }
        val report = File("build/reports/live07/timeline.txt")
        checkNotNull(report.parentFile).mkdirs()
        report.writeText(observations.joinToString("\n", postfix = "\n"))
    }

    private fun append(
        view: ComposeView,
        all: List<BubbleInput>,
    ) {
        val newest = all.last()
        checkNotNull(cache).prepare(newest)
        items.value = all
        view.layoutChat()
        check(visible().any { it.key == newest.key })
        check(counters.compositions.count { it == newest.key } == 1)
        check(
            counters.compositions.size <= 2 &&
                counters.compositions.all { it in all.takeLast(2).map { row -> row.key } },
        )
        capture("append")
    }

    private fun readReceipt(
        view: ComposeView,
        newest: BubbleInput,
    ) {
        val update = checkNotNull(scope).launch { ticks.changed(newest.key, Receipt.READ) }
        view.settleChat(15)
        check(update.isCompleted && !update.isCancelled)
        check(counters.compositions.isEmpty() && counters.measurements.isEmpty())
        capture("receipt")
    }

    private fun typingProbe(
        view: ComposeView,
        all: List<BubbleInput>,
    ) {
        items.value += typing
        view.layoutChat()
        check(counters.compositions == listOf(typing.key))
        capture("typing")
        items.value = all
        view.layoutChat()
        counters.reset()
    }

    private fun scroll(view: ComposeView) {
        val list = checkNotNull(state)
        val before = visible().map { it.key }.toSet()
        var moved = 0f
        checkNotNull(scope).launch { moved = list.scrollBy(288f) }
        view.layoutChat()
        check(moved == 288f)
        check(visible().any { it.key !in before })
        assertTrue(counters.compositions.none { it in before })
        assertTrue(counters.compositions.distinct().size == counters.compositions.size)
        capture("scroll")
    }
}
