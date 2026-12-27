package studio.apps.chat

import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Numeric literals identify the synthetic list geometry and actor and UI advances.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChatListPressTest {
    private enum class Press { TAP, HOLD, OVERLAP }

    @Test
    fun noticeMovingAPressedRowCancelsItsTap() = ListShadeWalk().pressAcrossNotice(Press.TAP)

    @Test
    fun noticeMovingAPressedRowCancelsItsHold() = ListShadeWalk().pressAcrossNotice(Press.HOLD)

    @Test
    fun noticeMovingARowKeepsATapStillInsideThatRow() = ListShadeWalk().pressAcrossNotice(Press.OVERLAP)

    private fun ListShadeWalk.pressAcrossNotice(press: Press) =
        withList { slot, session ->
            readRising(slot, session)
            scrollTo(5)
            val head = clipFirstRow()
            val before = listAnchor()
            val inside = press == Press.OVERLAP
            val row = if (inside) listRows().single { it.chatLabel() == before.label } else head
            val visible = row.boundsInRoot
            val point = if (inside) visible.center.copy(y = visible.bottom - 10f) else visible.center
            val initial = session.state.value
            val finger = TimelineFinger(this, point)
            slot.dispatchNotice(session)
            settleChat(if (press == Press.HOLD) 44 else 9)
            val banner = checkNotice(before)
            assertEquals(!inside, point in banner)
            val moved = listRows().single { it.id == row.id }
            assertTrue(moved.layoutInfo.isPlaced)
            assertEquals(visible.translate(0f, banner.height), moved.boundsInRoot)
            assertEquals(inside, point in moved.boundsInRoot)
            assertEquals(inside, point in moved.touchBoundsInRoot)
            assertEquals(row.chatLabel(), moved.chatLabel())
            finger.lift()
            drain(slot)
            if (!inside) {
                assertNull(session.state.value.viewState.openThread)
                assertTrue(popupNodes(this).isEmpty())
                assertEquals(initial.readThrough, session.state.value.readThrough)
                assertEquals(initial.viewState.readThrough, session.state.value.viewState.readThrough)
                assertEquals(before.below(banner.height), listAnchor())
                val fresh = TimelineFinger(this, moved.boundsInRoot.center)
                if (press == Press.HOLD) settleChat(44)
                fresh.lift()
                drain(slot)
            }
            checkResult(press, session)
            assertEquals(listOf(Input.Send), slot.committed(session))
        }

    private fun ComposeView.checkResult(
        press: Press,
        session: TitleSession,
    ) {
        when (press) {
            Press.HOLD -> assertTrue(popupNodes(this).isNotEmpty())
            Press.TAP -> assertEquals(ThreadId("desk-4"), session.state.value.viewState.openThread)
            Press.OVERLAP -> assertEquals(ThreadId("desk-5"), session.state.value.viewState.openThread)
        }
    }

    private fun ComposeView.clipFirstRow(): SemanticsNode {
        val list = chatNodes().single { SemanticsActions.ScrollBy in it.config }
        assertTrue(list.config[SemanticsActions.ScrollBy].action?.invoke(0f, 81f) == true)
        settleChat(36)
        val head = listRows().first { it.layoutInfo.isPlaced }
        assertEquals(3f, head.boundsInRoot.height)
        assertEquals(27f, head.touchBoundsInRoot.height)
        assertTrue(head.chatLabel()?.startsWith("Desk 4,") == true)
        return head
    }

    // Advance the session before a UI long press can fire on the original row.
    private fun ExchangeSlot.dispatchNotice(session: TitleSession) {
        val arrival = OpContext.InThread(ThreadId("inserted"))
        repeat(260) {
            val view = session.state.value.view
            if (view.items(arrival).isNotEmpty()) return
            timer.advance(160L)
        }
        error("Dispatch notice did not arrive")
    }

    private fun ComposeView.drain(slot: ExchangeSlot) {
        settleChat(36)
        slot.timer.advance(0L)
        settleChat(36)
    }
}
