package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.ui.phone.lock.Unlock
import studio.ui.phone.lock.lockSurface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class LockGesturesTest {
    private val sample = mutableStateOf(lockSample(360L, listOf(1)))
    private val actions = mutableListOf<Unlock<String>>()

    private fun exercise(check: ComposeView.() -> Unit) =
        withShell({ lockSurface(sample.value, lockStyle(true), onUnlock = actions::add) }, check)

    private fun ComposeView.row() = shellNodes().single { it.noticeDescription() != null }.boundsInRoot

    private fun ComposeView.clock() =
        shellNodes()
            .single { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == "06:00" } == true
            }.boundsInRoot

    @Test
    fun upwardDragsFromEdgeSideClockAndRowMoveThePageAndOpenOnlyHome() =
        exercise {
            val clock = clock()
            val row = row()
            for (start in listOf(Offset(180f, height - 2f), Offset(9f, 500f), clock.center, row.center)) {
                val down = SystemClock.uptimeMillis()
                touch(down, MotionEvent.ACTION_DOWN, start)
                touch(down, MotionEvent.ACTION_MOVE, start.copy(y = start.y - 32f))
                settleShell()
                assertEquals(clock.top - 32f, clock().top, "clock from $start")
                assertEquals(row.top - 32f, row().top, "row from $start")
                assertTrue(actions.isEmpty())
                val end = start.copy(y = start.y - 68f)
                touch(down, MotionEvent.ACTION_MOVE, end)
                touch(down, MotionEvent.ACTION_UP, end)
                settleShell()
                assertEquals(listOf<Unlock<String>>(Unlock.Home), actions, "from $start")
                actions.clear()
            }
        }

    @Test
    fun shortAndCancelledPullsDoNotOpenHomeOrTheRow() =
        exercise {
            val start = row().center
            for ((dy, action) in listOf(40f to MotionEvent.ACTION_UP, 80f to MotionEvent.ACTION_CANCEL)) {
                val down = SystemClock.uptimeMillis()
                val end = start.copy(y = start.y - dy)
                touch(down, MotionEvent.ACTION_DOWN, start)
                touch(down, MotionEvent.ACTION_MOVE, end)
                touch(down, action, end)
                settleShell()
                assertTrue(actions.isEmpty())
                assertEquals(start, row().center)
            }
        }

    @Test
    fun rowTapKeepsItsTargetWhileANewNoticeArrives() =
        exercise {
            val start = row().center
            val down = SystemClock.uptimeMillis()
            touch(down, MotionEvent.ACTION_DOWN, start)
            sample.value = lockSample(360L, listOf(1, 1))
            settleShell()
            assertEquals(start, row().center)
            touch(down, MotionEvent.ACTION_UP, start)
            settleShell()
            assertEquals(listOf<Unlock<String>>(Unlock.Open("context-0")), actions)
            assertEquals(2, shellNodes().count { it.noticeDescription() != null })
        }

    @Test
    fun oneAccessibleUnlockEvenWithNoNotice() =
        exercise {
            sample.value = lockSample(360L, emptyList())
            settleShell()
            val unlock = shellNodes().mapNotNull { it.config.getOrNull(SemanticsActions.OnClick) }.single()
            assertEquals("Unlock", unlock.label)
            assertTrue(unlock.action?.invoke() == true)
            assertEquals(listOf<Unlock<String>>(Unlock.Home), actions)
        }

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
