package studio.apps.chat

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntOffset
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class EdgeMenuTest : EdgePlacementFixture() {
    @Test
    fun openMenuRevealsTheSamePhotoAsTheCornerAfterHostMovement() =
        checkPlacement { label, source ->
            val root = Rect(0f, 0f, width.toFloat(), height.toFloat())
            val history = timelineNode().boundsInRoot
            val old = openMenu(label)
            shift.value = IntOffset(0, -history.top.toInt() - 19)
            settleChat()
            assertEquals(22f, source.boundsInRoot().height)
            assertEquals(3f, source.boundsInRoot().intersect(root).height)
            val arrow = checkNotNull(corner(label).config[SemanticsActions.OnClick].action)
            val show = assertNotNull(menuAction(label))
            assertFalse(old())
            assertTrue(show())
            settleChat(36)
            assertEquals(209f, source.boundsInRoot().intersect(root).height)
            assertFalse(arrow())
            assertFalse(show())
        }

    @Test
    fun menuWithdrawsTheOptionWhenTheHostHidesThePhoto() =
        checkPlacement { label, source ->
            val history = timelineNode().boundsInRoot
            val old = openMenu(label)
            shift.value = IntOffset(0, -history.top.toInt() - 22)
            settleChat()
            val slice = source.boundsInRoot()
            assertEquals(22f, slice.height)
            assertEquals(0f, slice.bottom)
            assertTrue(corners(label).isEmpty())
            assertFalse(old())
            assertNull(menuAction(label))
            settleChat()
            assertEquals(slice, source.boundsInRoot())
        }

    private fun ComposeView.openMenu(label: String): () -> Boolean {
        val more = chatNodes().single { it.chatLabel() == Lexicons.defaults.text(LexKeys.CHAT_MORE) }
        TimelineFinger(this, more.boundsInRoot.center).lift()
        layoutChat()
        return assertNotNull(menuAction(label))
    }

    private fun ComposeView.menuAction(label: String): (() -> Boolean)? {
        fun SemanticsNode.hasText(text: String) =
            config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text }

        val popup = popupNodes(this)
        assertTrue(popup.any { it.hasText(Lexicons.defaults.text(LexKeys.CHAT_SEARCH_THREAD)) })
        val options = popup.filter { it.hasText(label) }
        return if (options.isEmpty()) null else checkNotNull(options.single().config[SemanticsActions.OnClick].action)
    }
}
