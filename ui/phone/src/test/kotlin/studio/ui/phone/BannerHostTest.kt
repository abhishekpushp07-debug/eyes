package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.kit.StudioTheme
import studio.ui.kit.layout.PhoneFrame
import studio.ui.phone.notify.Arrival
import studio.ui.phone.notify.BadgeCounts
import studio.ui.phone.notify.BannerAction
import studio.ui.phone.notify.BannerWindow
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.bannerOverlay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// Inputs use mdpi touch coordinates and exact virtual animation frames.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
class BannerHostTest {
    private val notice = Arrival(7L, "thread", "A", "Line")
    private val input = NoticeSelection(listOf(notice), BadgeCounts())
    private val shown = NotificationCenter<String>().advance(input, 0L)
    private val current = mutableStateOf(shown.banner)
    private val actions = mutableListOf<BannerAction<String>>()

    private fun mounted(check: (ComposeView) -> Unit) {
        val style = noticeStyle(false)
        withShell({
            StudioTheme {
                PhoneFrame {
                    Column {
                        Spacer(Modifier.height(28.dp))
                        bannerOverlay(current, style, arrivalTheme().motion, onAction = { actions.add(it) })
                    }
                }
            }
        }) { view ->
            view.resizeShell(360, 640)
            view.settleShell(50)
            check(view)
        }
    }

    @Test
    fun exitBeginsAtFourSecondsAndStaleGesturesAreIgnored() =
        mounted { view ->
            assertEquals(notice, shown.advance(input, 3_999L).banner)
            val retained = view.tapAction()
            current.value = shown.advance(input, 4_000L).banner
            assertNull(current.value)
            view.settleShell(50)
            assertFalse(retained())
            current.value = notice.copy(seq = 8L, context = "replacement")
            view.settleShell(50)
            assertFalse(retained())
            assertTrue(actions.isEmpty())
        }

    @Test
    fun swipeDismissesOnlyOverlay() =
        mounted { view ->
            view.gesture(180f, 60f, dy = 42f)
            assertTrue(actions.isEmpty())
            view.gesture(180f, 60f, dy = -42f)
            view.gesture(180f, 60f, dx = 42f)
            assertEquals(List<BannerAction<String>>(2) { BannerAction.DismissOverlay(notice.seq) }, actions)
            val result = shown.advance(input, 0L, BannerWindow(dismissed = notice.seq))
            assertNull(result.banner)
            assertEquals(shown.lockStack, result.lockStack)
            assertEquals(shown.badges, result.badges)
        }

    @Test
    fun onlyBannerBoundsAreInteractive() =
        mounted { view ->
            view.gesture(180f, 10f)
            view.gesture(180f, 148f)
            view.gesture(180f, 530f)
            assertTrue(actions.isEmpty())
            view.gesture(180f, 60f)
            assertEquals(listOf<BannerAction<String>>(BannerAction.Open("thread")), actions)
        }

    @Test
    fun tapOnExitingBannerWins() =
        mounted { view ->
            current.value = null
            view.settleShell(3)
            assertTrue(view.tapAction()())
            assertEquals(listOf<BannerAction<String>>(BannerAction.Open("thread")), actions)
        }

    @Test
    fun resizingUsesNewColumnBounds() =
        mounted { view ->
            view.gesture(20f, 60f)
            view.resizeShell(840, 640)
            view.gesture(20f, 60f)
            assertEquals(1, actions.size)
            view.gesture(580f, 60f)
            assertEquals(2, actions.size)
        }

    private fun ComposeView.tapAction(): () -> Boolean {
        val row = shellNodes().single { it.noticeDescription() != null }
        return checkNotNull(row.config[SemanticsActions.OnClick].action)
    }

    private fun ComposeView.gesture(
        x: Float,
        y: Float,
        dx: Float = 0f,
        dy: Float = 0f,
    ) {
        val start = SystemClock.uptimeMillis()
        val events = listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP)
        for ((i, action) in events.withIndex()) {
            val event = MotionEvent.obtain(start, start + i * 16L, action, x + dx * i, y + dy * i, 0)
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
        settleShell()
    }
}
