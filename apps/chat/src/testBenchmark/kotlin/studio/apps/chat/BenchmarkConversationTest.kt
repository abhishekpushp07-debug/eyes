package studio.apps.chat

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.RowKind
import studio.apps.chat.timeline.TimelineBuild
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Device trace population and the initial middle anchor.
class BenchmarkConversationTest {
    @Test
    fun benchmarkUsesReleaseCountersAndTwoThousandMixedRows() {
        assertFalse(TimelineBuild.COUNTERS)
        val rows = scrollSamples()
        val indices = 0 until rows.size
        assertEquals(2_000, rows.size)
        assertEquals(1_000L, rows.key(1_000))
        assertEquals(2_000, indices.mapTo(mutableSetOf(), rows::key).size)
        assertEquals(setOf(RowKind.PILL, RowKind.BUBBLE, RowKind.MEDIA), indices.mapTo(mutableSetOf(), rows::kind))
        assertTrue(indices.any { rows[it].input.body.startsWith("🙂") })
        assertTrue(indices.map { rows[it].input.body.length }.distinct().size >= 5)
    }

    @Test
    fun macrobenchmarkCanFindAndScrollTheListInBothDirections() {
        withConversation(content = { BenchmarkConversation() }) { view ->
            val list =
                view.chatNodes().single {
                    it.config.getOrNull(SemanticsProperties.TestTag)?.endsWith(":id/chat_timeline") == true
                }
            val range = list.config[SemanticsProperties.VerticalScrollAxisRange]
            val initial = range.value()
            assertTrue(list.config.contains(SemanticsActions.ScrollBy))
            assertTrue(initial > 0f)
            assertTrue(initial < range.maxValue())

            val scrollTo = checkNotNull(list.config[SemanticsActions.ScrollToIndex].action)
            assertTrue(scrollTo(999))
            view.settleChat()
            assertTrue(range.value() < initial)
            assertTrue(scrollTo(1_001))
            view.settleChat()
            assertTrue(range.value() > initial)
            assertTrue(scrollTo(1_000))
            view.settleChat()
            assertEquals(initial, range.value())
        }
    }
}
