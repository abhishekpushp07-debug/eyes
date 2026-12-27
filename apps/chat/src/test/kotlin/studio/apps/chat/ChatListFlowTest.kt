package studio.apps.chat

import androidx.activity.ComponentActivity
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.list.RowActions
import studio.apps.chat.list.ThreadCell
import studio.apps.chat.list.threadList
import studio.apps.chat.list.threadRow
import studio.apps.chat.thread.ReadTracking
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals are scenario inputs and independently specified expected results.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChatListFlowTest {
    private val states = List(20) { mutableStateOf(sampleRow(it)) }
    private val cells = states.map { ThreadCell(it.value.label.id, it, mutableStateOf(false)) }
    private val order = mutableStateOf(cells)
    private val scroll = LazyListState()
    private val selected = mutableStateOf<ChatRoute>(ChatRoute.List)

    @Test
    fun mountedListAndShadePreserveTheSavedInputJournal() {
        ListShadeWalk().run()
    }

    @Test
    fun immediateBackFromANoticeRetiresBothRowActions() {
        val walk = ListShadeWalk()
        walk.withList { slot, session ->
            fun desk() = listRows().single { it.chatLabel()?.startsWith("Desk 2,") == true }

            val arrival = ThreadId("rising")
            val anchor = deliveryAnchor(walk, slot, session, arrival)
            val before = session.state.value
            assertNull(before.viewState.openThread)
            assertNull(before.readThrough[arrival])
            val banner = chatNodes().single { it.layoutInfo.isPlaced && SemanticsProperties.LiveRegion in it.config }
            assertTrue(banner.chatLabel()?.startsWith("Delivery,") == true)
            assertTrue(!banner.boundsInRoot.isEmpty)
            val open = assertNotNull(banner.config[SemanticsActions.OnClick].action)
            val row = desk()
            assertTrue(row.layoutInfo.isPlaced)
            val tap = assertNotNull(row.config[SemanticsActions.OnClick].action)
            val hold = assertNotNull(row.config[SemanticsActions.OnLongClick].action)

            assertTrue(open())
            (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            assertEquals(false to false, hold() to tap(), "Retained Desk 2 menu and tap immediately after Back")
            drain(slot)
            assertEquals(false to false, hold() to tap(), "Retained Desk 2 menu and tap after settlement")
            assertTrue(popupNodes(this).isEmpty())
            val restored = listAnchor()
            assertEquals(anchor.below(restored.viewport.top - anchor.viewport.top), restored)
            val after = session.state.value
            assertNull(after.viewState.openThread)
            assertEquals(before.readThrough, after.readThrough)
            assertEquals(before.viewState.readThrough, after.viewState.readThrough)

            val fresh = assertNotNull(desk().config[SemanticsActions.OnClick].action)
            assertTrue(fresh(), "A fresh tap on Desk 2 should open its thread")
            drain(slot)
            assertEquals(ThreadId("desk-2"), session.state.value.viewState.openThread)
            assertEquals(OpContext.InThread(ThreadId("desk-2")), session.state.value.director.focus)
            assertEquals(listOf(Input.Send), slot.committed(session))
        }
    }

    @Test
    fun immediateBackFromANoticeRetiresTheOpenRowMenu() {
        val walk = ListShadeWalk()
        walk.withList { slot, session ->
            val anchor = deliveryAnchor(walk, slot, session, ThreadId("rising"))
            val row = listRows().single { it.chatLabel()?.startsWith("Desk 2,") == true }
            assertTrue(row.config[SemanticsActions.OnLongClick].action?.invoke() == true)
            settleChat(16)
            val info = conversationInfo()
            val banner = chatNodes().single { it.layoutInfo.isPlaced && SemanticsProperties.LiveRegion in it.config }
            val open = assertNotNull(banner.config[SemanticsActions.OnClick].action)

            assertTrue(open())
            (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            assertEquals(false, info(), "The old menu must reject Conversation info immediately after Back")
            drain(slot)
            assertTrue(popupNodes(this).isEmpty())
            assertTrue("Shared media · 0" !in chatTexts())
            assertEquals(anchor, listAnchor())
        }
    }

    @Test
    fun onlyTheFirstRowTapCanOpenAThreadBeforeTheNextFrame() {
        ListShadeWalk().withList { slot, session ->
            fun rowTap(index: Int): () -> Boolean {
                val row = listRows().single { it.chatLabel()?.startsWith("Desk $index,") == true }
                assertTrue(row.layoutInfo.isPlaced)
                return assertNotNull(row.config[SemanticsActions.OnClick].action)
            }

            fun opened(): ThreadId? {
                drain(slot)
                return session.state.value.viewState.openThread
            }

            val first = rowTap(1)
            val second = rowTap(2)
            assertTrue(first())
            assertEquals(false to false, first() to second())
            assertEquals(ThreadId("desk-1"), opened())
            (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            assertNull(opened())
            val fresh = rowTap(2)
            assertTrue(fresh())
            assertEquals(ThreadId("desk-2"), opened())
        }
    }

    @Test
    fun immediateBackRetiresTheHeldRowMenuAction() {
        ListShadeWalk().withList { _, _ ->
            fun menu(): () -> Boolean {
                val row = listRows().single { it.chatLabel()?.startsWith("Desk 2,") == true }
                return assertNotNull(row.config[SemanticsActions.OnLongClick].action)
            }

            val held = menu()
            val first = listRows().single { it.chatLabel()?.startsWith("Desk 1,") == true }
            assertTrue(first.config[SemanticsActions.OnClick].action?.invoke() == true)
            (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            val immediate = held()
            settleChat(36)
            assertEquals(false to false, immediate to held())
            assertTrue(popupNodes(this).isEmpty())

            val fresh = menu()
            assertTrue(fresh())
            settleChat(16)
            val info = conversationInfo()
            assertTrue(info())
            settleChat(36)
            assertTrue(chatTexts().containsAll(listOf("Desk 2", "Shared media · 0")))
        }
    }

    @Test
    fun revealedRowRisesAndTappingItsBadgeRoutesToThatThread() {
        val target = cells[3]
        val style = sampleStyle()
        val open = RowActions({ selected.value = ChatRoute.Thread(it) })
        withConversation(content = {
            threadList(order, scroll) { row, typing, placement -> threadRow(row, typing, style, open, placement) }
        }) { view ->
            states[3].value = states[3].value.copy(unread = 1, preview = "New")
            order.value = listOf(target) + cells.filterNot { it == target }
            view.settleChat()
            assertEquals(
                target.id.value,
                scroll.layoutInfo.visibleItemsInfo
                    .first()
                    .key,
            )
            val node = view.chatNodes().single { it.chatLabel() == "Contact 3, New, 1 unread" }
            assertTrue(node.config[SemanticsActions.OnClick].action?.invoke() == true)
            assertEquals(ChatRoute.Thread(target.id), selected.value)
            val visit = ReadTracking(target.id, listOf(6L, 9L), setOf(9L), null, false)
            assertEquals(9L, visit.anchor?.seq)
            assertEquals(setOf(9L), visit.batch(setOf(9L), true, 300L).visible)
            states[3].value = states[3].value.copy(unread = 0)
            view.settleChat()
            assertTrue(view.chatNodes().any { it.chatLabel() == "Contact 3, New, 0 unread" })
        }
    }

    @Test
    fun returningFromTheNewlyLatestChatKeepsTheListAtTheTop() {
        val target = cells[3]
        withConversation(content = {
            val style = remember { sampleStyle() }
            val open = remember { RowActions({ selected.value = ChatRoute.Thread(it) }) }
            if (selected.value == ChatRoute.List) {
                threadList(order, scroll) { row, typing, placement -> threadRow(row, typing, style, open, placement) }
            }
        }) { view ->
            assertEquals(
                cells.first().id.value,
                scroll.layoutInfo.visibleItemsInfo
                    .first()
                    .key,
            )
            val row = view.chatNodes().single { it.chatLabel()?.startsWith("Contact 3,") == true }
            assertTrue(row.config[SemanticsActions.OnClick].action?.invoke() == true)
            assertEquals(ChatRoute.Thread(target.id), selected.value)
            view.settleChat()
            order.value = listOf(target) + cells.filterNot { it == target }
            view.settleChat()
            selected.value = ChatRoute.List
            view.settleChat()
            assertEquals(
                target.id.value,
                scroll.layoutInfo.visibleItemsInfo
                    .first()
                    .key,
            )
            assertEquals(0, scroll.firstVisibleItemScrollOffset)
        }
    }

    @Test
    fun keyedAnchorSurvivesNewlyVisibleThreadAndReturnFromRoute() {
        val retained = LazyListState(5, 8)
        withConversation(content = {
            val style = remember { sampleStyle() }
            val open = remember { RowActions({ selected.value = ChatRoute.Thread(it) }) }
            if (selected.value == ChatRoute.List) {
                threadList(order, retained) { row, typing, placement -> threadRow(row, typing, style, open, placement) }
            }
        }) { view ->
            val before =
                retained.layoutInfo.visibleItemsInfo
                    .first()
                    .key
            val added = sampleRow(22)
            order.value = listOf(ThreadCell(added.label.id, mutableStateOf(added), mutableStateOf(false))) + cells
            view.settleChat()
            assertEquals(
                before,
                retained.layoutInfo.visibleItemsInfo
                    .first()
                    .key,
            )
            selected.value = ChatRoute.Thread(cells[5].id)
            view.settleChat()
            selected.value = ChatRoute.List
            view.settleChat()
            assertEquals(
                before,
                retained.layoutInfo.visibleItemsInfo
                    .first()
                    .key,
            )
            assertEquals(8, retained.firstVisibleItemScrollOffset)
        }
    }

    private fun ComposeView.conversationInfo(): () -> Boolean {
        val info =
            popupNodes(this).single {
                val label = it.config.getOrNull(SemanticsProperties.Text)
                label?.any { text -> text.text == "Conversation info" } == true
            }
        return assertNotNull(info.config[SemanticsActions.OnClick].action)
    }

    private fun ComposeView.deliveryAnchor(
        walk: ListShadeWalk,
        slot: ExchangeSlot,
        session: TitleSession,
        arrival: ThreadId,
    ): DeskAnchor {
        val thread = OpContext.InThread(arrival)
        with(walk) {
            advanceUntil(slot) {
                session.state.value.director.notices
                    .any { it.context == thread }
            }
        }
        slot.timer.advance(0L)
        settleChat(36)
        val list = chatNodes().single { it.config.contains(SemanticsActions.ScrollBy) }
        assertTrue(list.config[SemanticsActions.ScrollBy].action?.invoke(0f, 24f) == true)
        settleChat(36)
        return listAnchor()
    }

    private fun ComposeView.drain(slot: ExchangeSlot) {
        settleChat(36)
        slot.timer.advance(0L)
        settleChat(36)
    }
}
