package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
        val down = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            if (action == MotionEvent.ACTION_UP) assertTrue(actions.isEmpty())
            val at = if (action == MotionEvent.ACTION_UP) release else y
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, point.x, at, 0)
            try {
                assertTrue(dispatchTouchEvent(event))
            } finally {
                event.recycle()
            }
            if (action == MotionEvent.ACTION_DOWN) header = nextHeader
            settleShell()
        }
        assertEquals(before.translate(0f, nextHeader - before.top), banner())
    }
}
