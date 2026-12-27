package studio.ui.phone

import android.os.SystemClock
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.snap
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import studio.kernel.StoryInstant
import studio.ui.kit.Studio
import studio.ui.phone.shell.ShadePull
import studio.ui.phone.shell.StatusProfile
import studio.ui.phone.shell.rememberShadePull
import studio.ui.phone.shell.shadeLayer
import studio.ui.phone.shell.statusBar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class StatusHandleTest {
    private val time = mutableStateOf(StoryInstant(MIDNIGHT))
    private val profile = StatusProfile("Carrier", CHARGE, time.value)
    private lateinit var pull: ShadePull

    @Test
    fun labelledActionAndBothEdgesOpenTheShadeWithoutStealingTaps() {
        for (scale in listOf(NORMAL_TYPE, LARGE_TYPE, DOUBLE_TYPE)) {
            var taps = NO_TAPS
            mounted(scale, { taps++ }) { _, view ->
                val nodes = view.shellNodes()
                val handle = nodes.single { it.config.contains(SemanticsActions.CustomActions) }
                val bounds = handle.boundsInRoot
                val minimum = TARGET_DP * view.resources.displayMetrics.density
                assertTrue(bounds.width >= minimum && bounds.height >= minimum, "At $scale× measured $bounds")
                assertFalse(handle.config.contains(SemanticsActions.OnClick))
                val next = nodes.single { it.config.contains(SemanticsActions.OnClick) }.boundsInRoot
                assertEquals(bounds.bottom, next.top)

                val action = handle.config[SemanticsActions.CustomActions].single()
                assertEquals("Alerts", action.label)
                assertTrue(action.action())
                view.closeWithBack()
                for (y in listOf(bounds.top + EDGE_PX, bounds.bottom - EDGE_PX)) {
                    val start = Offset(bounds.center.x, y)
                    view.gesture(start, start.copy(y = view.height * HALF))
                    view.closeWithBack()
                }
                view.gesture(bounds.center)
                assertFalse(pull.shown)
                assertEquals(NO_TAPS, taps)
                view.gesture(Offset(next.center.x, next.top + EDGE_PX))
                assertEquals(ONE_TAP, taps)
                assertFalse(pull.shown)
            }
        }
    }

    @Test
    fun closingWithBackRequiresAFreshAlertsAction() {
        mounted(NORMAL_TYPE, {}) { _, view ->
            val retained = view.alerts().single()
            assertTrue(retained.action())
            view.settleShell()
            assertTrue(pull.ready)
            val covered = view.alerts(unmerged = true)
            view.closeWithBack()
            for (old in covered + retained) {
                assertFalse(old.action())
                assertFalse(pull.shown)
            }
            assertTrue(view.alerts().single().action())
            view.closeWithBack()
        }
    }

    @Test
    fun immediateActivityResumeRetiresTheOldAlertsAction() {
        mounted(NORMAL_TYPE, {}) { activity, view ->
            val retained = view.alerts().single()
            activity.pause().resume()
            assertFalse(retained.action())
            assertFalse(pull.shown)
            view.settleShell()
            assertFalse(retained.action())
            assertFalse(pull.shown)
            assertTrue(view.alerts().single().action())
            view.closeWithBack()
        }
    }

    private fun ComposeView.alerts(unmerged: Boolean = false) =
        shellNodes(unmerged)
            .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            .filter { it.label == "Alerts" }

    private fun mounted(
        scale: Float,
        onTap: () -> Unit,
        check: (ActivityController<ComponentActivity>, ComposeView) -> Unit,
    ) {
        withShellActivity({
            val density = Density(LocalDensity.current.density, scale)
            CompositionLocalProvider(LocalDensity provides density) {
                pull = rememberShadePull { snap() }
                shadeLayer(pull, {
                    Column {
                        statusBar(time, profile, Studio.type.meta, pull.openHandle("Alerts")) {}
                        BasicText("Next", Modifier.fillMaxWidth().height(TARGET_DP.dp).clickable(onClick = onTap))
                    }
                }) { BasicText("Panel") }
            }
        }, check = check)
    }

    private fun ComposeView.closeWithBack() {
        settleShell()
        assertTrue(pull.ready)
        assertTrue("Panel" in shellText())
        (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
        settleShell()
        assertFalse(pull.shown)
        assertFalse("Panel" in shellText())
    }

    private fun ComposeView.gesture(
        start: Offset,
        end: Offset = start,
    ) {
        val down = SystemClock.uptimeMillis()

        fun send(
            action: Int,
            point: Offset,
        ) {
            val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, point.x, point.y, NO_META)
            try {
                dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
            settleShell()
        }
        send(MotionEvent.ACTION_DOWN, start)
        if (start != end) send(MotionEvent.ACTION_MOVE, end)
        send(MotionEvent.ACTION_UP, end)
    }

    private companion object {
        const val MIDNIGHT = 0L
        const val CHARGE = 75
        const val NORMAL_TYPE = 1f
        const val LARGE_TYPE = 1.3f
        const val DOUBLE_TYPE = 2f
        const val TARGET_DP = 48
        const val HALF = 0.5f
        const val EDGE_PX = 1f
        const val NO_TAPS = 0
        const val ONE_TAP = 1
        const val NO_META = 0
    }
}
