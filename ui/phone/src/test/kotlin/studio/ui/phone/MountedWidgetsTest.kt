package studio.ui.phone

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryInstant
import studio.ui.kit.StudioTheme
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.lock.LockWidget
import studio.ui.phone.lock.LockWidgets
import studio.ui.phone.lock.WidgetSelection
import studio.ui.phone.lock.lockSurface
import studio.ui.phone.lock.widgetSlot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Synthetic title events straddle midnight without changing the device clock.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MountedWidgetsTest {
    @Test
    fun sameMinuteLeavesTheCountAloneAndAFalseConditionRemovesIt() {
        val countdown = LockWidget.Countdown("Due", StoryInstant(1441L))
        val initial = WidgetSelection(StoryInstant(1439L), listOf(countdown))
        val fields = MutableStateFlow(initial)
        var updates = 0
        val widgets =
            LockWidgets({ key, text -> "$key $text" }) { label, remaining ->
                updates++
                "$label $remaining"
            }
        withShell({
            StudioTheme(arrivalTitle.manifest.phone) {
                val theme = arrivalTheme()
                val rows = remember { widgets.observe(fields) }.collectAsState(emptyList())
                val minute = fields.collectAsState().value.minute
                lockSurface(
                    LockScreen(minute, emptyList()),
                    theme.lock,
                    { widgetSlot(rows, theme.lock.heading.date) },
                ) {}
            }
        }) { view ->
            assertTrue("Due 2" in view.shellText())
            fields.value = initial.copy()
            view.settleShell()
            assertEquals(1, updates)
            fields.value = initial.copy(minute = initial.minute + 1L)
            view.settleShell()
            assertTrue("Due 1" in view.shellText())
            assertEquals(2, updates)
            fields.value = fields.value.copy(visible = emptyList())
            view.settleShell()
            assertFalse(view.shellText().any { it.startsWith("Due") })
        }
    }
}
