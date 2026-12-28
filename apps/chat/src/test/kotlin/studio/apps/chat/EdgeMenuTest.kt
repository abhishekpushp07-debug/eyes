package studio.apps.chat

import android.view.accessibility.AccessibilityNodeInfo
import android.view.inspector.WindowInspector
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntOffset
import androidx.core.view.allViews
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
    fun revealStopsAtTheOppositeEdgeWhenThePhotoIsTallerThanTheVisibleHistory() =
        checkPlacement(74f) { label, source ->
            val root = Rect(0f, 0f, width.toFloat(), height.toFloat())
            shift.value = IntOffset(0, height - timelineNode().boundsInRoot.top.toInt() - 180)
            settleChat(36)
            assertEquals(209, source.size.height)
            assertEquals(74f, source.boundsInRoot().intersect(root).height)
            val saved = openMenu(label)
            assertTrue(saved())
            settleChat(36)
            assertEquals(180f, source.boundsInRoot().intersect(root).height)
            assertFalse(saved())
            assertTrue(corners(label).isEmpty())
        }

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

    @Test
    fun menuRevealsMediaEvenWhenTheVisibleParentIsExactlyOneTargetHigh() =
        checkPlacement(48f) { label, source ->
            val corner = checkNotNull(corner(label).config[SemanticsActions.OnClick].action)
            val reveal = openMenu(label)
            assertTrue(reveal())
            settleChat(36)
            assertEquals(209f, source.boundsInRoot().height)
            assertFalse(corner())
            assertFalse(reveal())
            assertTrue(corners(label).isEmpty())
        }

    @Test
    fun menuRestoresAnExpandedTranscriptInsideALargerVoiceRow() =
        checkPlacement(74f, scale = 2f, voice = true) { label, source ->
            fun toggle() =
                mediaNodes().single { it.config.getOrNull(SemanticsProperties.StateDescription) == "Expanded" }

            val scroll = checkNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)
            val history = timelineNode().boundsInRoot
            assertTrue(scroll(0f, source.size.height - source.boundsInRoot().height))
            settleChat(36)
            val full = toggle().boundsInRoot
            assertTrue(full.height >= 48f)
            assertTrue(scroll(0f, history.top + 20f - full.bottom))
            settleChat(36)
            assertEquals(20f, toggle().boundsInRoot.height)
            assertTrue(source.boundsInRoot().height > 48f)
            val reveal = openMenu(label)
            assertTrue(reveal())
            settleChat(36)
            assertFalse(reveal())
            val restored = toggle()
            assertEquals(full.height, restored.boundsInRoot.height)
            assertTrue(restored.touchBoundsInRoot.height >= 48f)
            assertTrue(restored.touchBoundsInRoot.width >= 48f)
            TimelineFinger(this, restored.boundsInRoot.center).lift()
            assertTrue(mediaNodes().any { it.config.getOrNull(SemanticsProperties.StateDescription) == "Collapsed" })
        }

    @Test
    fun returningMoreRejectsAnOldClickAndAnInterruptedPress() =
        checkPlacement { label, _ ->
            fun more() = chatNodes().single { it.chatLabel() == Lexicons.defaults.text(LexKeys.CHAT_MORE) }

            val original = more()
            val saved = checkNotNull(original.config[SemanticsActions.OnClick].action)
            val finger = TimelineFinger(this, original.boundsInRoot.center)
            shift.value = IntOffset(0, -timelineNode().boundsInRoot.top.toInt())
            layoutChat()
            assertFalse(saved())
            shift.value = IntOffset.Zero
            layoutChat()
            finger.lift()
            settleChat()
            assertFalse(saved())
            assertTrue(popupNodes(this).isEmpty())
            assertTrue(checkNotNull(more().config[SemanticsActions.OnClick].action)())
            layoutChat()
            assertNotNull(menuAction(label))
        }

    @Test
    fun returningPhotoRequiresFreshMenuActions() =
        checkPlacement { label, source ->
            val history = timelineNode().boundsInRoot
            val before = source.boundsInRoot()
            val reveal = openMenu(label)
            val old = photoActions()
            assertEquals(before, source.boundsInRoot())
            shift.value = IntOffset(0, -history.top.toInt() - 22)
            layoutChat()
            assertEquals(-22f, timelineNode().boundsInRoot.top)
            settleChat()
            assertEquals(0f, source.boundsInRoot().bottom)
            assertFalse(reveal())
            assertTrue(old.none { it() })
            assertNull(menuAction(Lexicons.defaults.text(LexKeys.LIVE_REPLY_ACTION)))

            shift.value = IntOffset.Zero
            layoutChat()
            assertEquals(history, timelineNode().boundsInRoot)
            settleChat()
            assertEquals(before, source.boundsInRoot())
            val fresh = photoActions()
            assertTrue(old.none { it() })
            assertTrue(fresh.first()())
            assertTrue(fresh.none { it() })
            settleChat()
            assertTrue(chatNodes().any { it.chatLabel() == Lexicons.defaults.text(LexKeys.LIVE_QUOTE_DISMISS) })
        }

    @Test
    fun moreKeepsFullTargetsDuringEntry() {
        reduceMotion = false
        checkMenuEntry()
    }

    @Test
    fun moreKeepsFullTargetsWithReducedMotion() = checkMenuEntry()

    @Test
    fun hiddenReplyRejectsAccessibilityClicks() =
        checkHiddenReply { button ->
            val popup = WindowInspector.getGlobalWindowViews().single { it !== rootView }
            val owner = popup.allViews.single { it is RootForTest }
            val provider = assertNotNull(owner.accessibilityNodeProvider)
            provider.performAction(button.id, AccessibilityNodeInfo.ACTION_CLICK, null)
        }

    @Test
    fun hiddenReplyRejectsDirectClicks() =
        checkHiddenReply { button ->
            val click = button.config.getOrNull(SemanticsActions.OnClick)?.action
            click?.invoke() == true
        }

    private fun checkHiddenReply(click: ComposeView.(SemanticsNode) -> Boolean) {
        reduceMotion = false
        for (frame in 0..1) {
            checkPlacement { _, source ->
                tapMore()
                settleChat(frame)
                val hidden = popupNodes(this).menuButton(photoMenuLabels.first())
                assertTrue(hidden.layoutInfo.isPlaced)
                assertEquals(0f, hidden.computeEffectiveAlpha())
                assertFalse(click(hidden), "hidden click at frame $frame")
                assertTrue(SemanticsProperties.Disabled in hidden.config)
                assertFalse(SemanticsActions.OnClick in hidden.config)
                repeat(12) {
                    settleChat(1)
                    assertNoQuote()
                }
                assertEquals(22f, source.boundsInRoot().height)
                val visible = popupNodes(this).menuButton(photoMenuLabels.first())
                assertEquals(1f, visible.computeEffectiveAlpha())
                assertTrue(click(visible))
                assertFalse(click(visible))
                settleChat(12)
                assertTrue(popupNodes(this).isEmpty())
                val dismiss = Lexicons.defaults.text(LexKeys.LIVE_QUOTE_DISMISS)
                assertEquals(1, chatNodes().count { it.chatLabel() == dismiss })
            }
        }
    }

    private fun checkMenuEntry() =
        checkPlacement { label, source ->
            tapMore()
            val labels = popupNodes(this).mapNotNull { it.config.getOrNull(SemanticsProperties.Text) }
            repeat(16) {
                val items = popupNodes(this).filter { SemanticsProperties.Text in it.config }
                val alpha = items.first().computeEffectiveAlpha()
                val fresh = if (alpha > 0f) photoActions(items) else emptyList()
                assertEquals(labels, items.map { it.config[SemanticsProperties.Text] })
                for (item in items) {
                    assertTrue(item.layoutInfo.isPlaced)
                    assertEquals(alpha, item.computeEffectiveAlpha())
                    if (alpha == 0f) {
                        assertTrue(SemanticsProperties.Disabled in item.config)
                        assertFalse(SemanticsActions.OnClick in item.config)
                    }
                    val window = item.boundsInWindow
                    val hit = item.touchBoundsInRoot
                    assertTrue(window.width >= 48f && window.height >= 48f)
                    assertTrue(hit.width >= 48f && hit.height >= 48f)
                }
                if (alpha == 1f) {
                    assertEquals(22f, source.boundsInRoot().height)
                    val reveal = assertNotNull(menuAction(label))
                    assertTrue(fresh.first()())
                    assertFalse(reveal())
                    assertTrue(fresh.none { it() })
                    return@checkPlacement
                }
                settleChat(1)
            }
            error("More did not finish entering")
        }

    private fun List<SemanticsNode>.menuButton(label: String): SemanticsNode =
        single { node ->
            val text = node.config.getOrNull(SemanticsProperties.Text)
            text?.firstOrNull()?.text == label
        }

    private fun ComposeView.photoActions(items: List<SemanticsNode> = popupNodes(this)): List<() -> Boolean> =
        photoMenuLabels.map { label ->
            val button = items.menuButton(label)
            assertFalse(SemanticsProperties.Disabled in button.config)
            val hit = button.touchBoundsInRoot
            assertTrue(hit.width >= 48f && hit.height >= 48f)
            checkNotNull(button.config[SemanticsActions.OnClick].action)
        }

    private fun ComposeView.tapMore() {
        val more = chatNodes().single { it.chatLabel() == Lexicons.defaults.text(LexKeys.CHAT_MORE) }
        TimelineFinger(this, more.boundsInRoot.center).lift()
    }

    private fun ComposeView.openMenu(label: String): () -> Boolean {
        tapMore()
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
