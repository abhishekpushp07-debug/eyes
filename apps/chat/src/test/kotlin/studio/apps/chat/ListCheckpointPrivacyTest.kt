package studio.apps.chat

import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

private const val NO_UNREAD = 0
private const val SINGLE_GRAPHEME = 1

internal class ListCheckpointPrivacyTest {
    private val marker = "private-marker"
    private val first = E1ListCheckpointsTest.observe(ThreadId(marker), PreviewCategory.TEXT, "a\u0301", NO_UNREAD)
    private val second = first.copy(thread = ThreadId("other"))
    private val golden = ListMoment.entries.associateWith { listOf(first, second) }

    @Test
    fun comparisonsCountGraphemesAndCheckAllThreeMoments() {
        assertEquals(SINGLE_GRAPHEME, first.graphemes)
        E1ListCheckpointsTest.compare(golden, golden)
        for (missing in ListMoment.entries) {
            assertFailsWith<AssertionError> { E1ListCheckpointsTest.compare(golden, golden - missing) }
        }
    }

    @Test
    fun mismatchesNeverPrintTheObservedRows() {
        val alternatives =
            listOf(
                listOf(second, first),
                listOf(first),
                listOf(first.copy(kind = PreviewCategory.PILL), second),
                listOf(first.copy(graphemes = first.graphemes.inc()), second),
                listOf(first.copy(unread = first.unread.inc()), second),
            )
        for (rows in alternatives) {
            val actual = golden + (ListMoment.SECOND_GROUP to rows)
            val error = assertFailsWith<AssertionError> { E1ListCheckpointsTest.compare(golden, actual) }
            assertFalse(error.message.orEmpty().contains(marker))
        }
    }
}
