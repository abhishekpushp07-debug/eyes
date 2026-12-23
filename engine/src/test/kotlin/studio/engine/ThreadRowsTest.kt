package studio.engine

import studio.engine.query.ListPreviewKind
import studio.engine.query.ListReceipt
import studio.engine.query.RevealedActivity
import studio.engine.query.ThreadPreview
import studio.engine.query.ThreadRows
import studio.engine.query.ThreadSelection
import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
class ThreadRowsTest {
    private val now = StoryInstant(1_600L)

    private fun state(
        id: String,
        items: List<RevealedActivity>,
        existing: Boolean = false,
    ): ThreadSelection {
        val definition = ThreadDef(ThreadId(id), id, ThreadKind.CHAT, id, AppId("app"), preexisting = existing)
        return ThreadSelection(definition, null, items, 0L)
    }

    @Test
    fun twentyInterleavedRevealsOrderVisibleRowsAndRetainEmptyManifestOrder() {
        val items =
            (1L..20L).map { seq ->
                val text = ThreadPreview(ListPreviewKind.TEXT, "Line\n$seq")
                RevealedActivity(seq, now, text, true)
            }
        val first = state("one", items.filter { it.seq % 2L == 1L })
        val next = state("two", items.filter { it.seq % 2L == 0L })
        val empty = listOf(state("old", emptyList(), true), state("last", emptyList(), true))
        val hidden = state("hidden", emptyList())
        val rows = ThreadRows.project(empty + first + hidden + next, now)
        assertEquals(listOf("two", "one", "old", "last"), rows.map { it.id.value })
        assertEquals(listOf("Line 20", "Line 19", null, null), rows.map { it.activity.preview?.text })
        assertEquals(listOf(10, 10, 0, 0), rows.map { it.activity.unread })
        assertEquals("02:40", rows.first().activity.time)
        val typing = ThreadRows.project(empty + first.copy(typing = true) + hidden + next, now)
        assertEquals(listOf(false, true, false, false), typing.map { it.activity.typing })
        assertEquals(rows.first(), typing.first())
    }

    @Test
    fun omittedActionsKeepTheLastDisplayablePreview() {
        val media = ThreadPreview(ListPreviewKind.MEDIA, "Photo", playerReceipt = ListReceipt.READ)
        val earlier = StoryInstant(1_400L)
        val before = RevealedActivity(8L, earlier, media, false)
        val action = RevealedActivity(9L, earlier, null, false)
        val row = state("one", listOf(before, action))
        val display = ThreadRows.project(listOf(row), now).single().activity
        assertEquals(media, display.preview)
        assertEquals("1 Jan 1970", display.time)
        assertEquals(0, display.unread)
        assertFalse(display.typing)
        assertTrue(ThreadRows.project(emptyList(), now).isEmpty())
    }
}
