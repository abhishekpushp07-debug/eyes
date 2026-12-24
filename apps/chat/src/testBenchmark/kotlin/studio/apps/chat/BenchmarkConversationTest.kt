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
            assertTrue(list.config.contains(SemanticsActions.ScrollBy))
            assertTrue(range.value() > 0f)
            assertTrue(range.value() < range.maxValue())
        }
    }
}
