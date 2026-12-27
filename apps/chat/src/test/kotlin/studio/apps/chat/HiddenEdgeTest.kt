package studio.apps.chat

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.IntOffset
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HiddenEdgeTest : EdgePlacementFixture() {
    @Test
    fun revealBelowHiddenRows() = checkEdge(top = true)

    @Test
    fun revealAboveHiddenRows() = checkEdge(top = false)

    private fun checkEdge(top: Boolean) =
        checkPlacement(209f) { label, source ->
            val root = Rect(0f, 0f, width.toFloat(), height.toFloat())
            val history = timelineNode().boundsInRoot
            val scroll = checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)
            val distance = if (top) 72f else history.bottom - 22f - source.boundsInRoot().bottom
            assertTrue(scroll(0f, distance))
            settleChat(36)
            val photo = source.boundsInRoot()
            val neighbor = if (top) "Note 13" else "Note 15"
            assertFalse(messageNode(neighbor).boundsInRoot.intersect(root).isEmpty)
            val hidden = if (top) -photo.bottom.toInt() else height - photo.top.toInt()
            val y = if (top) 0f else height - 48f
            val target = Rect(history.right - 48f, y, history.right, y + 48f)

            fun buttons() =
                chatNodes().filter {
                    it.layoutInfo.isPlaced && it.chatLabel() == label && it.boundsInRoot.top == y
                }

            shift.value = IntOffset(0, hidden)
            settleChat(12)
            assertTrue(source.boundsInRoot().intersect(root).isEmpty)
            assertTrue(buttons().isEmpty())
            shift.value = IntOffset(0, hidden + if (top) 3 else -3)
            settleChat(12)
            assertTrue(messageNode(neighbor).touchBoundsInRoot.intersect(root).isEmpty)
            assertEquals(3f, source.boundsInRoot().intersect(root).height)
            val button = buttons().single()
            assertEquals(target, button.boundsInRoot)
            assertEquals(target, button.touchBoundsInRoot)
            val press = checkNotNull(button.config[SemanticsActions.OnClick].action)
            TimelineFinger(this, target.center).lift()
            settleChat(36)
            assertNoQuote()
            assertEquals(209f, source.boundsInRoot().intersect(root).height)
            assertFalse(press())
        }
}
