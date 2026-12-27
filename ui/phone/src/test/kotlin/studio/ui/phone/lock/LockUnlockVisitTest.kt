package studio.ui.phone.lock

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.lockSample
import studio.ui.phone.lockStyle
import studio.ui.phone.noticeDescription
import studio.ui.phone.settleShell
import studio.ui.phone.shell.ShadePull
import studio.ui.phone.shell.rememberShadePull
import studio.ui.phone.shell.shadeLayer
import studio.ui.phone.shellNodes
import studio.ui.phone.withShellActivity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class LockUnlockVisitTest {
    private val actions = mutableListOf<Unlock<String>>()

    @Test
    fun onlyTheFreshClockCanUnlockAfterResume() = checkHeading(timed = true)

    @Test
    fun onlyTheFreshUntimedButtonCanUnlockAfterResume() = checkHeading(timed = false)

    private fun checkHeading(timed: Boolean) {
        val sample = lockSample(360L, emptyList())
        val screen = if (timed) sample else sample.copy(minute = null)
        withShellActivity({ lockSurface(screen, lockStyle(true), onUnlock = actions::add) }) { activity, view ->
            val held = view.unlockAction()
            activity.pause()
            assertFalse(held())
            activity.resume()
            assertFalse(held())
            view.settleShell()
            assertFalse(held())
            assertTrue(actions.isEmpty())
            assertTrue(view.unlockAction().invoke())
            assertEquals(listOf<Unlock<String>>(Unlock.Home), actions)
        }
    }

    @Test
    fun dismissingTheShadeCannotReviveThePreviousClock() = checkShade(settle = true)

    @Test
    fun openingAndClosingTheShadeBetweenFramesRetiresTheClock() = checkShade(settle = false)

    private fun checkShade(settle: Boolean) {
        lateinit var pull: ShadePull
        withShellActivity({
            pull = rememberShadePull { snap() }
            shadeLayer(pull, {
                Box(pull.handle)
                lockSurface(lockSample(360L, emptyList()), lockStyle(true), onUnlock = actions::add)
            }) {}
        }) { _, view ->
            val held = view.unlockAction()
            val handle = view.shellNodes().single { it.config.contains(SemanticsActions.CustomActions) }
            assertTrue(handle.config[SemanticsActions.CustomActions].single().action())
            assertTrue(pull.shown)
            if (settle) {
                assertFalse(held())
                view.settleShell()
                assertTrue(pull.ready)
            }
            pull.dismiss()
            if (settle) view.settleShell()
            assertFalse(pull.shown)
            assertFalse(held())
            if (!settle) {
                view.settleShell()
                assertFalse(held())
            }
            assertTrue(actions.isEmpty())
            assertTrue(view.unlockAction().invoke())
            assertEquals(listOf<Unlock<String>>(Unlock.Home), actions)
        }
    }

    private fun ComposeView.unlockAction(): () -> Boolean {
        val heading = shellNodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnClick) }.single()
        return checkNotNull(heading.action)
    }

    @Test
    fun liftingBeforeTheFirstResumedFrameCannotFinishAnOldSwipe() = checkGesture(68f, settle = false)

    @Test
    fun returningMidSwipeResetsTravelBeforeLift() = checkGesture(68f, settle = true)

    @Test
    fun aHeldRowCannotBorrowTheResumedTap() = checkGesture(0f, settle = true)

    private fun checkGesture(
        travel: Float,
        settle: Boolean,
    ) {
        var screen by mutableStateOf(lockSample(360L, listOf(1)))
        withShellActivity({ lockSurface(screen, lockStyle(true), onUnlock = actions::add) }) { activity, view ->
            val start = view.rowCenter()
            val end = start.copy(y = start.y - travel)

            fun press(): Long {
                val down = SystemClock.uptimeMillis()
                view.touch(down, MotionEvent.ACTION_DOWN, start)
                if (travel > 0f) view.touch(down, MotionEvent.ACTION_MOVE, end)
                view.settleShell()
                assertEquals(end, view.rowCenter())
                return down
            }

            val held = press()
            activity.pause()
            if (travel == 0f) {
                val group = screen.rows.single()
                val update = group.copy(newest = group.newest.copy(preview = "Changed"))
                screen = screen.copy(rows = screen.rows.replacingAt(0, update))
            }
            activity.resume()
            if (settle) {
                view.settleShell()
                assertEquals(start, view.rowCenter())
                if (travel == 0f) {
                    assertTrue(view.shellNodes().any { it.noticeDescription()?.contains("Changed") == true })
                }
            }
            view.touch(held, MotionEvent.ACTION_UP, end)
            view.settleShell()
            assertTrue(actions.isEmpty())
            assertEquals(start, view.rowCenter())
            view.touch(press(), MotionEvent.ACTION_UP, end)
            view.settleShell()
            val expected = if (travel > 0f) Unlock.Home else Unlock.Open("context-0")
            assertEquals(listOf<Unlock<String>>(expected), actions)
        }
    }

    private fun ComposeView.rowCenter() = shellNodes().single { it.noticeDescription() != null }.boundsInRoot.center

    private fun ComposeView.touch(
        down: Long,
        action: Int,
        at: Offset,
    ) {
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, at.x, at.y, 0)
        try {
            dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }
}
