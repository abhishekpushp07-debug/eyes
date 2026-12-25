package studio.surfaces

import android.os.SystemClock
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.PinId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.surfaces.cross.BoardEditor
import studio.surfaces.cross.CrossState
import studio.surfaces.cross.SlotLabels
import studio.surfaces.cross.orderSlots
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class OrderRowInputTest {
    private val frames = ViewFrames()
    private val first = Target.Pin(PinId("P01"))
    private val middle = Target.Pin(PinId("P02"))
    private val last = Target.Pin(PinId("P03"))
    private val names = mapOf<Target, String>(first to "Oak", middle to "Elm", last to "Ash")
    private val labels = SlotLabels("Earlier", "Later", "Remove")

    @Test
    fun draggingAndSpokenMovesAgreeAndDraggingOutOfTheMiddleClosesTheGap() {
        val board = CrossState<ClaimId, Target>(emptyList(), setOf(PAIR, TRIO))
        names.keys.forEachIndexed { index, pin -> assertTrue(board.order.set(index, pin)) }
        val editor = BoardEditor(board)
        frames.mount { view ->
            view.show(editor)
            val end = view.node(last).boundsInRoot.center
            view.drag(end, view.node(first).boundsInRoot.center)
            val reordered = editor.current.filled
            assertEquals(listOf(last, first, middle), reordered.toList())
            repeat(PAIR) { view.action(last, labels.later) }
            assertEquals(names.keys.toList(), editor.current.filled.toList())
            repeat(PAIR) { view.action(last, labels.earlier) }
            assertEquals(reordered, editor.current.filled)
            val center = view.node(first).boundsInRoot
            view.drag(center.center, center.center + Offset(STILL, center.height))
            assertEquals(listOf(last, middle), editor.current.filled.toList())
            assertEquals(middle, board.order.at(PAIR.dec()))
            assertTrue(editor.current.canCommit)
            view.action(middle, labels.remove)
            assertEquals(listOf(last), editor.current.filled.toList())
            assertFalse(editor.current.canCommit)
        }
    }

    private fun ComposeView.show(editor: BoardEditor) {
        setContent {
            StudioTheme(reduceMotion = true) {
                val lex = Studio.lexicon
                val slots = remember(editor.current, lex) { editor.slotLabels(names, lex) }
                orderSlots(slots, editor.actions, labels, Studio.type.body)
            }
        }
    }

    private fun ComposeView.node(pin: Target.Pin): SemanticsNode {
        frames.advance(SETTLE)
        val root = getChildAt(FIRST) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner
            .getAllSemanticsNodes(
                mergingEnabled = true,
            ).single { names.getValue(pin) in it.label }
    }

    private fun ComposeView.action(
        pin: Target.Pin,
        label: String,
    ) {
        val offered = node(pin).config[SemanticsActions.CustomActions]
        assertTrue(offered.single { it.label == label }.action())
    }

    private fun ComposeView.drag(
        from: Offset,
        to: Offset,
    ) {
        val start = SystemClock.uptimeMillis()

        fun touch(
            action: Int,
            point: Offset,
        ) {
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, point.x, point.y, FIRST)
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
        touch(MotionEvent.ACTION_DOWN, from)
        frames.advance(ViewConfiguration.getLongPressTimeout() + FRAME)
        touch(MotionEvent.ACTION_MOVE, to)
        frames.advance(FRAME)
        touch(MotionEvent.ACTION_UP, to)
        frames.advance(SETTLE)
    }

    private companion object {
        const val FIRST = 0
        const val PAIR = 2
        const val TRIO = 3
        const val FRAME = 16L
        const val SETTLE = 64L
        const val STILL = 0f
    }
}
