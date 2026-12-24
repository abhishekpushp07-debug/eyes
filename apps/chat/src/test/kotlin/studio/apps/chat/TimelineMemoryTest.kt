package studio.apps.chat

import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.RowLayouts
import studio.apps.chat.timeline.Timeline
import studio.apps.chat.timeline.rememberRowLayouts
import java.lang.management.ManagementFactory
import java.lang.ref.Reference
import java.util.logging.Logger
import javax.management.ObjectName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

// Measure retained JVM heap with real shaped text. This excludes native graphics and the upstream engine.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class TimelineMemoryTest {
    private val log = Logger.getLogger("TimelineMemory")
    private val budget = RowCacheBudget(36, 128)

    @Test
    fun reverseViewAndFullMeasuredCachesStayUnderSixMegabytes() {
        var observed: RowLayouts<TextLayoutResult>? = null
        withConversation(content = {
            observed = rememberRowLayouts(360, 0, budget, style = { TextStyle(fontSize = 16.sp) })
        }) {
            val cache = checkNotNull(observed)
            // Warm class loading and font resolution. Record every subsequent paired sample.
            sample(cache)
            val deltas = List(5) { sample(cache) }
            val median = deltas.sorted()[2]
            val largest = deltas.max()
            log.info("synthetic_rows=2000 heap_bytes=$deltas median=$median")
            assertTrue(median > 0, "Inconclusive JVM samples: $deltas")
            assertTrue(largest <= 6_000_000, "Retained $largest bytes. " + topClassesIfExceeded(largest))
        }
    }

    private fun sample(cache: RowLayouts<TextLayoutResult>): Long {
        val other =
            studio.apps.chat.timeline
                .LayoutWindow(361, 1f, 1f, 0)
        cache.resize(other)
        cache.resize(other.copy(width = 360))
        assertEquals(0, cache.retainedRows)
        val baseline = heap()
        val items = List(2000) { row(it) }
        val rows = Timeline(items, { it.key }, { RowKind.BUBBLE })
        cache.prefetch(items.takeLast(150))
        val retained = heap() - baseline
        assertSame(items.last(), rows[0])
        assertEquals(budget.rows, cache.retainedRows)
        assertEquals(budget.texts, cache.retainedTexts)
        Reference.reachabilityFence(rows)
        Reference.reachabilityFence(cache)
        return retained
    }

    private fun row(id: Int) = BubbleInput(id.toLong(), "A sample with varied words $id", "Guest", ":${id % 60}")

    private fun heap(): Long {
        val runtime = Runtime.getRuntime()
        repeat(3) { runtime.gc() }
        return runtime.totalMemory() - runtime.freeMemory()
    }

    private fun topClassesIfExceeded(bytes: Long): String {
        if (bytes <= 6_000_000) return ""
        val server = ManagementFactory.getPlatformMBeanServer()
        val histogram =
            server.invoke(
                ObjectName("com.sun.management:type=DiagnosticCommand"),
                "gcClassHistogram",
                arrayOf(emptyArray<String>()),
                arrayOf("[Ljava.lang.String;"),
            )
        return histogram
            .toString()
            .lineSequence()
            .drop(2)
            .take(3)
            .joinToString()
    }
}
