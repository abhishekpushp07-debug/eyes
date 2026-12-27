package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.SideEffect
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

// Real phone bounds and gestures use mdpi screen coordinates.
@Suppress("MagicNumber")
internal abstract class BannerFixture {
    protected val notice = Arrival(7L, "thread", "A", "Line")
    protected val bannerInput = NoticeSelection(listOf(notice), BadgeCounts())
    protected val shown = NotificationCenter<String>().advance(bannerInput, 0L)
    protected val current = mutableStateOf(shown.banner)
    protected val actions = mutableListOf<BannerAction<String>>()

    protected var compositions = 0

    protected fun mounted(
        removeOnDismiss: Boolean = false,
        check: (ComposeView) -> Unit,
    ) {
        val style = noticeStyle(false)
        withShell({
            StudioTheme {
                PhoneFrame {
                    Column {
                        SideEffect { compositions++ }
                        Spacer(Modifier.height(28.dp))
                        bannerOverlay(current, style, arrivalTheme().motion) {
                            actions.add(it)
                            if (removeOnDismiss && it is BannerAction.DismissOverlay) current.value = null
                        }
                    }
                }
            }
        }) { view ->
            view.resizeShell(360, 640)
            view.settleShell(50)
            check(view)
        }
    }

    protected fun ComposeView.tapAction(): () -> Boolean {
        val row = shellNodes().single { it.noticeDescription() != null }
        return checkNotNull(row.config[SemanticsActions.OnClick].action)
    }

    protected fun ComposeView.gesture(
        x: Float,
        y: Float,
        dx: Float = 0f,
        dy: Float = 0f,
        frameAfterDown: Boolean = false,
    ) {
        swipeNotice(x, y, dx, dy, frameAfterDown)
        settleShell()
    }
}

private const val NOTICE_FRAME_MS = 16L
private const val NO_MODIFIERS = 0
private const val NEXT_FRAME = 1

internal fun ComposeView.swipeNotice(
    x: Float,
    y: Float,
    dx: Float = 0f,
    dy: Float = 0f,
    frameAfterDown: Boolean = false,
) {
    val start = SystemClock.uptimeMillis()
    val events =
        listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP)
    for ((i, action) in events.withIndex()) {
        val event = MotionEvent.obtain(start, start + i * NOTICE_FRAME_MS, action, x + dx * i, y + dy * i, NO_MODIFIERS)
        try {
            dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
        if (frameAfterDown && action == MotionEvent.ACTION_DOWN) settleShell(NEXT_FRAME)
    }
}

// Inputs use mdpi touch coordinates and exact virtual animation frames.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class BannerHostTest : BannerFixture() {
    @Test
    fun exitBeginsAtFourSecondsAndStaleGesturesAreIgnored() =
        mounted { view ->
            assertEquals(notice, shown.advance(bannerInput, 3_999L).banner)
            val before = compositions
            assertTrue(before > 0)
            val retained = view.tapAction()
            current.value = shown.advance(bannerInput, 4_000L).banner
            assertNull(current.value)
            view.settleShell(50)
            assertFalse(retained())
            current.value = notice.copy(seq = 8L, context = "replacement")
            view.settleShell(50)
            assertFalse(retained())
            assertTrue(actions.isEmpty())
            assertEquals(before, compositions)
        }

    @Test
    fun replacementRetiresTheOldPressBeforeTheNextFrame() =
        mounted { view ->
            val retained = view.tapAction()
            val next = notice.copy(seq = 8L, context = "replacement")
            current.value = next
            assertFalse(retained())
            assertTrue(actions.isEmpty())
            view.settleShell(50)
            assertTrue(view.tapAction()())
            assertEquals(listOf<BannerAction<String>>(BannerAction.Open(next.context)), actions)
        }

    @Test
    fun updatingOnlyThePreviewKeepsTheSamePressAndShowsTheNewText() =
        mounted { view ->
            val retained = view.tapAction()
            val updated = notice.copy(preview = "Updated line")
            current.value = updated
            view.settleShell(1)
            val card = view.shellNodes().single { it.noticeDescription() != null }
            assertEquals(noticeStyle(false).description(updated), card.noticeDescription())
            assertTrue(retained())
            assertEquals(listOf<BannerAction<String>>(BannerAction.Open(updated.context)), actions)
        }

    @Test
    fun swipingAwayABannerRetiresItsPressThroughoutExit() =
        mounted(removeOnDismiss = true) { view ->
            val retained = view.tapAction()
            view.gesture(180f, 60f, dy = -42f)
            assertNull(current.value)
            assertFalse(retained())
            view.settleShell(14) // The gesture already advanced three frames after lift.
            assertFalse(retained())
            assertEquals(listOf<BannerAction<String>>(BannerAction.DismissOverlay(notice.seq)), actions)
        }

    @Test
    fun swipeDismissesOnlyOverlay() =
        mounted { view ->
            view.gesture(180f, 60f, dy = 42f)
            assertTrue(actions.isEmpty())
            view.gesture(180f, 60f, dy = -42f)
            view.gesture(180f, 60f, dx = 42f)
            assertEquals(List<BannerAction<String>>(2) { BannerAction.DismissOverlay(notice.seq) }, actions)
            val result = shown.advance(bannerInput, 0L, BannerWindow(dismissed = notice.seq))
            assertNull(result.banner)
            assertEquals(shown.lockStack, result.lockStack)
            assertEquals(shown.badges, result.badges)
        }

    @Test
    fun pressBeginningOnAnInvisibleBannerCannotOpenItAsItFadesIn() {
        current.value = null
        val style = noticeStyle(false)
        var rowTaps = 0
        withShell({
            StudioTheme(reduceMotion = true) {
                Column {
                    bannerOverlay(current, style, arrivalTheme().motion) { actions.add(it) }
                    Spacer(Modifier.fillMaxWidth().height(84.dp).clickable { rowTaps++ })
                }
            }
        }) { view ->
            fun row() =
                view.shellNodes().single { SemanticsActions.OnClick in it.config && it.noticeDescription() == null }

            val original = row().boundsInRoot
            current.value = notice
            view.settleShell(1)
            val shifted = row().boundsInRoot
            assertTrue(shifted.top > original.top)
            assertTrue(view.shellNodes().none { it.noticeDescription() != null })
            val x = original.center.x
            val y = (original.top + shifted.top) / 2
            view.gesture(x, y, frameAfterDown = true)
            view.settleShell(50)
            assertTrue(actions.isEmpty())
            assertEquals(0, rowTaps)
            assertEquals(shifted, row().boundsInRoot)
            view.gesture(x, y)
            assertEquals(listOf<BannerAction<String>>(BannerAction.Open(notice.context)), actions)
            assertEquals(0, rowTaps)
        }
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
}
