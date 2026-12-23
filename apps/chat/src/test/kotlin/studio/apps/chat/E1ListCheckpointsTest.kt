package studio.apps.chat

import studio.kernel.Graphemes
import studio.kernel.ThreadId
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal enum class ListMoment { FIRST_GROUP, SECOND_GROUP, END }

internal enum class PreviewCategory { TEXT, MEDIA, PILL }

internal data class ListObservation(
    val thread: ThreadId,
    val kind: PreviewCategory?,
    val graphemes: Int,
    val unread: Int,
)

/** Local-only expectations and observations. Never include title text, thread IDs or counts in failure logs. */
internal object E1ListCheckpointsTest {
    fun observe(
        thread: ThreadId,
        kind: PreviewCategory?,
        preview: String,
        unread: Int,
    ): ListObservation = ListObservation(thread, kind, Graphemes.count(preview), unread)

    fun compare(
        expected: Map<ListMoment, List<ListObservation>>,
        actual: Map<ListMoment, List<ListObservation>>,
    ) {
        assertEquals(ListMoment.entries.toSet(), expected.keys)
        assertEquals(expected.keys, actual.keys)
        for (moment in ListMoment.entries) {
            val golden = expected.getValue(moment)
            val observed = actual.getValue(moment)
            assertTrue(golden.isNotEmpty(), "empty checkpoint at $moment")
            assertTrue(golden.size == observed.size, "list length at $moment")
            golden.zip(observed).forEachIndexed { index, (before, now) ->
                val row = "$moment row ${index.inc()}"
                assertTrue(before.thread == now.thread, "$row order")
                assertTrue(before.kind == now.kind, "$row preview kind")
                assertTrue(before.graphemes == now.graphemes, "$row preview length")
                assertTrue(before.unread == now.unread, "$row unread")
            }
        }
    }
}
