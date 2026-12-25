package studio.engine

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import studio.engine.director.DirectorState
import studio.engine.director.RevealedWorld
import studio.engine.director.Typing
import studio.engine.query.ListPreviewKind
import studio.engine.query.ListReceipt
import studio.engine.query.RevealedActivity
import studio.engine.query.Selectors
import studio.engine.query.ThreadPreview
import studio.engine.query.ThreadRows
import studio.engine.query.ThreadSelection
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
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
    fun aDateWithoutAnAuthoredTimeDoesNotReadAsMidnightToday() {
        val midnight = RevealedActivity(1L, StoryInstant(1440L), null, false)
        val exact = state("one", listOf(midnight))
        val dayOnly = state("two", listOf(midnight.copy(dated = true)))
        val rows = ThreadRows.project(listOf(exact, dayOnly), now)
        assertEquals("00:00", rows.single { it.id.value == "one" }.activity.time)
        assertEquals("2 Jan 1970", rows.single { it.id.value == "two" }.activity.time)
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

    @Test
    fun aCompiledMiniPrefixShowsItsLatestVisibleLinesAndOnlyOneTypingChange() =
        runBlocking {
            val (title, pack) = sample()
            val completed = playFirstRight(pack, World.start(title, pack)).world
            assertTrue(completed.seq >= 20)
            val visible = RevealedWorld(completed, 20, pack)
            val director = DirectorState(revealed = 20)
            val state = MutableStateFlow(SessionState(visible, director, SessionStatus.PLAYING))
            val selector = Selectors(state)
            val rows = selector.conversationRows.first()
            val expected =
                title.cast.threads
                    .mapNotNull { thread ->
                        val source = completed.threads[thread.id] ?: return@mapNotNull null
                        val items = source.items.filter { it.seq <= 20 }
                        if (items.isEmpty() && !thread.preexisting) null else thread.id to items
                    }.sortedByDescending { it.second.lastOrNull()?.seq }
            assertEquals(expected.map { it.first }, rows.map { it.row.id })
            val text =
                expected.mapNotNull { (id, items) ->
                    val line = items.lastOrNull() as? Item.Bubble ?: return@mapNotNull null
                    val body = line.body as? Body.Text ?: return@mapNotNull null
                    id to body.text.replace(Regex("[\r\n]+"), " ")
                }
            assertTrue(text.isNotEmpty())
            for ((id, preview) in text) assertTrue(rows.single { it.row.id == id }.row.preview == preview)
            val target = rows.first { it.row.kind == ThreadKind.CHAT }.row.id
            val context = OpContext.InThread(target)
            val peer = title.cast.contacts.first { it.kind == ContactKind.PERSON && it.typing.indicator }
            val typing = persistentMapOf<studio.engine.world.Ctx, Typing>(context to Typing(context, peer.id))
            state.value = state.value.copy(director = director.copy(locked = false, typing = typing))
            val changed = selector.conversationRows.first()
            assertEquals(listOf(target), changed.filter { it.row.typing }.map { it.row.id })
            assertEquals(rows.filterNot { it.row.id == target }, changed.filterNot { it.row.id == target })
        }
}
