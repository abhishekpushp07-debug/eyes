package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.phone.notify.BannerAction
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.bannerOverlay
import studio.ui.phone.shell.PhonePageLayout
import studio.ui.phone.shell.phonePage
import studio.ui.phone.shell.reportPhoneHeader
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
@Suppress("MagicNumber") // Change the mdpi header from 48 to 86 px under a stationary finger.
internal class MovingBannerPressTest : BannerFixture() {
    private var header by mutableIntStateOf(48)
    private val style = noticeStyle(false)
    private val motion = BannerMotion(0, reduceMotion = true)

    @Composable
    private fun page() {
        StudioTheme {
            phonePage(PhonePageLayout.ROOT_LIST, {
                bannerOverlay(current, style, motion) { actions.add(it) }
            }, Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().reportPhoneHeader().height(header.dp))
            }
        }
    }

    @Test
    fun liftingOutsideEitherEdgeLeavesTheSameBannerForAFreshTap() =
        withShell({ page() }) { view ->
            val original = view.banner()
            view.hold(original.top + 18f, nextHeader = 86)
            assertTrue(actions.isEmpty())
            val lowered = view.banner()
            view.hold(lowered.bottom - 18f, nextHeader = 48)
            assertTrue(actions.isEmpty())
            view.hold(lowered.top - 1f, nextHeader = 86)
            assertTrue(actions.isEmpty())
            view.gesture(lowered.center.x, lowered.center.y)
            assertEquals(BannerAction.Open(notice.context), actions.single())
        }

    @Test
    fun aReturningBannerCannotReviveAPressThatLeftItsBounds() =
        withShell({ page() }) { view ->
            val original = view.banner()
            val point = Offset(original.center.x, original.top + 18f)
            view.tapAcross(point) {
                header = 86
                view.settleShell()
                assertTrue(point !in view.banner())
                header = 48
            }
            assertEquals(original, view.banner())
            assertTrue(actions.isEmpty())
            view.gesture(point.x, point.y)
            assertEquals(BannerAction.Open(notice.context), actions.single())
        }

    @Test
    fun unplacingAndReturningToTheSameBoundsCancelsOnlyTheHeldPress() =
        withShell({ page() }) { view ->
            val card = view.banner()
            view.tapAcross(card.center) {
                header = view.height
                view.settleShell()
                val notice = view.shellNodes().single { SemanticsProperties.LiveRegion in it.config }
                assertTrue(!notice.layoutInfo.isPlaced)
                assertEquals(card, notice.boundsInRoot)
                header = 48
            }
            assertEquals(card, view.banner())
            assertTrue(actions.isEmpty())
            view.gesture(card.center.x, card.center.y)
            assertEquals(BannerAction.Open(notice.context), actions.single())
        }

    @Test
    fun aReplacementCannotInheritAPressOnAnUnplacedCard() =
        withShell({ page() }) { view ->
            val previous = view.tapAction()
            val next = notice.copy(seq = 8L, context = "replacement")
            val card = view.banner()
            view.tapAcross(card.center, acceptsRelease = false) {
                header = view.height
                view.settleShell()
                val hidden = view.shellNodes().single { SemanticsProperties.LiveRegion in it.config }
                assertTrue(!hidden.layoutInfo.isPlaced)
                current.value = next
                assertTrue(!previous())
                assertTrue(actions.isEmpty())
                view.settleShell()
                header = 48
            }
            assertEquals(card, view.banner())
            assertTrue(!previous())
            assertTrue(actions.isEmpty())
            assertTrue(view.tapAction()())
            assertEquals(BannerAction.Open(next.context), actions.single())
        }

    @Test
    fun aPressThatStaysInsideTheMovingBannerStillOpensIt() =
        withShell({ page() }) { view ->
            view.hold(view.banner().bottom - 1f, nextHeader = 86)
            assertEquals(BannerAction.Open(notice.context), actions.single())
        }

    @Test
    fun bothEndsOfTheTapMustStayOnTheMovedCard() =
        withShell({ page() }) { view ->
            val retained = view.tapAction()
            // The new top is inclusive, the new bottom exclusive.
            val bottom = view.banner().bottom
            view.hold(85f, nextHeader = 86, release = 86f)
            assertTrue(actions.isEmpty())
            view.hold(bottom - 1f, nextHeader = 48, release = bottom)
            assertTrue(actions.isEmpty())
            assertTrue(retained())
            assertEquals(BannerAction.Open(notice.context), actions.single())
        }

    @Test
    fun shrinkingTheRootPastTheFingerLeavesTheBannerForAFreshTap() = resizePress(390f, inside = false)

    @Test
    fun shrinkingTheRootKeepsTheLastVisiblePixelTappable() = resizePress(389f, inside = true)

    @Test
    fun movingTheHostAlsoMovesTheTargetWhenLocalBoundsStayTheSame() =
        withShell({ page() }) { view ->
            val card = view.banner()
            val parent = view.parent as View
            val point = Offset(view.left + card.center.x, view.top + card.top + 1f)
            val top = view.top
            view.tapAcross(point, receiver = parent) { view.offsetTopAndBottom(2) }
            assertEquals(top + 2, view.top)
            assertEquals(card, view.banner())
            assertTrue(actions.isEmpty())
            view.tapAcross(point + Offset(0f, 2f), receiver = parent) {}
            assertEquals(BannerAction.Open(notice.context), actions.single())
        }

    private fun resizePress(
        x: Float,
        inside: Boolean,
    ) = withShell({
        // Keep the same card at x0–412 without a clipping parent as the host narrows.
        Box(Modifier.fillMaxSize().wrapContentWidth(Alignment.Start, unbounded = true).width(412.dp)) { page() }
    }) { view ->
        val card = view.banner()
        val point = Offset(x, card.center.y)

        fun checkBounds(
            width: Float,
            visible: Boolean,
        ) {
            val root = view.shellNodes().first().boundsInRoot
            val banner = view.banner()
            val intersection = banner.intersect(root)
            assertEquals(Rect(0f, 0f, width, 915f), root)
            assertEquals(Rect(0f, 48f, 412f, card.bottom), banner)
            assertEquals(Rect(0f, 48f, width, card.bottom), intersection)
            assertTrue(point in banner)
            assertEquals(visible, point in intersection)
        }

        checkBounds(412f, visible = true)
        view.tapAcross(point) {
            view.resizeShell(390, 915)
            checkBounds(390f, inside)
        }
        if (!inside) {
            assertTrue(actions.isEmpty())
            view.gesture(card.center.x, card.center.y)
        }
        assertEquals(BannerAction.Open(notice.context), actions.single())
    }

    private fun ComposeView.banner() = shellNodes().single { SemanticsProperties.LiveRegion in it.config }.boundsInRoot

    private fun ComposeView.hold(
        y: Float,
        nextHeader: Int,
        release: Float = y,
    ) {
        val before = banner()
        assertEquals(header.toFloat(), before.top)
        val point = Offset(before.center.x, y)
        assertTrue(point in before)
        tapAcross(point, release) { header = nextHeader }
        assertEquals(before.translate(0f, nextHeader - before.top), banner())
    }

    private fun ComposeView.tapAcross(
        point: Offset,
        release: Float = point.y,
        receiver: View = this,
        acceptsRelease: Boolean = true,
        change: () -> Unit,
    ) {
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            if (action == MotionEvent.ACTION_UP) assertTrue(actions.isEmpty())
            val at = if (action == MotionEvent.ACTION_UP) release else point.y
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, point.x, at, 0)
            try {
                val dispatched = receiver.dispatchTouchEvent(event)
                if (action == MotionEvent.ACTION_UP && !acceptsRelease) assertTrue(actions.isEmpty())
                assertEquals(action == MotionEvent.ACTION_DOWN || acceptsRelease, dispatched)
            } finally {
                event.recycle()
            }
            if (action == MotionEvent.ACTION_DOWN) change()
            settleShell()
        }
    }
}
