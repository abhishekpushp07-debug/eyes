package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.ItemsPrefix
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.ScrollAnchor
import studio.engine.session.ViewState
import studio.engine.vm.WorldHash
import studio.engine.world.Item
import studio.kernel.ThreadId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

internal class ViewStateTest {
    private val thread = ThreadId("desk")

    @Test
    fun readPositionDoesNotMoveBackwardsOrCountFutureItems() {
        val items = List(TOTAL) { Item.PlayerAction(it.inc(), null, it.toString()) }.toPersistentList()
        val view = ViewState().markRead(thread, MARK)
        assertSame(view, view.markRead(thread, MARK.dec()))
        assertEquals(UNREAD, view.unread(thread, ItemsPrefix(items, SHOWN)))
    }

    @Test
    fun navigationSurvivesCloseWithoutTouchingTheJournalOrVM() {
        val store = AtomicStore(MemoryFileSpace())
        val view =
            ViewState(
                openThread = thread,
                scroll = persistentMapOf(thread to ScrollAnchor(MARK, OFFSET)),
                route = "search",
                searches = persistentListOf("photo"),
            ).markRead(thread, MARK)
        SaveRig(store).use { rig ->
            val session = rig.open()
            val hash = WorldHash.of(session.world)
            val journal = session.journal
            session.intent(Intent.View(view))
            rig.time.advance(NOW)
            assertEquals(view, session.state.value.viewState)
            assertEquals(journal, session.journal)
            assertEquals(hash, WorldHash.of(session.world))
            rig.close(session)
            val loaded = rig.open()
            assertEquals(view, loaded.state.value.viewState)
            rig.close(loaded)
        }
    }

    private companion object {
        const val MARK = 40
        const val TOTAL = 50
        const val SHOWN = 45
        const val UNREAD = 5
        const val OFFSET = 18
        const val NOW = 0L
    }
}
