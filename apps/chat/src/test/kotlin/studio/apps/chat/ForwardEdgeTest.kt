package studio.apps.chat

import androidx.compose.runtime.CompositionLocalMap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.rendererKey
import studio.apps.chat.timeline.EarlierAccess
import studio.apps.chat.timeline.LocalEarlierAccess
import studio.apps.chat.timeline.LocalPhotoRoute
import studio.apps.chat.timeline.LocalTextRoute
import studio.engine.world.Item
import studio.script.model.ir.Body
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val SUMMARY_CUT = 25f
private const val SUMMARY_SCALE = 1.3f
private const val MIN_HEIGHT_PX = 48
private const val SETTLE_FRAMES = 36
private const val TOUCH_TARGET_PX = 48f
private const val NO_HORIZONTAL_SCROLL = 0f
private const val NO_CLIP_PX = 0f
private const val COMPOSE_ROOT_INDEX = 0
private const val FRAMES_PER_LAYOUT = 1
private const val TRANSPARENT_ALPHA = 0f

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class ForwardEdgeTest : EdgePlacementFixture() {
    @Test
    fun summaryRevealDependsOnForwardedMetadata() {
        val body = Body.Forward("Summary, 8 messages")
        for (forwarded in listOf(false, true)) {
            neighborForwarded = forwarded
            withPlacement(SUMMARY_CUT, body, SUMMARY_SCALE, false) { label, _, chat ->
                val item = chat.items.filterIsInstance<Item.Bubble>().single { it.body == body }
                assertEquals(forwarded, item.meta.forwarded)
                assertEquals("forward", item.body.rendererKey())
                val title = timelineText("Summary")
                val access = assertNotNull(title.locals()[LocalEarlierAccess])
                val source = assertNotNull(access.source(item.seq))
                val measuredWidth = source.size.width.toFloat()
                val history = timelineNode().boundsInRoot
                val scroll = assertNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)
                assertTrue(scroll(NO_HORIZONTAL_SCROLL, history.top + SUMMARY_CUT - source.boundsInRoot().bottom))
                settlePlacement()
                assertEquals(history, timelineNode().boundsInRoot)
                val owner = summaryOwner(history.top)
                owner.checkCut(SUMMARY_CUT)
                assertEquals(measuredWidth, owner.boundsInWindow.width)
                assertEquals(source.boundsInRoot(), owner.boundsInRoot)
                assertSame(source, access.source(item.seq))
                owner.checkRoutes(access, item.seq)
                val top = source.positionInRoot().y
                val distance = history.top - top
                assertEquals(source.size.height - SUMMARY_CUT, distance)
                assertTrue(distance > NO_CLIP_PX && source.size.height >= MIN_HEIGHT_PX)
                checkMovement(label, item, access, owner, distance)
                assertEquals(history, timelineNode().boundsInRoot)
                assertSame(source, access.source(item.seq))
                assertEquals(distance, source.positionInRoot().y - top)
                val full = summaryOwner(history.top)
                assertEquals(title.id, timelineText("Summary").id)
                checkRevealed(full, owner.id, null, source.size.height.toFloat(), history)
                full.checkCut(source.size.height.toFloat())
                assertEquals(measuredWidth, full.boundsInWindow.width)
                assertNoQuote()
            }
        }
    }

    // The corner reads the placed row on the next frame, after the list offset changes.
    private fun ComposeView.settlePlacement() {
        val root = getChildAt(COMPOSE_ROOT_INDEX) as RootForTest
        repeat(SETTLE_FRAMES) {
            settleChat(FRAMES_PER_LAYOUT)
            root.measureAndLayoutForTest()
        }
    }

    private fun SemanticsNode.checkRoutes(
        access: EarlierAccess,
        seq: Int,
    ) {
        val locals = locals()
        assertSame(access, locals[LocalEarlierAccess])
        assertNull(locals[LocalPhotoRoute])
        assertNull(locals[LocalTextRoute])
        assertNotNull(access.photos.token())
        assertFalse(seq in access.photos.rows || seq in access.photos.textRows)
    }

    private fun ComposeView.checkMovement(
        label: String,
        item: Item.Bubble,
        access: EarlierAccess,
        owner: SemanticsNode,
        distance: Float,
    ) {
        val offer = access.offer(access.photos.thread)
        val forwarded = item.meta.forwarded
        assertEquals(!forwarded, offer != null)
        val slice = assertNotNull(access.current).earlierSlice(access)
        assertEquals(if (forwarded) null else item.seq, slice?.seq)
        assertEquals(if (forwarded) null else distance, slice?.distance?.toFloat())
        val neighbor = messageNode("Note 16")
        val prior = neighbor.positionInRoot.y
        val edge = corners(label)
        if (forwarded) {
            assertTrue(edge.isEmpty())
            val top = owner.positionInRoot.y
            settlePlacement()
            assertEquals(top, summaryOwner(timelineNode().boundsInRoot.top).positionInRoot.y)
            assertEquals(prior, messageNode("Note 16").positionInRoot.y)
            // A manual list scroll is a separate control when both reveal paths are unavailable.
            val scroll = assertNotNull(timelineNode().config[SemanticsActions.ScrollBy].action)
            assertTrue(scroll(NO_HORIZONTAL_SCROLL, distance))
        } else {
            edge.single().reveal(item.body as Body.Forward, owner)
        }
        settlePlacement()
        assertFalse(offer?.invoke() == true)
        val next = messageNode("Note 16")
        assertEquals(neighbor.id, next.id)
        assertEquals(distance, next.positionInRoot.y - prior)
    }

    private fun SemanticsNode.locals(): CompositionLocalMap =
        layoutInfo.javaClass.getMethod("getCompositionLocalMap").invoke(layoutInfo) as CompositionLocalMap

    private fun ComposeView.summaryOwner(top: Float): SemanticsNode {
        val merged = clippedReply(photoMenuLabels.first(), top)
        val raw = mediaNodes().single { it.id == merged.id }
        assertEquals(photoMenuLabels.first(), raw.config[SemanticsActions.CustomActions].single().label)
        assertFalse(SemanticsActions.OnClick in raw.config || SemanticsActions.OnLongClick in raw.config)
        return raw
    }

    private fun SemanticsNode.reveal(
        body: Body.Forward,
        owner: SemanticsNode,
    ) {
        checkCut(TOUCH_TARGET_PX)
        assertEquals(body.what, config[SemanticsProperties.StateDescription])
        assertFalse(touchBoundsInRoot.overlaps(owner.touchBoundsInRoot))
        val press = assertNotNull(config[SemanticsActions.OnClick].action)
        assertTrue(press())
        assertFalse(press())
    }

    private fun SemanticsNode.checkCut(height: Float) {
        assertTrue(layoutInfo.isPlaced && computeEffectiveAlpha() > TRANSPARENT_ALPHA)
        assertEquals(height, boundsInWindow.height)
        assertEquals(height, touchBoundsInRoot.height)
        assertEquals(boundsInRoot, touchBoundsInRoot)
        assertTrue(boundsInWindow.width >= TOUCH_TARGET_PX && touchBoundsInRoot.width >= TOUCH_TARGET_PX)
    }
}
